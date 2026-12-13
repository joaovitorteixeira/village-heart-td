package dev.jvthecoder.tdcore.wave;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The route monsters take from a Spawn Portal to the Heart of the Village. Players don't draw it: it is the
 * shortest walk a zombie-sized mob can find, so walls and buildings bend it. When the Heart is sealed off
 * the route stops at the wall nearest to it, and mobs break through from there (see FollowLaneGoal).
 *
 * <p>Routes are worked out with one long path search (far longer than a mob's own follow range) and kept
 * for a few seconds, so building a wall shows up in the Path Lens and in the mobs' walk shortly after.
 */
public final class LaneRoutes {
    /** How long a route is reused before it is searched again. */
    private static final int REFRESH_TICKS = 40;
    private static final int MAX_VISITED_NODES = 12000;
    /** Blocks of room around the Portal and the Heart for the search to go around things. */
    private static final int MARGIN = 24;

    /**
     * @param nodes       the blocks a mob stands on along the way, Portal first
     * @param reachesCore false if the Heart is walled in: the route ends where the mobs will start digging
     */
    public record Route(List<BlockPos> nodes, boolean reachesCore) {
        public static final Route EMPTY = new Route(List.of(), false);

        /** Walking length in blocks (a diagonal step counts as about 1.4). */
        public int length() {
            double total = 0;
            for (int i = 1; i < nodes.size(); i++) {
                total += Math.sqrt(nodes.get(i).distSqr(nodes.get(i - 1)));
            }
            return (int) Math.round(total);
        }
    }

    private record Cached(long time, BlockPos core, Route route) {
    }

    private static final Map<ServerLevel, Map<BlockPos, Cached>> CACHE = new WeakHashMap<>();

    private LaneRoutes() {
    }

    /** The current route from {@code portal} to the Heart, or {@link Route#EMPTY} if there's no Heart here. */
    public static Route route(ServerLevel level, BlockPos portal) {
        WaveDirector director = WaveDirector.get(level.getServer());
        BlockPos core = director.getCorePos();
        if (core == null || !level.dimension().equals(director.getCoreDimension())) {
            return Route.EMPTY;
        }
        Map<BlockPos, Cached> routes = CACHE.computeIfAbsent(level, l -> new java.util.HashMap<>());
        Cached cached = routes.get(portal);
        long now = level.getGameTime();
        if (cached == null || !cached.core().equals(core) || now - cached.time() >= REFRESH_TICKS || now < cached.time()) {
            cached = new Cached(now, core, compute(level, portal, core));
            routes.put(portal.immutable(), cached);
        }
        return cached.route();
    }

    /** Forgets every stored route, so the next request searches again (a Heart or Portal moved). */
    public static void clear() {
        CACHE.clear();
    }

    static Route compute(ServerLevel level, BlockPos portal, BlockPos core) {
        Zombie probe = EntityType.ZOMBIE.create(level);
        if (probe == null) {
            return Route.EMPTY;
        }
        BlockPos start = portal.above();
        probe.moveTo(start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 0F, 0F);

        BlockPos min = new BlockPos(Math.min(start.getX(), core.getX()) - MARGIN, Math.min(start.getY(), core.getY()) - MARGIN / 2,
                Math.min(start.getZ(), core.getZ()) - MARGIN);
        BlockPos max = new BlockPos(Math.max(start.getX(), core.getX()) + MARGIN, Math.max(start.getY(), core.getY()) + MARGIN / 2,
                Math.max(start.getZ(), core.getZ()) + MARGIN);
        PathNavigationRegion region = new PathNavigationRegion(level, min, max);

        Set<BlockPos> targets = new HashSet<>();
        for (Direction side : new Direction[]{Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            targets.add(core.relative(side));
        }
        float range = (float) Math.sqrt(start.distSqr(core)) + MARGIN * 2;
        WalkNodeEvaluator evaluator = new WalkNodeEvaluator();
        evaluator.setCanPassDoors(true);
        PathFinder finder = new PathFinder(evaluator, MAX_VISITED_NODES);
        @Nullable Path path = finder.findPath(region, probe, targets, range, 1, 1.0F);
        if (path == null || path.getNodeCount() == 0) {
            return Route.EMPTY;
        }
        List<BlockPos> nodes = new ArrayList<>(path.getNodeCount());
        for (int i = 0; i < path.getNodeCount(); i++) {
            nodes.add(path.getNodePos(i).immutable());
        }
        return new Route(List.copyOf(nodes), path.canReach());
    }
}

package dev.jvthecoder.tdcore.wave.goal;

import dev.jvthecoder.tdcore.api.EnemyBehavior;
import dev.jvthecoder.tdcore.config.TdConfig;
import dev.jvthecoder.tdcore.core.CoreBlockEntity;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.wave.LaneRoutes;
import dev.jvthecoder.tdcore.wave.WaveDirector;
import dev.jvthecoder.tdcore.wave.WaveMobs;
import dev.jvthecoder.tdcore.wave.role.EnemyRole;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

/**
 * Walks a wave mob along its Portal's route (see {@link LaneRoutes}) a few blocks at a time, then to the
 * Core. Pathing only to a point just ahead keeps each path search short. If the mob stops making progress, it breaks
 * the block in its way, so players can slow a lane with walls but can't seal the Core.
 */
public class FollowLaneGoal extends Goal {
    /** How many route steps ahead of itself a mob walks to; short paths stay cheap and well inside its follow range. */
    private static final int LOOKAHEAD = 10;
    private static final double CORE_REACHED_SQR = 2.0 * 2.0;
    /** A mob breaks a block only from this close (blocks from the block's center). */
    private static final double DIG_REACH = 2.6;
    /** Within this (squared, horizontal) of the Core, a mob that can't touch it digs its way in. */
    private static final double CORE_DIG_RANGE_SQR = 3.0 * 3.0;
    private static final int REPATH_TICKS = 40;
    private static final int PROGRESS_CHECK_TICKS = 20;
    /** Moved less than this (squared) between checks counts as no progress. */
    private static final double STUCK_DISTANCE = 0.5;
    /** Wave tag flag: the mob is breaking a block, braced against knockback (see WaveEvents). */
    public static final String DIGGING = "Digging";
    private static final double STUCK_DISTANCE_SQR = STUCK_DISTANCE * STUCK_DISTANCE;

    private final Mob mob;
    private int repathTicks;
    private int checkTicks;
    private int stuckChecks;
    private Vec3 lastCheckPos = Vec3.ZERO;
    private double lastCheckDist = Double.MAX_VALUE;
    /** How far along its route the mob is (the nearest route step), and where it was at the last check. */
    private int routeIndex = -1;
    private int lastCheckRouteIndex = -1;
    @Nullable
    private BlockPos digPos;
    private int digTicks;
    private int digNeeded;

    public FollowLaneGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        // A target the mob can't reach (WaveEvents drops those) never stops the lane.
        return mob.getTarget() == null && destination() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        repathTicks = 0;
        checkTicks = 0;
        stuckChecks = 0;
        lastCheckPos = mob.position();
        lastCheckDist = Double.MAX_VALUE;
        lastCheckRouteIndex = -1;
    }

    @Override
    public void stop() {
        // Keep the block being broken and its progress: a mob pulled away for a moment (a hit, a target that
        // turned out unreachable) picks the same block up where it left off.
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        BlockPos dest = destination();
        if (dest == null) {
            return;
        }
        boolean headingForCore = dest.equals(director().getCorePos());
        if (digPos != null) {
            tickDigging();
            return;
        }
        if (headingForCore && CoreBlockEntity.isTouching(mob, dest)) {
            // At the Core: stand and let the Core's contact damage do the rest.
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(Vec3.atCenterOf(dest));
            return;
        }
        if (headingForCore && nearCore(dest) && TdConfig.MOBS_BREAK_BLOCKS.get() && digTowardCore(dest)) {
            return;
        }
        if (headingForCore && mob.distanceToSqr(Vec3.atCenterOf(dest)) <= CORE_REACHED_SQR) {
            // Next to the Core but not touching, with nothing to break: stand still rather than circle.
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(Vec3.atCenterOf(dest));
            return;
        }
        if (--repathTicks <= 0 || mob.getNavigation().isDone()) {
            repathTicks = REPATH_TICKS;
            mob.getNavigation().moveTo(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5, 1.0);
        }
        if (++checkTicks >= PROGRESS_CHECK_TICKS) {
            checkTicks = 0;
            // Stuck means no progress toward the destination, not "didn't move": a mob knocked back by
            // arrows and walking forward again moves plenty but gets nowhere.
            double distNow = Math.sqrt(horizontalDistSqr(dest));
            boolean moved = mob.position().distanceToSqr(lastCheckPos) >= STUCK_DISTANCE_SQR;
            // The destination moves ahead along the route as the mob walks, so moving along the route counts too.
            boolean closer = lastCheckDist - distNow >= STUCK_DISTANCE || routeIndex > lastCheckRouteIndex;
            stuckChecks = moved && closer ? 0 : stuckChecks + 1;
            if (blockedPathEndsHere() && blockAhead(dest) != null) {
                stuckChecks = Math.max(stuckChecks, 99); // the path itself says the way is shut
            }
            lastCheckPos = mob.position();
            lastCheckDist = distNow;
            lastCheckRouteIndex = routeIndex;
            // Sappers start breaking walls as soon as they stall; others wait a little longer. A role
            // (Digger, Warp Mage...) can change the wait and handle the block its own way.
            EnemyRole role = WaveMobs.role(mob);
            int patience = WaveMobs.isSapper(mob) ? 1 : 2;
            if (role != null) {
                patience = Math.max(1, role.lanePatience(patience));
            }
            if (stuckChecks >= patience) {
                if (role != null && role.behaviors().stream().anyMatch(b -> b.onLaneBlocked(mob, dest))) {
                    stuckChecks = 0;
                } else if (TdConfig.MOBS_BREAK_BLOCKS.get()) {
                    startDigging(dest);
                }
            }
        }
    }

    // ---- Lane --------------------------------------------------------------------------------

    private WaveDirector director() {
        return WaveDirector.get(((ServerLevel) mob.level()).getServer());
    }

    /**
     * A point a little way ahead along the Portal's route (see {@link LaneRoutes}), or the Core near the end.
     * The mob finds itself on the route each time, so a route that bends around a new wall is picked up at
     * once. Null if there's no Core here.
     */
    @Nullable
    private BlockPos destination() {
        if (!(mob.level() instanceof ServerLevel level)) {
            return null;
        }
        WaveDirector director = WaveDirector.get(level.getServer());
        BlockPos core = director.getCorePos();
        if (core == null || !level.dimension().equals(director.getCoreDimension())) {
            return null;
        }
        BlockPos portal = WaveMobs.portal(mob);
        List<BlockPos> route = portal == null ? List.of() : LaneRoutes.route(level, portal).nodes();
        if (route.isEmpty()) {
            routeIndex = -1;
            return core;
        }
        int nearest = 0;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < route.size(); i++) {
            BlockPos node = route.get(i);
            double dx = mob.getX() - (node.getX() + 0.5);
            double dy = (mob.getY() - node.getY()) * 2;
            double dz = mob.getZ() - (node.getZ() + 0.5);
            double d = dx * dx + dy * dy + dz * dz;
            if (d <= best) {
                best = d;
                nearest = i;
            }
        }
        routeIndex = nearest;
        int ahead = nearest + LOOKAHEAD;
        // Near the end of the route: go for the Core (and dig toward it if the route stopped at a wall).
        return ahead >= route.size() - 1 ? core : route.get(ahead);
    }

    // ---- Breaking blocked lanes --------------------------------------------------------------

    private void startDigging(BlockPos dest) {
        BlockPos block = blockAhead(dest);
        if (block != null) {
            beginDig(block);
        }
    }

    /**
     * The first breakable block in the way toward {@code dest}: right in front first, then up to 3 blocks
     * ahead (a mob knocked back off a wall), at feet, head and one above. Null if the way is clear.
     */
    @Nullable
    private BlockPos blockAhead(BlockPos dest) {
        Direction facing = Direction.getNearest(dest.getX() + 0.5 - mob.getX(), 0, dest.getZ() + 0.5 - mob.getZ());
        for (int ahead = 1; ahead <= 3; ahead++) {
            BlockPos feet = mob.blockPosition().relative(facing, ahead);
            for (BlockPos candidate : new BlockPos[]{feet, feet.above(), feet.above(2)}) {
                if (canBreak(candidate)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    /** The mob's path stops short of its destination (something blocks it) and the mob is near that end. */
    private boolean blockedPathEndsHere() {
        net.minecraft.world.level.pathfinder.Path path = mob.getNavigation().getPath();
        if (path == null || path.canReach() || path.getEndNode() == null) {
            return false;
        }
        BlockPos end = path.getEndNode().asBlockPos();
        return horizontalDistSqr(end) <= 3.0 * 3.0;
    }

    private double horizontalDistSqr(BlockPos pos) {
        double dx = mob.getX() - (pos.getX() + 0.5);
        double dz = mob.getZ() - (pos.getZ() + 0.5);
        return dx * dx + dz * dz;
    }

    private boolean nearCore(BlockPos core) {
        double dx = mob.getX() - (core.getX() + 0.5);
        double dz = mob.getZ() - (core.getZ() + 0.5);
        double dy = mob.getY() - core.getY();
        return dx * dx + dz * dz <= CORE_DIG_RANGE_SQR && dy > -3.0 && dy < 4.0;
    }

    /**
     * Close to the Core but not touching it (it's buried, or walled in): break the block between the mob and
     * the Core, or walk into the gap if there is one. The Core's side nearest to the mob is chosen, which is
     * the block under its feet when it stands on top. Returns false if nothing could be done.
     */
    private boolean digTowardCore(BlockPos core) {
        Vec3 at = mob.position();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (Direction side : new Direction[]{Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            BlockPos next = core.relative(side);
            double d = Vec3.atCenterOf(next).distanceToSqr(at);
            if (d < bestDist) {
                bestDist = d;
                best = next;
            }
        }
        if (best == null) {
            return false;
        }
        if (canBreak(best)) {
            beginDig(best);
            return true;
        }
        if (mob.level().getBlockState(best).getCollisionShape(mob.level(), best).isEmpty()) {
            // An open side: step into it (from there the mob touches the Core).
            if (mob.getNavigation().isDone()) {
                mob.getNavigation().moveTo(best.getX() + 0.5, best.getY(), best.getZ() + 0.5, 1.0);
            }
            return true;
        }
        return false;
    }

    private void beginDig(BlockPos candidate) {
        BlockState state = mob.level().getBlockState(candidate);
        float hardness = state.getDestroySpeed(mob.level(), candidate);
        digPos = candidate;
        digTicks = 0;
        WaveMobs.roleData(mob).putBoolean(DIGGING, true);
        digNeeded = Mth.clamp(Math.round(20 + hardness * 30), 20, TdConfig.MAX_DIG_TICKS.get());
        EnemyRole role = WaveMobs.role(mob);
        if (role != null) {
            for (EnemyBehavior behavior : role.behaviors()) {
                digNeeded = Math.max(1, behavior.digTicks(mob, candidate, state, digNeeded));
            }
        }
        mob.getNavigation().stop();
    }

    private void tickDigging() {
        BlockPos pos = digPos;
        // Gone, or the mob ended up far from it (a Warp, a fall).
        double distSqr = pos == null ? 0 : mob.distanceToSqr(Vec3.atCenterOf(pos));
        if (pos == null || !canBreak(pos) || distSqr > 8.0 * 8.0) {
            stopDigging();
            return;
        }
        if (distSqr > DIG_REACH * DIG_REACH) {
            // Knocked back (arrows, a sword): walk back to the block and carry on where it left off.
            // Steer straight at it: a path to a solid block often ends where the mob already stands.
            mob.getNavigation().stop();
            mob.getMoveControl().setWantedPosition(pos.getX() + 0.5, mob.getY(), pos.getZ() + 0.5, 1.0);
            return;
        }
        mob.getNavigation().stop();
        mob.getLookControl().setLookAt(Vec3.atCenterOf(pos));
        if (digTicks % 20 == 0) {
            mob.swing(InteractionHand.MAIN_HAND);
        }
        digTicks++;
        mob.level().destroyBlockProgress(mob.getId(), pos, Math.min(9, digTicks * 10 / digNeeded));
        if (digTicks >= digNeeded) {
            mob.level().destroyBlock(pos, true, mob);
            stopDigging();
            stuckChecks = 0;
            repathTicks = 0;
        }
    }

    private void stopDigging() {
        WaveMobs.roleData(mob).remove(DIGGING);
        if (digPos != null) {
            mob.level().destroyBlockProgress(mob.getId(), digPos, -1);
            digPos = null;
        }
    }

    /** Solid, breakable, and not one of the pack's own key blocks. */
    private boolean canBreak(BlockPos pos) {
        BlockState state = mob.level().getBlockState(pos);
        return !state.isAir()
                && state.getFluidState().isEmpty()
                && state.getDestroySpeed(mob.level(), pos) >= 0
                && !state.getCollisionShape(mob.level(), pos).isEmpty()
                && !state.is(TdRegistries.CORE.get())
                && !state.is(TdRegistries.SPAWN_PORTAL.get());
    }
}

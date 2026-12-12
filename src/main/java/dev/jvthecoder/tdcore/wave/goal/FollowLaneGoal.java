package dev.jvthecoder.tdcore.wave.goal;

import dev.jvthecoder.tdcore.config.TdConfig;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.wave.WaveDirector;
import dev.jvthecoder.tdcore.wave.WaveMobs;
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
 * Walks a wave mob along its Portal's lane, one waypoint at a time, then to the Core. Pathing only
 * between nearby waypoints keeps each path search short. If the mob stops making progress, it breaks
 * the block in its way, so players can slow a lane with walls but can't seal the Core.
 */
public class FollowLaneGoal extends Goal {
    private static final double WAYPOINT_REACHED = 2.5;
    private static final double CORE_REACHED_SQR = 2.0 * 2.0;
    private static final int REPATH_TICKS = 40;
    private static final int PROGRESS_CHECK_TICKS = 20;
    /** Moved less than this (squared) between checks counts as no progress. */
    private static final double STUCK_DISTANCE_SQR = 0.5 * 0.5;

    private final Mob mob;
    private int repathTicks;
    private int checkTicks;
    private int stuckChecks;
    private Vec3 lastCheckPos = Vec3.ZERO;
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
    }

    @Override
    public void stop() {
        stopDigging();
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        BlockPos dest = destination();
        if (dest == null) {
            return;
        }
        boolean headingForCore = dest.equals(director().getCorePos());
        if (headingForCore && mob.distanceToSqr(Vec3.atCenterOf(dest)) <= CORE_REACHED_SQR) {
            // At the Core: stand and let the Core's contact damage do the rest.
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(Vec3.atCenterOf(dest));
            return;
        }
        if (digPos != null) {
            tickDigging();
            return;
        }
        if (--repathTicks <= 0 || mob.getNavigation().isDone()) {
            repathTicks = REPATH_TICKS;
            mob.getNavigation().moveTo(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5, 1.0);
        }
        if (++checkTicks >= PROGRESS_CHECK_TICKS) {
            checkTicks = 0;
            stuckChecks = mob.position().distanceToSqr(lastCheckPos) < STUCK_DISTANCE_SQR ? stuckChecks + 1 : 0;
            lastCheckPos = mob.position();
            // Sappers start breaking walls as soon as they stall; others wait a little longer.
            int patience = WaveMobs.isSapper(mob) ? 1 : 2;
            if (stuckChecks >= patience && TdConfig.MOBS_BREAK_BLOCKS.get()) {
                startDigging(dest);
            }
        }
    }

    // ---- Lane --------------------------------------------------------------------------------

    private WaveDirector director() {
        return WaveDirector.get(((ServerLevel) mob.level()).getServer());
    }

    /** The next waypoint not yet reached, or the Core once the lane is done. Null if there's no Core here. */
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
        List<BlockPos> lane = portal == null ? List.of() : director.getLane(portal);
        int index = WaveMobs.waypoint(mob);
        while (index < lane.size() && reached(lane.get(index))) {
            index++;
            WaveMobs.setWaypoint(mob, index);
        }
        return index < lane.size() ? lane.get(index) : core;
    }

    private boolean reached(BlockPos waypoint) {
        double dx = mob.getX() - (waypoint.getX() + 0.5);
        double dz = mob.getZ() - (waypoint.getZ() + 0.5);
        return dx * dx + dz * dz <= WAYPOINT_REACHED * WAYPOINT_REACHED && Math.abs(mob.getY() - waypoint.getY()) < 3.0;
    }

    // ---- Breaking blocked lanes --------------------------------------------------------------

    private void startDigging(BlockPos dest) {
        Direction facing = Direction.getApproximateNearest(dest.getX() + 0.5 - mob.getX(), 0, dest.getZ() + 0.5 - mob.getZ());
        BlockPos feet = mob.blockPosition().relative(facing);
        for (BlockPos candidate : new BlockPos[]{feet, feet.above(), feet.above(2)}) {
            if (canBreak(candidate)) {
                BlockState state = mob.level().getBlockState(candidate);
                float hardness = state.getDestroySpeed(mob.level(), candidate);
                digPos = candidate;
                digTicks = 0;
                digNeeded = Mth.clamp(Math.round(20 + hardness * 30), 20, TdConfig.MAX_DIG_TICKS.get());
                mob.getNavigation().stop();
                return;
            }
        }
    }

    private void tickDigging() {
        BlockPos pos = digPos;
        if (pos == null || !canBreak(pos)) {
            stopDigging();
            return;
        }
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

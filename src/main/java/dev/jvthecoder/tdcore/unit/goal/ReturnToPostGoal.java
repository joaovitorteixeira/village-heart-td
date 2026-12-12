package dev.jvthecoder.tdcore.unit.goal;

import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** When a unit has nothing to fight, it walks back to its post. */
public class ReturnToPostGoal extends Goal {
    private static final double ARRIVED_DISTANCE_SQR = 2.0 * 2.0;

    private final UnitEntity unit;
    private final double speedModifier;

    public ReturnToPostGoal(UnitEntity unit, double speedModifier) {
        this.unit = unit;
        this.speedModifier = speedModifier;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        BlockPos post = unit.getPost();
        return post != null
                && unit.getTarget() == null
                && unit.distanceToSqr(Vec3.atBottomCenterOf(post)) > ARRIVED_DISTANCE_SQR;
    }

    @Override
    public void start() {
        moveToPost();
    }

    @Override
    public void tick() {
        if (unit.getNavigation().isDone()) {
            moveToPost();
        }
    }

    @Override
    public void stop() {
        unit.getNavigation().stop();
    }

    private void moveToPost() {
        BlockPos post = unit.getPost();
        if (post != null) {
            unit.getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, speedModifier);
        }
    }
}

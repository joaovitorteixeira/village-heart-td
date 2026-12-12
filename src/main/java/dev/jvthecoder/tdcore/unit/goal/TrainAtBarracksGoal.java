package dev.jvthecoder.tdcore.unit.goal;

import dev.jvthecoder.tdcore.barracks.Training;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * While a unit is training: walk to the Barracks and stay there. The training clock only runs while
 * the unit is close to the Barracks Board.
 */
public class TrainAtBarracksGoal extends Goal {
    private final UnitEntity unit;

    public TrainAtBarracksGoal(UnitEntity unit) {
        this.unit = unit;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return unit.isTraining();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        Training training = unit.getTraining();
        if (training == null) {
            return;
        }
        BlockPos barracks = training.barracks();
        if (unit.distanceToSqr(Vec3.atBottomCenterOf(barracks)) <= Training.AT_BARRACKS_DISTANCE * Training.AT_BARRACKS_DISTANCE) {
            unit.getNavigation().stop();
            unit.getLookControl().setLookAt(Vec3.atCenterOf(barracks));
            if (training.tick()) {
                unit.finishTraining();
            }
        } else if (unit.getNavigation().isDone()) {
            unit.getNavigation().moveTo(barracks.getX() + 0.5, barracks.getY(), barracks.getZ() + 0.5, 1.0);
        }
    }
}

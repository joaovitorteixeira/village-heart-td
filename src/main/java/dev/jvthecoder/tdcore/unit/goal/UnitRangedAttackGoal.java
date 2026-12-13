package dev.jvthecoder.tdcore.unit.goal;

import dev.jvthecoder.tdcore.api.UnitAttack;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/**
 * For RANGED classes (Archer, Mage): hold position while the target is in range and in sight, aim,
 * and fire whenever the attack is off cooldown and can be paid for. Out of range or out of sight, walk
 * toward the target; the unit's leash keeps it near its post.
 */
public class UnitRangedAttackGoal extends Goal {
    private final UnitEntity unit;
    private int repathTicks = 0;

    public UnitRangedAttackGoal(UnitEntity unit) {
        this.unit = unit;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = unit.getTarget();
        return !unit.isTraining() && unit.getAttack().role() == UnitAttack.Role.RANGED && target != null && target.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        unit.setAggressive(true); // synced: the client raises the bow
    }

    @Override
    public void stop() {
        unit.setAggressive(false);
        unit.getNavigation().stop();
    }

    @Override
    public void tick() {
        LivingEntity target = unit.getTarget();
        if (target == null) {
            return;
        }
        double range = unit.getStats().get(StatType.RANGE);
        boolean inRange = unit.distanceToSqr(target) <= range * range;
        boolean seen = unit.getSensing().hasLineOfSight(target);
        unit.getLookControl().setLookAt(target, 30.0F, 30.0F);

        if (inRange && seen) {
            unit.getNavigation().stop();
            UnitAttack attack = unit.getAttack();
            if (unit.isAttackReady() && attack.canAttack(unit, target)) {
                unit.faceTarget(target);
                if (attack.attack(unit, target)) {
                    unit.startAttackCooldown();
                }
            }
        } else if (--repathTicks <= 0) {
            repathTicks = 10;
            unit.getNavigation().moveTo(target, 1.0);
        }
    }
}

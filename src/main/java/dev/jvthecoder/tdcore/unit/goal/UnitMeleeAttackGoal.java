package dev.jvthecoder.tdcore.unit.goal;

import dev.jvthecoder.tdcore.api.UnitAttack;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

/**
 * Vanilla melee goal for units whose class attack is MELEE. The hit itself is the class attack, and
 * the time between hits is the attack's cooldown (from the attack_speed stat) instead of vanilla's
 * fixed one second.
 */
public class UnitMeleeAttackGoal extends MeleeAttackGoal {
    private final UnitEntity unit;

    public UnitMeleeAttackGoal(UnitEntity unit, double speedModifier, boolean followEvenIfNotSeen) {
        super(unit, speedModifier, followEvenIfNotSeen);
        this.unit = unit;
    }

    @Override
    public boolean canUse() {
        return isMelee() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return isMelee() && super.canContinueToUse();
    }

    private boolean isMelee() {
        return !unit.isTraining() && unit.getAttack().role() == UnitAttack.Role.MELEE;
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        if (!unit.isAttackReady()) {
            return;
        }
        UnitAttack attack = unit.getAttack();
        if (unit.isWithinMeleeAttackRange(target) && unit.getSensing().hasLineOfSight(target) && attack.canAttack(unit, target)) {
            if (attack.attack(unit, target)) {
                unit.startAttackCooldown();
            }
        }
    }
}

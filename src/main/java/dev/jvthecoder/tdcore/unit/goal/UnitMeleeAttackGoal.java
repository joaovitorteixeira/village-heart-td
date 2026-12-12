package dev.jvthecoder.tdcore.unit.goal;

import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

/**
 * Vanilla melee goal, but the time between hits comes from the unit's ATTACK_SPEED stat instead
 * of the fixed one second vanilla uses.
 */
public class UnitMeleeAttackGoal extends MeleeAttackGoal {
    private final UnitEntity unit;
    private long nextAttackTick;

    public UnitMeleeAttackGoal(UnitEntity unit, double speedModifier, boolean followEvenIfNotSeen) {
        super(unit, speedModifier, followEvenIfNotSeen);
        this.unit = unit;
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        long now = unit.level().getGameTime();
        if (now < nextAttackTick) {
            return;
        }
        if (unit.isWithinMeleeAttackRange(target) && unit.getSensing().hasLineOfSight(target)) {
            nextAttackTick = now + attackIntervalTicks();
            unit.swing(InteractionHand.MAIN_HAND);
            unit.doHurtTarget((ServerLevel) unit.level(), target);
        }
    }

    private int attackIntervalTicks() {
        double attacksPerSecond = Math.max(0.1, unit.getStats().get(StatType.ATTACK_SPEED));
        return Math.max(1, (int) Math.round(20.0 / attacksPerSecond));
    }
}

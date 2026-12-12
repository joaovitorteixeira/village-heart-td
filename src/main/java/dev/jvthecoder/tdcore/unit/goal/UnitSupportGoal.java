package dev.jvthecoder.tdcore.unit.goal;

import dev.jvthecoder.tdcore.api.UnitAttack;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * For SUPPORT classes (Cleric): every half second, find the most hurt ally (unit or player) within
 * range of the unit's post, walk until it is in range and in sight, and use the class attack on it.
 */
public class UnitSupportGoal extends Goal {
    /** Allies below this share of their max health get help. */
    public static final float HURT_RATIO = 0.8F;
    private static final int SEARCH_INTERVAL = 10;

    private final UnitEntity unit;
    @Nullable
    private LivingEntity ally;
    private int searchTicks = 0;

    public UnitSupportGoal(UnitEntity unit) {
        this.unit = unit;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (unit.isTraining() || unit.getAttack().role() != UnitAttack.Role.SUPPORT || !unit.isAttackReady()) {
            return false;
        }
        if (--searchTicks > 0) {
            return false;
        }
        searchTicks = SEARCH_INTERVAL;
        ally = findMostHurtAlly();
        return ally != null && unit.getAttack().canAttack(unit, ally);
    }

    @Override
    public boolean canContinueToUse() {
        return ally != null && ally.isAlive() && ally.getHealth() < ally.getMaxHealth() * HURT_RATIO
                && unit.getAttack().role() == UnitAttack.Role.SUPPORT;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        ally = null;
        unit.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (ally == null) {
            return;
        }
        double range = unit.getStats().get(StatType.RANGE);
        unit.getLookControl().setLookAt(ally, 30.0F, 30.0F);
        if (unit.distanceToSqr(ally) <= range * range && unit.getSensing().hasLineOfSight(ally)) {
            unit.getNavigation().stop();
            if (unit.isAttackReady() && unit.getAttack().canAttack(unit, ally)) {
                unit.faceTarget(ally);
                if (unit.getAttack().attack(unit, ally)) {
                    unit.startAttackCooldown();
                }
                ally = null; // look for whoever needs it most next
            }
        } else {
            unit.getNavigation().moveTo(ally, 1.0);
        }
    }

    @Nullable
    private LivingEntity findMostHurtAlly() {
        double range = unit.getStats().get(StatType.RANGE);
        LivingEntity best = null;
        float bestRatio = HURT_RATIO;
        for (LivingEntity candidate : unit.level().getEntitiesOfClass(LivingEntity.class, unit.getBoundingBox().inflate(range),
                e -> e.isAlive() && (e instanceof UnitEntity || (e instanceof Player p && !p.isSpectator())))) {
            float ratio = candidate.getHealth() / candidate.getMaxHealth();
            if (ratio < bestRatio && unit.isInGuardArea(candidate)) {
                bestRatio = ratio;
                best = candidate;
            }
        }
        return best;
    }
}

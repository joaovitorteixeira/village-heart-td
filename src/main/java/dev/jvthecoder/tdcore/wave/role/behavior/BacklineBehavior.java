package dev.jvthecoder.tdcore.wave.role.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.api.EnemyBehavior;
import dev.jvthecoder.tdcore.api.UnitAttack;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;

/**
 * Sniper: shoots from {@code range} blocks and picks the back line first: units that fire, cast or
 * heal (Archer, Mage, Cleric, Engineer) before the ones in melee.
 */
public record BacklineBehavior(float range) implements EnemyBehavior {
    public static final MapCodec<BacklineBehavior> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(4.0F, 64.0F).optionalFieldOf("range", 24.0F).forGetter(BacklineBehavior::range)
    ).apply(i, BacklineBehavior::new));

    private static final ResourceLocation FOLLOW_RANGE = TdCore.id("role_sniper_range");

    @Override
    public MapCodec<? extends EnemyBehavior> codec() {
        return CODEC;
    }

    @Override
    public void onSpawn(Mob mob, int round) {
        AttributeInstance follow = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null && follow.getBaseValue() < range) {
            follow.addOrReplacePermanentModifier(new AttributeModifier(FOLLOW_RANGE, range - follow.getBaseValue(), AttributeModifier.Operation.ADD_VALUE));
        }
    }

    @Override
    public void addGoals(Mob mob) {
        if (mob instanceof AbstractSkeleton skeleton) {
            // Takes over from the vanilla bow goal (range 15), which has a lower priority.
            mob.goalSelector.addGoal(2, new RangedBowAttackGoal<>(skeleton, 1.0, 20, range));
        }
        mob.targetSelector.addGoal(0, new BacklineTargetGoal(mob, range));
    }

    /** True for units that stand back: ranged and support classes. */
    public static boolean isBackline(UnitEntity unit) {
        return unit.getAttack().role() != UnitAttack.Role.MELEE;
    }

    /** Every second, aims at the nearest visible back-line unit, or the nearest unit if there is none. */
    static final class BacklineTargetGoal extends TargetGoal {
        private final float range;
        private int cooldown;
        @Nullable
        private UnitEntity candidate;

        BacklineTargetGoal(Mob mob, float range) {
            super(mob, true);
            this.range = range;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (--cooldown > 0) {
                return false;
            }
            cooldown = 20;
            TargetingConditions conditions = TargetingConditions.forCombat().range(range);
            candidate = mob.level().getEntitiesOfClass(UnitEntity.class, mob.getBoundingBox().inflate(range),
                            u -> conditions.test(mob, u) && mob.getSensing().hasLineOfSight(u)).stream()
                    .min(Comparator.<UnitEntity>comparingInt(u -> isBackline(u) ? 0 : 1).thenComparingDouble(mob::distanceToSqr))
                    .orElse(null);
            LivingEntity current = mob.getTarget();
            if (candidate == null || candidate == current) {
                return false;
            }
            // Switch only to someone better: a back-liner when the current target isn't one.
            return current == null || !current.isAlive()
                    || (isBackline(candidate) && !(current instanceof UnitEntity u && isBackline(u)));
        }

        @Override
        protected double getFollowDistance() {
            return range;
        }

        @Override
        public void start() {
            mob.setTarget(candidate);
            super.start();
        }
    }
}

package dev.jvthecoder.tdcore.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.world.entity.LivingEntity;

import java.util.function.Function;

/**
 * How a unit acts on a target: a sword swing, an arrow, a thrown potion, an Ars spell. The class JSON
 * picks the type and configures it: {@code {"type": "tdcore:arrow"}}. Range, line of sight and cooldown
 * are handled by the unit's goals; an attack only checks its own resources and does the action.
 */
public interface UnitAttack {
    Codec<UnitAttack> CODEC = Codec.lazyInitialized(
            () -> TdApi.UNIT_ATTACKS.byNameCodec().dispatch(UnitAttack::codec, Function.identity()));

    /** How the unit's goals use this attack. */
    enum Role {
        /** Walks into contact with enemies. */
        MELEE,
        /** Holds position and fires at enemies within range. */
        RANGED,
        /** Never targets enemies; acts on hurt allies (units and players) within range. */
        SUPPORT
    }

    MapCodec<? extends UnitAttack> codec();

    Role role();

    /** True if the unit can act on this target now: enough mana, ammo left, a valid target. */
    default boolean canAttack(UnitEntity unit, LivingEntity target) {
        return true;
    }

    /** Does the attack. Returns true if it happened, which starts the cooldown. */
    boolean attack(UnitEntity unit, LivingEntity target);

    /** Ticks between attacks. By default it comes from the attack_speed stat (attacks per second). */
    default int cooldownTicks(UnitEntity unit) {
        double perSecond = Math.max(0.05, unit.getStats().get(StatType.ATTACK_SPEED));
        return Math.max(1, (int) Math.round(20.0 / perSecond));
    }
}

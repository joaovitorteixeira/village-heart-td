package dev.jvthecoder.tdcore.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;

import java.util.Map;

/**
 * A pool a unit fills and spends: mana, arrows, potions, rotational charge. The unit owns the amount
 * (it is tdcore data, saved with the unit); the resource only says how big the pool is and how it
 * refills. A class has at most one resource, set by the {@code resource} block of its JSON.
 */
public interface UnitResource {
    /** The most this unit can hold. */
    double capacity(UnitEntity unit, Spec spec);

    /** Called once a second on the server. Returns the new amount (the unit clamps it to capacity). */
    double refill(UnitEntity unit, Spec spec, double current);

    /**
     * Lets the resource turn its JSON block into base stats, before levels and modifiers apply. Mana
     * adds {@code max} to max_mana and {@code regen} to mana_regen, so gear and levels can raise them.
     */
    default void addBaseStats(Spec spec, Map<StatType, Double> base) {
    }

    /** The {@code resource} block of a class JSON: {@code {"type": "tdcore:mana", "max": 100, "regen": 2}}. */
    record Spec(UnitResource type, double max, double regen) {
        public static final Codec<Spec> CODEC = RecordCodecBuilder.create(i -> i.group(
                TdApi.UNIT_RESOURCES.byNameCodec().fieldOf("type").forGetter(Spec::type),
                Codec.DOUBLE.optionalFieldOf("max", 0.0).forGetter(Spec::max),
                Codec.DOUBLE.optionalFieldOf("regen", 0.0).forGetter(Spec::regen)
        ).apply(i, Spec::new));
    }
}

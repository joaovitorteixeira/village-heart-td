package dev.jvthecoder.tdcore.wave;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;

import java.util.List;
import java.util.Optional;

/**
 * One wave, loaded from {@code data/<namespace>/td_waves/*.json}. A file lists the rounds it is used
 * for ({@code rounds}), or is a generic template for a whole tier ({@code template_tier}) that
 * covers every round without its own file.
 *
 * <pre>{@code
 * {
 *   "rounds": [7],
 *   "groups": [
 *     { "entity": "minecraft:zombie", "count": 12, "burst": 4, "interval_ticks": 100 },
 *     { "entity": "minecraft:witch", "count": 2, "delay_ticks": 600 }
 *   ],
 *   "modifier_rolls": 1,
 *   "reward": { "coins": 40, "loot_table": "tdcore:rewards/tier1" }
 * }
 * }</pre>
 *
 * Counts are the base count c0; the Wave Director scales them by round and player count.
 */
public record WaveDefinition(
        List<Integer> rounds,
        Optional<Integer> templateTier,
        List<SpawnGroup> groups,
        int modifierRolls,
        Reward reward) {

    public static final Codec<WaveDefinition> CODEC = RecordCodecBuilder.create(i -> i.group(
            ExtraCodecs.POSITIVE_INT.listOf().optionalFieldOf("rounds", List.of()).forGetter(WaveDefinition::rounds),
            Codec.intRange(1, 4).optionalFieldOf("template_tier").forGetter(WaveDefinition::templateTier),
            SpawnGroup.CODEC.listOf().fieldOf("groups").forGetter(WaveDefinition::groups),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("modifier_rolls", 0).forGetter(WaveDefinition::modifierRolls),
            Reward.CODEC.optionalFieldOf("reward", Reward.NONE).forGetter(WaveDefinition::reward)
    ).apply(i, WaveDefinition::new));

    /** A group of one mob type, released in bursts. */
    public record SpawnGroup(EntityType<?> entity, int count, int burst, int intervalTicks, int delayTicks) {
        public static final Codec<SpawnGroup> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.ENTITY_TYPE.byNameCodec().fieldOf("entity").forGetter(SpawnGroup::entity),
                ExtraCodecs.POSITIVE_INT.fieldOf("count").forGetter(SpawnGroup::count),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("burst", 1).forGetter(SpawnGroup::burst),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("interval_ticks", 100).forGetter(SpawnGroup::intervalTicks),
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("delay_ticks", 0).forGetter(SpawnGroup::delayTicks)
        ).apply(i, SpawnGroup::new));
    }

    /** Given to every participating player when the round is cleared. */
    public record Reward(int coins, Optional<ResourceLocation> lootTable) {
        public static final Reward NONE = new Reward(0, Optional.empty());
        public static final Codec<Reward> CODEC = RecordCodecBuilder.create(i -> i.group(
                ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("coins", 0).forGetter(Reward::coins),
                ResourceLocation.CODEC.optionalFieldOf("loot_table").forGetter(Reward::lootTable)
        ).apply(i, Reward::new));
    }
}

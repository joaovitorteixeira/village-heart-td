package dev.jvthecoder.tdcore.unit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.api.TrainingRequirement;
import dev.jvthecoder.tdcore.api.UnitAttack;
import dev.jvthecoder.tdcore.api.UnitResource;
import dev.jvthecoder.tdcore.stat.StatType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * A unit class, loaded from {@code data/<namespace>/td_classes/<name>.json}. The file name is the id.
 *
 * <pre>{@code
 * {
 *   "requires_mod": "ars_nouveau",                       // optional: skipped (with a log line) when missing
 *   "training": { "items": { "mainhand": "#minecraft:swords", "offhand": "minecraft:shield" },
 *                 "coins": 30, "ticks": 600, "requirements": [ ... ] },  // or "item": "minecraft:bow" (main hand)
 *   "resource": { "type": "tdcore:arrows", "max": 32, "regen": 0.2 },
 *   "attack": { "type": "tdcore:arrow" },
 *   "base_stats": { "max_health": 18, "damage": 4, "range": 16 },
 *   "per_level": { "damage": 0.4 },
 *   "equipment": { "mainhand": "minecraft:bow" },         // shown in the unit's crossed arms (offhand: at its side)
 *   "profession": "minecraft:fletcher",                  // outfit; any villager profession, default none
 *   "promotes_to": [ { "class": "tdcore:marksman", "level": 5 } ],
 *   "equipment_bonuses": { "offhand": [ { "item": "#c:tools/shield", "stats": { "block_chance": 0.4 } } ] },
 *   "item_level_gates": { "mainhand": [ { "item": "minecraft:diamond_sword", "min_level": 5 } ] }
 * }
 * }</pre>
 */
public record UnitClass(
        ResourceLocation id,
        Optional<String> requiresMod,
        Optional<Training> training,
        Optional<UnitResource.Spec> resource,
        UnitAttack attack,
        Map<StatType, Double> baseStats,
        Map<StatType, Double> perLevel,
        Map<EquipmentSlot, Item> equipment,
        List<Promotion> promotesTo,
        ResourceLocation profession,
        Map<EquipmentSlot, List<EquipmentBonus>> equipmentBonuses,
        Map<EquipmentSlot, List<ItemLevelGate>> itemLevelGates) {

    private static final ResourceLocation UNNAMED = TdCore.id("unnamed");
    public static final ResourceLocation NO_PROFESSION = ResourceLocation.withDefaultNamespace("none");
    static final Codec<Map<StatType, Double>> STATS = Codec.unboundedMap(StatType.CODEC, Codec.DOUBLE);

    private static final Codec<Map<EquipmentSlot, List<EquipmentBonus>>> EQUIPMENT_BONUSES_CODEC =
            Codec.unboundedMap(EquipmentSlot.CODEC, EquipmentBonus.CODEC.listOf());
    private static final Codec<Map<EquipmentSlot, List<ItemLevelGate>>> ITEM_LEVEL_GATES_CODEC =
            Codec.unboundedMap(EquipmentSlot.CODEC, ItemLevelGate.CODEC.listOf());

    public static final Codec<UnitClass> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.optionalFieldOf("requires_mod").forGetter(UnitClass::requiresMod),
            Training.CODEC.optionalFieldOf("training").forGetter(UnitClass::training),
            UnitResource.Spec.CODEC.optionalFieldOf("resource").forGetter(UnitClass::resource),
            UnitAttack.CODEC.fieldOf("attack").forGetter(UnitClass::attack),
            STATS.optionalFieldOf("base_stats", Map.of()).forGetter(UnitClass::baseStats),
            STATS.optionalFieldOf("per_level", Map.of()).forGetter(UnitClass::perLevel),
            Codec.unboundedMap(EquipmentSlot.CODEC, BuiltInRegistries.ITEM.byNameCodec())
                    .optionalFieldOf("equipment", Map.of()).forGetter(UnitClass::equipment),
            Promotion.CODEC.listOf().optionalFieldOf("promotes_to", List.of()).forGetter(UnitClass::promotesTo),
            ResourceLocation.CODEC.optionalFieldOf("profession", NO_PROFESSION).forGetter(UnitClass::profession),
            EQUIPMENT_BONUSES_CODEC.optionalFieldOf("equipment_bonuses", Map.of()).forGetter(UnitClass::equipmentBonuses),
            ITEM_LEVEL_GATES_CODEC.optionalFieldOf("item_level_gates", Map.of()).forGetter(UnitClass::itemLevelGates)
    ).apply(i, (mod, training, resource, attack, base, perLevel, equipment, promotes, profession, eqBonuses, levelGates) ->
            new UnitClass(UNNAMED, mod, training, resource, attack, base, perLevel, equipment, promotes, profession, eqBonuses, levelGates)));

    public UnitClass withId(ResourceLocation newId) {
        return new UnitClass(newId, requiresMod, training, resource, attack, baseStats, perLevel, equipment, promotesTo, profession, equipmentBonuses, itemLevelGates);
    }

    /** Every base stat at this level: the class values, the per-level bonus, and what the resource adds. */
    public Map<StatType, Double> statsAtLevel(int level) {
        Map<StatType, Double> stats = new HashMap<>(baseStats);
        perLevel.forEach((type, bonus) -> stats.merge(type, bonus * (level - 1), Double::sum));
        resource.ifPresent(spec -> spec.type().addBaseStats(spec, stats));
        return stats;
    }

    /** Adds any equipment bonuses matching the items currently held by the unit. Modifies {@code stats} in place. */
    public void applyEquipmentBonuses(Map<StatType, Double> stats, Function<EquipmentSlot, ItemStack> getItem) {
        equipmentBonuses.forEach((slot, bonusList) -> {
            ItemStack inSlot = getItem.apply(slot);
            for (EquipmentBonus bonus : bonusList) {
                if (bonus.item().test(inSlot)) {
                    bonus.stats().forEach((type, amount) -> stats.merge(type, amount, Double::sum));
                }
            }
        });
    }

    /**
     * The minimum unit level required to hold {@code stack} in {@code slot}, from {@code item_level_gates}.
     * Returns 1 if no gate restricts this item.
     */
    public int minLevelFor(EquipmentSlot slot, ItemStack stack) {
        List<ItemLevelGate> gates = itemLevelGates.getOrDefault(slot, List.of());
        int min = 1;
        for (ItemLevelGate gate : gates) {
            if (gate.item().test(stack)) {
                min = Math.max(min, gate.minLevel());
            }
        }
        return min;
    }

    public String translationKey() {
        return "unit." + id.getNamespace() + "." + id.getPath();
    }

    /**
     * Turning a Recruit into this class at a Barracks. {@code items} is the kit the player hands over,
     * by slot: each item goes into the unit's hand and stays there (with its enchantments). A class
     * trains once the unit holds everything it lists. {@code "item"} is short for a main-hand item.
     * Coins are announced until coins exist (milestone 4).
     */
    public record Training(Map<EquipmentSlot, ItemMatcher> items, int coins, int ticks, List<TrainingRequirement> requirements) {
        private static final Codec<Map<EquipmentSlot, ItemMatcher>> SLOTS = Codec.unboundedMap(EquipmentSlot.CODEC, ItemMatcher.CODEC);

        public static final Codec<Training> CODEC = RecordCodecBuilder.<Training>create(i -> i.group(
                ItemMatcher.CODEC.optionalFieldOf("item").forGetter(t -> Optional.empty()),
                SLOTS.optionalFieldOf("items", Map.of()).forGetter(Training::items),
                Codec.intRange(0, 1_000_000).optionalFieldOf("coins", 0).forGetter(Training::coins),
                Codec.intRange(1, 72_000).optionalFieldOf("ticks", 600).forGetter(Training::ticks),
                TrainingRequirement.CODEC.listOf().optionalFieldOf("requirements", List.of()).forGetter(Training::requirements)
        ).apply(i, (item, items, coins, ticks, requirements) -> {
            Map<EquipmentSlot, ItemMatcher> all = new java.util.EnumMap<>(EquipmentSlot.class);
            all.putAll(items);
            item.ifPresent(matcher -> all.putIfAbsent(EquipmentSlot.MAINHAND, matcher));
            return new Training(Map.copyOf(all), coins, ticks, requirements);
        })).validate(t -> t.items().isEmpty() ? DataResult.error(() -> "Training needs an \"item\" or \"items\"") : DataResult.success(t));

        /** True if the unit holds every item of the kit. */
        public boolean isMetBy(UnitEntity unit) {
            return items.entrySet().stream().allMatch(e -> e.getValue().test(unit.getItemBySlot(e.getKey())));
        }
    }

    /** An advanced class this one can become at a level. Loaded now; promoting comes later. */
    public record Promotion(ResourceLocation unitClass, int level) {
        public static final Codec<Promotion> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("class").forGetter(Promotion::unitClass),
                Codec.intRange(1, 100).fieldOf("level").forGetter(Promotion::level)
        ).apply(i, Promotion::new));
    }

    /** Extra stats granted when a matching item is held in a specific slot (e.g. a shield granting block_chance). */
    public record EquipmentBonus(ItemMatcher item, Map<StatType, Double> stats) {
        public static final Codec<EquipmentBonus> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemMatcher.CODEC.fieldOf("item").forGetter(EquipmentBonus::item),
                UnitClass.STATS.fieldOf("stats").forGetter(EquipmentBonus::stats)
        ).apply(i, EquipmentBonus::new));
    }

    /** Minimum unit level required to hold a matching item in a specific slot. */
    public record ItemLevelGate(ItemMatcher item, int minLevel) {
        public static final Codec<ItemLevelGate> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemMatcher.CODEC.fieldOf("item").forGetter(ItemLevelGate::item),
                Codec.intRange(1, 100).fieldOf("min_level").forGetter(ItemLevelGate::minLevel)
        ).apply(i, ItemLevelGate::new));
    }
}

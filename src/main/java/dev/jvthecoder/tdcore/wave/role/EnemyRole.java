package dev.jvthecoder.tdcore.wave.role;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.api.EnemyBehavior;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * An enemy role ("monster class"), loaded from {@code data/<namespace>/td_enemy_roles/*.json}: the gear,
 * stats and behaviours that turn a plain wave mob into a Digger, a Brute, a Warp Mage...
 *
 * <pre>{@code
 * {
 *   "entity": "minecraft:zombie",
 *   "applies_to": ["minecraft:zombie", "minecraft:husk"],
 *   "unlock_round": 3,
 *   "weight": 10,
 *   "name_color": "gold",
 *   "attributes": [{ "attribute": "minecraft:generic.max_health", "amount": -0.2, "operation": "add_multiplied_base" }],
 *   "equipment": { "mainhand": ["minecraft:wooden_pickaxe", "minecraft:stone_pickaxe", "minecraft:iron_pickaxe"] },
 *   "behaviors": [{ "type": "tdcore:dig" }]
 * }
 * }</pre>
 *
 * Equipment lists are indexed by gear tier ({@link GearTier}); a short list repeats its last item.
 */
public record EnemyRole(
        ResourceLocation id,
        Optional<EntityType<?>> entity,
        EntityMatcher appliesTo,
        int unlockRound,
        int weight,
        ChatFormatting nameColor,
        List<AttributeEntry> attributes,
        Map<EquipmentSlot, List<Item>> equipment,
        List<String> removeGoals,
        List<EnemyBehavior> behaviors) {

    private static final ResourceLocation UNSET = ResourceLocation.withDefaultNamespace("unset");

    public static final Codec<EnemyRole> CODEC = RecordCodecBuilder.create(i -> i.group(
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().optionalFieldOf("entity").forGetter(EnemyRole::entity),
            EntityMatcher.CODEC.optionalFieldOf("applies_to", EntityMatcher.NONE).forGetter(EnemyRole::appliesTo),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("unlock_round", 1).forGetter(EnemyRole::unlockRound),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("weight", 10).forGetter(EnemyRole::weight),
            ChatFormatting.CODEC.optionalFieldOf("name_color", ChatFormatting.WHITE).forGetter(EnemyRole::nameColor),
            AttributeEntry.CODEC.listOf().optionalFieldOf("attributes", List.of()).forGetter(EnemyRole::attributes),
            Codec.unboundedMap(EquipmentSlot.CODEC, BuiltInRegistries.ITEM.byNameCodec().listOf())
                    .optionalFieldOf("equipment", Map.of()).forGetter(EnemyRole::equipment),
            Codec.STRING.listOf().optionalFieldOf("remove_goals", List.of()).forGetter(EnemyRole::removeGoals),
            EnemyBehavior.CODEC.listOf().optionalFieldOf("behaviors", List.of()).forGetter(EnemyRole::behaviors)
    ).apply(i, (entity, appliesTo, unlock, weight, color, attributes, equipment, removeGoals, behaviors) ->
            new EnemyRole(UNSET, entity, appliesTo, unlock, weight, color, attributes, equipment, removeGoals, behaviors)));

    public EnemyRole withId(ResourceLocation newId) {
        return new EnemyRole(newId, entity, appliesTo, unlockRound, weight, nameColor, attributes, equipment, removeGoals, behaviors);
    }

    public String translationKey() {
        return "enemy_role." + id.getNamespace() + "." + id.getPath();
    }

    public MutableComponent displayName() {
        return Component.translatable(translationKey()).withStyle(nameColor);
    }

    /** True if random promotion may give this role to a mob of this type. */
    public boolean canPromote(EntityType<?> type) {
        return weight > 0 && appliesTo.test(type);
    }

    /** The item for this slot at a gear tier, or empty if the role doesn't set the slot. */
    public ItemStack gear(EquipmentSlot slot, int gearTier) {
        List<Item> items = equipment.get(slot);
        if (items == null || items.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Item item = items.get(Math.min(gearTier, items.size() - 1));
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    public int lanePatience(int fallback) {
        int best = -1;
        for (EnemyBehavior behavior : behaviors) {
            int p = behavior.lanePatience();
            if (p >= 0 && (best < 0 || p < best)) {
                best = p;
            }
        }
        return best >= 0 ? best : fallback;
    }

    /** One attribute change: {@code {"attribute": "minecraft:generic.max_health", "amount": 2.0}}. */
    public record AttributeEntry(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        public static final Codec<AttributeEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.ATTRIBUTE.holderByNameCodec().fieldOf("attribute").forGetter(AttributeEntry::attribute),
                Codec.DOUBLE.fieldOf("amount").forGetter(AttributeEntry::amount),
                AttributeModifier.Operation.CODEC.optionalFieldOf("operation", AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
                        .forGetter(AttributeEntry::operation)
        ).apply(i, AttributeEntry::new));
    }
}

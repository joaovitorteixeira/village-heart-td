package dev.jvthecoder.tdcore.api;

import com.mojang.serialization.MapCodec;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.wave.role.behavior.BacklineBehavior;
import dev.jvthecoder.tdcore.wave.role.behavior.BuffAuraBehavior;
import dev.jvthecoder.tdcore.wave.role.behavior.DemolishBehavior;
import dev.jvthecoder.tdcore.wave.role.behavior.DigBehavior;
import dev.jvthecoder.tdcore.wave.role.behavior.DrainBehavior;
import dev.jvthecoder.tdcore.wave.role.behavior.HealAuraBehavior;
import dev.jvthecoder.tdcore.wave.role.behavior.RushBehavior;
import dev.jvthecoder.tdcore.wave.role.behavior.TankBehavior;
import dev.jvthecoder.tdcore.wave.role.behavior.WarpBehavior;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.attack.ArrowAttack;
import dev.jvthecoder.tdcore.unit.attack.HealingPotionAttack;
import dev.jvthecoder.tdcore.unit.attack.MeleeAttack;
import dev.jvthecoder.tdcore.unit.resource.BlockNearbyRequirement;
import dev.jvthecoder.tdcore.unit.resource.ItemAmmoResource;
import dev.jvthecoder.tdcore.unit.resource.ManaResource;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * The compat API: five registries that the core and every compat module add entries to.
 *
 * <ul>
 *   <li>{@code tdcore:stat_type}: stats ({@link StatType})</li>
 *   <li>{@code tdcore:unit_resource}: pools a unit fills and spends ({@link UnitResource})</li>
 *   <li>{@code tdcore:unit_attack}: attack types, each a codec for its JSON config ({@link UnitAttack})</li>
 *   <li>{@code tdcore:training_requirement}: extra conditions to train a class ({@link TrainingRequirement})</li>
 *   <li>{@code tdcore:enemy_behavior}: what an enemy role does ({@link EnemyBehavior})</li>
 * </ul>
 *
 * A compat module makes its own {@link DeferredRegister} for these keys and registers it on the mod
 * bus, exactly like this class does for the core entries.
 */
public final class TdApi {
    public static final ResourceKey<Registry<StatType>> STAT_TYPE_KEY = ResourceKey.createRegistryKey(TdCore.id("stat_type"));
    public static final ResourceKey<Registry<UnitResource>> UNIT_RESOURCE_KEY = ResourceKey.createRegistryKey(TdCore.id("unit_resource"));
    public static final ResourceKey<Registry<MapCodec<? extends UnitAttack>>> UNIT_ATTACK_KEY =
            ResourceKey.createRegistryKey(TdCore.id("unit_attack"));
    public static final ResourceKey<Registry<MapCodec<? extends TrainingRequirement>>> TRAINING_REQUIREMENT_KEY =
            ResourceKey.createRegistryKey(TdCore.id("training_requirement"));

    public static final ResourceKey<Registry<MapCodec<? extends EnemyBehavior>>> ENEMY_BEHAVIOR_KEY =
            ResourceKey.createRegistryKey(TdCore.id("enemy_behavior"));

    private static final DeferredRegister<StatType> STATS = DeferredRegister.create(STAT_TYPE_KEY, TdCore.MOD_ID);
    private static final DeferredRegister<UnitResource> RESOURCES = DeferredRegister.create(UNIT_RESOURCE_KEY, TdCore.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends UnitAttack>> ATTACKS = DeferredRegister.create(UNIT_ATTACK_KEY, TdCore.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends TrainingRequirement>> REQUIREMENTS =
            DeferredRegister.create(TRAINING_REQUIREMENT_KEY, TdCore.MOD_ID);

    private static final DeferredRegister<MapCodec<? extends EnemyBehavior>> BEHAVIORS = DeferredRegister.create(ENEMY_BEHAVIOR_KEY, TdCore.MOD_ID);

    public static final Registry<StatType> STAT_TYPES = STATS.makeRegistry(b -> b.sync(true));
    public static final Registry<UnitResource> UNIT_RESOURCES = RESOURCES.makeRegistry(b -> b.sync(true));
    public static final Registry<MapCodec<? extends UnitAttack>> UNIT_ATTACKS = ATTACKS.makeRegistry(b -> b.sync(true));
    public static final Registry<MapCodec<? extends TrainingRequirement>> TRAINING_REQUIREMENTS = REQUIREMENTS.makeRegistry(b -> b.sync(true));
    public static final Registry<MapCodec<? extends EnemyBehavior>> ENEMY_BEHAVIORS = BEHAVIORS.makeRegistry(b -> b.sync(true));

    static {
        for (StatType stat : List.of(StatType.MAX_HEALTH, StatType.ARMOR, StatType.DAMAGE, StatType.ATTACK_SPEED, StatType.RANGE,
                StatType.MOVEMENT_SPEED, StatType.HEALTH_REGEN, StatType.MAX_MANA, StatType.MANA_REGEN, StatType.SPELL_POWER,
                StatType.WORK_SPEED, StatType.BLOCK_CHANCE, StatType.TAUNT_RADIUS, StatType.PROJECTILE_SPEED,
                StatType.FIRE_RATE, StatType.SPREAD, StatType.AIM_PREDICTION)) {
            STATS.register(stat.id().getPath(), () -> stat);
        }
        RESOURCES.register("mana", ManaResource::new);
        RESOURCES.register("arrows", () -> new ItemAmmoResource(stack -> stack.is(Items.ARROW)));
        RESOURCES.register("healing_potions", () -> new ItemAmmoResource(ItemAmmoResource::isHealingPotion));
        ATTACKS.register("melee", () -> MeleeAttack.CODEC);
        ATTACKS.register("arrow", () -> ArrowAttack.CODEC);
        ATTACKS.register("healing_potion", () -> HealingPotionAttack.CODEC);
        REQUIREMENTS.register("block_nearby", () -> BlockNearbyRequirement.CODEC);
        BEHAVIORS.register("dig", () -> DigBehavior.CODEC);
        BEHAVIORS.register("warp", () -> WarpBehavior.CODEC);
        BEHAVIORS.register("tank", () -> TankBehavior.CODEC);
        BEHAVIORS.register("rush", () -> RushBehavior.CODEC);
        BEHAVIORS.register("heal_aura", () -> HealAuraBehavior.CODEC);
        BEHAVIORS.register("buff_aura", () -> BuffAuraBehavior.CODEC);
        BEHAVIORS.register("demolish", () -> DemolishBehavior.CODEC);
        BEHAVIORS.register("backline", () -> BacklineBehavior.CODEC);
        BEHAVIORS.register("drain", () -> DrainBehavior.CODEC);
    }

    private TdApi() {
    }

    public static void register(IEventBus modBus) {
        STATS.register(modBus);
        RESOURCES.register(modBus);
        ATTACKS.register(modBus);
        REQUIREMENTS.register(modBus);
        BEHAVIORS.register(modBus);
    }
}

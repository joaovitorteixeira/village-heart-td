package dev.jvthecoder.tdcore.registry;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.core.CoreBlock;
import dev.jvthecoder.tdcore.core.CoreBlockEntity;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import dev.jvthecoder.tdcore.wave.PathMarkerItem;
import dev.jvthecoder.tdcore.wave.SpawnPortalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Every block, item, entity and tab the mod adds. */
public final class TdRegistries {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TdCore.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TdCore.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TdCore.MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, TdCore.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TdCore.MOD_ID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TdCore.MOD_ID);

    // ---- Core --------------------------------------------------------------------------------

    public static final DeferredBlock<CoreBlock> CORE = BLOCKS.registerBlock("core", CoreBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(5.0F, 1200.0F)
                    .lightLevel(state -> 10)
                    .sound(SoundType.AMETHYST)
                    .pushReaction(PushReaction.BLOCK));

    public static final DeferredItem<BlockItem> CORE_ITEM = ITEMS.registerSimpleBlockItem("core", CORE);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoreBlockEntity>> CORE_BE =
            BLOCK_ENTITIES.register("core", () -> new BlockEntityType<>(CoreBlockEntity::new, CORE.get()));

    // ---- Waves -------------------------------------------------------------------------------

    public static final DeferredBlock<SpawnPortalBlock> SPAWN_PORTAL = BLOCKS.registerBlock("spawn_portal", SpawnPortalBlock::new,
            () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(5.0F, 1200.0F)
                    .lightLevel(state -> 7)
                    .sound(SoundType.STONE)
                    .pushReaction(PushReaction.BLOCK));

    public static final DeferredItem<BlockItem> SPAWN_PORTAL_ITEM = ITEMS.registerSimpleBlockItem("spawn_portal", SPAWN_PORTAL);

    /** The Spawn Portal a Path Marker is editing. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> SELECTED_PORTAL =
            COMPONENTS.registerComponentType("selected_portal",
                    b -> b.persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC));

    public static final DeferredItem<PathMarkerItem> PATH_MARKER = ITEMS.registerItem("path_marker",
            PathMarkerItem::new, p -> p.stacksTo(1));

    // ---- Units -------------------------------------------------------------------------------

    public static final DeferredHolder<EntityType<?>, EntityType<UnitEntity>> UNIT = ENTITIES.register("unit",
            key -> EntityType.Builder.<UnitEntity>of(UnitEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, key)));

    public static final DeferredItem<SpawnEggItem> UNIT_SPAWN_EGG = ITEMS.registerItem("unit_spawn_egg",
            SpawnEggItem::new, p -> p.spawnEgg(UNIT.get()));

    // ---- Creative tab ------------------------------------------------------------------------

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.tdcore"))
                    .icon(() -> new ItemStack(CORE_ITEM.get()))
                    .displayItems((params, output) -> {
                        output.accept(CORE_ITEM.get());
                        output.accept(SPAWN_PORTAL_ITEM.get());
                        output.accept(PATH_MARKER.get());
                        output.accept(UNIT_SPAWN_EGG.get());
                    })
                    .build());

    private TdRegistries() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        TABS.register(modBus);
        COMPONENTS.register(modBus);
    }
}

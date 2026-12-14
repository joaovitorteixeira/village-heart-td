package dev.jvthecoder.tdcore.registry;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.barracks.BarracksBlock;
import dev.jvthecoder.tdcore.core.CoreBlock;
import dev.jvthecoder.tdcore.core.CoreBlockEntity;
import dev.jvthecoder.tdcore.unit.CommandBatonItem;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import dev.jvthecoder.tdcore.wave.PathLensItem;
import dev.jvthecoder.tdcore.wave.SpawnPortalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.UUID;

/** Every block, item, entity and tab the mod adds. */
public final class TdRegistries {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TdCore.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TdCore.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TdCore.MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, TdCore.MOD_ID);
    public static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, TdCore.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TdCore.MOD_ID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TdCore.MOD_ID);

    // ---- Core --------------------------------------------------------------------------------

    public static final DeferredBlock<CoreBlock> CORE = BLOCKS.register("core", () -> new CoreBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(5.0F, 1200.0F)
                    .lightLevel(state -> 10)
                    .sound(SoundType.AMETHYST)
                    .pushReaction(PushReaction.BLOCK)));

    public static final DeferredItem<BlockItem> CORE_ITEM = ITEMS.registerSimpleBlockItem("core", CORE);

    @SuppressWarnings("DataFlowIssue") // the data fixer type is allowed to be null
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoreBlockEntity>> CORE_BE =
            BLOCK_ENTITIES.register("core", () -> BlockEntityType.Builder.of(CoreBlockEntity::new, CORE.get()).build(null));

    // ---- Waves -------------------------------------------------------------------------------

    public static final DeferredBlock<SpawnPortalBlock> SPAWN_PORTAL = BLOCKS.register("spawn_portal", () -> new SpawnPortalBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(5.0F, 1200.0F)
                    .lightLevel(state -> 11)
                    .noOcclusion()
                    .sound(SoundType.STONE)
                    .pushReaction(PushReaction.BLOCK)));

    public static final DeferredItem<BlockItem> SPAWN_PORTAL_ITEM = ITEMS.registerSimpleBlockItem("spawn_portal", SPAWN_PORTAL);

    /** Shows the monsters' route from each Spawn Portal to the Heart. */
    public static final DeferredItem<PathLensItem> PATH_LENS = ITEMS.register("path_lens",
            () -> new PathLensItem(new Item.Properties().stacksTo(1)));

    // ---- Units -------------------------------------------------------------------------------

    public static final DeferredHolder<EntityType<?>, EntityType<UnitEntity>> UNIT = ENTITIES.register("unit",
            () -> EntityType.Builder.<UnitEntity>of(UnitEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build(TdCore.id("unit").toString()));

    public static final DeferredItem<DeferredSpawnEggItem> UNIT_SPAWN_EGG = ITEMS.register("unit_spawn_egg",
            () -> new DeferredSpawnEggItem(UNIT, 0x5D4037, 0x7E57C2, new Item.Properties()));

    /** The unit a Commander's Baton is giving orders to. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> SELECTED_UNIT =
            COMPONENTS.registerComponentType("selected_unit",
                    b -> b.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC));

    public static final DeferredItem<CommandBatonItem> COMMAND_BATON = ITEMS.register("command_baton",
            () -> new CommandBatonItem(new Item.Properties().stacksTo(1)));

    /** Currency earned by clearing waves and spent on unit training. */
    public static final DeferredItem<Item> COIN = ITEMS.registerSimpleItem("coin", new Item.Properties().stacksTo(64));

    public static final DeferredItem<dev.jvthecoder.tdcore.guide.GuideBookItem> GUIDE_BOOK = ITEMS.register("guide_book",
            () -> new dev.jvthecoder.tdcore.guide.GuideBookItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<net.minecraft.world.inventory.MenuType<?>, net.minecraft.world.inventory.MenuType<dev.jvthecoder.tdcore.unit.UnitMenu>> UNIT_MENU =
            MENUS.register("unit", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(dev.jvthecoder.tdcore.unit.UnitMenu::fromNetwork));

    // ---- Barracks ----------------------------------------------------------------------------

    public static final DeferredBlock<BarracksBlock> BARRACKS = BLOCKS.register("barracks_board", () -> new BarracksBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.5F)
                    .sound(SoundType.WOOD)));

    public static final DeferredItem<BlockItem> BARRACKS_ITEM = ITEMS.registerSimpleBlockItem("barracks_board", BARRACKS);

    // ---- Creative tab ------------------------------------------------------------------------

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.tdcore"))
                    .icon(() -> new ItemStack(CORE_ITEM.get()))
                    .displayItems((params, output) -> {
                        output.accept(GUIDE_BOOK.get());
                        output.accept(CORE_ITEM.get());
                        output.accept(SPAWN_PORTAL_ITEM.get());
                        output.accept(PATH_LENS.get());
                        output.accept(UNIT_SPAWN_EGG.get());
                        output.accept(BARRACKS_ITEM.get());
                        output.accept(COMMAND_BATON.get());
                        output.accept(COIN.get());
                    })
                    .build());

    private TdRegistries() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        MENUS.register(modBus);
        TABS.register(modBus);
        COMPONENTS.register(modBus);
    }
}

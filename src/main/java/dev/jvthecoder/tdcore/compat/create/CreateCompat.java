package dev.jvthecoder.tdcore.compat.create;

import com.simibubi.create.api.stress.BlockStressValues;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.api.TdApi;
import dev.jvthecoder.tdcore.api.UnitResource;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Create compat: the Turret (a kinetic block) and the {@code tdcore:rotational_charge} resource that
 * Engineers run on. Loaded only when Create is installed (see Compat), so the Turret doesn't exist
 * without Create.
 */
public final class CreateCompat {
    /** Stress units the Turret draws per RPM, like a light Create machine. */
    public static final double STRESS_IMPACT = 4.0;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TdCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TdCore.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TdCore.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, TdCore.MOD_ID);
    private static final DeferredRegister<UnitResource> RESOURCES = DeferredRegister.create(TdApi.UNIT_RESOURCE_KEY, TdCore.MOD_ID);

    public static final DeferredBlock<TurretBlock> TURRET = BLOCKS.register("turret", () -> new TurretBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()));
    public static final DeferredItem<BlockItem> TURRET_ITEM = ITEMS.registerSimpleBlockItem("turret", TURRET);

    @SuppressWarnings("DataFlowIssue") // the data fixer type is allowed to be null
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TurretBlockEntity>> TURRET_BE =
            BLOCK_ENTITIES.register("turret", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new TurretBlockEntity(CreateCompat.TURRET_BE.get(), pos, state), TURRET.get()).build(null));

    public static final DeferredHolder<EntityType<?>, EntityType<TurretShot>> TURRET_SHOT = ENTITIES.register("turret_shot",
            () -> EntityType.Builder.<TurretShot>of(TurretShot::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("turret_shot"));

    static {
        RESOURCES.register("rotational_charge", RotationalChargeResource::new);
    }

    private CreateCompat() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        RESOURCES.register(modBus);
        modBus.addListener(CreateCompat::setup);
        modBus.addListener(CreateCompat::registerCapabilities);
        modBus.addListener(CreateCompat::addToCreativeTab);
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> BlockStressValues.IMPACTS.register(TURRET.get(), () -> STRESS_IMPACT));
    }

    /** Hoppers, funnels and pipes can load ammo into the Turret. */
    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TURRET_BE.get(), (turret, side) -> turret.getAmmo());
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(TdRegistries.MAIN_TAB.getKey())) {
            event.accept(TURRET_ITEM.get());
        }
    }
}

package dev.jvthecoder.tdcore;

import com.mojang.logging.LogUtils;
import dev.jvthecoder.tdcore.config.TdConfig;
import dev.jvthecoder.tdcore.api.TdApi;
import dev.jvthecoder.tdcore.compat.Compat;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import org.slf4j.Logger;

@Mod(TdCore.MOD_ID)
public final class TdCore {
    public static final String MOD_ID = "tdcore";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TdCore(IEventBus modBus, ModContainer container) {
        TdApi.register(modBus);
        TdRegistries.register(modBus);
        Compat.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, TdConfig.SPEC);
        modBus.addListener(TdCore::registerAttributes);
        LOGGER.info("Tower Defense Core loading");
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(TdRegistries.UNIT.get(), UnitEntity.createAttributes().build());
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}

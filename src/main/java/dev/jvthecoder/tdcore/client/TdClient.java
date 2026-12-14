package dev.jvthecoder.tdcore.client;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.net.TdNetwork;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import net.neoforged.api.distmarker.Dist;
import dev.jvthecoder.tdcore.compat.Compat;
import dev.jvthecoder.tdcore.compat.create.CreateClientCompat;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Client-only setup. Never referenced from common code, so dedicated servers don't load it. */
@EventBusSubscriber(modid = TdCore.MOD_ID, value = Dist.CLIENT)
public final class TdClient {
    private TdClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TdRegistries.UNIT.get(), UnitRenderer::new);
        if (ModList.get().isLoaded(Compat.CREATE)) {
            CreateClientCompat.registerRenderers(event);
        }
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(UnitModel.LAYER, UnitModel::createLayer);
    }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        dev.jvthecoder.tdcore.guide.GuideBook.setOpener(() -> Minecraft.getInstance().setScreen(new GuideScreen()));
        if (ModList.get().isLoaded(Compat.CREATE)) {
            CreateClientCompat.registerScreenOpeners();
        }
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(TdRegistries.UNIT_MENU.get(), UnitScreen::new);
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, TdCore.id("wave_hud"), new WaveHudLayer());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        TdNetwork.clearClientHud();
    }
}

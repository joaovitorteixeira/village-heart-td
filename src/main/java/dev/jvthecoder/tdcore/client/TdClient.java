package dev.jvthecoder.tdcore.client;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only setup. Never referenced from common code, so dedicated servers don't load it. */
@EventBusSubscriber(modid = TdCore.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TdClient {
    private TdClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TdRegistries.UNIT.get(), UnitRenderer::new);
    }
}

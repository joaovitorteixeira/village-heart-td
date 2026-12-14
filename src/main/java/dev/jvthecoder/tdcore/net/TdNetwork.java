package dev.jvthecoder.tdcore.net;

import dev.jvthecoder.tdcore.TdCore;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Payload registration. The client handler only stores data here, in common code with no client
 * classes, so a dedicated server never loads anything client-only.
 */
@EventBusSubscriber(modid = TdCore.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class TdNetwork {
    private static final String VERSION = "2";

    /** Last HUD state the client received, or null if none yet (read by the client HUD layer). */
    @Nullable
    private static volatile WaveHudPayload clientHud;

    private TdNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(VERSION)
                .playToClient(WaveHudPayload.TYPE, WaveHudPayload.STREAM_CODEC, (payload, context) -> clientHud = payload)
                .playToServer(RenameUnitPayload.TYPE, RenameUnitPayload.STREAM_CODEC,
                        (payload, context) -> payload.handle(context.player()));
    }

    @Nullable
    public static WaveHudPayload clientHud() {
        return clientHud;
    }

    /** Clears the client copy, for example on disconnect. */
    public static void clearClientHud() {
        clientHud = null;
    }
}

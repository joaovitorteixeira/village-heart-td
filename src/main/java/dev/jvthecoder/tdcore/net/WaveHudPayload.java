package dev.jvthecoder.tdcore.net;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.wave.WaveState;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * Server to client, every half second: what the wave HUD shows. The server is the authority; the
 * client only draws it.
 *
 * @param round       the round being fought, or the next one during Preparation
 * @param ticksLeft   Preparation countdown
 * @param mobsLeft    live plus queued wave mobs
 * @param roles       enemy role ids seen this round (Combat only)
 * @param coreLocked  the Core can no longer be mined (first round has started)
 * @param core        where the Core is, so Portals can face it (the origin if there is none)
 * @param portals     every Spawn Portal and whether it is open this round, for the portal effect
 */
public record WaveHudPayload(WaveState state, int round, int ticksLeft, int mobsLeft, int mobsTotal,
                             List<String> modifiers, List<String> roles, int coreHealth, int coreMaxHealth, boolean coreLocked,
                             BlockPos core, List<PortalView> portals)
        implements CustomPacketPayload {

    /** A Spawn Portal as the client draws it. */
    public record PortalView(BlockPos pos, boolean open) {
    }

    public static final Type<WaveHudPayload> TYPE = new Type<>(TdCore.id("wave_hud"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WaveHudPayload> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.write(buf), WaveHudPayload::read);

    private void write(FriendlyByteBuf buf) {
        buf.writeEnum(state);
        buf.writeVarInt(round);
        buf.writeVarInt(ticksLeft);
        buf.writeVarInt(mobsLeft);
        buf.writeVarInt(mobsTotal);
        buf.writeCollection(modifiers, FriendlyByteBuf::writeUtf);
        buf.writeCollection(roles, FriendlyByteBuf::writeUtf);
        buf.writeVarInt(coreHealth);
        buf.writeVarInt(coreMaxHealth);
        buf.writeBoolean(coreLocked);
        buf.writeBlockPos(core);
        buf.writeCollection(portals, (b, p) -> {
            b.writeBlockPos(p.pos());
            b.writeBoolean(p.open());
        });
    }

    private static WaveHudPayload read(FriendlyByteBuf buf) {
        return new WaveHudPayload(buf.readEnum(WaveState.class), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readList(FriendlyByteBuf::readUtf), buf.readList(FriendlyByteBuf::readUtf), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
                buf.readBlockPos(), buf.readList(b -> new PortalView(b.readBlockPos(), b.readBoolean())));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

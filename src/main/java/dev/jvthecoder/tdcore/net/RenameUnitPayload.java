package dev.jvthecoder.tdcore.net;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Client to server: the player typed a new name on a unit's sheet. Empty clears it. */
public record RenameUnitPayload(int entityId, String name) implements CustomPacketPayload {
    public static final Type<RenameUnitPayload> TYPE = new Type<>(TdCore.id("rename_unit"));

    public static final StreamCodec<ByteBuf, RenameUnitPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RenameUnitPayload::entityId,
            ByteBufCodecs.stringUtf8(UnitEntity.MAX_NAME * 4), RenameUnitPayload::name,
            RenameUnitPayload::new);

    /** Renames the unit if the player is close enough to have just opened its sheet. */
    public void handle(Player player) {
        Entity entity = player.level().getEntity(entityId);
        if (entity instanceof UnitEntity unit && unit.isAlive() && player.distanceToSqr(unit) < 16 * 16) {
            unit.rename(name);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

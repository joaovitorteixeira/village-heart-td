package dev.jvthecoder.tdcore.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * What the unit sheet shows, sent with the menu when a player right-clicks a unit with an empty hand.
 * A snapshot: stats do not update while the sheet is open.
 *
 * @param name        the unit's custom name, or empty when it has none
 * @param resourceKey translation key of the unit's resource pool, or empty when it has none
 * @param status      training progress or a hint for Recruits, if any
 */
public record UnitInfoPayload(int entityId, String name, String classKey, int level, int maxLevel, int xp, int xpNext,
                              float health, float maxHealth, float armor, float damage, float attackSpeed, float range,
                              String resourceKey, float resource, float resourceCapacity,
                              ItemStack mainHand, ItemStack offHand,
                              ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet, Optional<Component> status,
                              String trainingClassKey)
{

    public static final StreamCodec<RegistryFriendlyByteBuf, UnitInfoPayload> STREAM_CODEC =
            StreamCodec.of((buf, p) -> p.write(buf), UnitInfoPayload::read);

    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<Component>> STATUS_CODEC =
            ByteBufCodecs.optional(ComponentSerialization.STREAM_CODEC);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeUtf(name);
        buf.writeUtf(classKey);
        buf.writeVarInt(level);
        buf.writeVarInt(maxLevel);
        buf.writeVarInt(xp);
        buf.writeVarInt(xpNext);
        buf.writeFloat(health);
        buf.writeFloat(maxHealth);
        buf.writeFloat(armor);
        buf.writeFloat(damage);
        buf.writeFloat(attackSpeed);
        buf.writeFloat(range);
        buf.writeUtf(resourceKey);
        buf.writeFloat(resource);
        buf.writeFloat(resourceCapacity);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, mainHand);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, offHand);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, head);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, chest);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, legs);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, feet);
        STATUS_CODEC.encode(buf, status);
        buf.writeUtf(trainingClassKey);
    }

    private static UnitInfoPayload read(RegistryFriendlyByteBuf buf) {
        return new UnitInfoPayload(buf.readVarInt(), buf.readUtf(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readUtf(), buf.readFloat(), buf.readFloat(),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                STATUS_CODEC.decode(buf), buf.readUtf());
    }
}

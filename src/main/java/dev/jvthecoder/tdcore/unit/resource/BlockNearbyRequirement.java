package dev.jvthecoder.tdcore.unit.resource;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.api.TrainingRequirement;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * {@code tdcore:block_nearby}: the Barracks needs at least {@code count} of a block within
 * {@code radius}, for example a brewing stand before it can train Clerics.
 */
public record BlockNearbyRequirement(Block block, int radius, int count) implements TrainingRequirement {
    public static final MapCodec<BlockNearbyRequirement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(BlockNearbyRequirement::block),
            Codec.intRange(1, 16).optionalFieldOf("radius", 8).forGetter(BlockNearbyRequirement::radius),
            Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(BlockNearbyRequirement::count)
    ).apply(i, BlockNearbyRequirement::new));

    @Override
    public MapCodec<BlockNearbyRequirement> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public Component check(ServerLevel level, BlockPos barracks, UnitEntity recruit) {
        int found = 0;
        for (BlockPos pos : BlockPos.betweenClosed(barracks.offset(-radius, -radius, -radius), barracks.offset(radius, radius, radius))) {
            if (level.getBlockState(pos).is(block) && ++found >= count) {
                return null;
            }
        }
        return Component.translatable("message.tdcore.training_needs_block", count, block.getName(), radius);
    }
}

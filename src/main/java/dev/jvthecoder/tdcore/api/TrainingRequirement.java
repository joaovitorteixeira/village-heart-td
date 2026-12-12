package dev.jvthecoder.tdcore.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * An extra condition to train a class, on top of its training item: a building nearby, a research
 * unlock. Listed in the class JSON under {@code training.requirements}.
 */
public interface TrainingRequirement {
    Codec<TrainingRequirement> CODEC = Codec.lazyInitialized(
            () -> TdApi.TRAINING_REQUIREMENTS.byNameCodec().dispatch(TrainingRequirement::codec, Function.identity()));

    MapCodec<? extends TrainingRequirement> codec();

    /** Null if the requirement is met at this Barracks, otherwise the reason to show the player. */
    @Nullable
    Component check(ServerLevel level, BlockPos barracks, UnitEntity recruit);
}

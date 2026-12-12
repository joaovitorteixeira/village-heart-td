package dev.jvthecoder.tdcore.core;

import com.mojang.serialization.MapCodec;
import dev.jvthecoder.tdcore.net.TdNetwork;
import dev.jvthecoder.tdcore.net.WaveHudPayload;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.wave.WaveDirector;
import dev.jvthecoder.tdcore.wave.WaveState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * The Heart of the Village: the block players must protect. Placing it starts a run (only one per
 * world). Once the first round starts it can't be mined. Sneak and use it with an empty hand to press
 * Start and skip the rest of Preparation.
 */
public class CoreBlock extends BaseEntityBlock {
    public static final MapCodec<CoreBlock> CODEC = simpleCodec(CoreBlock::new);

    public CoreBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        // BaseEntityBlock defaults to INVISIBLE; we want the normal block model.
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoreBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, TdRegistries.CORE_BE.get(), CoreBlockEntity::serverTick);
    }

    // ---- One Core per world, locked once the run starts --------------------------------------

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getLevel() instanceof ServerLevel level
                && !WaveDirector.get(level.getServer()).canPlaceCore(level, context.getClickedPos())) {
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(
                        Component.translatable("message.tdcore.core_already_placed").withStyle(ChatFormatting.RED), true);
            }
            return null;
        }
        return super.getStateForPlacement(context);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel serverLevel) {
            WaveDirector.get(serverLevel.getServer()).setCore(serverLevel, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            WaveDirector.get(serverLevel.getServer()).onCoreRemoved(serverLevel, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return isLocked(player) ? 0.0F : super.getDestroyProgress(state, player, level, pos);
    }

    /** Server: asks the director. Client: uses the last HUD sync, so mining shows no progress. */
    public static boolean isLocked(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            return WaveDirector.get(serverPlayer.server).isCoreLocked();
        }
        if (player.level().isClientSide) {
            WaveHudPayload hud = TdNetwork.clientHud();
            return hud != null && hud.coreLocked();
        }
        return false;
    }

    // ---- Status and Start button -------------------------------------------------------------

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof CoreBlockEntity core) {
            WaveDirector director = WaveDirector.get(serverLevel.getServer());
            if (player.isShiftKeyDown()) {
                if (!director.skipPreparation(serverLevel.getServer(), (ServerPlayer) player)) {
                    player.displayClientMessage(Component.translatable("message.tdcore.start_not_now").withStyle(ChatFormatting.RED), true);
                }
            } else {
                player.displayClientMessage(statusMessage(director, core), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static Component statusMessage(WaveDirector director, CoreBlockEntity core) {
        Component hp = Component.translatable("message.tdcore.core_status", core.getHealth(), core.getMaxHealth());
        WaveState state = director.getState();
        if (state == WaveState.PREPARATION) {
            int seconds = director.getCountdownTicks() / 20;
            return hp.copy().append("  ").append(Component.translatable("message.tdcore.core_status_prep",
                    director.getRound() + 1, seconds / 60, String.format("%02d", seconds % 60)));
        }
        if (state == WaveState.COMBAT) {
            return hp.copy().append("  ").append(Component.translatable("message.tdcore.core_status_combat",
                    director.getRound(), director.getLiveMobCount()));
        }
        return hp;
    }
}

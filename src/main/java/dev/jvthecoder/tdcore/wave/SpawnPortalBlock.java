package dev.jvthecoder.tdcore.wave;

import dev.jvthecoder.tdcore.registry.TdRegistries;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Marks where monsters enter. Each Portal owns a lane (stored in the {@link WaveDirector}) that
 * players draw with the Path Marker. It can't be placed near the Core, and Portals open in
 * placement order at the rounds set in config.
 */
public class SpawnPortalBlock extends Block {
    /** A small, low stone with a crystal on top; the rift itself is drawn above it by the client. */
    private static final VoxelShape SHAPE = Shapes.or(Block.box(4, 0, 4, 12, 3, 12), Block.box(5.5, 3, 5.5, 10.5, 5, 10.5));

    public SpawnPortalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getLevel() instanceof ServerLevel level) {
            Component problem = WaveDirector.get(level.getServer()).portalPlacementProblem(level, context.getClickedPos());
            if (problem != null) {
                if (context.getPlayer() != null) {
                    context.getPlayer().displayClientMessage(problem.copy().withStyle(ChatFormatting.RED), true);
                }
                return null;
            }
        }
        return super.getStateForPlacement(context);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel serverLevel) {
            WaveDirector director = WaveDirector.get(serverLevel.getServer());
            director.addPortal(pos);
            if (placer instanceof Player player) {
                player.displayClientMessage(statusMessage(director, pos), false);
            }
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            WaveDirector.get(serverLevel.getServer()).removePortal(pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            WaveDirector director = WaveDirector.get(serverLevel.getServer());
            player.displayClientMessage(statusMessage(director, pos), false);
            if (director.getCorePos() != null) {
                player.displayClientMessage(PathLensItem.routeLine(serverLevel, pos, director.getPortals().indexOf(pos) + 1), false);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static Component statusMessage(WaveDirector director, BlockPos pos) {
        int unlock = director.unlockRoundOf(pos);
        Component opens = unlock < 0
                ? Component.translatable("message.tdcore.portal_never_opens").withStyle(ChatFormatting.RED)
                : Component.translatable("message.tdcore.portal_opens", unlock);
        return Component.translatable("message.tdcore.portal_status", opens)
                .withStyle(ChatFormatting.LIGHT_PURPLE);
    }
}

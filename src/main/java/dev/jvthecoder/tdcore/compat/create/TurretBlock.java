package dev.jvthecoder.tdcore.compat.create;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.function.Consumer;



/**
 * The Turret: a Create kinetic block driven by a shaft from below. An Engineer posted next to it mans
 * it; it then fires iron nuggets from its inventory at monsters, faster the faster it spins.
 */
public class TurretBlock extends KineticBlock implements IBE<TurretBlockEntity> {
    /** Set by TdClient (client-only) to open the turret GUI; no-op until registered. */
    public static volatile Consumer<BlockPos> openScreen = pos -> {};

    public TurretBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return Direction.Axis.Y;
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == Direction.DOWN;
    }

    @Override
    public Class<TurretBlockEntity> getBlockEntityClass() {
        return TurretBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TurretBlockEntity> getBlockEntityType() {
        return CreateCompat.TURRET_BE.get();
    }

    /** Right-click with ammo or an upgrade item to load it. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        TurretBlockEntity.UpgradeEntry upgradeEntry = TurretBlockEntity.isUpgrade(stack);
        if (upgradeEntry != null) {
            return onBlockEntityUseItemOn(level, pos, turret -> {
                if (!level.isClientSide()) {
                    boolean installed = turret.installUpgrade(stack);
                    if (installed) {
                        stack.shrink(1);
                        player.displayClientMessage(
                                Component.translatable(upgradeEntry.descKey()).withStyle(ChatFormatting.AQUA), false);
                    } else {
                        player.displayClientMessage(
                                Component.translatable("message.tdcore.turret_upgrade_already").withStyle(ChatFormatting.RED), false);
                    }
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide());
            });
        }
        if (!TurretBlockEntity.isAmmo(stack)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return onBlockEntityUseItemOn(level, pos, turret -> {
            if (!level.isClientSide()) {
                ItemStack rest = ItemHandlerHelper.insertItem(turret.getAmmo(), stack.copy(), false);
                stack.setCount(rest.getCount());
                turret.sendData(); // push updated ammo count to clients
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        });
    }

    /**
     * Right-click with an empty hand: open the Turret screen (client) or handle sneak on server.
     * Sneak + empty hand: return the most recently installed upgrade item.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                return onBlockEntityUse(level, pos, turret -> {
                    ItemStack removed = turret.removeFirstUpgrade();
                    if (!removed.isEmpty()) {
                        if (!player.addItem(removed)) {
                            player.drop(removed, false);
                        }
                        player.displayClientMessage(
                                Component.translatable("message.tdcore.turret_upgrade_removed", removed.getHoverName())
                                        .withStyle(ChatFormatting.YELLOW), false);
                    }
                    return InteractionResult.sidedSuccess(false);
                });
            }
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide()) {
            openScreen.accept(pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}

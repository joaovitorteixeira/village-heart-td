package dev.jvthecoder.tdcore.compat.create;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import dev.jvthecoder.tdcore.stat.StatType;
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

/**
 * The Turret: a Create kinetic block driven by a shaft from below. An Engineer posted next to it mans
 * it; it then fires iron nuggets from its inventory at monsters, faster the faster it spins.
 */
public class TurretBlock extends KineticBlock implements IBE<TurretBlockEntity> {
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

    private static String fmt(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.format(java.util.Locale.ROOT, "%.1f", value);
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
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        });
    }

    /**
     * Right-click with an empty hand: show stats and installed upgrades.
     * Sneak + empty hand: return the most recently installed upgrade item.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return onBlockEntityUse(level, pos, turret -> {
            if (!level.isClientSide()) {
                if (player.isShiftKeyDown()) {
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
                }
                player.displayClientMessage(Component.translatable("message.tdcore.turret_status",
                        (int) Math.abs(turret.getSpeed()), turret.countAmmo(),
                        Component.translatable(turret.findEngineer() != null ? "message.tdcore.turret_manned" : "message.tdcore.turret_unmanned"))
                        .withStyle(ChatFormatting.GOLD), false);
                var stats = turret.getStats();
                double perSecond = 20.0 / turret.intervalTicks(turret.findEngineer());
                player.displayClientMessage(Component.translatable("message.tdcore.turret_stats",
                        fmt(stats.get(StatType.DAMAGE)), fmt(stats.get(StatType.RANGE)),
                        fmt(stats.get(StatType.PROJECTILE_SPEED) * 20), turret.getSpeed() == 0 ? "0" : fmt(perSecond))
                        .withStyle(ChatFormatting.GRAY), false);
                java.util.List<String> installedKeys = turret.installedUpgradeKeys();
                if (!installedKeys.isEmpty()) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < installedKeys.size(); i++) {
                        if (i > 0) sb.append(", ");
                        sb.append(net.minecraft.network.chat.Component.translatable(installedKeys.get(i)).getString());
                    }
                    player.displayClientMessage(
                            Component.translatable("message.tdcore.turret_upgrades", sb.toString())
                                    .withStyle(ChatFormatting.AQUA), false);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        });
    }
}

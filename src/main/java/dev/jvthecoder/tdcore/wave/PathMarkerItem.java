package dev.jvthecoder.tdcore.wave;

import dev.jvthecoder.tdcore.registry.TdRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Consumer;

/**
 * Draws a Spawn Portal's lane:
 * <ul>
 *   <li>use on a Portal: select it (sneak: clear its lane)</li>
 *   <li>use on any other block: add a waypoint on that face</li>
 *   <li>sneak and use in the air: remove the last waypoint</li>
 * </ul>
 * While held, the selected lane is shown with particles (see {@code WaveEvents}).
 */
public class PathMarkerItem extends Item {
    /** Mobs path between waypoints with their own follow range; longer gaps may fail to path. */
    public static final int RECOMMENDED_SPACING = 32;

    public PathMarkerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!(level instanceof ServerLevel serverLevel) || player == null) {
            return InteractionResult.SUCCESS;
        }
        WaveDirector director = WaveDirector.get(serverLevel.getServer());
        ItemStack stack = context.getItemInHand();
        BlockPos clicked = context.getClickedPos();

        if (level.getBlockState(clicked).is(TdRegistries.SPAWN_PORTAL.get()) && director.isPortal(clicked)) {
            if (player.isShiftKeyDown()) {
                director.clearLane(clicked);
                player.displayClientMessage(Component.translatable("message.tdcore.marker_cleared"), true);
            } else {
                stack.set(TdRegistries.SELECTED_PORTAL.get(), clicked.immutable());
                player.displayClientMessage(Component.translatable("message.tdcore.marker_selected",
                        director.getLane(clicked).size()), true);
            }
            return InteractionResult.SUCCESS;
        }

        BlockPos portal = selectedPortal(stack, director);
        if (portal == null) {
            player.displayClientMessage(Component.translatable("message.tdcore.marker_no_portal").withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        BlockPos waypoint = clicked.relative(context.getClickedFace());
        List<BlockPos> lane = director.getLane(portal);
        BlockPos previous = lane.isEmpty() ? portal : lane.getLast();
        int count = director.addWaypoint(portal, waypoint);
        int gap = (int) Math.sqrt(previous.distSqr(waypoint));
        Component msg = Component.translatable("message.tdcore.marker_added", count);
        if (gap > RECOMMENDED_SPACING) {
            msg = msg.copy().append(" ").append(Component.translatable("message.tdcore.marker_far", gap, RECOMMENDED_SPACING)
                    .withStyle(ChatFormatting.YELLOW));
        }
        player.displayClientMessage(msg, true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            WaveDirector director = WaveDirector.get(serverLevel.getServer());
            BlockPos portal = selectedPortal(stack, director);
            if (portal != null) {
                int left = director.removeLastWaypoint(portal);
                player.displayClientMessage(Component.translatable("message.tdcore.marker_removed", left), true);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** The selected Portal, or null (and the selection is cleared) if it no longer exists. */
    private static BlockPos selectedPortal(ItemStack stack, WaveDirector director) {
        BlockPos portal = stack.get(TdRegistries.SELECTED_PORTAL.get());
        if (portal != null && !director.isPortal(portal)) {
            stack.remove(TdRegistries.SELECTED_PORTAL.get());
            return null;
        }
        return portal;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(TdRegistries.SELECTED_PORTAL.get());
    }

    @Override
    @SuppressWarnings("deprecation") // still called by vanilla; the replacement is a tooltip data component
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.tdcore.path_marker.tooltip").withStyle(ChatFormatting.GRAY));
        BlockPos portal = stack.get(TdRegistries.SELECTED_PORTAL.get());
        if (portal != null) {
            tooltip.accept(Component.translatable("item.tdcore.path_marker.selected", portal.getX(), portal.getY(), portal.getZ())
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }
}

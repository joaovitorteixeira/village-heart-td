package dev.jvthecoder.tdcore.wave;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Shows the route monsters will walk from each Spawn Portal to the Heart of the Village, as particles
 * while it is held (see {@code WaveEvents}). The route can't be drawn by hand: it bends around walls and
 * buildings, so players shape it by building. Using it reports each route's length, or that the Heart is
 * walled in and the monsters will break through.
 */
public class PathLensItem extends Item {
    public PathLensItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel serverLevel) {
            WaveDirector director = WaveDirector.get(serverLevel.getServer());
            if (director.getCorePos() == null) {
                player.displayClientMessage(Component.translatable("message.tdcore.lens_no_core").withStyle(ChatFormatting.RED), true);
            } else if (director.getPortals().isEmpty()) {
                player.displayClientMessage(Component.translatable("message.tdcore.lens_no_portal").withStyle(ChatFormatting.RED), true);
            } else {
                int index = 1;
                for (BlockPos portal : director.getPortals()) {
                    player.displayClientMessage(routeLine(serverLevel, portal, index++), false);
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** "Portal 1: 46 blocks to the Heart", or that the way is shut and they will dig. */
    public static Component routeLine(ServerLevel level, BlockPos portal, int index) {
        LaneRoutes.Route route = LaneRoutes.route(level, portal);
        if (route.nodes().isEmpty()) {
            return Component.translatable("message.tdcore.lens_route_none", index).withStyle(ChatFormatting.GRAY);
        }
        return route.reachesCore()
                ? Component.translatable("message.tdcore.lens_route", index, route.length()).withStyle(ChatFormatting.LIGHT_PURPLE)
                : Component.translatable("message.tdcore.lens_route_blocked", index, route.length()).withStyle(ChatFormatting.GOLD);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.tdcore.path_lens.tooltip").withStyle(ChatFormatting.GRAY));
    }
}

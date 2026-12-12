package dev.jvthecoder.tdcore.unit;

import dev.jvthecoder.tdcore.registry.TdRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;
import java.util.UUID;

/**
 * Commander's Baton: right-click a unit to select it, then right-click a block to make the spot above
 * it the unit's post. The unit guards the area around its post and returns to it after a fight.
 */
public class CommandBatonItem extends Item {
    public CommandBatonItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof UnitEntity unit)) {
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide()) {
            // interactLivingEntity gets a copy in creative; write to the held stack.
            player.getItemInHand(hand).set(TdRegistries.SELECTED_UNIT.get(), unit.getUUID());
            player.displayClientMessage(Component.translatable("message.tdcore.baton_selected",
                    Component.translatable(unit.getUnitClass().translationKey())), true);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (!(context.getLevel() instanceof ServerLevel level) || player == null) {
            return InteractionResult.SUCCESS;
        }
        UUID id = context.getItemInHand().get(TdRegistries.SELECTED_UNIT.get());
        Entity entity = id == null ? null : level.getEntity(id);
        if (!(entity instanceof UnitEntity unit) || !unit.isAlive()) {
            context.getItemInHand().remove(TdRegistries.SELECTED_UNIT.get());
            player.displayClientMessage(Component.translatable("message.tdcore.baton_no_unit").withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        BlockPos post = context.getClickedPos().relative(context.getClickedFace());
        unit.setPost(post);
        unit.setTarget(null);
        player.displayClientMessage(Component.translatable("message.tdcore.baton_post_set",
                Component.translatable(unit.getUnitClass().translationKey()), post.getX(), post.getY(), post.getZ()), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(TdRegistries.SELECTED_UNIT.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.tdcore.command_baton.tooltip").withStyle(ChatFormatting.GRAY));
    }
}

package dev.jvthecoder.tdcore.wave.role.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.jvthecoder.tdcore.api.EnemyBehavior;
import dev.jvthecoder.tdcore.wave.WaveMobs;
import dev.jvthecoder.tdcore.wave.role.GearTier;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Digger: breaks a blocked lane as soon as it stalls, at a player's mining speed for its tool. Before
 * each block it swaps to the best pickaxe, axe or shovel of its gear tier. A block its tool can't
 * harvest (obsidian with an iron pickaxe) falls back to the slow dig every wave mob has.
 */
public record DigBehavior(float speed) implements EnemyBehavior {
    public static final MapCodec<DigBehavior> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0.1F, 100.0F).optionalFieldOf("speed", 1.0F).forGetter(DigBehavior::speed)
    ).apply(i, DigBehavior::new));

    /** Never faster than this, so a breaking block is still visible. */
    private static final int MIN_TICKS = 4;

    private static final List<List<Item>> TOOLS = List.of(
            List.of(Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE),
            List.of(Items.WOODEN_AXE, Items.STONE_AXE, Items.IRON_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE),
            List.of(Items.WOODEN_SHOVEL, Items.STONE_SHOVEL, Items.IRON_SHOVEL, Items.DIAMOND_SHOVEL, Items.NETHERITE_SHOVEL));

    @Override
    public MapCodec<? extends EnemyBehavior> codec() {
        return CODEC;
    }

    @Override
    public int lanePatience() {
        return 1;
    }

    @Override
    public int digTicks(Mob mob, BlockPos pos, BlockState state, int ticks) {
        float hardness = state.getDestroySpeed(mob.level(), pos);
        if (hardness <= 0) {
            return ticks;
        }
        ItemStack tool = bestTool(mob, state);
        if (!tool.isEmpty() && !ItemStack.isSameItem(tool, mob.getMainHandItem())) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, tool);
            mob.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        }
        ItemStack held = mob.getMainHandItem();
        if (!state.requiresCorrectToolForDrops() || held.isCorrectToolForDrops(state)) {
            // Vanilla player formula: each tick does speed / hardness / 30 of the block.
            float perTick = Math.max(1.0F, held.getDestroySpeed(state)) * speed / hardness / 30.0F;
            return Math.min(ticks, Math.max(MIN_TICKS, Mth.ceil(1.0F / perTick)));
        }
        return ticks;
    }

    /** The tool of the mob's gear tier that mines this block fastest; the held item if none helps. */
    private static ItemStack bestTool(Mob mob, BlockState state) {
        int tier = GearTier.forRound(WaveMobs.round(mob));
        ItemStack best = mob.getMainHandItem();
        float bestSpeed = best.getDestroySpeed(state);
        for (List<Item> family : TOOLS) {
            ItemStack candidate = new ItemStack(family.get(tier));
            float s = candidate.getDestroySpeed(state);
            if (s > bestSpeed) {
                best = candidate;
                bestSpeed = s;
            }
        }
        return best;
    }
}

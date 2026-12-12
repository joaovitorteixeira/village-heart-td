package dev.jvthecoder.tdcore.unit.resource;

import dev.jvthecoder.tdcore.api.UnitResource;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.function.Predicate;

/**
 * Ammo taken from containers near the unit's post: arrows for Archers, healing potions for Clerics.
 * Each matching item is one point. {@code max} is the pool size; {@code regen} is a slow free refill
 * per second, so a unit with no supply chest still acts now and then.
 */
public final class ItemAmmoResource implements UnitResource {
    /** Containers within this many blocks of the post (or of the unit, if it has none) are used. */
    public static final int SUPPLY_RADIUS = 3;

    private final Predicate<ItemStack> ammo;

    public ItemAmmoResource(Predicate<ItemStack> ammo) {
        this.ammo = ammo;
    }

    @Override
    public double capacity(UnitEntity unit, Spec spec) {
        return spec.max();
    }

    @Override
    public double refill(UnitEntity unit, Spec spec, double current) {
        double amount = current + spec.regen();
        int missing = (int) Math.floor(spec.max() - amount);
        if (missing > 0) {
            amount += pullFromSupplies(unit, missing);
        }
        return amount;
    }

    private int pullFromSupplies(UnitEntity unit, int wanted) {
        Level level = unit.level();
        BlockPos center = unit.getPost() != null ? unit.getPost() : unit.blockPosition();
        int taken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-SUPPLY_RADIUS, -SUPPLY_RADIUS, -SUPPLY_RADIUS),
                center.offset(SUPPLY_RADIUS, SUPPLY_RADIUS, SUPPLY_RADIUS))) {
            if (level.getBlockEntity(pos) == null) {
                continue;
            }
            IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
            if (handler == null) {
                continue;
            }
            for (int slot = 0; slot < handler.getSlots() && taken < wanted; slot++) {
                ItemStack inSlot = handler.getStackInSlot(slot);
                if (!inSlot.isEmpty() && ammo.test(inSlot)) {
                    taken += handler.extractItem(slot, wanted - taken, false).getCount();
                }
            }
            if (taken >= wanted) {
                break;
            }
        }
        return taken;
    }

    /** Any potion, splash or lingering potion of Healing or strong Healing. */
    public static boolean isHealingPotion(ItemStack stack) {
        if (!stack.is(Items.POTION) && !stack.is(Items.SPLASH_POTION) && !stack.is(Items.LINGERING_POTION)) {
            return false;
        }
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return contents != null && (contents.is(Potions.HEALING) || contents.is(Potions.STRONG_HEALING));
    }
}

package dev.jvthecoder.tdcore.unit;

import com.mojang.datafixers.util.Pair;
import dev.jvthecoder.tdcore.net.UnitInfoPayload;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import dev.jvthecoder.tdcore.barracks.Training;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jetbrains.annotations.Nullable;

/**
 * The unit sheet with the player's inventory under it, like a horse's. The four armor slots can be
 * filled and emptied by hand. An item dropped on a hand goes through training rules (a Recruit starts
 * training; a trained unit only takes its own class's gear, such as a better sword), and hands can't be
 * emptied, since the unit's class depends on them.
 */
public class UnitMenu extends AbstractContainerMenu {
    public static final int SLOT_SIZE = 18;
    /** Where the equipment row and the player inventory start, relative to the screen's top-left. */
    public static final int GEAR_X = 12;
    public static final int GEAR_Y = 106;
    public static final int INVENTORY_X = 46;
    public static final int INVENTORY_Y = 138;

    static final EquipmentSlot[] GEAR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    private static final ResourceLocation[] EMPTY_ICONS = {
            InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
            InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS,
            ResourceLocation.withDefaultNamespace("item/empty_slot_sword"), InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD};

    @Nullable
    private final UnitEntity unit;
    /** What the sheet shows; only on the client (sent when the menu opens). */
    @Nullable
    private final UnitInfoPayload info;
    /** Live training progress synced every tick: slot 0 = percent (−1 if not training), slot 1 = seconds left. */
    private final SimpleContainerData trainingData = new SimpleContainerData(2);

    /** Client side: rebuilt from the data the server sent with the open request. */
    public static UnitMenu fromNetwork(int id, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        UnitInfoPayload info = UnitInfoPayload.STREAM_CODEC.decode(buf);
        Entity entity = playerInventory.player.level().getEntity(info.entityId());
        return new UnitMenu(id, playerInventory, entity instanceof UnitEntity u ? u : null, info);
    }

    public UnitMenu(int id, Inventory playerInventory, @Nullable UnitEntity unit, @Nullable UnitInfoPayload info) {
        super(TdRegistries.UNIT_MENU.get(), id);
        this.unit = unit;
        this.info = info;
        Container gear = new Gear(unit);
        for (int i = 0; i < GEAR.length; i++) {
            int x = GEAR_X + i * 20 + (i >= 4 ? 8 : 0) + 1;
            addSlot(new GearSlot(gear, unit, GEAR[i], i, x, GEAR_Y + 1, EMPTY_ICONS[i]));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, INVENTORY_X + col * SLOT_SIZE + 1, INVENTORY_Y + row * SLOT_SIZE + 1));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, INVENTORY_X + col * SLOT_SIZE + 1, INVENTORY_Y + 3 * SLOT_SIZE + 5));
        }
        addDataSlots(trainingData);
    }

    /** Training percent (0–100) live from the server, or −1 when not training. */
    public int getTrainingPercent() {
        return trainingData.get(0);
    }

    /** Training seconds left, live from the server. */
    public int getTrainingSecondsLeft() {
        return trainingData.get(1);
    }

    @Override
    public void broadcastChanges() {
        if (unit != null) {
            dev.jvthecoder.tdcore.barracks.Training t = unit.getTraining();
            trainingData.set(0, t != null ? t.percent() : -1);
            trainingData.set(1, t != null ? t.secondsLeft() : 0);
        }
        super.broadcastChanges();
    }

    @Nullable
    public UnitInfoPayload info() {
        return info;
    }

    @Nullable
    public UnitEntity unit() {
        return unit;
    }

    /** Clicking a hand slot while carrying an item hands it over the way right-clicking the unit does. */
    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= 4 && slotId < GEAR.length && clickType == ClickType.PICKUP && !getCarried().isEmpty() && unit != null) {
            if (player instanceof ServerPlayer serverPlayer) {
                ItemStack carried = getCarried();
                Training.giveItem(serverPlayer.serverLevel(), player, unit, carried);
                setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
                broadcastChanges();
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public boolean stillValid(Player player) {
        return unit != null && unit.isAlive() && player.distanceToSqr(unit) < 8 * 8;
    }

    /** Shift-click: armor from the inventory goes to its slot; armor from the unit goes back to the inventory. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int gearEnd = GEAR.length;
        if (index < gearEnd) {
            if (!moveItemStackTo(stack, gearEnd, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (UnitClasses.kitSlotFor(stack) != null && unit != null) {
            // A weapon or training item: hand it over through the training rules.
            if (player instanceof ServerPlayer serverPlayer) {
                Training.giveItem(serverPlayer.serverLevel(), player, unit, stack);
                slot.setChanged();
            }
            return ItemStack.EMPTY;
        } else {
            boolean moved = false;
            for (int i = 0; i < 4 && !moved; i++) {
                Slot target = slots.get(i);
                if (!target.hasItem() && target.mayPlace(stack)) {
                    moved = moveItemStackTo(stack, i, i + 1, false);
                }
            }
            if (!moved) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    /** The unit's six equipment slots as a container. */
    private record Gear(@Nullable UnitEntity unit) implements Container {
        @Override
        public int getContainerSize() {
            return GEAR.length;
        }

        @Override
        public boolean isEmpty() {
            for (int i = 0; i < GEAR.length; i++) {
                if (!getItem(i).isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public ItemStack getItem(int index) {
            return unit == null ? ItemStack.EMPTY : unit.getItemBySlot(GEAR[index]);
        }

        @Override
        public ItemStack removeItem(int index, int count) {
            ItemStack current = getItem(index);
            if (current.isEmpty() || count <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack taken = current.split(count);
            setItem(index, current);
            return taken;
        }

        @Override
        public ItemStack removeItemNoUpdate(int index) {
            ItemStack current = getItem(index);
            setItem(index, ItemStack.EMPTY);
            return current;
        }

        @Override
        public void setItem(int index, ItemStack stack) {
            if (unit != null) {
                unit.setItemSlot(GEAR[index], stack);
                unit.setDropChance(GEAR[index], 2.0F); // the player's gear always drops back
            }
        }

        @Override
        public void setChanged() {
        }

        @Override
        public boolean stillValid(Player player) {
            return unit != null && unit.isAlive();
        }

        @Override
        public void clearContent() {
        }
    }

    /** An armor slot takes armor for its body part; the hand slots only show what the unit holds. */
    private static final class GearSlot extends Slot {
        @Nullable
        private final UnitEntity unit;
        private final EquipmentSlot part;
        private final ResourceLocation emptyIcon;

        GearSlot(Container container, @Nullable UnitEntity unit, EquipmentSlot part, int index, int x, int y, ResourceLocation emptyIcon) {
            super(container, index, x, y);
            this.unit = unit;
            this.part = part;
            this.emptyIcon = emptyIcon;
        }

        private boolean isArmor() {
            return part.getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return isArmor() && unit != null && stack.canEquip(part, unit);
        }

        @Override
        public boolean mayPickup(Player player) {
            if (!isArmor()) {
                return false;
            }
            ItemStack stack = getItem();
            return player.isCreative() || stack.isEmpty()
                    || !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
        }

        @Override
        public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
            return Pair.of(InventoryMenu.BLOCK_ATLAS, emptyIcon);
        }
    }
}

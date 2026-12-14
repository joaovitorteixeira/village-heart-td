package dev.jvthecoder.tdcore.barracks;

import dev.jvthecoder.tdcore.api.TrainingRequirement;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.unit.ItemMatcher;
import dev.jvthecoder.tdcore.unit.UnitClass;
import dev.jvthecoder.tdcore.unit.UnitClasses;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A Recruit training into a class at a Barracks. Started by using the class's training item on the
 * Recruit; the clock runs while the Recruit stands at the Barracks Board.
 */
public final class Training {
    /** The Recruit must be within this many blocks of the Barracks Board for training to progress. */
    public static final double AT_BARRACKS_DISTANCE = 3.0;

    private final ResourceLocation unitClass;
    private final BlockPos barracks;
    private final int totalTicks;
    private int ticksLeft;

    public Training(ResourceLocation unitClass, BlockPos barracks, int totalTicks, int ticksLeft) {
        this.unitClass = unitClass;
        this.barracks = barracks.immutable();
        this.totalTicks = Math.max(1, totalTicks);
        this.ticksLeft = ticksLeft;
    }

    public ResourceLocation unitClass() {
        return unitClass;
    }

    public BlockPos barracks() {
        return barracks;
    }

    public int ticksLeft() {
        return ticksLeft;
    }

    public int percent() {
        return (int) Math.round(100.0 * (totalTicks - Math.max(0, ticksLeft)) / totalTicks);
    }

    public int secondsLeft() {
        return Math.max(0, ticksLeft) / 20;
    }

    /** One tick at the Barracks. Returns true when training is done. */
    public boolean tick() {
        return --ticksLeft <= 0;
    }

    public MutableComponent status() {
        return Component.translatable("message.tdcore.training_status",
                Component.translatable("unit." + unitClass.getNamespace() + "." + unitClass.getPath()), percent(), secondsLeft());
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Class", unitClass.toString());
        tag.putLong("Barracks", barracks.asLong());
        tag.putInt("Total", totalTicks);
        tag.putInt("Left", ticksLeft);
        return tag;
    }

    @Nullable
    public static Training load(CompoundTag tag) {
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("Class"));
        return id == null ? null : new Training(id, BlockPos.of(tag.getLong("Barracks")), tag.getInt("Total"), tag.getInt("Left"));
    }

    /**
     * A player used {@code stack} on {@code recruit}. Starts training if the stack is a class's training
     * item, the unit is a Recruit, a Barracks Board is near with a free bed, and the class's extra
     * requirements are met. Tells the player the outcome either way.
     */
    /**
     * The player hands {@code stack} to a unit. The item goes into the unit's hand straight away and stays
     * there, enchantments and all; the unit fights with it once trained.
     * <ul>
     *   <li>Recruit (or a unit still training): the item joins its kit. When the unit holds a whole class
     *       kit, it starts training as that class (or switches, if a bigger kit now matches: a shield
     *       added to a sword turns Militia training into Shieldbearer training). A partial kit is kept and
     *       the player is told what's missing.</li>
     *   <li>Trained unit: it only swaps an item of its own kit, for example a better sword for a Militia.</li>
     * </ul>
     * An item it replaces goes back to the player.
     *
     * @return true if the unit took the item
     */
    public static boolean giveItem(ServerLevel level, Player player, UnitEntity unit, ItemStack stack) {
        EquipmentSlot slot = UnitClasses.kitSlotFor(stack);
        if (slot == null) {
            return false;
        }
        if (!unit.isRecruit() && !unit.isTraining()) {
            UnitClass uc = unit.getUnitClass();
            UnitClass.Training kit = uc.training().orElse(null);
            ItemMatcher own = kit == null ? null : kit.items().get(slot);
            boolean isKitItem = own != null && own.test(stack);
            boolean isEquipBonusItem = uc.equipmentBonuses().getOrDefault(slot, List.of())
                    .stream().anyMatch(b -> b.item().test(stack));
            if (!isKitItem && !isEquipBonusItem) {
                return fail(player, Component.translatable("message.tdcore.training_not_recruit"));
            }
            if (isKitItem) {
                int minLevel = uc.minLevelFor(slot, stack);
                if (minLevel > unit.getUnitLevel()) {
                    return fail(player, Component.translatable("message.tdcore.unit_level_too_low", minLevel));
                }
            }
            hand(player, unit, slot, stack);
            player.displayClientMessage(Component.translatable("message.tdcore.unit_takes_item",
                    Component.translatable(uc.translationKey()), stack.getHoverName()).withStyle(ChatFormatting.GREEN), false);
            return true;
        }

        ItemStack previous = unit.getItemBySlot(slot).copy();
        unit.setItemSlot(slot, stack.copyWithCount(1));
        UnitClass target = UnitClasses.bestKitMatch(unit);
        if (target != null) {
            int minLevel = target.minLevelFor(slot, stack);
            if (minLevel > 1) {
                unit.setItemSlot(slot, previous);
                return fail(player, Component.translatable("message.tdcore.unit_level_too_low", minLevel));
            }
        }
        Training current = unit.getTraining();
        boolean switching = target != null && (current == null || !current.unitClass().equals(target.id()));
        BlockPos barracks = current != null ? current.barracks() : null;
        UnitClass.Training spec = target != null ? target.training().orElse(null) : null;
        if (switching) {
            if (barracks == null) {
                barracks = BarracksBlock.findNear(level, unit.blockPosition());
            }
            Component problem = checkCanTrain(level, unit, target, barracks, current == null);
            if (problem != null) {
                unit.setItemSlot(slot, previous);
                return fail(player, problem);
            }
            // Coin check before accepting the item so a broke player keeps their item.
            if (spec != null && spec.coins() > 0 && !player.getAbilities().instabuild) {
                int held = player.getInventory().countItem(TdRegistries.COIN.get());
                if (held < spec.coins()) {
                    unit.setItemSlot(slot, previous);
                    player.displayClientMessage(Component.translatable("message.tdcore.training_need_coins", spec.coins(),
                            Component.translatable(target.translationKey())).withStyle(ChatFormatting.RED), false);
                    return false;
                }
            }
        }
        unit.setItemSlot(slot, previous);
        hand(player, unit, slot, stack);

        if (target == null) {
            List<UnitClass> kits = UnitClasses.kitsUsing(unit.getItemBySlot(slot));
            MutableComponent names = Component.empty();
            for (int i = 0; i < kits.size(); i++) {
                names.append(i > 0 ? ", " : "").append(Component.translatable(kits.get(i).translationKey()));
            }
            player.displayClientMessage(Component.translatable("message.tdcore.training_kit_incomplete", names)
                    .withStyle(ChatFormatting.YELLOW), false);
            return true;
        }
        if (!switching) {
            player.displayClientMessage(Component.translatable("message.tdcore.unit_takes_item",
                    Component.translatable(target.translationKey()), stack.getHoverName()).withStyle(ChatFormatting.GREEN), false);
            return true;
        }
        // Consume coins after the item is accepted.
        if (spec != null && spec.coins() > 0 && !player.getAbilities().instabuild) {
            int remaining = spec.coins();
            for (int i = 0; i < player.getInventory().getContainerSize() && remaining > 0; i++) {
                ItemStack invSlot = player.getInventory().getItem(i);
                if (invSlot.is(TdRegistries.COIN.get())) {
                    int take = Math.min(remaining, invSlot.getCount());
                    invSlot.shrink(take);
                    remaining -= take;
                }
            }
        }
        unit.startTraining(new Training(target.id(), barracks, spec != null ? spec.ticks() : 600, spec != null ? spec.ticks() : 600));
        MutableComponent msg = Component.translatable(current == null ? "message.tdcore.training_started" : "message.tdcore.training_switched",
                Component.translatable(target.translationKey()), (spec != null ? spec.ticks() : 600) / 20).withStyle(ChatFormatting.GREEN);
        if (spec != null && spec.coins() > 0 && !player.getAbilities().instabuild) {
            msg.append(" ").append(Component.translatable("message.tdcore.training_coins_paid", spec.coins()).withStyle(ChatFormatting.GOLD));
        }
        player.displayClientMessage(msg, false);
        return true;
    }

    /** Why the unit can't start training as {@code target} at {@code barracks}, or null if it can. */
    @Nullable
    private static Component checkCanTrain(ServerLevel level, UnitEntity unit, UnitClass target, @Nullable BlockPos barracks, boolean needsBed) {
        if (barracks == null) {
            return Component.translatable("message.tdcore.training_no_barracks", BarracksBlock.SEARCH_RADIUS);
        }
        if (needsBed) {
            BarracksBlock.Housing housing = BarracksBlock.housing(level, barracks);
            if (housing.residents() >= housing.beds()) {
                return Component.translatable("message.tdcore.training_no_bed", housing.residents(), housing.beds());
            }
        }
        for (TrainingRequirement requirement : target.training().orElseThrow().requirements()) {
            Component problem = requirement.check(level, barracks, unit);
            if (problem != null) {
                return problem;
            }
        }
        return null;
    }

    /** Moves one item from the player into the unit's slot; the unit keeps it (and drops it when it dies). */
    private static void hand(Player player, UnitEntity unit, EquipmentSlot slot, ItemStack stack) {
        ItemStack previous = unit.getItemBySlot(slot);
        unit.setItemSlot(slot, stack.copyWithCount(1));
        unit.setDropChance(slot, 2.0F); // > 1: always dropped, never damaged
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
            if (!previous.isEmpty() && !player.getInventory().add(previous)) {
                unit.spawnAtLocation(previous);
            }
        }
        unit.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
    }

    private static boolean fail(Player player, Component reason) {
        player.displayClientMessage(reason.copy().withStyle(ChatFormatting.RED), true);
        return false;
    }
}

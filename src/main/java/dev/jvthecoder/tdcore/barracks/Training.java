package dev.jvthecoder.tdcore.barracks;

import dev.jvthecoder.tdcore.api.TrainingRequirement;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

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

    /** One tick at the Barracks. Returns true when training is done. */
    public boolean tick() {
        return --ticksLeft <= 0;
    }

    public MutableComponent status() {
        int percent = (int) Math.round(100.0 * (totalTicks - Math.max(0, ticksLeft)) / totalTicks);
        return Component.translatable("message.tdcore.training_status",
                Component.translatable("unit." + unitClass.getNamespace() + "." + unitClass.getPath()), percent, Math.max(0, ticksLeft) / 20);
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
    public static boolean tryStart(ServerLevel level, Player player, UnitEntity recruit, ItemStack stack) {
        UnitClass unitClass = UnitClasses.trainedBy(stack);
        if (unitClass == null || unitClass.training().isEmpty()) {
            return false;
        }
        UnitClass.Training spec = unitClass.training().get();
        if (!recruit.isRecruit()) {
            return fail(player, Component.translatable("message.tdcore.training_not_recruit"));
        }
        if (recruit.isTraining()) {
            return fail(player, Component.translatable("message.tdcore.training_busy"));
        }
        BlockPos barracks = BarracksBlock.findNear(level, recruit.blockPosition());
        if (barracks == null) {
            return fail(player, Component.translatable("message.tdcore.training_no_barracks", BarracksBlock.SEARCH_RADIUS));
        }
        BarracksBlock.Housing housing = BarracksBlock.housing(level, barracks);
        if (housing.residents() >= housing.beds()) {
            return fail(player, Component.translatable("message.tdcore.training_no_bed", housing.residents(), housing.beds()));
        }
        for (TrainingRequirement requirement : spec.requirements()) {
            Component problem = requirement.check(level, barracks, recruit);
            if (problem != null) {
                return fail(player, problem);
            }
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        recruit.startTraining(new Training(unitClass.id(), barracks, spec.ticks(), spec.ticks()));
        MutableComponent msg = Component.translatable("message.tdcore.training_started",
                Component.translatable(unitClass.translationKey()), spec.ticks() / 20).withStyle(ChatFormatting.GREEN);
        if (spec.coins() > 0) {
            // TODO milestone 4: charge the coins.
            msg.append(" ").append(Component.translatable("message.tdcore.training_coins_later", spec.coins()).withStyle(ChatFormatting.GRAY));
        }
        player.displayClientMessage(msg, false);
        return true;
    }

    private static boolean fail(Player player, Component reason) {
        player.displayClientMessage(reason.copy().withStyle(ChatFormatting.RED), true);
        return false;
    }
}

package dev.jvthecoder.tdcore.stat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * One change to one stat, identified by a unique id so the same source can replace or remove it
 * (for example when gear is swapped or a timed buff ends).
 */
public record StatModifier(ResourceLocation id, StatType stat, Operation operation, double amount) {

    public enum Operation {
        /** Added to the base value. */
        FLAT,
        /** Summed with the other percentages, then multiplied: +0.10 means +10%. */
        PERCENT
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Id", id.toString());
        tag.putString("Stat", stat.id().toString());
        tag.putString("Op", operation.name());
        tag.putDouble("Amount", amount);
        return tag;
    }

    @Nullable
    public static StatModifier load(CompoundTag tag) {
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("Id"));
        StatType stat = StatType.byId(tag.getString("Stat"));
        if (id == null || stat == null) {
            return null;
        }
        Operation op;
        try {
            op = Operation.valueOf(tag.getString("Op"));
        } catch (IllegalArgumentException e) {
            return null;
        }
        return new StatModifier(id, stat, op, tag.getDouble("Amount"));
    }
}

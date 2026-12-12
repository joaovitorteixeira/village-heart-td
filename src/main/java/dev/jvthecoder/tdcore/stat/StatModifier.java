package dev.jvthecoder.tdcore.stat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * One change to one stat, identified by a unique id so the same source can replace or remove it
 * (for example when gear is swapped or a timed buff ends).
 */
public record StatModifier(Identifier id, StatType stat, Operation operation, double amount) {

    public enum Operation {
        /** Added to the base value. */
        FLAT,
        /** Summed with the other percentages, then multiplied: +0.10 means +10%. */
        PERCENT
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Id", id.toString());
        tag.putString("Stat", stat.id());
        tag.putString("Op", operation.name());
        tag.putDouble("Amount", amount);
        return tag;
    }

    @Nullable
    public static StatModifier load(CompoundTag tag) {
        Identifier id = Identifier.tryParse(tag.getStringOr("Id", ""));
        StatType stat = StatType.byId(tag.getStringOr("Stat", ""));
        if (id == null || stat == null) {
            return null;
        }
        Operation op;
        try {
            op = Operation.valueOf(tag.getStringOr("Op", ""));
        } catch (IllegalArgumentException e) {
            return null;
        }
        return new StatModifier(id, stat, op, tag.getDoubleOr("Amount", 0));
    }
}

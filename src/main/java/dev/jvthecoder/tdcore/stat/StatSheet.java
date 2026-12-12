package dev.jvthecoder.tdcore.stat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Holds a unit's stats and calculates the final value of each one:
 *
 * <pre>final = (base + flat) * (1 + sum of percents) * morale</pre>
 *
 * Base values come from the unit's class and level and are not saved (they are rebuilt from the
 * class on load). Modifiers and morale are saved.
 */
public final class StatSheet {
    public static final double MIN_MORALE = 0.6;
    public static final double MAX_MORALE = 1.25;

    private final Map<StatType, Double> base = new HashMap<>();
    private final Map<ResourceLocation, StatModifier> modifiers = new LinkedHashMap<>();
    private final Map<StatType, Double> cache = new HashMap<>();
    private double morale = 1.0;
    private boolean cacheValid = false;
    /** Goes up on every change, so the owner knows when to push values to vanilla attributes. */
    private int version = 0;

    /** Replaces every base value (on class change or level up), so stats the new class lacks drop to 0. */
    public void setAllBase(Map<StatType, Double> values) {
        base.clear();
        base.putAll(values);
        changed();
    }

    public void setBase(StatType type, double value) {
        base.put(type, value);
        changed();
    }

    public double getBase(StatType type) {
        return base.getOrDefault(type, 0.0);
    }

    public void addModifier(StatModifier modifier) {
        modifiers.put(modifier.id(), modifier);
        changed();
    }

    public void removeModifier(ResourceLocation id) {
        if (modifiers.remove(id) != null) {
            changed();
        }
    }

    public Collection<StatModifier> getModifiers() {
        return Collections.unmodifiableCollection(modifiers.values());
    }

    public double getMorale() {
        return morale;
    }

    public void setMorale(double value) {
        double clamped = Mth.clamp(value, MIN_MORALE, MAX_MORALE);
        if (clamped != morale) {
            morale = clamped;
            changed();
        }
    }

    public double get(StatType type) {
        if (!cacheValid) {
            recompute();
        }
        return cache.getOrDefault(type, 0.0);
    }

    public int version() {
        return version;
    }

    private void changed() {
        cacheValid = false;
        version++;
    }

    private void recompute() {
        Map<StatType, Double> flat = new HashMap<>();
        Map<StatType, Double> percent = new HashMap<>();
        for (StatModifier m : modifiers.values()) {
            Map<StatType, Double> target = m.operation() == StatModifier.Operation.FLAT ? flat : percent;
            target.merge(m.stat(), m.amount(), Double::sum);
        }
        // Only stats with a base value or a modifier can be non-zero.
        Set<StatType> types = new HashSet<>(base.keySet());
        types.addAll(flat.keySet());
        types.addAll(percent.keySet());
        cache.clear();
        for (StatType type : types) {
            double value = (getBase(type) + flat.getOrDefault(type, 0.0))
                    * (1.0 + percent.getOrDefault(type, 0.0))
                    * morale;
            cache.put(type, Math.max(0.0, value));
        }
        cacheValid = true;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (StatModifier m : modifiers.values()) {
            list.add(m.save());
        }
        tag.put("Modifiers", list);
        tag.putDouble("Morale", morale);
        return tag;
    }

    public void load(CompoundTag tag) {
        modifiers.clear();
        ListTag list = tag.getList("Modifiers", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            StatModifier m = StatModifier.load(list.getCompound(i));
            if (m != null) {
                modifiers.put(m.id(), m);
            }
        }
        morale = tag.contains("Morale") ? Mth.clamp(tag.getDouble("Morale"), MIN_MORALE, MAX_MORALE) : 1.0;
        changed();
    }
}

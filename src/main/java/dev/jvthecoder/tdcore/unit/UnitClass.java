package dev.jvthecoder.tdcore.unit;

import dev.jvthecoder.tdcore.stat.StatType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.function.Supplier;

/**
 * A unit class: its base stats, the bonus it gets per level, and the weapon it starts with.
 * Milestone 3 loads these from data pack JSON; for now they are defined in {@link UnitClasses}.
 */
public record UnitClass(
        ResourceLocation id,
        Map<StatType, Double> baseStats,
        Map<StatType, Double> perLevel,
        Supplier<ItemStack> startingWeapon) {

    public double statAtLevel(StatType type, int level) {
        return baseStats.getOrDefault(type, 0.0) + perLevel.getOrDefault(type, 0.0) * (level - 1);
    }

    public String translationKey() {
        return "unit." + id.getNamespace() + "." + id.getPath();
    }
}

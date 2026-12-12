package dev.jvthecoder.tdcore.unit;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.stat.StatType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/** Built-in unit classes. Starting values: tune them in playtests. */
public final class UnitClasses {
    private static final Map<ResourceLocation, UnitClass> BY_ID = new LinkedHashMap<>();

    /** Cheap frontline blocker that guards a point with a sword. */
    public static final UnitClass MILITIA = register(new UnitClass(
            TdCore.id("militia"),
            Map.of(
                    StatType.MAX_HEALTH, 24.0,
                    StatType.ARMOR, 4.0,
                    StatType.DAMAGE, 2.0,       // the iron sword adds +5 on top through vanilla equipment
                    StatType.ATTACK_SPEED, 1.0,
                    StatType.RANGE, 12.0,       // guard radius around the post
                    StatType.MOVEMENT_SPEED, 0.3,
                    StatType.HEALTH_REGEN, 0.25),
            Map.of(
                    StatType.MAX_HEALTH, 2.0,
                    StatType.DAMAGE, 0.5,
                    StatType.ATTACK_SPEED, 0.05),
            () -> new ItemStack(Items.IRON_SWORD)));

    private UnitClasses() {
    }

    private static UnitClass register(UnitClass unitClass) {
        BY_ID.put(unitClass.id(), unitClass);
        return unitClass;
    }

    @Nullable
    public static UnitClass get(@Nullable ResourceLocation id) {
        return id == null ? null : BY_ID.get(id);
    }
}

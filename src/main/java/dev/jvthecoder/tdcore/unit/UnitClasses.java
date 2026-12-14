package dev.jvthecoder.tdcore.unit;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.attack.MeleeAttack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Loads every class under {@code data/<namespace>/td_classes/}. Reloaded with {@code /reload}. A class
 * whose {@code requires_mod} isn't installed is skipped with a log line, before anything else in the
 * file is read, so its mod's item and attack ids never cause an error.
 */
public final class UnitClasses extends SimpleJsonResourceReloadListener {
    public static final String DIRECTORY = "td_classes";
    public static final ResourceLocation RECRUIT_ID = TdCore.id("recruit");
    public static final ResourceLocation SOLDIER_ID = TdCore.id("soldier");

    /** Used when the data pack has no recruit, so a unit always has a class. */
    private static final UnitClass FALLBACK_RECRUIT = new UnitClass(RECRUIT_ID, Optional.empty(), Optional.empty(), Optional.empty(),
            MeleeAttack.INSTANCE,
            Map.of(StatType.MAX_HEALTH, 16.0, StatType.DAMAGE, 1.0, StatType.ATTACK_SPEED, 1.0, StatType.RANGE, 8.0,
                    StatType.MOVEMENT_SPEED, 0.3, StatType.HEALTH_REGEN, 0.1),
            Map.of(), Map.of(), List.of(), UnitClass.NO_PROFESSION, Map.of(), Map.of());

    private static volatile Map<ResourceLocation, UnitClass> byId = Map.of(RECRUIT_ID, FALLBACK_RECRUIT);
    /** Goes up on every reload, so units know to look their class up again. */
    private static volatile int generation = 0;

    public UnitClasses() {
        super(new com.google.gson.Gson(), DIRECTORY);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
        Map<ResourceLocation, UnitClass> loaded = new LinkedHashMap<>();
        files.forEach((id, json) -> {
            String requiredMod = json instanceof JsonObject obj && obj.has("requires_mod") ? obj.get("requires_mod").getAsString() : null;
            if (requiredMod != null && !ModList.get().isLoaded(requiredMod)) {
                TdCore.LOGGER.info("Skipping unit class {}: needs mod '{}', which isn't installed", id, requiredMod);
                return;
            }
            UnitClass.CODEC.parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(error -> TdCore.LOGGER.error("Skipping unit class {}: {}", id, error))
                    .ifPresent(unitClass -> loaded.put(id, unitClass.withId(id)));
        });
        loaded.putIfAbsent(RECRUIT_ID, FALLBACK_RECRUIT);
        byId = Map.copyOf(loaded);
        generation++;
        TdCore.LOGGER.info("Loaded {} unit classes: {}", loaded.size(), loaded.keySet());
    }

    @Nullable
    public static UnitClass get(@Nullable ResourceLocation id) {
        return id == null ? null : byId.get(id);
    }

    public static UnitClass getOrRecruit(@Nullable ResourceLocation id) {
        UnitClass found = get(id);
        return found != null ? found : byId.getOrDefault(RECRUIT_ID, FALLBACK_RECRUIT);
    }

    public static Map<ResourceLocation, UnitClass> all() {
        return byId;
    }

    public static int generation() {
        return generation;
    }

    /**
     * The slot a class kit or equipment_bonus puts this item in, or null if no class uses it. Training-kit
     * items are checked first; equipment_bonus items (like shields) are also included so they can be
     * handed to a trained unit through the same interaction path.
     */
    @Nullable
    public static EquipmentSlot kitSlotFor(ItemStack stack) {
        for (UnitClass unitClass : byId.values()) {
            if (unitClass.training().isPresent()) {
                for (Map.Entry<EquipmentSlot, ItemMatcher> entry : unitClass.training().get().items().entrySet()) {
                    if (entry.getValue().test(stack)) {
                        return entry.getKey();
                    }
                }
            }
            for (Map.Entry<EquipmentSlot, List<UnitClass.EquipmentBonus>> entry : unitClass.equipmentBonuses().entrySet()) {
                if (entry.getValue().stream().anyMatch(b -> b.item().test(stack))) {
                    return entry.getKey();
                }
            }
        }
        return null;
    }

    /**
     * The class whose whole kit the unit holds. With several, the one with the biggest kit wins, so a
     * sword and a shield make a Shieldbearer rather than a Militia.
     */
    @Nullable
    public static UnitClass bestKitMatch(UnitEntity unit) {
        UnitClass best = null;
        for (UnitClass unitClass : byId.values()) {
            if (unitClass.training().isPresent() && unitClass.training().get().isMetBy(unit)
                    && (best == null || unitClass.training().get().items().size() > best.training().get().items().size())) {
                best = unitClass;
            }
        }
        return best;
    }

    /** Classes whose kit includes this item, for hints like "add a shield to make a Shieldbearer". */
    public static List<UnitClass> kitsUsing(ItemStack stack) {
        return byId.values().stream().filter(c -> c.training().isPresent()
                && c.training().get().items().values().stream().anyMatch(m -> m.test(stack))).toList();
    }
}

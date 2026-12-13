package dev.jvthecoder.tdcore.wave;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import dev.jvthecoder.tdcore.TdCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Loads every wave file under {@code data/<namespace>/td_waves/} and answers "which wave is round r?".
 * Reloaded with {@code /reload}, so waves can be tuned without restarting.
 */
public final class WaveDefinitions extends SimpleJsonResourceReloadListener {
    public static final String DIRECTORY = "td_waves";
    private static final Gson GSON = new GsonBuilder().create();

    /** Used when no file covers a round and no template exists for its tier, so the game never stalls. */
    private static final WaveDefinition FALLBACK = new WaveDefinition(List.of(), Optional.empty(),
            List.of(new WaveDefinition.SpawnGroup(java.util.Optional.of(EntityType.ZOMBIE), java.util.Optional.empty(), 6, 2, 100, 0)), 0, WaveDefinition.Reward.NONE);

    private static volatile Map<Integer, WaveDefinition> byRound = Map.of();
    private static volatile Map<Integer, WaveDefinition> byTier = Map.of();

    public WaveDefinitions() {
        super(GSON, DIRECTORY);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
        Map<Integer, WaveDefinition> rounds = new HashMap<>();
        Map<Integer, WaveDefinition> tiers = new HashMap<>();
        files.forEach((id, json) -> WaveDefinition.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(error -> TdCore.LOGGER.error("Skipping wave {}: {}", id, error))
                .ifPresent(def -> {
                    def.templateTier().ifPresent(tier -> putUnique(tiers, tier, def, id, "template for tier"));
                    def.rounds().forEach(round -> putUnique(rounds, round, def, id, "round"));
                    if (def.rounds().isEmpty() && def.templateTier().isEmpty()) {
                        TdCore.LOGGER.warn("Wave {} has neither 'rounds' nor 'template_tier', so it is never used", id);
                    }
                }));
        byRound = Map.copyOf(rounds);
        byTier = Map.copyOf(tiers);
        TdCore.LOGGER.info("Loaded {} round waves and {} tier templates", rounds.size(), tiers.size());
    }

    private static void putUnique(Map<Integer, WaveDefinition> map, int key, WaveDefinition def, ResourceLocation id, String what) {
        if (map.put(key, def) != null) {
            TdCore.LOGGER.warn("Wave {} replaces an earlier file for {} {}", id, what, key);
        }
    }

    /** The wave for round {@code round}: its own file, else its tier's template, else a built-in fallback. */
    public static WaveDefinition forRound(int round) {
        WaveDefinition own = byRound.get(round);
        if (own != null) {
            return own;
        }
        WaveDefinition template = byTier.get(tierOf(round));
        return template != null ? template : FALLBACK;
    }

    /** Progression tiers from the design doc: 1–5 Village, 6–10 Outpost, 11–20 Fortress, 21+ Citadel. */
    public static int tierOf(int round) {
        if (round <= 5) {
            return 1;
        }
        if (round <= 10) {
            return 2;
        }
        return round <= 20 ? 3 : 4;
    }
}

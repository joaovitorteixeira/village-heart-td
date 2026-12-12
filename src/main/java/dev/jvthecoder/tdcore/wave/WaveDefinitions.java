package dev.jvthecoder.tdcore.wave;

import dev.jvthecoder.tdcore.TdCore;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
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
public final class WaveDefinitions extends SimpleJsonResourceReloadListener<WaveDefinition> {
    public static final String DIRECTORY = "td_waves";

    /** Used when no file covers a round and no template exists for its tier, so the game never stalls. */
    private static final WaveDefinition FALLBACK = new WaveDefinition(List.of(), Optional.empty(),
            List.of(new WaveDefinition.SpawnGroup(EntityType.ZOMBIE, 6, 2, 100, 0)), 0, WaveDefinition.Reward.NONE);

    private static volatile Map<Integer, WaveDefinition> byRound = Map.of();
    private static volatile Map<Integer, WaveDefinition> byTier = Map.of();

    public WaveDefinitions() {
        super(WaveDefinition.CODEC, FileToIdConverter.json(DIRECTORY));
    }

    @Override
    protected void apply(Map<Identifier, WaveDefinition> files, ResourceManager resources, ProfilerFiller profiler) {
        // Files that fail to parse are logged and skipped by the base class.
        Map<Integer, WaveDefinition> rounds = new HashMap<>();
        Map<Integer, WaveDefinition> tiers = new HashMap<>();
        files.forEach((id, def) -> {
            def.templateTier().ifPresent(tier -> putUnique(tiers, tier, def, id, "template for tier"));
            def.rounds().forEach(round -> putUnique(rounds, round, def, id, "round"));
            if (def.rounds().isEmpty() && def.templateTier().isEmpty()) {
                TdCore.LOGGER.warn("Wave {} has neither 'rounds' nor 'template_tier', so it is never used", id);
            }
        });
        byRound = Map.copyOf(rounds);
        byTier = Map.copyOf(tiers);
        TdCore.LOGGER.info("Loaded {} round waves and {} tier templates", rounds.size(), tiers.size());
    }

    private static void putUnique(Map<Integer, WaveDefinition> map, int key, WaveDefinition def, Identifier id, String what) {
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

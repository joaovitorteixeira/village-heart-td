package dev.jvthecoder.tdcore.wave.role;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.config.TdConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads every role under {@code data/<namespace>/td_enemy_roles/}. Reloaded with {@code /reload}. A role
 * whose {@code requires_mod} isn't installed is skipped before the rest of the file is read.
 */
public final class EnemyRoles extends SimpleJsonResourceReloadListener {
    public static final String DIRECTORY = "td_enemy_roles";

    private static volatile Map<ResourceLocation, EnemyRole> byId = Map.of();

    public EnemyRoles() {
        super(new com.google.gson.Gson(), DIRECTORY);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
        Map<ResourceLocation, EnemyRole> loaded = new LinkedHashMap<>();
        files.forEach((id, json) -> {
            String requiredMod = json instanceof JsonObject obj && obj.has("requires_mod") ? obj.get("requires_mod").getAsString() : null;
            if (requiredMod != null && !ModList.get().isLoaded(requiredMod)) {
                TdCore.LOGGER.info("Skipping enemy role {}: needs mod '{}', which isn't installed", id, requiredMod);
                return;
            }
            EnemyRole.CODEC.parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(error -> TdCore.LOGGER.error("Skipping enemy role {}: {}", id, error))
                    .ifPresent(role -> loaded.put(id, role.withId(id)));
        });
        byId = Map.copyOf(loaded);
        TdCore.LOGGER.info("Loaded {} enemy roles: {}", loaded.size(), loaded.keySet());
    }

    @Nullable
    public static EnemyRole get(@Nullable ResourceLocation id) {
        return id == null ? null : byId.get(id);
    }

    public static Map<ResourceLocation, EnemyRole> all() {
        return byId;
    }

    /**
     * Chance that a wave mob of round {@code round} without a role from its wave file gets a random one:
     * grows by {@code rolePromotionPerRound} each round from {@code rolePromotionFromRound}, up to
     * {@code rolePromotionMax}.
     */
    public static double promotionChance(int round) {
        int from = TdConfig.ROLE_PROMOTION_FROM_ROUND.get();
        if (round < from) {
            return 0.0;
        }
        return Math.min(TdConfig.ROLE_PROMOTION_MAX.get(), TdConfig.ROLE_PROMOTION_PER_ROUND.get() * (round - from + 1));
    }

    /** Roles a mob of this type may be promoted to in this round. */
    public static List<EnemyRole> promotable(EntityType<?> type, int round) {
        return byId.values().stream().filter(r -> r.unlockRound() <= round && r.canPromote(type)).toList();
    }

    /** Rolls random promotion for one mob: a role, or null to stay plain. */
    @Nullable
    public static EnemyRole rollPromotion(RandomSource random, EntityType<?> type, int round) {
        if (random.nextDouble() >= promotionChance(round)) {
            return null;
        }
        List<EnemyRole> options = promotable(type, round);
        int total = options.stream().mapToInt(EnemyRole::weight).sum();
        if (total <= 0) {
            return null;
        }
        int pick = random.nextInt(total);
        for (EnemyRole role : options) {
            pick -= role.weight();
            if (pick < 0) {
                return role;
            }
        }
        return null;
    }
}

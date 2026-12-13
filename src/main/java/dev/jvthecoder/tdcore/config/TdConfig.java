package dev.jvthecoder.tdcore.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * Server config ({@code world/serverconfig/tdcore-server.toml}). Every number here is a starting
 * point from the design doc, meant to be tuned in playtests.
 */
public final class TdConfig {
    public static final ModConfigSpec SPEC;

    // ---- Rounds -----------------------------------------------------------------------------
    public static final ModConfigSpec.IntValue PREPARATION_SECONDS;
    public static final ModConfigSpec.BooleanValue PAUSE_WHEN_EMPTY;
    public static final ModConfigSpec.EnumValue<DefeatMode> DEFEAT_MODE;
    public static final ModConfigSpec.DoubleValue RESTART_CORE_HEALTH;

    // ---- Scaling: count(r) = floor(c0 * (1 + a*r) * (1 + b*(p - 1))) ------------------------
    public static final ModConfigSpec.DoubleValue COUNT_PER_ROUND;
    public static final ModConfigSpec.DoubleValue COUNT_PER_EXTRA_PLAYER;
    public static final ModConfigSpec.DoubleValue HEALTH_PER_ROUND;
    public static final ModConfigSpec.DoubleValue DAMAGE_PER_ROUND;
    public static final ModConfigSpec.IntValue MODIFIERS_FROM_ROUND;
    public static final ModConfigSpec.IntValue ROLE_PROMOTION_FROM_ROUND;
    public static final ModConfigSpec.DoubleValue ROLE_PROMOTION_PER_ROUND;
    public static final ModConfigSpec.DoubleValue ROLE_PROMOTION_MAX;

    // ---- Spawning and lanes -----------------------------------------------------------------
    public static final ModConfigSpec.IntValue MAX_LIVE_MOBS;
    public static final ModConfigSpec.IntValue PORTAL_MIN_DISTANCE;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> PORTAL_UNLOCK_ROUNDS;
    public static final ModConfigSpec.BooleanValue MOBS_BREAK_BLOCKS;
    public static final ModConfigSpec.IntValue MAX_DIG_TICKS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.push("rounds");
        PREPARATION_SECONDS = b.comment("Length of the Preparation phase. Players can press Start on the Core to skip it.")
                .defineInRange("preparationSeconds", 600, 5, 3600);
        PAUSE_WHEN_EMPTY = b.comment("Freeze the round timer and spawns while no players are online.")
                .define("pauseWhenEmpty", true);
        DEFEAT_MODE = b.comment("END_RUN: the run is over when the Core falls. RESTART_ROUND: the Core comes back with less HP and the round replays.")
                .defineEnum("defeatMode", DefeatMode.END_RUN);
        RESTART_CORE_HEALTH = b.comment("With RESTART_ROUND, the fraction of max HP the Core comes back with (the penalty).")
                .defineInRange("restartCoreHealth", 0.5, 0.05, 1.0);
        b.pop();

        b.push("scaling");
        COUNT_PER_ROUND = b.comment("Mob count grows by this fraction of the base count per round.")
                .defineInRange("countPerRound", 0.15, 0.0, 10.0);
        COUNT_PER_EXTRA_PLAYER = b.comment("Mob count grows by this fraction per online player after the first.")
                .defineInRange("countPerExtraPlayer", 0.5, 0.0, 10.0);
        HEALTH_PER_ROUND = b.comment("Mob max health grows by this fraction of its base per round.")
                .defineInRange("healthPerRound", 0.08, 0.0, 10.0);
        DAMAGE_PER_ROUND = b.comment("Mob attack damage grows by this fraction of its base per round.")
                .defineInRange("damagePerRound", 0.05, 0.0, 10.0);
        MODIFIERS_FROM_ROUND = b.comment("First round that rolls wave modifiers.")
                .defineInRange("modifiersFromRound", 5, 1, 1000);
        b.pop();

        b.push("roles");
        ROLE_PROMOTION_FROM_ROUND = b.comment("First round in which plain wave mobs can be promoted to a random enemy role.")
                .defineInRange("promotionFromRound", 3, 1, 1000);
        ROLE_PROMOTION_PER_ROUND = b.comment("Promotion chance added each round from promotionFromRound (0.03 = +3% a round).")
                .defineInRange("promotionPerRound", 0.03, 0.0, 1.0);
        ROLE_PROMOTION_MAX = b.comment("Highest promotion chance, reached after enough rounds.")
                .defineInRange("promotionMax", 0.4, 0.0, 1.0);
        b.pop();

        b.push("spawning");
        MAX_LIVE_MOBS = b.comment("Cap on live wave mobs. The rest wait in the queue and are released as mobs die.")
                .defineInRange("maxLiveMobs", 60, 1, 1000);
        PORTAL_MIN_DISTANCE = b.comment("Spawn Portals can't be placed closer than this many blocks to the Core.")
                .defineInRange("portalMinDistance", 24, 0, 256);
        PORTAL_UNLOCK_ROUNDS = b.comment("Round at which each Portal becomes active, in placement order. A fifth Portal with only four entries is never active.")
                .defineListAllowEmpty("portalUnlockRounds", List.of(1, 6, 11, 21), () -> 1, o -> o instanceof Integer i && i >= 1);
        MOBS_BREAK_BLOCKS = b.comment("Wave mobs attack blocks that block their lane, so walls slow them but can't seal the Core.")
                .define("mobsBreakBlocks", true);
        MAX_DIG_TICKS = b.comment("Longest time a mob needs to break one block, whatever its hardness.")
                .defineInRange("maxDigTicks", 400, 20, 6000);
        b.pop();

        SPEC = b.build();
    }

    public enum DefeatMode {
        END_RUN,
        RESTART_ROUND
    }

    private TdConfig() {
    }
}

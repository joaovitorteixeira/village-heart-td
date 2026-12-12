package dev.jvthecoder.tdcore.test;

import dev.jvthecoder.tdcore.TdCore;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;
import java.util.function.Consumer;

/**
 * Registers every game test. Since 1.21.5 a test is a test function (code) plus a test instance
 * (structure, time limit, environment), both in registries. Run with {@code ./gradlew runGameTestServer}.
 *
 * <p>Each test gets its own environment (set to midnight). Tests are batched by environment, so this runs them
 * one batch at a time and they never share the Wave Director.
 */
@EventBusSubscriber(modid = TdCore.MOD_ID)
public final class TdGameTests {
    /** Every test: name, code, arena structure and time limit in ticks. */
    private static final List<Entry> TESTS = List.of(
            new Entry("militia_defends_core_from_zombie", MilestoneOneGameTests::militiaDefendsCoreFromZombie, TestArenas.ARENA, 800),
            new Entry("undefended_core_takes_damage", MilestoneOneGameTests::undefendedCoreTakesDamage, TestArenas.ARENA, 400),
            new Entry("core_breaks_at_zero_health", MilestoneOneGameTests::coreBreaksAtZeroHealth, TestArenas.ARENA, 100),
            new Entry("unit_stats_survive_save_and_load", MilestoneOneGameTests::unitStatsSurviveSaveAndLoad, TestArenas.ARENA, 100),
            new Entry("ten_rounds_play_end_to_end", MilestoneTwoGameTests::tenRoundsPlayEndToEnd, TestArenas.ARENA_LARGE, 30000),
            new Entry("mob_follows_lane_then_hits_core", MilestoneTwoGameTests::mobFollowsLaneThenHitsCore, TestArenas.ARENA_LARGE, 1500),
            new Entry("mobs_break_through_walls", MilestoneTwoGameTests::mobsBreakThroughWalls, TestArenas.ARENA_LARGE, 2400),
            new Entry("placement_and_lock_rules", MilestoneTwoGameTests::placementAndLockRules, TestArenas.ARENA_LARGE, 100),
            new Entry("path_marker_selects_portal_and_adds_waypoints", MilestoneTwoGameTests::pathMarkerSelectsPortalAndAddsWaypoints, TestArenas.ARENA_LARGE, 100),
            new Entry("scaling_and_modifiers", MilestoneTwoGameTests::scalingAndModifiers, TestArenas.ARENA_LARGE, 100),
            new Entry("defeat_ends_run_and_clears_wave", MilestoneTwoGameTests::defeatEndsRunAndClearsWave, TestArenas.ARENA_LARGE, 600),
            new Entry("defeat_restarts_round_when_configured", MilestoneTwoGameTests::defeatRestartsRoundWhenConfigured, TestArenas.ARENA_LARGE, 600),
            new Entry("director_survives_save_and_load", MilestoneTwoGameTests::directorSurvivesSaveAndLoad, TestArenas.ARENA_LARGE, 400),
            new Entry("hud_payload_round_trip", MilestoneTwoGameTests::hudPayloadRoundTrip, TestArenas.ARENA, 100));

    /** Tests start at midnight, so zombies don't burn in the sun and end a test for the wrong reason. */
    private static final int MIDNIGHT = 18000;

    private record Entry(String name, Consumer<GameTestHelper> function, String structure, int maxTicks) {
    }

    private TdGameTests() {
    }

    @SubscribeEvent
    public static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, helper -> TESTS.forEach(t -> helper.register(TdCore.id(t.name()), t.function())));
    }

    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        for (Entry t : TESTS) {
            Holder<TestEnvironmentDefinition> environment =
                    event.registerEnvironment(TdCore.id(t.name()), new TestEnvironmentDefinition.TimeOfDay(MIDNIGHT));
            event.registerTest(TdCore.id(t.name()), new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, TdCore.id(t.name())),
                    new TestData<>(environment, TdCore.id(t.structure()), t.maxTicks(), 0, true)));
        }
    }
}

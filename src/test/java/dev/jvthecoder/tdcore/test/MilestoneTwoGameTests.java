package dev.jvthecoder.tdcore.test;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.config.TdConfig;
import dev.jvthecoder.tdcore.core.CoreBlockEntity;
import dev.jvthecoder.tdcore.net.WaveHudPayload;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.wave.WaveDefinition;
import dev.jvthecoder.tdcore.wave.WaveDefinitions;
import dev.jvthecoder.tdcore.wave.LaneRoutes;
import dev.jvthecoder.tdcore.wave.WaveDirector;
import dev.jvthecoder.tdcore.wave.WaveMobs;
import dev.jvthecoder.tdcore.wave.WaveModifier;
import dev.jvthecoder.tdcore.wave.WaveState;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Milestone 2: the Wave Director, Spawn Portals, lanes, scaling and wave JSON.
 * The gate is {@link #tenRoundsPlayEndToEnd}. Each test runs in its own batch, since the
 * Wave Director is one per world.
 */
@GameTestHolder(TdCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MilestoneTwoGameTests {
    private static final int SIZE = 31;
    private static final BlockPos CORE = new BlockPos(15, 1, 26);
    private static final BlockPos PORTAL = new BlockPos(15, 1, 3);

    private MilestoneTwoGameTests() {
    }

    // ---- The gate ------------------------------------------------------------------------------

    /**
     * Ten rounds from the shipped wave JSON run end to end: each round spawns its scaled count from
     * the Portal, rolls modifiers from round 5, and is cleared, paid and followed by Preparation.
     * Mobs are killed as they appear, so this checks the round loop, not combat balance.
     */
    @GameTest(template = TestArenas.ARENA_LARGE, timeoutTicks = 30000, batch = "m2_ten_rounds")
    public static void tenRoundsPlayEndToEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WaveDirector director = setUp(helper);
        TdConfig.PREPARATION_SECONDS.set(5);
        director.setNextRound(level.getServer(), 1, 20);

        Map<Integer, Set<UUID>> spawnedByRound = new HashMap<>();
        Map<Integer, List<WaveModifier>> modifiersByRound = new HashMap<>();
        Set<Integer> splitChildRounds = new HashSet<>();
        Vec3 portalTop = Vec3.atBottomCenterOf(helper.absolutePos(PORTAL.above()));
        AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(SIZE + 8);

        helper.onEachTick(() -> {
            if (director.getState() == WaveState.COMBAT) {
                modifiersByRound.putIfAbsent(director.getRound(), director.getModifiers());
            }
            for (Mob mob : level.getEntitiesOfClass(Mob.class, area, m -> m.isAlive() && WaveMobs.isWaveMob(m))) {
                int round = WaveMobs.round(mob);
                if (spawnedByRound.computeIfAbsent(round, r -> new HashSet<>()).add(mob.getUUID())) {
                    if (WaveMobs.isSplitChild(mob)) {
                        splitChildRounds.add(round);
                    } else if (mob.position().distanceToSqr(portalTop.x, mob.getY(), portalTop.z) > 4.0) {
                        // Seen first after its spawn tick: a Swift spider may already have moved over a block.
                        helper.fail("Round " + round + " mob spawned away from the Portal at " + mob.position());
                    }
                }
                mob.kill(); // the "defense"
            }
        });

        helper.succeedWhen(() -> {
            helper.assertTrue(director.getRound() >= 10 && director.getState() == WaveState.PREPARATION,
                    "Round 10 not cleared yet: round " + director.getRound() + ", " + director.getState());
            for (int round = 1; round <= 10; round++) {
                WaveDefinition wave = WaveDefinitions.forRound(round);
                int expected = 0;
                for (WaveDefinition.SpawnGroup group : wave.groups()) {
                    expected += WaveDirector.scaledCount(group.count(), round, 1);
                }
                int seen = spawnedByRound.getOrDefault(round, Set.of()).size();
                // Splitting adds silverfish on top of the queued mobs.
                boolean ok = splitChildRounds.contains(round) ? seen > expected : seen == expected;
                helper.assertTrue(ok, "Round " + round + ": expected " + expected + " mobs, saw " + seen);

                List<WaveModifier> mods = modifiersByRound.getOrDefault(round, List.of());
                int wantMods = round >= TdConfig.MODIFIERS_FROM_ROUND.get() ? wave.modifierRolls() : 0;
                helper.assertTrue(mods.size() == wantMods, "Round " + round + ": expected " + wantMods + " modifiers, got " + mods);
            }
            TdCore.LOGGER.info("Ten-round gate passed. Mobs per round: {}. Modifiers: {}",
                    spawnedByRound.entrySet().stream().sorted(Map.Entry.comparingByKey())
                            .map(e -> e.getKey() + "=" + e.getValue().size()).toList(),
                    modifiersByRound);
            director.reset(level.getServer());
        });
    }

    // ---- Lanes ---------------------------------------------------------------------------------

    /**
     * A wall with one gap: the route goes through the gap, and a wave mob walks it (around the wall, not
     * through it) and damages the Core.
     */
    @GameTest(template = TestArenas.ARENA_LARGE, timeoutTicks = 1500, batch = "m2_lane")
    public static void mobWalksRouteAroundWall(GameTestHelper helper) {
        WaveDirector director = setUp(helper);
        CoreBlockEntity core = helper.getBlockEntity(CORE);
        TestArenas.border(helper, SIZE, 4, Blocks.BEDROCK);
        // A wall across the middle with a gap at x = 3.
        for (int x = 1; x < SIZE - 1; x++) {
            if (x == 3) {
                continue;
            }
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(x, y, 15, Blocks.OAK_PLANKS);
            }
        }
        LaneRoutes.clear();
        LaneRoutes.Route route = LaneRoutes.route(helper.getLevel(), helper.absolutePos(PORTAL));
        helper.assertTrue(route.reachesCore(), "The route should reach the Core through the gap");
        helper.assertTrue(route.nodes().stream().anyMatch(n -> n.equals(helper.absolutePos(new BlockPos(3, 1, 15)))),
                "The route should pass through the gap at x = 3: " + route.nodes());

        spawnWaveMob(helper, EntityType.ZOMBIE, 1, List.of());
        helper.succeedWhen(() -> {
            helper.assertTrue(core.getHealth() < core.getMaxHealth(), "Core not damaged yet");
            for (int x = 1; x < SIZE - 1; x++) {
                if (x != 3) {
                    helper.assertTrue(!helper.getBlockState(new BlockPos(x, 1, 15)).isAir()
                            && !helper.getBlockState(new BlockPos(x, 2, 15)).isAir(), "The zombie broke the wall at x = " + x + " instead of going around");
                }
            }
            director.reset(helper.getLevel().getServer());
        });
    }

    /** A wall across the lane slows mobs but can't seal the Core: they break through and reach it. */
    @GameTest(template = TestArenas.ARENA_LARGE, timeoutTicks = 2400, batch = "m2_wall")
    public static void mobsBreakThroughWalls(GameTestHelper helper) {
        WaveDirector director = setUp(helper);
        CoreBlockEntity core = helper.getBlockEntity(CORE);
        TestArenas.border(helper, SIZE, 4, Blocks.BEDROCK);
        for (int x = 1; x < SIZE - 1; x++) {
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(x, y, 15, Blocks.OAK_PLANKS);
            }
        }
        spawnWaveMob(helper, EntityType.ZOMBIE, 1, List.of());

        helper.succeedWhen(() -> {
            helper.assertTrue(core.getHealth() < core.getMaxHealth(), "Core not damaged yet");
            boolean holed = false;
            for (int x = 1; x < SIZE - 1 && !holed; x++) {
                holed = helper.getBlockState(new BlockPos(x, 1, 15)).isAir() || helper.getBlockState(new BlockPos(x, 2, 15)).isAir();
            }
            helper.assertTrue(holed, "Core damaged but the wall is intact");
            director.reset(helper.getLevel().getServer());
        });
    }

    // ---- Rules -----------------------------------------------------------------------------------

    /** One Core per world, Portals keep their distance, the Core locks once round 1 starts, Portals open by round. */
    @GameTest(template = TestArenas.ARENA_LARGE, batch = "m2_rules")
    public static void placementAndLockRules(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WaveDirector director = setUp(helper);
        TdConfig.PORTAL_MIN_DISTANCE.set(24);

        helper.assertFalse(director.canPlaceCore(level, helper.absolutePos(new BlockPos(5, 1, 5))), "A second Core was allowed");
        helper.assertTrue(director.portalPlacementProblem(level, helper.absolutePos(CORE.north(10))) != null, "Portal 10 blocks from the Core was allowed");
        helper.assertTrue(director.portalPlacementProblem(level, helper.absolutePos(CORE.north(25))) == null, "Portal 25 blocks from the Core was refused");
        helper.assertFalse(director.isCoreLocked(), "Core locked before the first round");

        BlockPos second = helper.absolutePos(new BlockPos(28, 1, 3));
        director.addPortal(second);
        helper.assertTrue(director.activePortals(1).size() == 1, "Second Portal open in round 1");
        helper.assertTrue(director.activePortals(6).size() == 2, "Second Portal closed in round 6");
        helper.assertTrue(director.unlockRoundOf(second) == 6, "Second Portal should open at round 6");

        director.setNextRound(level.getServer(), 1, 1);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(director.getState() == WaveState.COMBAT, "Round 1 didn't start");
            helper.assertTrue(director.isCoreLocked(), "Core not locked after round 1 started");
            director.reset(level.getServer());
            helper.succeed();
        });
    }

    /** The route bends when a wall goes up, and a sealed Core gives a route that stops short (mobs will dig). */
    @GameTest(template = TestArenas.ARENA_LARGE, batch = "m2_marker")
    public static void routeFollowsWalls(GameTestHelper helper) {
        setUp(helper);
        BlockPos portal = helper.absolutePos(PORTAL);
        LaneRoutes.clear();
        LaneRoutes.Route open = LaneRoutes.route(helper.getLevel(), portal);
        helper.assertTrue(open.reachesCore(), "An open arena should have a full route");

        // A wall across the straight line makes the route longer.
        for (int x = 8; x <= 22; x++) {
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(x, y, 15, Blocks.OAK_PLANKS);
            }
        }
        LaneRoutes.clear();
        LaneRoutes.Route bent = LaneRoutes.route(helper.getLevel(), portal);
        helper.assertTrue(bent.reachesCore() && bent.length() > open.length(),
                "The wall should bend the route: " + open.length() + " -> " + bent.length() + " " + bent.nodes().stream().map(helper::relativePos).toList());

        // Seal the Core in a box: the route stops short.
        BlockPos c = CORE;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int y = 1; y <= 3; y++) {
                    if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                        helper.setBlock(c.getX() + dx, y, c.getZ() + dz, Blocks.BEDROCK);
                    }
                }
                helper.setBlock(c.getX() + dx, 4, c.getZ() + dz, Blocks.BEDROCK);
            }
        }
        LaneRoutes.clear();
        LaneRoutes.Route sealed = LaneRoutes.route(helper.getLevel(), portal);
        helper.assertTrue(!sealed.reachesCore() && !sealed.nodes().isEmpty(), "A sealed Core should give a route that stops short");
        WaveDirector.get(helper.getLevel().getServer()).reset(helper.getLevel().getServer());
        helper.succeed();
    }

    /** Scaling follows the design doc formulas, and modifiers change the mob's attributes. */
    @GameTest(template = TestArenas.ARENA_LARGE, batch = "m2_scaling")
    public static void scalingAndModifiers(GameTestHelper helper) {
        setUp(helper);
        // count = floor(c0 * (1 + 0.15 r) * (1 + 0.5 (p - 1)))
        helper.assertTrue(WaveDirector.scaledCount(12, 7, 1) == 24, "count(12, r7, 1p)");
        helper.assertTrue(WaveDirector.scaledCount(12, 7, 2) == 36, "count(12, r7, 2p)");
        helper.assertTrue(WaveDirector.scaledCount(1, 1, 1) == 1, "count(1, r1, 1p)");

        Zombie plain = spawnWaveMob(helper, EntityType.ZOMBIE, 10, List.of());
        Zombie modded = spawnWaveMob(helper, EntityType.ZOMBIE, 10, List.of(WaveModifier.ARMORED, WaveModifier.SWIFT));
        double baseHealth = 20.0;
        // health(r) = h * (1 + 0.08 r): 20 * 1.8 = 36 at round 10
        helper.assertTrue(Math.abs(plain.getMaxHealth() - baseHealth * 1.8) < 0.01, "Round 10 health: " + plain.getMaxHealth());
        helper.assertTrue(Math.abs(plain.getHealth() - plain.getMaxHealth()) < 0.01, "Wave mob didn't spawn at full health");
        double plainArmor = plain.getAttributeValue(Attributes.ARMOR);
        double moddedArmor = modded.getAttributeValue(Attributes.ARMOR);
        helper.assertTrue(Math.abs(moddedArmor - plainArmor * 1.5) < 0.01, "Armored: " + plainArmor + " -> " + moddedArmor);
        // No finalizeSpawn here, so neither zombie is a baby and speed is base * 1.3 exactly.
        double plainSpeed = plain.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double moddedSpeed = modded.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(Math.abs(moddedSpeed - plainSpeed * 1.3) < 1e-6, "Swift: " + plainSpeed + " -> " + moddedSpeed);
        helper.assertTrue(WaveDefinitions.tierOf(5) == 1 && WaveDefinitions.tierOf(6) == 2
                && WaveDefinitions.tierOf(20) == 3 && WaveDefinitions.tierOf(21) == 4, "Tier boundaries");
        // Rounds past the hand-written ones fall back to their tier template.
        helper.assertTrue(WaveDefinitions.forRound(15).templateTier().orElse(0) == 3, "Round 15 should use the tier 3 template");
        WaveDirector.get(helper.getLevel().getServer()).reset(helper.getLevel().getServer());
        helper.succeed();
    }

    // ---- Defeat and saving -------------------------------------------------------------------------

    /** After a defeat, a new Heart can go anywhere, and Portal distance is measured from the new one. */
    @GameTest(template = TestArenas.ARENA_LARGE, batch = "m2_replace_core")
    public static void newHeartAfterDefeatMovesPortalRule(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WaveDirector director = setUp(helper);
        CoreBlockEntity core = helper.getBlockEntity(CORE);
        core.damage(level, core.getBlockPos(), core.getMaxHealth());
        helper.assertTrue(director.getState() == WaveState.DEFEAT, "Not in DEFEAT after the Heart fell");
        BlockPos newCore = new BlockPos(3, 1, 15);
        helper.assertTrue(director.canPlaceCore(level, helper.absolutePos(newCore)), "A new Heart was refused after defeat");
        helper.setBlock(newCore, TdRegistries.CORE.get());
        director.setCore(level, helper.absolutePos(newCore));
        helper.assertTrue(helper.absolutePos(newCore).equals(director.getCorePos()), "Director still has the old Heart");
        TdConfig.PORTAL_MIN_DISTANCE.set(10);
        // 4 blocks from the old Heart, 23 from the new one: allowed.
        helper.assertTrue(director.portalPlacementProblem(level, helper.absolutePos(new BlockPos(26, 1, 24))) == null,
                "Portal far from the new Heart was refused (measured from the old one?)");
        helper.assertTrue(director.portalPlacementProblem(level, helper.absolutePos(new BlockPos(6, 1, 15))) != null,
                "Portal 3 blocks from the new Heart was allowed");
        TdConfig.PORTAL_MIN_DISTANCE.set(0);
        director.reset(level.getServer());
        helper.succeed();
    }

    /** When the Core falls the wave is cleared and the run ends; a new Core starts a new run. */
    @GameTest(template = TestArenas.ARENA_LARGE, timeoutTicks = 600, batch = "m2_defeat")
    public static void defeatEndsRunAndClearsWave(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WaveDirector director = setUp(helper);
        CoreBlockEntity core = helper.getBlockEntity(CORE);
        director.setNextRound(level.getServer(), 3, 1);

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(director.getState() == WaveState.COMBAT && director.getLiveMobCount() > 0, "No live wave mobs to clear");
            core.damage(level, core.getBlockPos(), core.getMaxHealth());
            helper.assertTrue(director.getState() == WaveState.DEFEAT, "Not in DEFEAT after the Core fell");
            helper.assertTrue(director.getLiveMobCount() == 0, "Wave mobs still tracked after defeat");
            helper.assertBlockPresent(Blocks.AIR, CORE);
            helper.runAfterDelay(2, () -> {
                AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(SIZE + 8);
                helper.assertTrue(level.getEntitiesOfClass(Mob.class, area, WaveMobs::isWaveMob).isEmpty(), "Wave mobs left in the world");
                helper.setBlock(CORE, TdRegistries.CORE.get());
                director.setCore(level, helper.absolutePos(CORE));
                helper.assertTrue(director.getState() == WaveState.PREPARATION && director.getRound() == 0, "New Core didn't start a new run");
                director.reset(level.getServer());
                helper.succeed();
            });
        });
    }

    /** With RESTART_ROUND, the Core comes back with half HP and the lost round is fought again. */
    @GameTest(template = TestArenas.ARENA_LARGE, timeoutTicks = 600, batch = "m2_restart")
    public static void defeatRestartsRoundWhenConfigured(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WaveDirector director = setUp(helper);
        TdConfig.DEFEAT_MODE.set(TdConfig.DefeatMode.RESTART_ROUND);
        CoreBlockEntity core = helper.getBlockEntity(CORE);
        director.setNextRound(level.getServer(), 4, 1);

        helper.runAfterDelay(40, () -> {
            helper.assertTrue(director.getState() == WaveState.COMBAT && director.getRound() == 4, "Round 4 didn't start");
            core.damage(level, core.getBlockPos(), core.getMaxHealth());
            helper.runAfterDelay(3, () -> {
                CoreBlockEntity restored = helper.getBlockEntity(CORE);
                helper.assertTrue(restored.getHealth() == restored.getMaxHealth() / 2, "Core restored with " + restored.getHealth() + " HP");
                helper.assertTrue(director.getState() == WaveState.PREPARATION && director.getRound() + 1 == 4, "Round 4 isn't next");
                TdConfig.DEFEAT_MODE.set(TdConfig.DefeatMode.END_RUN);
                director.reset(level.getServer());
                helper.succeed();
            });
        });
    }

    /** A mid-round save and reload keeps the round, the queue, the live mobs and every lane. */
    @GameTest(template = TestArenas.ARENA_LARGE, timeoutTicks = 400, batch = "m2_save")
    public static void directorSurvivesSaveAndLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WaveDirector director = setUp(helper);
        director.setNextRound(level.getServer(), 7, 1);

        helper.runAfterDelay(30, () -> {
            CompoundTag saved = director.save(new CompoundTag(), level.registryAccess());
            WaveDirector copy = WaveDirector.load(saved, level.registryAccess());
            helper.assertTrue(copy.getState() == WaveState.COMBAT && copy.getRound() == 7, "State or round lost");
            helper.assertTrue(copy.getLiveMobCount() == director.getLiveMobCount() && copy.getLiveMobCount() > 0, "Live mobs lost");
            helper.assertTrue(copy.getWaveTotal() == director.getWaveTotal(), "Wave total lost");
            helper.assertTrue(copy.hudPayload(level).mobsLeft() == director.hudPayload(level).mobsLeft(), "Queue lost");
            helper.assertTrue(copy.getModifiers().equals(director.getModifiers()), "Modifiers lost");
            helper.assertTrue(copy.getPortals().equals(director.getPortals()), "Portals lost");
            helper.assertTrue(helper.absolutePos(CORE).equals(copy.getCorePos()), "Core position lost");
            director.reset(level.getServer());
            helper.succeed();
        });
    }

    /** The HUD packet encodes and decodes to the same values (the test server has no players to send it to). */
    @GameTest(template = TestArenas.ARENA, batch = "m2_hud")
    public static void hudPayloadRoundTrip(GameTestHelper helper) {
        WaveHudPayload sent = new WaveHudPayload(WaveState.COMBAT, 7, 123, 18, 40,
                List.of("armored", "swift"), List.of("tdcore:digger", "tdcore:brute"), 150, 200, true,
                new BlockPos(4, 64, -9), List.of(new WaveHudPayload.PortalView(new BlockPos(30, 64, 2), true),
                        new WaveHudPayload.PortalView(new BlockPos(-40, 70, 12), false)));
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        WaveHudPayload.STREAM_CODEC.encode(buf, sent);
        WaveHudPayload received = WaveHudPayload.STREAM_CODEC.decode(buf);
        helper.assertTrue(sent.equals(received), "HUD payload changed in transit: " + received);
        helper.assertTrue(buf.readableBytes() == 0, "HUD payload left unread bytes");
        helper.succeed();
    }

    // ---- Helpers ---------------------------------------------------------------------------------

    /** Floor, Core and one Portal, registered with a fresh Wave Director (long Preparation). */
    private static WaveDirector setUp(GameTestHelper helper) {
        TestArenas.floor(helper, SIZE);
        WaveDirector director = TestArenas.freshDirector(helper);
        helper.setBlock(CORE, TdRegistries.CORE.get());
        helper.setBlock(PORTAL, TdRegistries.SPAWN_PORTAL.get());
        director.setCore(helper.getLevel(), helper.absolutePos(CORE));
        director.addPortal(helper.absolutePos(PORTAL));
        return director;
    }

    /** Spawns a mob on the Portal as the Wave Director would. */
    private static <T extends Mob> T spawnWaveMob(GameTestHelper helper, EntityType<T> type, int round, List<WaveModifier> modifiers) {
        ServerLevel level = helper.getLevel();
        T mob = type.create(level);
        helper.assertTrue(mob != null, "Could not create " + type);
        BlockPos at = helper.absolutePos(PORTAL.above());
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
        WaveMobs.prepare(mob, round, helper.absolutePos(PORTAL), 0, modifiers, false);
        level.addFreshEntity(mob);
        return mob;
    }
}

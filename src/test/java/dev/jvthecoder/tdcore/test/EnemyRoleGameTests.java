package dev.jvthecoder.tdcore.test;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.api.TdApi;
import dev.jvthecoder.tdcore.config.TdConfig;
import dev.jvthecoder.tdcore.core.CoreBlockEntity;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.unit.UnitClass;
import dev.jvthecoder.tdcore.unit.UnitClasses;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import dev.jvthecoder.tdcore.wave.WaveDefinition;
import dev.jvthecoder.tdcore.wave.WaveDirector;
import dev.jvthecoder.tdcore.wave.WaveMobs;
import dev.jvthecoder.tdcore.wave.WaveState;
import dev.jvthecoder.tdcore.wave.role.EnemyRole;
import dev.jvthecoder.tdcore.wave.role.EnemyRoles;
import dev.jvthecoder.tdcore.wave.role.GearTier;
import dev.jvthecoder.tdcore.wave.role.behavior.DigBehavior;
import dev.jvthecoder.tdcore.wave.role.behavior.WarpBehavior;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Enemy roles: data, promotion, gear by round, and each behaviour in a live arena. */
@GameTestHolder(TdCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EnemyRoleGameTests {
    private static final int SIZE = 31;
    private static final BlockPos CORE = new BlockPos(15, 1, 26);
    private static final BlockPos PORTAL = new BlockPos(15, 1, 3);
    private static final List<String> SHIPPED = List.of("runner", "digger", "brute", "captain", "warp_mage", "sniper",
            "shaman", "demolisher", "hexer");

    private EnemyRoleGameTests() {
    }

    private static EnemyRole role(String name) {
        EnemyRole role = EnemyRoles.get(TdCore.id(name));
        if (role == null) {
            throw new IllegalStateException("Enemy role " + name + " is not loaded");
        }
        return role;
    }

    // ---- Data and rules ---------------------------------------------------------------------

    /** All shipped roles load; gear tiers, promotion chance and unlock rounds follow the rules. */
    @GameTest(template = TestArenas.ARENA, batch = "roles_data")
    public static void roleDataAndPromotionRules(GameTestHelper helper) {
        for (String name : SHIPPED) {
            helper.assertTrue(EnemyRoles.get(TdCore.id(name)) != null, "Role not loaded: " + name);
        }
        helper.assertTrue(GearTier.forRound(1) == 0 && GearTier.forRound(4) == 0, "Rounds 1-4 should be gear tier 0");
        helper.assertTrue(GearTier.forRound(5) == 1 && GearTier.forRound(9) == 1, "Rounds 5-9 should be gear tier 1");
        helper.assertTrue(GearTier.forRound(10) == 2 && GearTier.forRound(19) == 2, "Rounds 10-19 should be gear tier 2");
        helper.assertTrue(GearTier.forRound(20) == 3 && GearTier.forRound(30) == 4, "Rounds 20 and 30 should be tiers 3 and 4");

        TdConfig.ROLE_PROMOTION_FROM_ROUND.set(3);
        TdConfig.ROLE_PROMOTION_PER_ROUND.set(0.03);
        TdConfig.ROLE_PROMOTION_MAX.set(0.4);
        helper.assertTrue(EnemyRoles.promotionChance(2) == 0.0, "No promotion before round 3");
        helper.assertTrue(Math.abs(EnemyRoles.promotionChance(3) - 0.03) < 1e-9, "3% promotion in round 3");
        helper.assertTrue(Math.abs(EnemyRoles.promotionChance(12) - 0.30) < 1e-9, "30% promotion in round 12");
        helper.assertTrue(EnemyRoles.promotionChance(100) == 0.4, "Promotion chance should cap at 40%");

        List<EnemyRole> zombieRound2 = EnemyRoles.promotable(EntityType.ZOMBIE, 2);
        helper.assertTrue(zombieRound2.contains(role("runner")) && !zombieRound2.contains(role("digger")),
                "Round 2 zombies should only be promotable to Runner, got " + zombieRound2.stream().map(EnemyRole::id).toList());
        helper.assertTrue(EnemyRoles.promotable(EntityType.ZOMBIE, 4).containsAll(List.of(role("runner"), role("digger"), role("brute"))),
                "Round 4 zombies should be promotable to Runner, Digger and Brute");
        List<EnemyRole> witches = EnemyRoles.promotable(EntityType.WITCH, 7);
        helper.assertTrue(witches.contains(role("shaman")) && !witches.contains(role("hexer")), "Hexer unlocks at round 11, not 7");
        helper.assertTrue(EnemyRoles.promotable(EntityType.WITCH, 11).contains(role("hexer")), "Hexer should unlock at round 11");

        var badGroup = WaveDefinition.SpawnGroup.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"count\": 2}"));
        helper.assertTrue(badGroup.isError(), "A wave group with neither entity nor role was accepted");
        var roleGroup = WaveDefinition.SpawnGroup.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"role\": \"tdcore:digger\", \"count\": 2}"));
        helper.assertTrue(roleGroup.isSuccess() && roleGroup.getOrThrow().entity().isEmpty(), "A role-only wave group was refused");
        cleanup(helper);
        helper.succeed();
    }

    /** A role's gear follows the round's tier, never drops, and the role name shows on hover only. */
    @GameTest(template = TestArenas.ARENA, batch = "roles_gear")
    public static void roleGearFollowsRound(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        Mob early = spawnRoleMob(helper, EntityType.ZOMBIE, role("digger"), 2, new BlockPos(5, 1, 5));
        Mob late = spawnRoleMob(helper, EntityType.ZOMBIE, role("digger"), 12, new BlockPos(7, 1, 5));
        Mob plain = spawnRoleMob(helper, EntityType.ZOMBIE, null, 25, new BlockPos(9, 1, 5));
        Mob brute = spawnRoleMob(helper, EntityType.ZOMBIE, role("brute"), 25, new BlockPos(11, 1, 5));

        helper.assertTrue(early.getMainHandItem().is(Items.WOODEN_PICKAXE), "Round 2 Digger should hold a wooden pickaxe");
        helper.assertTrue(late.getMainHandItem().is(Items.IRON_PICKAXE), "Round 12 Digger should hold an iron pickaxe");
        helper.assertTrue(brute.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE), "Round 25 Brute should wear diamond");
        helper.assertTrue(brute.getOffhandItem().is(Items.SHIELD), "Brute should carry a shield");
        helper.assertTrue(brute.getMaxHealth() > plain.getMaxHealth() * 2.9, "Brute should have about 3x health: "
                + brute.getMaxHealth() + " vs " + plain.getMaxHealth());
        helper.assertTrue(brute.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1.0, "Brute should ignore knockback");
        helper.assertTrue(late.hasCustomName() && !late.isCustomNameVisible(), "Role name should be set and shown on hover only");
        helper.assertTrue(WaveMobs.role(late) == role("digger") && WaveMobs.role(plain) == null, "Role not stored on the mob");
        // Drop chances are private; a killed role mob must not leave its gear.
        late.kill();
        helper.runAfterDelay(2, () -> {
            boolean dropped = !helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    late.getBoundingBox().inflate(3), e -> e.getItem().is(Items.IRON_PICKAXE)).isEmpty();
            helper.assertFalse(dropped, "Digger dropped its pickaxe");
            cleanup(helper);
            helper.succeed();
        });
    }

    /** Wave files assign roles; the round lists them and they survive a save and load mid-round. */
    @GameTest(template = TestArenas.ARENA_LARGE, batch = "roles_wave", timeoutTicks = 200)
    public static void waveFileRolesSurviveSaveLoad(GameTestHelper helper) {
        WaveDirector director = setUp(helper);
        ServerLevel level = helper.getLevel();
        director.setNextRound(level.getServer(), 6, 1);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(director.getState() == WaveState.COMBAT, "Round 6 didn't start");
            List<String> roles = director.hudPayload(level).roles();
            helper.assertTrue(roles.contains("tdcore:warp_mage") && roles.contains("tdcore:sniper"), "Round 6 roles missing: " + roles);
            CompoundTag saved = director.save(new CompoundTag(), level.registryAccess());
            WaveDirector copy = WaveDirector.load(saved, level.registryAccess());
            helper.assertTrue(copy.hudPayload(level).roles().equals(roles), "Roles changed after save/load");
            String queue = saved.getList("Queue", 10).toString();
            helper.assertTrue(queue.contains("tdcore:warp_mage"), "Queued role groups lost their role: " + queue);
            director.reset(level.getServer());
            cleanup(helper);
            helper.succeed();
        });
    }

    // ---- Digger ------------------------------------------------------------------------------

    /** The Digger mines at tool speed, swaps tools per block, and can't speed up what its tier can't harvest. */
    @GameTest(template = TestArenas.ARENA, batch = "roles_dig")
    public static void diggerUsesToolSpeed(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        Mob digger = spawnRoleMob(helper, EntityType.ZOMBIE, role("digger"), 12, new BlockPos(5, 1, 5));
        DigBehavior dig = (DigBehavior) role("digger").behaviors().getFirst();
        BlockPos pos = helper.absolutePos(new BlockPos(6, 1, 5));
        int plainStone = 65; // what a plain wave mob needs for stone (20 + 1.5 * 30)

        int stone = dig.digTicks(digger, pos, Blocks.STONE.defaultBlockState(), plainStone);
        helper.assertTrue(stone <= 10, "Iron pickaxe should break stone in about 8 ticks, took " + stone);
        int planks = dig.digTicks(digger, pos, Blocks.OAK_PLANKS.defaultBlockState(), 80);
        helper.assertTrue(digger.getMainHandItem().is(Items.IRON_AXE), "Digger should swap to an axe for planks");
        helper.assertTrue(planks < 80, "Axe should speed up planks");
        int obsidian = dig.digTicks(digger, pos, Blocks.OBSIDIAN.defaultBlockState(), 400);
        helper.assertTrue(obsidian == 400, "Iron tools can't harvest obsidian, so no speed-up: " + obsidian);
        cleanup(helper);
        helper.succeed();
    }

    /** In a live lane, a Digger holes a stone wall and reaches the Core. */
    @GameTest(template = TestArenas.ARENA_LARGE, batch = "roles_dig_live", timeoutTicks = 600)
    public static void diggerBreaksStoneWall(GameTestHelper helper) {
        WaveDirector director = setUp(helper);
        CoreBlockEntity core = helper.getBlockEntity(CORE);
        TestArenas.border(helper, SIZE, 4, Blocks.BEDROCK);
        wall(helper, 15, Blocks.STONE);
        spawnRoleMob(helper, EntityType.ZOMBIE, role("digger"), 12, PORTAL.above());
        helper.succeedWhen(() -> {
            helper.assertTrue(core.getHealth() < core.getMaxHealth(), "Core not damaged yet");
            cleanup(helper);
            director.reset(helper.getLevel().getServer());
        });
    }

    /** Being shot by an archer behind the wall doesn't stop a mob from breaking the wall. */
    @GameTest(template = TestArenas.ARENA_LARGE, batch = "roles_dig_shot", timeoutTicks = 700)
    public static void mobKeepsDiggingWhileShotFromBehindWall(GameTestHelper helper) {
        WaveDirector director = setUp(helper);
        TestArenas.border(helper, SIZE, 4, Blocks.BEDROCK);
        wall(helper, 15, Blocks.OAK_PLANKS);
        UnitEntity archer = TestArenas.spawnUnit(helper, ResourceLocation.parse("tdcore:archer"), new BlockPos(15, 1, 20));
        archer.setNoAi(true);
        Mob zombie = spawnRoleMob(helper, EntityType.ZOMBIE, null, 1, PORTAL.above());
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        zombie.setHealth(1000.0F);
        helper.onEachTick(() -> {
            // Like archers firing every second once the zombie is at the wall and digging.
            if (zombie.isAlive() && zombie.tickCount % 20 == 0 && helper.relativeVec(zombie.position()).z > 12.0) {
                zombie.invulnerableTime = 0;
                zombie.hurt(helper.getLevel().damageSources().mobAttack(archer), 0.5F);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.getTarget() != archer, "Zombie targets the unreachable archer");
            boolean holed = false;
            for (int x = 1; x < SIZE - 1 && !holed; x++) {
                holed = helper.getBlockState(new BlockPos(x, 1, 15)).isAir() || helper.getBlockState(new BlockPos(x, 2, 15)).isAir();
            }
            helper.assertTrue(holed, "Wall not holed while the zombie was being shot");
            cleanup(helper);
            director.reset(helper.getLevel().getServer());
        });
    }

    /** A Heart buried under the floor: mobs standing on top break the block under them and hit it. */
    @GameTest(template = TestArenas.ARENA_LARGE, batch = "roles_buried_core", timeoutTicks = 600)
    public static void mobsDigDownToBuriedCore(GameTestHelper helper) {
        TestArenas.floor(helper, SIZE);
        WaveDirector director = TestArenas.freshDirector(helper);
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
                helper.setBlock(x, 2, z, Blocks.DIRT);
            }
        }
        TestArenas.border(helper, SIZE, 5, Blocks.BEDROCK);
        helper.setBlock(CORE, TdRegistries.CORE.get()); // under the dirt layer
        BlockPos portal = PORTAL.above(2);
        helper.setBlock(portal, TdRegistries.SPAWN_PORTAL.get());
        director.setCore(helper.getLevel(), helper.absolutePos(CORE));
        director.addPortal(helper.absolutePos(portal));
        CoreBlockEntity core = helper.getBlockEntity(CORE);
        ServerLevel level = helper.getLevel();
        Mob zombie = EntityType.ZOMBIE.create(level);
        BlockPos at = helper.absolutePos(portal.above());
        zombie.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
        WaveMobs.prepare(zombie, 1, helper.absolutePos(portal), 0, List.of(), false);
        level.addFreshEntity(zombie);
        helper.succeedWhen(() -> {
            helper.assertTrue(core.getHealth() < core.getMaxHealth(), "Buried Heart not damaged yet");
            cleanup(helper);
            director.reset(level.getServer());
        });
    }

    // ---- Warp Mage ---------------------------------------------------------------------------

    /** Behind a wall it can't break, the Warp Mage teleports to the other side. */
    @GameTest(template = TestArenas.ARENA_LARGE, batch = "roles_warp", timeoutTicks = 600)
    public static void warpMageCrossesSealedWall(GameTestHelper helper) {
        WaveDirector director = setUp(helper);
        TestArenas.border(helper, SIZE, 4, Blocks.BEDROCK);
        wall(helper, 15, Blocks.OBSIDIAN);
        TdConfig.MOBS_BREAK_BLOCKS.set(false);
        Mob mage = spawnRoleMob(helper, EntityType.EVOKER, role("warp_mage"), 6, PORTAL.above());
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.relativeVec(mage.position()).z > 16, "Warp Mage still behind the wall");
            TdConfig.MOBS_BREAK_BLOCKS.set(true);
            cleanup(helper);
            director.reset(helper.getLevel().getServer());
        });
    }

    /** Damage while channeling interrupts the warp. */
    @GameTest(template = TestArenas.ARENA_LARGE, batch = "roles_warp_interrupt")
    public static void warpChannelIsInterruptedByDamage(GameTestHelper helper) {
        WaveDirector director = setUp(helper);
        Mob mage = spawnRoleMob(helper, EntityType.EVOKER, role("warp_mage"), 6, new BlockPos(15, 1, 8));
        mage.setNoAi(true); // so it can't walk; only a warp would move it
        WarpBehavior warp = (WarpBehavior) role("warp_mage").behaviors().getFirst();
        helper.assertTrue(warp.onLaneBlocked(mage, helper.absolutePos(CORE)), "Warp didn't start on an open floor");
        helper.assertTrue(WarpBehavior.isChanneling(mage), "Warp Mage isn't channeling");
        mage.hurt(helper.getLevel().damageSources().generic(), 1.0F);
        helper.assertFalse(WarpBehavior.isChanneling(mage), "Damage didn't interrupt the channel");
        Vec3 before = mage.position();
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(mage.position().distanceToSqr(before) < 9.0, "Warp Mage teleported after being interrupted");
            director.reset(helper.getLevel().getServer());
            cleanup(helper);
            helper.succeed();
        });
    }

    // ---- Brute -------------------------------------------------------------------------------

    /** The Brute's shield stops some arrows from the front and none from behind. */
    @GameTest(template = TestArenas.ARENA, batch = "roles_brute")
    public static void bruteBlocksFrontalArrows(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        Mob brute = spawnRoleMob(helper, EntityType.ZOMBIE, role("brute"), 4, new BlockPos(10, 1, 10));
        brute.setNoAi(true);
        brute.setYRot(0.0F); // facing +z
        int frontHits = shoot(helper, brute, 20, 4.0);
        int backHits = shoot(helper, brute, 10, -4.0);
        helper.assertTrue(frontHits >= 2 && frontHits <= 18, "About half the frontal arrows should be blocked, " + frontHits + "/20 hit");
        helper.assertTrue(backHits == 10, "Arrows from behind should all hit, " + backHits + "/10 did");
        cleanup(helper);
        helper.succeed();
    }

    private static int shoot(GameTestHelper helper, Mob target, int arrows, double dz) {
        int hits = 0;
        for (int i = 0; i < arrows; i++) {
            Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
            arrow.setPos(target.getX(), target.getY() + 1.0, target.getZ() + dz);
            target.invulnerableTime = 0;
            target.setHealth(target.getMaxHealth());
            if (target.hurt(helper.getLevel().damageSources().arrow(arrow, null), 1.0F)) {
                hits++;
            }
        }
        return hits;
    }

    // ---- Runner ------------------------------------------------------------------------------

    /** The Runner ignores a unit right beside it and keeps running its lane. */
    @GameTest(template = TestArenas.ARENA_LARGE, batch = "roles_runner", timeoutTicks = 200)
    public static void runnerIgnoresUnits(GameTestHelper helper) {
        WaveDirector director = setUp(helper);
        UnitEntity unit = TestArenas.spawnUnit(helper, UnitClasses.RECRUIT_ID, new BlockPos(17, 1, 6));
        unit.setNoAi(true);
        Mob runner = spawnRoleMob(helper, EntityType.ZOMBIE, role("runner"), 2, PORTAL.above());
        Mob plain = spawnRoleMob(helper, EntityType.ZOMBIE, null, 2, new BlockPos(5, 1, 3));
        helper.assertTrue(runner.getAttributeValue(Attributes.MOVEMENT_SPEED) > plain.getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.5,
                "Runner should be much faster than a plain zombie");
        plain.discard();
        double startZ = helper.relativeVec(runner.position()).z;
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(runner.getTarget() == null, "Runner picked a target: " + runner.getTarget());
            helper.assertTrue(helper.relativeVec(runner.position()).z > startZ + 4, "Runner didn't run its lane");
            director.reset(helper.getLevel().getServer());
            cleanup(helper);
            helper.succeed();
        });
    }

    // ---- Auras -------------------------------------------------------------------------------

    /** The Captain speeds up and strengthens wave mobs near it. */
    @GameTest(template = TestArenas.ARENA, batch = "roles_captain")
    public static void captainBuffsNearbyMobs(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        Mob captain = spawnRoleMob(helper, EntityType.PILLAGER, role("captain"), 5, new BlockPos(10, 1, 10));
        captain.setNoAi(true);
        Mob zombie = spawnRoleMob(helper, EntityType.ZOMBIE, null, 5, new BlockPos(13, 1, 10));
        zombie.setNoAi(true);
        helper.assertTrue(captain.getItemBySlot(EquipmentSlot.HEAD).is(Items.RED_BANNER), "Captain should wear a banner");
        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.hasEffect(MobEffects.MOVEMENT_SPEED), "Zombie near the Captain has no Speed");
            helper.assertTrue(zombie.hasEffect(MobEffects.DAMAGE_BOOST), "Zombie near the Captain has no Strength");
            cleanup(helper);
        });
    }

    /** The Shaman heals hurt wave mobs near it. */
    @GameTest(template = TestArenas.ARENA, batch = "roles_shaman")
    public static void shamanHealsWaveMobs(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        Mob shaman = spawnRoleMob(helper, EntityType.WITCH, role("shaman"), 7, new BlockPos(10, 1, 10));
        shaman.setNoAi(true);
        Mob zombie = spawnRoleMob(helper, EntityType.ZOMBIE, null, 7, new BlockPos(13, 1, 10));
        zombie.setNoAi(true);
        zombie.setHealth(5.0F);
        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.getHealth() > 5.0F, "Shaman didn't heal the zombie");
            cleanup(helper);
        });
    }

    /** The Hexer drains the resource pool of a Mage or Engineer near it (skipped without Ars and Create). */
    @GameTest(template = TestArenas.ARENA, batch = "roles_hexer")
    public static void hexerDrainsMana(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        UnitClass drained = UnitClasses.all().values().stream()
                .filter(c -> c.resource().isPresent() && List.of("tdcore:mana", "tdcore:rotational_charge")
                        .contains(String.valueOf(TdApi.UNIT_RESOURCES.getKey(c.resource().get().type()))))
                .findFirst().orElse(null);
        if (drained == null) {
            helper.succeed(); // no Mage or Engineer class without the compat mods
            return;
        }
        UnitEntity unit = TestArenas.spawnUnit(helper, drained.id(), new BlockPos(10, 1, 10));
        unit.setNoAi(true);
        double full = unit.getResourceCapacity();
        unit.setResourceAmount(full);
        Mob hexer = spawnRoleMob(helper, EntityType.WITCH, role("hexer"), 11, new BlockPos(13, 1, 10));
        hexer.setNoAi(true);
        helper.succeedWhen(() -> {
            helper.assertTrue(unit.getResourceAmount() < full - 5, "Hexer didn't drain "
                    + drained.id() + ": " + unit.getResourceAmount() + "/" + full);
            cleanup(helper);
        });
    }

    // ---- Demolisher --------------------------------------------------------------------------

    /** The Demolisher blows a hole in the wall next to the Core, and the Core survives. */
    @GameTest(template = TestArenas.ARENA_LARGE, batch = "roles_demolish", timeoutTicks = 600)
    public static void demolisherBreaksWallNotCore(GameTestHelper helper) {
        WaveDirector director = setUp(helper);
        TestArenas.border(helper, SIZE, 4, Blocks.BEDROCK);
        wall(helper, 24, Blocks.COBBLESTONE);
        Mob demolisher = spawnRoleMob(helper, EntityType.CREEPER, role("demolisher"), 8, new BlockPos(15, 1, 18));
        helper.succeedWhen(() -> {
            helper.assertFalse(demolisher.isAlive(), "Demolisher hasn't exploded yet");
            boolean holed = false;
            for (int x = 1; x < SIZE - 1 && !holed; x++) {
                holed = helper.getBlockState(new BlockPos(x, 1, 24)).isAir() || helper.getBlockState(new BlockPos(x, 2, 24)).isAir();
            }
            helper.assertTrue(holed, "Demolisher exploded but the wall is intact");
            helper.assertBlockPresent(TdRegistries.CORE.get(), CORE);
            helper.assertBlockPresent(TdRegistries.SPAWN_PORTAL.get(), PORTAL);
            cleanup(helper);
            director.reset(helper.getLevel().getServer());
        });
    }

    // ---- Sniper ------------------------------------------------------------------------------

    /** The Sniper aims at the Cleric behind the line, not the closer Militia. */
    @GameTest(template = TestArenas.ARENA_LARGE, batch = "roles_sniper", timeoutTicks = 200)
    public static void sniperPicksBackline(GameTestHelper helper) {
        WaveDirector director = setUp(helper);
        UnitEntity militia = TestArenas.spawnUnit(helper, UnitClasses.MILITIA_ID, new BlockPos(15, 1, 10));
        UnitEntity cleric = TestArenas.spawnUnit(helper, ResourceLocation.parse("tdcore:cleric"), new BlockPos(15, 1, 20));
        militia.setNoAi(true);
        cleric.setNoAi(true);
        Mob sniper = spawnRoleMob(helper, EntityType.SKELETON, role("sniper"), 6, new BlockPos(15, 1, 4));
        helper.succeedWhen(() -> {
            helper.assertTrue(sniper.getTarget() == cleric, "Sniper targets " + sniper.getTarget() + ", not the Cleric");
            cleanup(helper);
            director.reset(helper.getLevel().getServer());
        });
    }

    // ---- Helpers -----------------------------------------------------------------------------

    /** Removes this test's wave mobs (they aren't tracked by the Director), so later tests don't see them. */
    private static void cleanup(GameTestHelper helper) {
        net.minecraft.world.phys.AABB area = new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(SIZE + 8);
        helper.getLevel().getEntitiesOfClass(Mob.class, area, WaveMobs::isWaveMob).forEach(Mob::discard);
        TdConfig.MOBS_BREAK_BLOCKS.set(true);
    }

    private static WaveDirector setUp(GameTestHelper helper) {
        TestArenas.floor(helper, SIZE);
        WaveDirector director = TestArenas.freshDirector(helper);
        helper.setBlock(CORE, TdRegistries.CORE.get());
        helper.setBlock(PORTAL, TdRegistries.SPAWN_PORTAL.get());
        director.setCore(helper.getLevel(), helper.absolutePos(CORE));
        director.addPortal(helper.absolutePos(PORTAL));
        return director;
    }

    /** A wall across the arena at {@code z}, three blocks high. */
    private static void wall(GameTestHelper helper, int z, Block block) {
        for (int x = 1; x < SIZE - 1; x++) {
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(x, y, z, block);
            }
        }
    }

    /** Spawns a wave mob of the Portal's lane, with a role (or none), as the Wave Director would. */
    private static <T extends Mob> T spawnRoleMob(GameTestHelper helper, EntityType<T> type, EnemyRole role, int round, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        T mob = type.create(level);
        helper.assertTrue(mob != null, "Could not create " + type);
        BlockPos at = helper.absolutePos(pos);
        mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
        WaveMobs.prepare(mob, round, helper.absolutePos(PORTAL), 0, List.of(), false, role);
        level.addFreshEntity(mob);
        return mob;
    }
}

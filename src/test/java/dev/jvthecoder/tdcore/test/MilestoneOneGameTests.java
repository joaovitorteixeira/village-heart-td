package dev.jvthecoder.tdcore.test;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.core.CoreBlockEntity;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.stat.StatModifier;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Milestone 1 gate, automated: "a unit defends the Core from a spawned zombie".
 * Run with {@code ./gradlew runGameTestServer}; the server exits non-zero if a test fails.
 *
 * <p>Every test uses the empty 21x6x21 {@code tdcore:arena} template and lays its own stone floor.
 * Positions are relative to the arena.
 */
@GameTestHolder(TdCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MilestoneOneGameTests {
    private static final String ARENA = "arena";
    private static final BlockPos CORE = new BlockPos(10, 1, 10);
    private static final BlockPos MILITIA_POST = new BlockPos(10, 1, 13);
    private static final BlockPos ZOMBIE_START = new BlockPos(10, 1, 19);

    private MilestoneOneGameTests() {
    }

    /** The gate itself: the zombie dies, the Core keeps most of its HP, the unit lives and goes back to its post. */
    @GameTest(template = ARENA, timeoutTicks = 800, batch = "gate")
    public static void militiaDefendsCoreFromZombie(GameTestHelper helper) {
        CoreBlockEntity core = buildArenaWithCore(helper);
        UnitEntity militia = helper.spawn(TdRegistries.UNIT.get(), MILITIA_POST);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, ZOMBIE_START);

        helper.onEachTick(() -> {
            if (!militia.isAlive()) {
                helper.fail("Militia died defending the Core", militia);
            }
            if (core.isRemoved()) {
                helper.fail("Core was destroyed", CORE);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertFalse(zombie.isAlive(), "Zombie is still alive");
            helper.assertTrue(core.getHealth() > core.getMaxHealth() / 2,
                    "Core lost more than half its HP: " + core.getHealth() + "/" + core.getMaxHealth());
            Vec3 post = Vec3.atBottomCenterOf(helper.absolutePos(MILITIA_POST));
            helper.assertTrue(militia.distanceToSqr(post) <= 3.0 * 3.0, "Militia has not returned to its post");
            TdCore.LOGGER.info("Gate passed: Core at {}/{} HP, militia at {}/{} HP, level {}",
                    core.getHealth(), core.getMaxHealth(), militia.getHealth(), militia.getMaxHealth(), militia.getUnitLevel());
        });
    }

    /** With no defenders, a zombie walks to the Core on its own and damages it. */
    @GameTest(template = ARENA, timeoutTicks = 400, batch = "undefended")
    public static void undefendedCoreTakesDamage(GameTestHelper helper) {
        CoreBlockEntity core = buildArenaWithCore(helper);
        helper.spawn(EntityType.ZOMBIE, ZOMBIE_START);

        helper.succeedWhen(() -> helper.assertTrue(core.getHealth() < core.getMaxHealth(),
                "Core has not taken damage from the zombie"));
    }

    /** At 0 HP the Core block breaks. */
    @GameTest(template = ARENA, batch = "core_breaks")
    public static void coreBreaksAtZeroHealth(GameTestHelper helper) {
        CoreBlockEntity core = buildArenaWithCore(helper);
        core.damage(helper.getLevel(), core.getBlockPos(), core.getMaxHealth());

        helper.succeedWhen(() -> helper.assertBlockPresent(Blocks.AIR, CORE));
    }

    /** Class, level, XP, modifiers and morale all survive a save and reload, and give the same final stats. */
    @GameTest(template = ARENA, batch = "unit_save")
    public static void unitStatsSurviveSaveAndLoad(GameTestHelper helper) {
        buildArena(helper);
        UnitEntity unit = helper.spawn(TdRegistries.UNIT.get(), MILITIA_POST);
        unit.gainXp(unit.xpToNextLevel());
        unit.getStats().addModifier(new StatModifier(TdCore.id("test_armor"), StatType.ARMOR, StatModifier.Operation.FLAT, 3.0));
        unit.getStats().addModifier(new StatModifier(TdCore.id("test_damage"), StatType.DAMAGE, StatModifier.Operation.PERCENT, 0.5));
        unit.getStats().setMorale(1.1);
        unit.aiStep(); // pushes the changed stats into vanilla attributes

        // Level 2 Militia: (24 base + 2 per level) * morale 1.1 = 28.6 max health.
        helper.assertTrue(unit.getUnitLevel() == 2, "Expected level 2, got " + unit.getUnitLevel());
        helper.assertTrue(Math.abs(unit.getMaxHealth() - 28.6F) < 0.01F, "Expected 28.6 max health, got " + unit.getMaxHealth());

        CompoundTag saved = unit.saveWithoutId(new CompoundTag());
        UnitEntity copy = TdRegistries.UNIT.get().create(helper.getLevel());
        helper.assertTrue(copy != null, "Could not create a unit");
        copy.load(saved);

        helper.assertTrue(copy.getUnitLevel() == unit.getUnitLevel(), "Level changed on reload");
        helper.assertTrue(copy.getUnitClass() == unit.getUnitClass(), "Class changed on reload");
        helper.assertTrue(copy.getStats().getModifiers().size() == 2, "Modifiers lost on reload");
        for (StatType type : StatType.values()) {
            double before = unit.getStats().get(type);
            double after = copy.getStats().get(type);
            helper.assertTrue(Math.abs(before - after) < 1e-9, type.id() + " changed on reload: " + before + " -> " + after);
        }
        helper.assertTrue(Math.abs(copy.getMaxHealth() - unit.getMaxHealth()) < 0.01F, "Max health attribute changed on reload");
        helper.succeed();
    }

    // ---- Helpers ----------------------------------------------------------------------------

    private static void buildArena(GameTestHelper helper) {
        for (int x = 0; x < 21; x++) {
            for (int z = 0; z < 21; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        // Night, so zombies don't burn in the sun and end the test for the wrong reason.
        helper.setNight();
        // The test server has no players, and a level with no players and no forced chunks stops
        // ticking entities after 300 ticks. Force-load the arena so longer tests keep running.
        BlockPos min = helper.absolutePos(BlockPos.ZERO);
        BlockPos max = helper.absolutePos(new BlockPos(20, 0, 20));
        for (int cx = Math.min(min.getX(), max.getX()) >> 4; cx <= Math.max(min.getX(), max.getX()) >> 4; cx++) {
            for (int cz = Math.min(min.getZ(), max.getZ()) >> 4; cz <= Math.max(min.getZ(), max.getZ()) >> 4; cz++) {
                helper.getLevel().setChunkForced(cx, cz, true);
            }
        }
    }

    private static CoreBlockEntity buildArenaWithCore(GameTestHelper helper) {
        buildArena(helper);
        helper.setBlock(CORE, TdRegistries.CORE.get());
        return helper.getBlockEntity(CORE);
    }
}

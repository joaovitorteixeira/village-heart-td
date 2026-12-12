package dev.jvthecoder.tdcore.test;

import dev.jvthecoder.tdcore.config.TdConfig;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.unit.UnitClass;
import dev.jvthecoder.tdcore.unit.UnitClasses;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import dev.jvthecoder.tdcore.wave.WaveDirector;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Shared setup for game tests. Positions are relative to the test's arena. */
final class TestArenas {
    /** Empty 21x6x21 template. */
    static final String ARENA = "arena";
    /** Empty 31x8x31 template, for lanes and walls. */
    static final String ARENA_LARGE = "arena_large";

    private TestArenas() {
    }

    /** Lays a stone floor at y=0, makes it night, and force-loads the arena's chunks. */
    static void floor(GameTestHelper helper, int size) {
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        // Night, so zombies don't burn in the sun and end the test for the wrong reason.
        helper.setNight();
        // The test server has no players, and a level with no players and no forced chunks stops
        // ticking entities after 300 ticks. Force-load the arena so longer tests keep running.
        BlockPos a = helper.absolutePos(BlockPos.ZERO);
        BlockPos b = helper.absolutePos(new BlockPos(size - 1, 0, size - 1));
        for (int cx = Math.min(a.getX(), b.getX()) >> 4; cx <= Math.max(a.getX(), b.getX()) >> 4; cx++) {
            for (int cz = Math.min(a.getZ(), b.getZ()) >> 4; cz <= Math.max(a.getZ(), b.getZ()) >> 4; cz++) {
                helper.getLevel().setChunkForced(cx, cz, true);
            }
        }
    }

    /** A wall of {@code block} around the edge of a {@code size} arena, {@code height} blocks high. */
    static void border(GameTestHelper helper, int size, int height, Block block) {
        for (int y = 1; y <= height; y++) {
            for (int i = 0; i < size; i++) {
                helper.setBlock(i, y, 0, block);
                helper.setBlock(i, y, size - 1, block);
                helper.setBlock(0, y, i, block);
                helper.setBlock(size - 1, y, i, block);
            }
        }
    }

    /** Spawns a unit and gives it a class from the loaded JSON, as if it had just finished training. */
    static UnitEntity spawnUnit(GameTestHelper helper, ResourceLocation classId, BlockPos pos) {
        UnitClass unitClass = UnitClasses.get(classId);
        if (unitClass == null) {
            throw new IllegalStateException("Unit class " + classId + " is not loaded");
        }
        UnitEntity unit = helper.spawn(TdRegistries.UNIT.get(), pos);
        unit.applyClass(unitClass, true);
        return unit;
    }

    /**
     * Resets the Wave Director and sets config for a headless test: no pause without players, a long
     * Preparation unless the test shortens it, Portals allowed anywhere, END_RUN on defeat.
     */
    static WaveDirector freshDirector(GameTestHelper helper) {
        TdConfig.PAUSE_WHEN_EMPTY.set(false);
        TdConfig.PREPARATION_SECONDS.set(3600);
        TdConfig.PORTAL_MIN_DISTANCE.set(0);
        TdConfig.DEFEAT_MODE.set(TdConfig.DefeatMode.END_RUN);
        WaveDirector director = WaveDirector.get(helper.getLevel().getServer());
        director.reset(helper.getLevel().getServer());
        return director;
    }
}

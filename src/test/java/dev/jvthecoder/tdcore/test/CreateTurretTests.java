package dev.jvthecoder.tdcore.test;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.compat.create.CreateCompat;
import dev.jvthecoder.tdcore.compat.create.TurretBlockEntity;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Test bodies that touch Create classes. Kept apart from MilestoneThreeGameTests so that class still
 * loads (and its other tests run) when Create is absent: the JVM only loads this one when called.
 */
final class CreateTurretTests {
    private static final BlockPos ENEMY_POS = new BlockPos(14, 1, 10);

    private CreateTurretTests() {
    }

    static void mannedTurretFires(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        BlockPos turretPos = new BlockPos(6, 2, 10);
        BlockState motor = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "creative_motor")).defaultBlockState();
        helper.setBlock(turretPos.below(), motor.setValue(BlockStateProperties.FACING, Direction.UP));
        helper.setBlock(turretPos, CreateCompat.TURRET.get());
        TurretBlockEntity turret = helper.getBlockEntity(turretPos);
        turret.getAmmo().insertItem(0, new ItemStack(Items.IRON_NUGGET, 16), false);

        UnitEntity engineer = TestArenas.spawnUnit(helper, TdCore.id("engineer"), new BlockPos(5, 1, 11));
        engineer.setPost(helper.absolutePos(new BlockPos(5, 1, 11)));
        double chargeBefore = engineer.getResourceAmount();
        Zombie zombie = stillZombie(helper);
        float start = zombie.getHealth();

        helper.succeedWhen(() -> {
            helper.assertTrue(turret.getSpeed() != 0, "The Turret is not spinning");
            helper.assertTrue(turret.countAmmo() < 16, "The Turret fired no nuggets");
            helper.assertTrue(zombie.getHealth() < start, "The zombie was not hit");
            TdCore.LOGGER.info("Turret passed: {} RPM, {} nuggets left, Engineer charge {} -> {}",
                    turret.getSpeed(), turret.countAmmo(), chargeBefore, engineer.getResourceAmount());
        });
    }

    static void unmannedTurretHolds(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        BlockPos turretPos = new BlockPos(6, 2, 10);
        BlockState motor = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "creative_motor")).defaultBlockState();
        helper.setBlock(turretPos.below(), motor.setValue(BlockStateProperties.FACING, Direction.UP));
        helper.setBlock(turretPos, CreateCompat.TURRET.get());
        TurretBlockEntity turret = helper.getBlockEntity(turretPos);
        turret.getAmmo().insertItem(0, new ItemStack(Items.IRON_NUGGET, 16), false);
        stillZombie(helper);

        helper.runAtTickTime(100, () -> {
            helper.assertTrue(turret.getSpeed() != 0, "The Turret is not spinning");
            helper.assertTrue(turret.countAmmo() == 16, "An unmanned Turret fired");
            helper.succeed();
        });
    }

    private static Zombie stillZombie(GameTestHelper helper) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, ENEMY_POS);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        return zombie;
    }
}

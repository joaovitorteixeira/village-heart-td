package dev.jvthecoder.tdcore.test;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.compat.create.CreateCompat;
import dev.jvthecoder.tdcore.compat.create.TurretBlockEntity;
import dev.jvthecoder.tdcore.compat.create.TurretShot;
import dev.jvthecoder.tdcore.stat.StatModifier;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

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

    /**
     * A shot is a real projectile: it takes time to arrive, and if the target steps aside after the shot
     * leaves (here: teleported 4 blocks sideways), it misses. Aim prediction is off and spread is 0 so
     * the only thing that changes is the target moving.
     */
    static void shotTravelsAndCanMiss(GameTestHelper helper) {
        TurretBlockEntity turret = spinningTurret(helper, 1);
        turret.getStats().addModifier(new StatModifier(TdCore.id("test_no_spread"), StatType.SPREAD, StatModifier.Operation.FLAT, -100));
        turret.getStats().addModifier(new StatModifier(TdCore.id("test_no_lead"), StatType.AIM_PREDICTION, StatModifier.Operation.FLAT, -100));
        UnitEntity engineer = TestArenas.spawnUnit(helper, TdCore.id("engineer"), new BlockPos(5, 1, 11));
        engineer.setPost(helper.absolutePos(new BlockPos(5, 1, 11)));
        Zombie zombie = stillZombie(helper);
        float start = zombie.getHealth();
        boolean[] dodged = {false};
        int[] firedAt = {-1};

        helper.onEachTick(() -> {
            List<TurretShot> shots = helper.getLevel().getEntitiesOfClass(TurretShot.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(30));
            if (!shots.isEmpty() && firedAt[0] < 0) {
                firedAt[0] = (int) helper.getTick();
                helper.assertTrue(zombie.getHealth() == start, "Damage arrived on the same tick as the shot");
                Vec3 side = zombie.position().add(0, 0, 4);
                zombie.teleportTo(side.x, side.y, side.z);
            }
            if (firedAt[0] >= 0 && helper.getTick() > firedAt[0] + 40) {
                helper.assertTrue(turret.countAmmo() == 0, "The Turret did not fire its only nugget");
                helper.assertTrue(zombie.getHealth() == start, "The shot hit a zombie that moved out of its path");
                helper.assertTrue(shots.isEmpty(), "The missed shot never despawned");
                helper.succeed();
            }
        });
    }

    /** A Turret upgrade is a StatModifier on the Turret's stats; it changes how it shoots and is saved. */
    static void upgradesChangeStatsAndAreSaved(GameTestHelper helper) {
        TurretBlockEntity turret = spinningTurret(helper, 0);
        helper.runAtTickTime(5, () -> {
            int before = turret.intervalTicks(null);
            ResourceLocation id = TdCore.id("test_rapid_fire");
            turret.getStats().addModifier(new StatModifier(id, StatType.FIRE_RATE, StatModifier.Operation.PERCENT, 1.0));
            helper.assertTrue(turret.intervalTicks(null) < before, "Fire rate upgrade did not shorten the interval: " + before);

            CompoundTag saved = turret.saveWithoutMetadata(helper.getLevel().registryAccess());
            turret.getStats().removeModifier(id);
            turret.loadWithComponents(saved, helper.getLevel().registryAccess());
            helper.assertTrue(turret.getStats().getModifiers().stream().anyMatch(m -> m.id().equals(id)), "The upgrade was not saved");
            helper.assertTrue(Math.abs(turret.getStats().get(StatType.FIRE_RATE) - 2.0) < 1e-9, "Fire rate after reload: " + turret.getStats().get(StatType.FIRE_RATE));
            helper.succeed();
        });
    }

    /** A zombie 5 blocks away, inside the Engineer's guard area: before, it walked off to punch it. */
    static void engineerHoldsStation(GameTestHelper helper) {
        spinningTurret(helper, 0); // no ammo, so the zombie stays alive
        BlockPos post = new BlockPos(5, 1, 11);
        UnitEntity engineer = TestArenas.spawnUnit(helper, TdCore.id("engineer"), post);
        engineer.setPost(helper.absolutePos(post));
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(5, 1, 16));
        zombie.setNoAi(true);
        Vec3 home = Vec3.atBottomCenterOf(helper.absolutePos(post));
        helper.onEachTick(() -> {
            if (engineer.position().distanceTo(home) > 1.5) {
                helper.fail("The Engineer left its Turret: " + engineer.position().distanceTo(home) + " blocks away");
            }
        });
        helper.runAtTickTime(120, () -> {
            helper.assertTrue(engineer.isHoldingStation(), "The Engineer is not marked as manning the Turret");
            helper.succeed();
        });
    }

    private static TurretBlockEntity spinningTurret(GameTestHelper helper, int nuggets) {
        TestArenas.floor(helper, 21);
        BlockPos turretPos = new BlockPos(6, 2, 10);
        BlockState motor = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "creative_motor")).defaultBlockState();
        helper.setBlock(turretPos.below(), motor.setValue(BlockStateProperties.FACING, Direction.UP));
        helper.setBlock(turretPos, CreateCompat.TURRET.get());
        TurretBlockEntity turret = helper.getBlockEntity(turretPos);
        if (nuggets > 0) {
            turret.getAmmo().insertItem(0, new ItemStack(Items.IRON_NUGGET, nuggets), false);
        }
        return turret;
    }

    private static Zombie stillZombie(GameTestHelper helper) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, ENEMY_POS);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        return zombie;
    }
}

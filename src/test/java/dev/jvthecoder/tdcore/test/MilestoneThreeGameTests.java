package dev.jvthecoder.tdcore.test;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.barracks.Training;
import dev.jvthecoder.tdcore.compat.Compat;
import dev.jvthecoder.tdcore.compat.arsnouveau.ArsSpellAttack;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.stat.StatModifier;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitClasses;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Milestone 3: classes from JSON, the compat API, Barracks training, and the gate, "a mage casts an Ars
 * spell paid from its own mana". The test runtime loads Ars Nouveau (see build.gradle).
 */
@GameTestHolder(TdCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MilestoneThreeGameTests {
    private static final ResourceLocation ARCHER = TdCore.id("archer");
    private static final ResourceLocation CLERIC = TdCore.id("cleric");
    private static final ResourceLocation MAGE = TdCore.id("apprentice_mage");
    private static final BlockPos UNIT_POS = new BlockPos(4, 1, 10);
    private static final BlockPos ENEMY_POS = new BlockPos(14, 1, 10);

    private MilestoneThreeGameTests() {
    }

    /**
     * The gate: an Apprentice Mage with mana for exactly one cast fires a real Ars spell (projectile,
     * harm, amplify) at a zombie. The zombie is hurt and the cost comes out of the unit's own pool.
     */
    @GameTest(template = TestArenas.ARENA, timeoutTicks = 200, batch = "m3_gate")
    public static void mageCastsArsSpellFromItsOwnMana(GameTestHelper helper) {
        if (skipWithoutArs(helper)) {
            return;
        }
        TestArenas.floor(helper, 21);
        UnitEntity mage = TestArenas.spawnUnit(helper, MAGE, UNIT_POS);
        stopManaRegen(mage);
        ArsSpellAttack spell = (ArsSpellAttack) mage.getAttack();
        int cost = spell.cost();
        helper.assertTrue(cost > 0 && cost <= mage.getResourceCapacity(), "Unexpected spell cost " + cost);
        mage.setResourceAmount(cost);
        Zombie zombie = stillZombie(helper);
        float start = zombie.getHealth();

        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.getHealth() < start, "The zombie was not hit by the spell");
            helper.assertTrue(mage.getResourceAmount() < 1e-6, "Mana left after one cast: " + mage.getResourceAmount());
            TdCore.LOGGER.info("Gate passed: Ars spell cost {} mana, zombie at {}/{} HP", cost, zombie.getHealth(), zombie.getMaxHealth());
        });
    }

    /** With an empty pool and no regen the mage can't cast: the spell is paid by the unit, not for free. */
    @GameTest(template = TestArenas.ARENA, timeoutTicks = 200, batch = "m3_no_mana")
    public static void mageWithoutManaDoesNotCast(GameTestHelper helper) {
        if (skipWithoutArs(helper)) {
            return;
        }
        TestArenas.floor(helper, 21);
        UnitEntity mage = TestArenas.spawnUnit(helper, MAGE, UNIT_POS);
        stopManaRegen(mage);
        mage.setResourceAmount(0);
        Zombie zombie = stillZombie(helper);
        float start = zombie.getHealth();

        helper.onEachTick(() -> {
            if (zombie.getHealth() < start) {
                helper.fail("The mage cast a spell with no mana");
            }
        });
        helper.runAtTickTime(100, helper::succeed);
    }

    /** An Archer with an empty quiver refills from a chest next to its post and shoots the zombie. */
    @GameTest(template = TestArenas.ARENA, timeoutTicks = 300, batch = "m3_archer")
    public static void archerShootsArrowsFromItsSupplyChest(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        BlockPos chestPos = UNIT_POS.offset(-1, 0, -2);
        helper.setBlock(chestPos, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(chestPos);
        chest.setItem(0, new ItemStack(Items.ARROW, 5));
        UnitEntity archer = TestArenas.spawnUnit(helper, ARCHER, UNIT_POS);
        archer.setResourceAmount(0);
        Zombie zombie = stillZombie(helper);
        float start = zombie.getHealth();

        helper.succeedWhen(() -> {
            helper.assertTrue(chest.getItem(0).isEmpty(), "The Archer did not take arrows from the chest");
            helper.assertTrue(zombie.getHealth() < start, "The zombie was not shot");
        });
    }

    /** A Cleric throws a healing potion at a badly hurt Militia nearby. */
    @GameTest(template = TestArenas.ARENA, timeoutTicks = 80, batch = "m3_cleric")
    public static void clericHealsAHurtUnit(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        UnitEntity cleric = TestArenas.spawnUnit(helper, CLERIC, UNIT_POS);
        UnitEntity militia = TestArenas.spawnUnit(helper, UnitClasses.SOLDIER_ID, UNIT_POS.offset(3, 0, 0));
        militia.setHealth(5.0F);
        double potionsBefore = cleric.getResourceAmount();

        helper.onEachTick(() -> {
            if (cleric.getResourceAmount() < potionsBefore - 1.5) {
                helper.fail("The Cleric threw a second potion: the first one missed");
            }
        });
        helper.succeedWhen(() -> {
            // A splash of Healing heals up to 4 (less the farther it lands); regen alone is 0.25 per second.
            helper.assertTrue(militia.getHealth() >= 7.0F, "Militia not healed: " + militia.getHealth());
            helper.assertTrue(cleric.getResourceAmount() < potionsBefore, "The Cleric did not spend a potion");
        });
    }

    /**
     * Using a bow on a Recruit next to a Barracks Board with one bed trains it into an Archer that lives
     * there. A second Recruit is refused: the only bed is taken.
     */
    @GameTest(template = TestArenas.ARENA, timeoutTicks = 1400, batch = "m3_barracks")
    public static void recruitTrainsIntoArcherAtBarracks(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        BlockPos board = new BlockPos(10, 1, 10);
        helper.setBlock(board, TdRegistries.BARRACKS.get());
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        helper.setBlock(new BlockPos(13, 1, 12), bed.setValue(BedBlock.PART, BedPart.FOOT));
        helper.setBlock(new BlockPos(13, 1, 11), bed.setValue(BedBlock.PART, BedPart.HEAD));

        UnitEntity recruit = helper.spawn(TdRegistries.UNIT.get(), new BlockPos(10, 1, 14));
        UnitEntity second = helper.spawn(TdRegistries.UNIT.get(), new BlockPos(7, 1, 14));
        helper.assertTrue(recruit.isRecruit(), "A new unit should be a Recruit");
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.getInventory().setItem(1, new ItemStack(TdRegistries.COIN.get(), 30)); // Archer costs 30 coins

        helper.assertTrue(Training.giveItem(helper.getLevel(), player, recruit, new ItemStack(Items.BOW)), "Training did not start");
        helper.assertFalse(Training.giveItem(helper.getLevel(), player, second, new ItemStack(Items.BOW)),
                "A second Recruit trained with only one bed");

        BlockPos absoluteBoard = helper.absolutePos(board);
        helper.succeedWhen(() -> {
            helper.assertTrue(recruit.getUnitClass().id().equals(ARCHER), "Still " + recruit.getUnitClass().id());
            helper.assertTrue(absoluteBoard.equals(recruit.getHome()), "The Archer does not live at the Barracks");
            helper.assertTrue(recruit.getMainHandItem().is(Items.BOW), "The Archer has no bow");
            helper.assertTrue(second.isRecruit(), "The second Recruit changed class");
        });
    }

    /**
     * Create: a creative motor spins a Turret from below; an Engineer posted next to it mans it and the
     * Turret fires iron nuggets at a zombie, paid from the Engineer's rotational charge.
     */
    @GameTest(template = TestArenas.ARENA, timeoutTicks = 300, batch = "m3_turret")
    public static void engineerMansACreateTurret(GameTestHelper helper) {
        if (!ModList.get().isLoaded(Compat.CREATE)) {
            TdCore.LOGGER.info("Create not loaded: skipping the Turret test");
            helper.succeed();
            return;
        }
        CreateTurretTests.mannedTurretFires(helper);
    }

    /** A Turret with no Engineer posted nearby doesn't fire, even while spinning. */
    @GameTest(template = TestArenas.ARENA, timeoutTicks = 120, batch = "m3_turret_unmanned")
    public static void unmannedTurretDoesNotFire(GameTestHelper helper) {
        if (!ModList.get().isLoaded(Compat.CREATE)) {
            helper.succeed();
            return;
        }
        CreateTurretTests.unmannedTurretHolds(helper);
    }

    /** The Commander's Baton selects a unit with a click and moves its post with a click on a block. */
    @GameTest(template = TestArenas.ARENA, timeoutTicks = 100, batch = "m3_baton")
    public static void batonMovesAUnitsPost(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        UnitEntity unit = TestArenas.spawnUnit(helper, UnitClasses.SOLDIER_ID, UNIT_POS);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        ItemStack baton = new ItemStack(TdRegistries.COMMAND_BATON.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, baton);

        baton.interactLivingEntity(player, unit, InteractionHand.MAIN_HAND);
        BlockPos ground = helper.absolutePos(new BlockPos(15, 0, 15));
        helper.useBlock(new BlockPos(15, 0, 15), player, new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false));
        helper.assertTrue(helper.absolutePos(new BlockPos(15, 1, 15)).equals(unit.getPost()), "Post not moved: " + unit.getPost());
        helper.succeed();
    }

    /**
     * Every shipped class loads (the mage because Ars is present), a class whose mod is missing is
     * skipped, stats come from JSON, and the class and resource pool survive a save.
     */
    @GameTest(template = TestArenas.ARENA, batch = "m3_classes")
    public static void classesLoadFromJson(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        for (String name : new String[]{"recruit", "soldier", "archer", "cleric"}) {
            helper.assertTrue(UnitClasses.get(TdCore.id(name)) != null, "Class " + name + " did not load");
        }
        boolean ars = ModList.get().isLoaded(Compat.ARS_NOUVEAU);
        boolean create = ModList.get().isLoaded(Compat.CREATE);
        helper.assertTrue((UnitClasses.get(TdCore.id("engineer")) != null) == create, "Engineer loaded without Create, or missing with it");
        helper.assertTrue((UnitClasses.get(MAGE) != null) == ars, "Apprentice Mage loaded: " + (UnitClasses.get(MAGE) != null) + ", Ars: " + ars);
        helper.assertTrue(UnitClasses.get(TdCore.id("needs_missing_mod")) == null, "A class for a missing mod loaded");

        UnitEntity archer = TestArenas.spawnUnit(helper, ARCHER, UNIT_POS);
        helper.assertTrue(Math.abs(archer.getMaxHealth() - 18.0F) < 0.01F, "Archer max health from JSON: " + archer.getMaxHealth());
        helper.assertTrue(Math.abs(archer.getResourceCapacity() - 32.0) < 1e-9, "Archer quiver size: " + archer.getResourceCapacity());
        archer.setResourceAmount(7);

        CompoundTag saved = archer.saveWithoutId(new CompoundTag());
        UnitEntity copy = TdRegistries.UNIT.get().create(helper.getLevel());
        helper.assertTrue(copy != null, "Could not create a unit");
        copy.load(saved);
        helper.assertTrue(copy.getUnitClass().id().equals(ARCHER), "Class lost on reload");
        helper.assertTrue(Math.abs(copy.getResourceAmount() - 7.0) < 1e-9, "Arrows lost on reload: " + copy.getResourceAmount());

        if (ars) {
            UnitEntity mage = TestArenas.spawnUnit(helper, MAGE, UNIT_POS.offset(2, 0, 0));
            helper.assertTrue(Math.abs(mage.getStats().get(StatType.MAX_MANA) - 100.0) < 1e-9, "Mage max mana: " + mage.getStats().get(StatType.MAX_MANA));
            helper.assertTrue(Math.abs(mage.getResourceAmount() - 100.0) < 1e-9, "A new mage starts with full mana");
        }
        helper.succeed();
    }

    // ---- Helpers ----------------------------------------------------------------------------

    /** Run with -PnoCompat, Ars isn't loaded: the mage class is skipped, so its tests pass as skipped. */
    private static boolean skipWithoutArs(GameTestHelper helper) {
        if (ModList.get().isLoaded(Compat.ARS_NOUVEAU)) {
            return false;
        }
        TdCore.LOGGER.info("Ars Nouveau not loaded: skipping a mage test");
        helper.succeed();
        return true;
    }

    private static void stopManaRegen(UnitEntity mage) {
        mage.getStats().addModifier(new StatModifier(TdCore.id("test_no_regen"), StatType.MANA_REGEN, StatModifier.Operation.FLAT, -1000));
    }

    /** A zombie that stands still, so a test is about aiming and paying, not about chasing. */
    private static Zombie stillZombie(GameTestHelper helper) {
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, ENEMY_POS);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        return zombie;
    }
}

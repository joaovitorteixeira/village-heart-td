package dev.jvthecoder.tdcore.test;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.compat.Compat;
import dev.jvthecoder.tdcore.stat.StatModifier;
import dev.jvthecoder.tdcore.stat.StatType;
import dev.jvthecoder.tdcore.unit.UnitClasses;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Milestone 3 polish: units show their class (outfit, badge, held items), the Shieldbearer blocks and
 * taunts, and Turret shots are real projectiles with upgradable stats.
 */
@GameTestHolder(TdCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MilestoneThreeUnitLookGameTests {
    private static final BlockPos UNIT_POS = new BlockPos(10, 1, 10);

    private MilestoneThreeUnitLookGameTests() {
    }

    /** Each class wears its profession's outfit and holds its items; the badge follows the level. */
    @GameTest(template = TestArenas.ARENA, batch = "m3_look")
    public static void unitsWearTheirClass(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        UnitEntity recruit = helper.spawn(dev.jvthecoder.tdcore.registry.TdRegistries.UNIT.get(), UNIT_POS);
        helper.assertTrue(recruit.getVillagerData().getProfession() == VillagerProfession.NONE, "A Recruit has an outfit");

        UnitEntity archer = TestArenas.spawnUnit(helper, TdCore.id("archer"), UNIT_POS.offset(2, 0, 0));
        helper.assertTrue(archer.getVillagerData().getProfession() == VillagerProfession.FLETCHER, "Archer outfit: " + archer.getVillagerData());
        helper.assertTrue(archer.getMainHandItem().is(Items.BOW), "The Archer holds no bow");
        helper.assertTrue(archer.getVillagerData().getLevel() == 1, "Level 1 badge");
        archer.gainXp(30 + 40 + 50 + 60); // to level 5
        helper.assertTrue(archer.getUnitLevel() == 5, "Archer level " + archer.getUnitLevel());
        helper.assertTrue(archer.getVillagerData().getLevel() == 3, "Level 5 should show the gold badge, got " + archer.getVillagerData().getLevel());

        UnitEntity guard = TestArenas.spawnUnit(helper, UnitClasses.SOLDIER_ID, UNIT_POS.offset(-2, 0, 0));
        guard.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new net.minecraft.world.item.ItemStack(Items.SHIELD));
        helper.assertTrue(guard.getVillagerData().getProfession() == VillagerProfession.WEAPONSMITH, "Soldier outfit");
        helper.assertTrue(guard.getMainHandItem().is(Items.IRON_SWORD) && guard.getOffhandItem().is(Items.SHIELD), "Soldier needs sword and shield");

        if (ModList.get().isLoaded(Compat.ARS_NOUVEAU)) {
            UnitEntity mage = TestArenas.spawnUnit(helper, TdCore.id("apprentice_mage"), UNIT_POS.offset(0, 0, 2));
            helper.assertTrue(mage.getVillagerData().getProfession() == VillagerProfession.LIBRARIAN, "Mage outfit");
            helper.assertFalse(mage.getMainHandItem().isEmpty(), "The mage holds no spell book");
        }
        helper.succeed();
    }

    /** With a shield, hits from the front are often blocked; hits from behind never are. */
    @GameTest(template = TestArenas.ARENA, batch = "m3_shield")
    public static void shieldbearerBlocksFromTheFront(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        UnitEntity guard = TestArenas.spawnUnit(helper, UnitClasses.SOLDIER_ID, UNIT_POS);
        guard.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new net.minecraft.world.item.ItemStack(Items.SHIELD));
        guard.setNoAi(true);
        guard.getStats().addModifier(new StatModifier(TdCore.id("test_max_block"), StatType.BLOCK_CHANCE, StatModifier.Operation.FLAT, 10));
        guard.setYRot(0);
        guard.setYHeadRot(0); // facing south (+z)
        Zombie front = helper.spawn(EntityType.ZOMBIE, UNIT_POS.offset(0, 0, 2));
        Zombie back = helper.spawn(EntityType.ZOMBIE, UNIT_POS.offset(0, 0, -2));
        front.setNoAi(true);
        back.setNoAi(true);

        int blockedFront = hits(guard, front, 20);
        int blockedBack = hits(guard, back, 20);
        helper.assertTrue(blockedFront >= 12, "Blocked only " + blockedFront + "/20 hits from the front at 90%");
        helper.assertTrue(blockedBack == 0, "Blocked " + blockedBack + " hits from behind");

        UnitEntity militia = TestArenas.spawnUnit(helper, UnitClasses.SOLDIER_ID, UNIT_POS.offset(4, 0, 0));
        militia.setNoAi(true);
        helper.assertTrue(hits(militia, front, 20) == 0, "A unit without a shield blocked");
        helper.succeed();
    }

    /** Returns how many of {@code count} hits from {@code attacker} were blocked. */
    private static int hits(UnitEntity unit, Zombie attacker, int count) {
        int blocked = 0;
        for (int i = 0; i < count; i++) {
            unit.setHealth(unit.getMaxHealth());
            unit.invulnerableTime = 0;
            if (!unit.hurt(unit.damageSources().mobAttack(attacker), 1.0F)) {
                blocked++;
            }
        }
        return blocked;
    }

    /** A zombie fighting a Soldier (shieldless) near a shielded Soldier turns on the shielded one. */
    @GameTest(template = TestArenas.ARENA, timeoutTicks = 100, batch = "m3_taunt")
    public static void shieldbearerTauntsMonsters(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        UnitEntity guard = TestArenas.spawnUnit(helper, UnitClasses.SOLDIER_ID, UNIT_POS);
        guard.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new net.minecraft.world.item.ItemStack(Items.SHIELD));
        UnitEntity militia = TestArenas.spawnUnit(helper, UnitClasses.SOLDIER_ID, UNIT_POS.offset(4, 0, 0));
        guard.setNoAi(true);
        militia.setNoAi(true);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, UNIT_POS.offset(5, 0, 2));
        zombie.setTarget(militia);

        helper.succeedWhen(() -> helper.assertTrue(zombie.getTarget() == guard, "Zombie still targets " + zombie.getTarget()));
    }

    @GameTest(template = TestArenas.ARENA, timeoutTicks = 200, batch = "m3_turret_miss")
    public static void turretShotTravelsAndCanMiss(GameTestHelper helper) {
        if (!ModList.get().isLoaded(Compat.CREATE)) {
            helper.succeed();
            return;
        }
        CreateTurretTests.shotTravelsAndCanMiss(helper);
    }

    @GameTest(template = TestArenas.ARENA, timeoutTicks = 100, batch = "m3_turret_upgrade")
    public static void turretUpgradesAreStatModifiers(GameTestHelper helper) {
        if (!ModList.get().isLoaded(Compat.CREATE)) {
            helper.succeed();
            return;
        }
        CreateTurretTests.upgradesChangeStatsAndAreSaved(helper);
    }
}

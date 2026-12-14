package dev.jvthecoder.tdcore.test;

import dev.jvthecoder.tdcore.TdCore;
import dev.jvthecoder.tdcore.barracks.Training;
import dev.jvthecoder.tdcore.compat.Compat;
import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.unit.UnitClasses;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Training by handing over a kit: the items go into the unit's hands at once (enchantments kept), a
 * sword trains a Soldier (sword+shield later gives the shielded variant), and trained units can swap in
 * a better weapon. Uses the real right-click path ({@code Player.interactOn}), like a player in game.
 */
@GameTestHolder(TdCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class KitTrainingGameTests {
    private static final BlockPos BOARD = new BlockPos(10, 1, 10);
    private static final BlockPos UNIT_POS = new BlockPos(10, 1, 13);

    private KitTrainingGameTests() {
    }

    /**
     * Diamond sword is rejected for Recruit training (level gate). Enchanted iron sword is accepted;
     * enchantments survive training. After training, giving a shield is accepted via equipment_bonuses.
     */
    @GameTest(template = TestArenas.ARENA, timeoutTicks = 200, batch = "kit_shieldbearer")
    public static void swordTrainsSoldierShieldAddsBonus(GameTestHelper helper) {
        barracks(helper, 1);
        UnitEntity recruit = helper.spawn(TdRegistries.UNIT.get(), UNIT_POS);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(1, new ItemStack(TdRegistries.COIN.get(), 20)); // Soldier costs 20 coins

        // Diamond sword requires level 5 — rejected for a Recruit.
        click(player, recruit, new ItemStack(Items.DIAMOND_SWORD));
        helper.assertFalse(recruit.isTraining(), "A diamond sword should not start Soldier training on a Recruit");
        helper.assertTrue(player.getMainHandItem().is(Items.DIAMOND_SWORD), "The rejected diamond sword disappeared");

        // Iron sword (no level gate) with an enchantment — accepted; enchantment must survive training.
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
        click(player, recruit, sword);
        helper.assertTrue(recruit.getMainHandItem().is(Items.IRON_SWORD), "The iron sword is not in the unit's hand");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "The player kept the iron sword");
        helper.assertTrue(recruit.isTraining() && recruit.getTraining().unitClass().equals(UnitClasses.SOLDIER_ID),
                "An iron sword should start Soldier training");

        // Skip most of the training time.
        Training t = recruit.getTraining();
        recruit.startTraining(new Training(t.unitClass(), t.barracks(), 20, 20));
        helper.succeedWhen(() -> {
            helper.assertTrue(recruit.getUnitClass().id().equals(UnitClasses.SOLDIER_ID), "Still " + recruit.getUnitClass().id());
            ItemStack held = recruit.getMainHandItem();
            helper.assertTrue(held.is(Items.IRON_SWORD) && held.isEnchanted(), "The trained unit lost the enchanted iron sword: " + held);
            // Now give the trained Soldier a shield — it should be accepted via equipment_bonuses.
            click(player, recruit, new ItemStack(Items.SHIELD));
            helper.assertTrue(recruit.getOffhandItem().is(Items.SHIELD), "The trained Soldier did not accept the shield");
        });
    }

    /** A shield alone is held (and shown) but starts nothing: the kit isn't complete. */
    @GameTest(template = TestArenas.ARENA, batch = "kit_partial")
    public static void shieldAloneWaitsForASword(GameTestHelper helper) {
        barracks(helper, 1);
        UnitEntity recruit = helper.spawn(TdRegistries.UNIT.get(), UNIT_POS);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        click(player, recruit, new ItemStack(Items.SHIELD));
        helper.assertTrue(recruit.getOffhandItem().is(Items.SHIELD), "The Recruit should hold the shield");
        helper.assertFalse(recruit.isTraining(), "A shield alone started training");
        helper.succeed();
    }

    /**
     * A trained Soldier swaps in a better sword and gives its old one back; a netherite sword is refused
     * below level 8; a shield is accepted (equipment_bonus) and gives back whatever was in the offhand.
     */
    @GameTest(template = TestArenas.ARENA, batch = "kit_swap")
    public static void trainedUnitSwapsInABetterWeapon(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        UnitEntity soldier = TestArenas.spawnUnit(helper, UnitClasses.SOLDIER_ID, UNIT_POS);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        // Stone sword has no level gate — accepted immediately.
        click(player, soldier, new ItemStack(Items.STONE_SWORD));
        helper.assertTrue(soldier.getMainHandItem().is(Items.STONE_SWORD), "The Soldier did not take the stone sword");
        helper.assertTrue(player.getInventory().countItem(Items.IRON_SWORD) == 1, "The old iron sword was not returned");

        // Diamond sword requires level 5; unit is level 1 — rejected.
        click(player, soldier, new ItemStack(Items.DIAMOND_SWORD));
        helper.assertTrue(soldier.getMainHandItem().is(Items.STONE_SWORD), "The Soldier took a diamond sword below level 5");
        helper.assertTrue(player.getMainHandItem().is(Items.DIAMOND_SWORD), "The rejected diamond sword disappeared");

        // Netherite sword requires level 8; unit is level 1 — rejected.
        click(player, soldier, new ItemStack(Items.NETHERITE_SWORD));
        helper.assertTrue(soldier.getMainHandItem().is(Items.STONE_SWORD), "The Soldier took a netherite sword below level 8");
        helper.assertTrue(player.getMainHandItem().is(Items.NETHERITE_SWORD), "The rejected netherite sword disappeared");

        // Shield is an equipment_bonus item — accepted in offhand.
        click(player, soldier, new ItemStack(Items.SHIELD));
        helper.assertTrue(soldier.getOffhandItem().is(Items.SHIELD), "The Soldier did not accept the shield");
        helper.succeed();
    }

    /** An Engineer posted at a Turret stays there while a monster stands in its guard area. */
    @GameTest(template = TestArenas.ARENA, timeoutTicks = 140, batch = "kit_engineer_station")
    public static void engineerStaysAtItsTurret(GameTestHelper helper) {
        if (!ModList.get().isLoaded(Compat.CREATE)) {
            helper.succeed();
            return;
        }
        CreateTurretTests.engineerHoldsStation(helper);
    }

    // ---- Helpers ----------------------------------------------------------------------------

    private static void click(Player player, UnitEntity unit, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.interactOn(unit, InteractionHand.MAIN_HAND);
    }

    private static void barracks(GameTestHelper helper, int beds) {
        TestArenas.floor(helper, 21);
        helper.setBlock(BOARD, TdRegistries.BARRACKS.get());
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        for (int i = 0; i < beds; i++) {
            helper.setBlock(new BlockPos(13 + i * 2, 1, 12), bed.setValue(BedBlock.PART, BedPart.FOOT));
            helper.setBlock(new BlockPos(13 + i * 2, 1, 11), bed.setValue(BedBlock.PART, BedPart.HEAD));
        }
    }

}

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
 * sword then a shield makes a Shieldbearer, and trained units can swap in a better weapon. Uses the real
 * right-click path ({@code Player.interactOn}), like a player in game.
 */
@GameTestHolder(TdCore.MOD_ID)
@PrefixGameTestTemplate(false)
public final class KitTrainingGameTests {
    private static final BlockPos BOARD = new BlockPos(10, 1, 10);
    private static final BlockPos UNIT_POS = new BlockPos(10, 1, 13);

    private KitTrainingGameTests() {
    }

    /** Right-click with an enchanted sword, then a shield: the unit holds both and trains as a Shieldbearer. */
    @GameTest(template = TestArenas.ARENA, timeoutTicks = 200, batch = "kit_shieldbearer")
    public static void swordThenShieldTrainsShieldbearer(GameTestHelper helper) {
        barracks(helper, 2);
        UnitEntity recruit = helper.spawn(TdRegistries.UNIT.get(), UNIT_POS);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);

        click(player, recruit, sword);
        helper.assertTrue(recruit.getMainHandItem().is(Items.DIAMOND_SWORD), "The sword is not in the unit's hand");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "The player kept the sword");
        helper.assertTrue(recruit.isTraining() && recruit.getTraining().unitClass().equals(UnitClasses.MILITIA_ID),
                "A sword alone should start Militia training");

        click(player, recruit, new ItemStack(Items.SHIELD));
        helper.assertTrue(recruit.getOffhandItem().is(Items.SHIELD), "The shield is not in the unit's off hand");
        helper.assertTrue(recruit.getTraining().unitClass().equals(TdCore.id("shieldbearer")),
                "Sword and shield should switch to Shieldbearer training, got " + recruit.getTraining().unitClass());

        // Skip most of the training time.
        Training t = recruit.getTraining();
        recruit.startTraining(new Training(t.unitClass(), t.barracks(), 20, 20));
        helper.succeedWhen(() -> {
            helper.assertTrue(recruit.getUnitClass().id().equals(TdCore.id("shieldbearer")), "Still " + recruit.getUnitClass().id());
            ItemStack held = recruit.getMainHandItem();
            helper.assertTrue(held.is(Items.DIAMOND_SWORD) && held.isEnchanted(), "The trained unit lost the player's enchanted sword: " + held);
            helper.assertTrue(recruit.getOffhandItem().is(Items.SHIELD), "The trained unit lost the shield");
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

    /** A trained Militia takes a better sword and gives its old one back. A shield is refused. */
    @GameTest(template = TestArenas.ARENA, batch = "kit_swap")
    public static void trainedUnitSwapsInABetterWeapon(GameTestHelper helper) {
        TestArenas.floor(helper, 21);
        UnitEntity militia = TestArenas.spawnUnit(helper, UnitClasses.MILITIA_ID, UNIT_POS);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        click(player, militia, new ItemStack(Items.NETHERITE_SWORD));
        helper.assertTrue(militia.getMainHandItem().is(Items.NETHERITE_SWORD), "The Militia did not take the netherite sword");
        helper.assertTrue(player.getInventory().countItem(Items.IRON_SWORD) == 1, "The old iron sword was not returned");

        click(player, militia, new ItemStack(Items.SHIELD));
        helper.assertTrue(militia.getOffhandItem().isEmpty(), "A trained Militia took a shield (that would change its class)");
        helper.assertTrue(player.getMainHandItem().is(Items.SHIELD), "The refused shield was used up");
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

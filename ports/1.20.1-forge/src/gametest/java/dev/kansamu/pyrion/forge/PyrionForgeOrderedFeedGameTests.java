package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.ForgingTableBlockEntity;
import dev.kansamu.pyrion.forge.machine.WorkshopMachine;
import dev.kansamu.pyrion.forge.machine.WorkshopMachineMenu;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeOrderedFeedGameTests {
    private static final String BATCH = "pyrion_ordered_forge_feed";

    private static ForgingTableBlockEntity place(GameTestHelper test) {
        BlockPos pos = new BlockPos(1, 1, 1);
        test.setBlock(pos, PyrionForgeMachineRegistries.FORGING_TABLE);
        return (ForgingTableBlockEntity) test.getBlockEntity(pos);
    }

    private static void tick(GameTestHelper test, ForgingTableBlockEntity table, int count) {
        for (int i = 0; i < count; i++) {
            WorkshopMachine.serverTick(test.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
    }

    private static IItemHandler port(ForgingTableBlockEntity table, Direction side) {
        return table.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElseThrow(IllegalStateException::new);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void orderedFeedRollsPlatesAndProtectsOutput(GameTestHelper test) {
        var table = place(test);
        var top = port(table, Direction.UP);
        var bottom = port(table, Direction.DOWN);
        var ingots = new ItemStack(PyrionForgeEquipmentRegistries.PYRION_STEEL_INGOT, 2);
        test.assertTrue(top.insertItem(0, ingots, true).isEmpty() && table.getItem(0).isEmpty(),
                "Simulated plate input rejected or modified inventory");
        test.assertTrue(top.insertItem(0, ingots, false).isEmpty(), "Top rejected ingots");
        test.assertTrue(bottom.extractItem(0, 1, false).isEmpty(), "Bottom stole input");
        tick(test, table, 80);
        test.assertTrue(top.extractItem(2, 2, false).isEmpty(), "Top extracted output");
        var player = test.makeMockPlayer();
        var menu = new WorkshopMachineMenu(0, player.getInventory(), table);
        player.getInventory().setItem(9, new ItemStack(PyrionForgeRegistries.PYRION_STEEL_PLATE.get()));
        menu.quickMoveStack(player, 5);
        var output = bottom.extractItem(2, 64, false);
        test.assertTrue(output.is(PyrionForgeRegistries.PYRION_STEEL_PLATE.get())
                && output.getCount() == 2, "Shift-click merged into output or rolling failed");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void orderedFeedAcceptsSecondaryFirstAndRejectsMixedPlans(GameTestHelper test) {
        var table = place(test);
        var side = port(table, Direction.WEST);
        var sand = new ItemStack(PyrionForgeContentCoverageRegistries.CHIME_SAND.get());
        test.assertTrue(side.insertItem(1, sand, false).isEmpty(), "Sand must be accepted before crystal");
        var ingot = new ItemStack(PyrionForgeEquipmentRegistries.PYRION_STEEL_INGOT);
        test.assertFalse(side.insertItem(0, ingot, false).isEmpty(), "Mixed unrelated recipes");
        var player = test.makeMockPlayer();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PyrionForgeRegistries.PYRION_CRYSTAL.get()));
        test.assertTrue(table.insertFromPlayer(player) && player.getMainHandItem().isEmpty(),
                "Hand feed did not complete the pair");
        test.assertTrue(table.duration() == 100 && table.activePyrionCost() == 250, "Wrong inlay plan");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void orderedFeedSwitchingPlansRestartsWork(GameTestHelper test) {
        var table = place(test);
        var top = port(table, Direction.UP);
        top.insertItem(0, new ItemStack(PyrionForgeEquipmentRegistries.PYRION_STEEL_INGOT, 2), false);
        tick(test, table, 40);
        test.assertTrue(table.progress() == 40, "Rolling did not start");
        var player = test.makeMockPlayer();
        var menu = new WorkshopMachineMenu(0, player.getInventory(), table);
        test.assertFalse(menu.quickMoveStack(player, 0).isEmpty(), "Could not take back ingots");
        top.insertItem(0, new ItemStack(PyrionForgeRegistries.IRON_PLATE.get()), false);
        top.insertItem(1, new ItemStack(PyrionForgeRegistries.PYRION_STEEL_PLATE.get()), false);
        tick(test, table, 1);
        test.assertTrue(table.progress() == 1 && table.activeRecipeId() == null,
                "Legacy job inherited rolling progress");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void orderedFeedBucketPowersThreeMaterialSpring(GameTestHelper test) {
        var table = place(test);
        var player = test.makeMockPlayer();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PyrionForgeFluidRegistries.PYRION_BUCKET.get()));
        test.assertTrue(table.insertFromPlayer(player) && player.getMainHandItem().is(Items.BUCKET)
                && table.fluidAmount() == 1000, "Pyrion bucket did not fill the forge");
        var top = port(table, Direction.UP);
        test.assertTrue(top.insertItem(3, new ItemStack(PyrionForgeRegistries.RING_IRON_INGOT.get()), false)
                .isEmpty(), "Rejected shared third ingredient");
        test.assertTrue(top.insertItem(1, new ItemStack(PyrionForgeContentCoverageRegistries.CHIME_SAND.get()), false)
                .isEmpty(), "Rejected sand");
        test.assertTrue(top.insertItem(0, new ItemStack(PyrionForgeExtendedRegistries.FRUIT_HUSK.get()), false)
                .isEmpty(), "Rejected husk");
        tick(test, table, 90);
        var springs = port(table, Direction.DOWN).extractItem(2, 64, false);
        test.assertTrue(springs.is(PyrionForgeRegistries.RING_SPRING.get()) && springs.getCount() == 2
                && table.fluidAmount() == 750 && table.getItem(3).isEmpty(), "Wrong spring batch");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void orderedFeedRestoresFourMaterialsAndChargesOnce(GameTestHelper test) {
        var table = place(test);
        var oldSave = table.saveWithoutMetadata();
        oldSave.getCompound("Inventory").putInt("Size", 3);
        table.load(oldSave);
        var side = port(table, Direction.EAST);
        test.assertTrue(side.getSlots() == 5, "Old save removed extra inputs");
        var player = test.makeMockPlayer();
        var menu = new WorkshopMachineMenu(0, player.getInventory(), table);
        player.getInventory().setItem(9, new ItemStack(PyrionForgeRegistries.LOOM_SILK.get()));
        test.assertFalse(menu.quickMoveStack(player, 5).isEmpty(), "Shift-click failed to feed slot four");
        test.assertTrue(side.insertItem(3, new ItemStack(PyrionForgeRegistries.RING_IRON_INGOT.get(), 2),
                false).isEmpty(), "Third material rejected");
        test.assertTrue(side.insertItem(1, new ItemStack(PyrionForgeRegistries.RING_BLOOM_ITEM.get()),
                false).isEmpty(), "Second material rejected");
        test.assertTrue(side.insertItem(0, new ItemStack(PyrionForgeExtendedRegistries.CLAY_SHELL.get()),
                false).isEmpty(), "First material rejected");
        tick(test, table, 1);
        test.assertTrue(table.progress() == 0 && table.duration() == 120, "Dry forge started or plan missing");
        var fluid = table.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).orElseThrow(IllegalStateException::new);
        fluid.fill(new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), 500), IFluidHandler.FluidAction.EXECUTE);
        tick(test, table, 23);
        table.load(table.saveWithoutMetadata());
        test.assertTrue(table.progress() == 23 && table.getItem(4).is(PyrionForgeRegistries.LOOM_SILK.get()),
                "Save lost work or silk");
        tick(test, table, 97);
        test.assertTrue(table.fluidAmount() == 250 && table.completedBatches() == 1,
                "Wrong fluid or batch count");
        test.assertTrue(table.getItem(0).isEmpty() && table.getItem(1).isEmpty()
                && table.getItem(3).getCount() == 1 && table.getItem(4).isEmpty(), "Wrong ingredient counts");
        test.assertTrue(port(table, Direction.DOWN).extractItem(2, 1, false)
                .is(PyrionForgeEquipmentRegistries.FIELD_FLASK), "Missing field flask");
        test.succeed();
    }
}

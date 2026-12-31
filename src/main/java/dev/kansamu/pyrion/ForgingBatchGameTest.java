package dev.kansamu.pyrion;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ForgingBatchGameTest {
    private static final int OUT = ForgingTable.OUTPUT;

    private static ForgingTable place(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        var root = test.absolutePos(pos);
        var block = Pyrion.FORGING_TABLE.get();
        var state = block.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        return (ForgingTable) level.getBlockEntity(root);
    }

    private static ForgingTable powered(GameTestHelper test) {
        var table = place(test, new BlockPos(2, 2, 2));
        DriveGameTest.crank(test.getLevel(), table.getBlockPos().west(2));
        return table;
    }

    private static void run(ForgingTable table, int ticks) {
        for (int i = 0; i < ticks; i++) {
            ForgingTable.tick(table.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
    }

    private static void reload(ForgingTable table) {
        var registry = table.getLevel().registryAccess();
        table.loadWithComponents(table.saveWithoutMetadata(registry), registry);
    }

    @GameTest(template = "kiln_test")
    public static void forgeOrderCountsRunsAndRestarts(GameTestHelper test) {
        var table = powered(test);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(table.getBlockPos().north(2).getBottomCenter());
        var menu = new ForgingMenu(1, player.getInventory(), table.inventory, table.data);
        reload(table);
        test.assertTrue(menu.reading(ForgingTable.LIMIT) == 0 && !menu.clickMenuButton(player, 2)
                && !menu.clickMenuButton(player, -1), "Bad preset or legacy default");
        table.inventory.setItem(0, new ItemStack(SteelGear.INGOT.get(), 48));
        for (int target : new int[]{1, 1, 4, 16}) {
            int before = table.inventory.getItem(0).getCount();
            test.assertTrue(menu.clickMenuButton(player, target) && menu.reading(ForgingTable.COMPLETED) == 0,
                    "Failed to start " + target);
            run(table, 80 * target);
            reload(table);
            run(table, 100);
            test.assertTrue(menu.reading(ForgingTable.LIMIT) == target && menu.reading(ForgingTable.COMPLETED) == target
                    && menu.reading(4) == 8 && !table.working() && table.progress == 0
                    && table.inventory.getItem(0).getCount() == before - 2 * target
                    && table.automation.extractItem(OUT, 64, true).getCount() == 2 * target
                    && table.automation.extractItem(OUT, 64, false).getCount() == 2 * target,
                    "Overrun or item count used as batch count");
            run(table, 100);
            test.assertTrue(table.inventory.getItem(OUT).isEmpty()
                    && !table.automation.insertItem(0, new ItemStack(SteelGear.INGOT.get()), false).isEmpty(),
                    "Collection restarted a finished order");
        }
        test.assertTrue(menu.clickMenuButton(player, 0), "Cannot select unlimited");
        run(table, 160);
        test.assertTrue(table.automation.extractItem(OUT, 64, false).getCount() == 4 && table.inventory.isEmpty(),
                "Continuous forging lost the last two runs");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void forgeOrderWaitsForSupplyAndSpace(GameTestHelper test) {
        var table = powered(test);
        table.data.set(ForgingTable.LIMIT, 4);
        table.inventory.setItem(0, new ItemStack(Pyrion.CRYSTAL.get(), 5));
        table.inventory.setItem(1, new ItemStack(WorkshopMaterials.SAND.get(), 5));
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 499), FluidAction.EXECUTE);
        run(table, 150);
        test.assertTrue(table.data.get(4) == 3 && table.data.get(ForgingTable.COMPLETED) == 1
                && table.data.get(0) == 249 && table.automation.extractItem(OUT, 64, false).getCount() == 1,
                "Short fluid paid for a second run");
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 751), FluidAction.EXECUTE);
        run(table, 15);
        int work = table.progress;
        var crystal = table.inventory.removeItem(0, 4);
        run(table, 100);
        reload(table);
        run(table, 5);
        test.assertTrue(work > 0 && table.progress == work && table.data.get(4) == 1, "Missing material lost work");
        table.inventory.setItem(0, crystal);
        table.inventory.setItem(OUT, new ItemStack(Items.DIRT, 64));
        reload(table);
        reload(table);
        run(table, 100);
        test.assertTrue(table.data.get(4) == 2 && table.progress == work && table.data.get(0) == 1000
                && table.data.get(ForgingTable.COMPLETED) == 1, "Blocked order settled during reload");
        table.automation.extractItem(OUT, 64, false);
        run(table, 400);
        test.assertTrue(table.data.get(ForgingTable.COMPLETED) == 4 && table.data.get(0) == 250
                && table.inventory.getItem(0).getCount() == 1 && table.inventory.getItem(1).getCount() == 1
                && table.automation.extractItem(OUT, 64, false).getCount() == 3, "Wrong balance after resuming");
        test.succeed();
    }

    private static void offer(GameTestHelper test, ForgingTable table, IItemHandler feed, ItemStack stack) {
        var registry = test.getLevel().registryAccess();
        var before = table.saveWithoutMetadata(registry);
        test.assertTrue(ItemHandlerHelper.insertItemStacked(feed, stack, true).isEmpty()
                && before.equals(table.saveWithoutMetadata(registry)), "Simulation mutated or refused " + stack);
        test.assertTrue(ItemHandlerHelper.insertItemStacked(feed, stack, false).isEmpty(), "Rejected " + stack);
    }

    @GameTest(template = "kiln_test")
    public static void forgeOrderSharedIngredientRouting(GameTestHelper test) {
        var table = powered(test);
        var root = table.getBlockPos();
        var items = Capabilities.ItemHandler.BLOCK;
        var feed = test.getLevel().getCapability(items, root.east().above(), Direction.UP);
        var take = test.getLevel().getCapability(items, root.above(), Direction.NORTH);
        var plate = Pyrion.STEEL_PLATE.get();
        var resin = Pyrion.RING_RESIN.get();
        var pearl = Pyrion.TIDE_PEARL.get();
        var garden = BuiltInRegistries.ITEM.get(Pyrion.id("breath_garden"));
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 2000), FluidAction.EXECUTE);
        table.data.set(ForgingTable.LIMIT, 4);
        for (var first : java.util.List.of(plate, resin, pearl)) {
            offer(test, table, feed, new ItemStack(first));
            if (first != plate) offer(test, table, feed, new ItemStack(plate));
            if (first != resin) offer(test, table, feed, new ItemStack(resin));
            if (first != pearl) offer(test, table, feed, new ItemStack(pearl));
            run(table, 100);
            test.assertTrue(table.progress == 0 && take.getStackInSlot(OUT).isEmpty(), "One plate started a garden");
            offer(test, table, feed, new ItemStack(plate));
            run(table, 100);
            test.assertTrue(take.extractItem(OUT, 64, false).is(garden) && table.inventory.isEmpty(), "Missing garden");
        }
        offer(test, table, feed, new ItemStack(resin));
        offer(test, table, feed, new ItemStack(Pyrion.RING_INGOT.get(), 2));
        offer(test, table, feed, new ItemStack(Pyrion.FOCUS.get(), 2));
        offer(test, table, feed, new ItemStack(plate, 4));
        run(table, 250);
        test.assertTrue(take.extractItem(OUT, 64, false).is(Pyrion.DRIVE_CORE.get()) && table.inventory.isEmpty()
                && table.data.get(0) == 250 && table.data.get(4) == 8, "Garden recipe broke reverse core feed");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void forgeOrderCreatePorts(GameTestHelper test) {
        if (Pyrion.withCreate()) CreatePorts.check(test, powered(test));
        test.succeed();
    }

    // Keep Create types out of the class loaded by a standalone GameTest server.
    private static final class CreatePorts {
        static void check(GameTestHelper test, ForgingTable table) {
            var level = test.getLevel();
            var root = table.getBlockPos();
            var input = root.east().above();
            var feed = ArmInteractionPoint.create(level, input, level.getBlockState(input));
            var take = ArmInteractionPoint.create(level, root, level.getBlockState(root));
            test.assertTrue(feed != null && take != null, "Missing Create forge points");
            table.data.set(ForgingTable.LIMIT, 1);
            table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 500), FluidAction.EXECUTE);
            for (var item : java.util.List.of(Pyrion.TIDE_PEARL.get(), Pyrion.STEEL_PLATE.get(),
                    Pyrion.STEEL_PLATE.get(), Pyrion.RING_RESIN.get())) {
                var stack = new ItemStack(item);
                int count = table.inventory.countItem(item);
                test.assertTrue(feed.insert(null, stack, true).isEmpty() && table.inventory.countItem(item) == count
                        && feed.insert(null, stack, false).isEmpty(), "Create rejected " + stack);
            }
            run(table, 120);
            var garden = BuiltInRegistries.ITEM.get(Pyrion.id("breath_garden"));
            test.assertTrue(feed.extract(null, OUT, 64, false).isEmpty()
                    && take.extract(null, OUT, 64, true).is(garden) && take.extract(null, OUT, 64, false).is(garden)
                    && take.extract(null, OUT, 64, false).isEmpty() && table.data.get(0) == 250
                    && !feed.insert(null, new ItemStack(Pyrion.STEEL_PLATE.get()), true).isEmpty(),
                    "Create extraction or stop failed");
        }
    }

    @GameTest(template = "root_walk_test")
    public static void gardenLineSurvivesShortagesAndReload(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(5, 2, 5));
        var furnaceBlock = Pyrion.STEEL_FURNACE.get();
        var state = furnaceBlock.defaultBlockState().setValue(SteelFurnaceBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(pos, state);
        furnaceBlock.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        var furnace = (SteelFurnace) level.getBlockEntity(pos);
        DriveGameTest.crank(level, pos.west(2));
        var table = place(test, new BlockPos(10, 2, 12));
        DriveGameTest.crank(level, table.getBlockPos().west(2));
        var tankPos = pos.south(7);
        level.setBlockAndUpdate(tankPos, Pyrion.TANK.get().defaultBlockState());
        var tank = (Tank) level.getBlockEntity(tankPos);
        tank.toggleReserve();
        var storage = tank.port();
        storage.fill(new FluidStack(Pyrion.SOURCE.get(), 8000), FluidAction.EXECUTE);
        int n = 16;
        furnace.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT, n * 2));
        furnace.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL, n * 2));
        test.assertTrue(furnace.inlet().fill(storage.drain(4000, FluidAction.EXECUTE), FluidAction.EXECUTE) == 4000,
                "Furnace rejected fuel");
        for (int i = 0; i < n * 2 * SteelFurnace.TICKS; i++) {
            SteelFurnace.tick(level, pos, furnace.getBlockState(), furnace);
        }
        var ingots = furnace.inventory.removeItem(SteelFurnace.OUTPUT, 64);
        test.assertTrue(ingots.is(SteelGear.INGOT.get()) && ingots.getCount() == n * 2 && furnace.inventory.isEmpty()
                && furnace.inlet().getFluidInTank(0).isEmpty(), "Steel stage did not balance");
        table.data.set(ForgingTable.LIMIT, n);
        offer(test, table, table.automation, ingots);
        run(table, 80 * n);
        var plates = table.automation.extractItem(OUT, 64, false);
        test.assertTrue(plates.is(Pyrion.STEEL_PLATE.get()) && plates.getCount() == n * 2, "Lost plates");
        table.data.set(ForgingTable.LIMIT, n);
        offer(test, table, table.automation, new ItemStack(Pyrion.TIDE_PEARL.get(), n - 1));
        offer(test, table, table.automation, plates);
        offer(test, table, table.automation, new ItemStack(Pyrion.RING_RESIN.get(), n));
        table.inlet.fill(storage.drain(2000, FluidAction.EXECUTE), FluidAction.EXECUTE);
        run(table, 850);
        reload(table);
        test.assertTrue(table.data.get(ForgingTable.COMPLETED) == 8 && table.data.get(0) == 0, "First tankful");
        table.inlet.fill(storage.drain(2000, FluidAction.EXECUTE), FluidAction.EXECUTE);
        run(table, 450);
        test.assertTrue(table.data.get(ForgingTable.COMPLETED) == 12 && tank.stored().getAmount() == 1000
                && storage.drain(1, FluidAction.SIMULATE).isEmpty(), "Reserve was not protected");
        storage.fill(new FluidStack(Pyrion.SOURCE.get(), 1000), FluidAction.EXECUTE);
        table.inlet.fill(storage.drain(1000, FluidAction.EXECUTE), FluidAction.EXECUTE);
        run(table, 150);
        reload(table);
        run(table, 200);
        test.assertTrue(table.data.get(ForgingTable.COMPLETED) == 15 && table.data.get(0) == 250, "Missing pearl");
        offer(test, table, table.automation, new ItemStack(Pyrion.TIDE_PEARL.get()));
        run(table, 100);
        reload(table);
        var result = table.automation.extractItem(OUT, 64, false);
        test.assertTrue(result.is(Pyrion.BREATH_GARDEN.get().asItem()) && result.getCount() == n
                && table.inventory.isEmpty() && table.data.get(ForgingTable.COMPLETED) == n
                && table.data.get(0) == 0 && tank.stored().getAmount() == 1000, "Final batch imbalance");
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 320)
    public static void forgeOrderHopperLine(GameTestHelper test) {
        var table = place(test, new BlockPos(10, 4, 12));
        var root = table.getBlockPos();
        var level = test.getLevel();
        var hopper = Blocks.HOPPER.defaultBlockState();
        var feed = root.east().above().north();
        level.setBlockAndUpdate(feed, hopper.setValue(HopperBlock.FACING, Direction.SOUTH));
        level.setBlockAndUpdate(root.below(), hopper);
        var source = (Container) level.getBlockEntity(feed);
        var sink = (Container) level.getBlockEntity(root.below());
        table.data.set(ForgingTable.LIMIT, 1);
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 500), FluidAction.EXECUTE);
        source.setItem(0, new ItemStack(Pyrion.TIDE_PEARL.get(), 2));
        source.setItem(1, new ItemStack(Pyrion.RING_RESIN.get(), 2));
        source.setItem(2, new ItemStack(Pyrion.STEEL_PLATE.get(), 4));
        if (Pyrion.withCreate()) CreateSteelLine.connect(level, root);
        else DriveGameTest.holdCrank(test, root.west(2));
        test.runAfterDelay(290, () -> {
            var garden = BuiltInRegistries.ITEM.get(Pyrion.id("breath_garden"));
            test.assertTrue(source.isEmpty() && sink.countItem(garden) == 1 && table.data.get(0) == 250
                    && table.inventory.countItem(Pyrion.STEEL_PLATE.get()) == 2 && table.data.get(4) == 8,
                    "Hoppers failed to deliver and extract exactly one order");
            test.succeed();
        });
    }
}

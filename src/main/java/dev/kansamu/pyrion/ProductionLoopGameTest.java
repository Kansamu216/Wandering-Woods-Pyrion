package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ProductionLoopGameTest {
    private static final int OUT = ForgingTable.OUTPUT;

    @GameTest(template = "root_walk_test", timeoutTicks = 900)
    public static void fourCrystalsSupplyTwoFocusBatches(GameTestHelper test) {
        var level = test.getLevel();
        var core = test.absolutePos(new BlockPos(5, 2, 7));
        var kilnBlock = Pyrion.CORE.get();
        var kilnState = kilnBlock.defaultBlockState().setValue(KilnBlock.CELL, KilnBlock.CORE)
                .setValue(KilnBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(core, kilnState);
        kilnBlock.setPlacedBy(level, core, kilnState, null, ItemStack.EMPTY);
        var kiln = (Kiln) level.getBlockEntity(core);

        // The tank separates the kiln outlet from the pipe network. Only the forge can initiate a pull.
        var buffer = core.east(2);
        var rear = buffer.east(3);
        var root = rear.north(2);
        var block = Pyrion.FORGING_TABLE.get();
        var state = block.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        block.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var table = (ForgingTable) level.getBlockEntity(root);
        level.setBlockAndUpdate(buffer, Pyrion.TANK.get().defaultBlockState());
        for (int i = 1; i <= 3; i++) level.setBlockAndUpdate(buffer.east(i), Pyrion.PIPE.get().defaultBlockState());

        var items = Capabilities.ItemHandler.BLOCK;
        var hatch = level.getCapability(items, core.above(2), Direction.UP);
        var feed = level.getCapability(items, root.east().above(), Direction.UP);
        var product = level.getCapability(items, root.above(), Direction.NORTH);
        var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, buffer, Direction.EAST);
        test.assertTrue(kiln != null && table != null && tank != null && hatch != null && feed != null && product != null,
                "Missing controller or sided production port");
        var line = new Line(test, kiln, tank, table, feed, product);
        line.check("empty line", 0, 0, 0, 0, 0);
        insert(test, hatch, 0, new ItemStack(Pyrion.CRYSTAL.get(), 4));
        insert(test, hatch, 1, new ItemStack(Items.COAL, 2));
        insert(test, feed, 0, new ItemStack(Pyrion.TIDE_PEARL.get(), 2));
        insert(test, feed, 1, new ItemStack(Pyrion.WIND_FLOSS.get(), 2));
        insert(test, feed, 2, new ItemStack(Pyrion.FROST_RESIN.get(), 2));

        var shaft = root.west(2);
        level.setBlockAndUpdate(shaft, Pyrion.CRANK.get().defaultBlockState());
        var crank = (DriveUnit) level.getBlockEntity(shaft);
        test.assertTrue(crank != null, "Missing forge crank");
        for (int tick = 380; tick <= 840; tick += 5) {
            if (tick <= 455 || tick >= 500) test.runAfterDelay(tick, () -> crank.turn(false));
        }

        test.runAfterDelay(410, () -> {
            line.checkFuel();
            line.check("missing sulfur", 1000, 0, 2, 0, 0);
            var pipe = level.getCapability(Capabilities.FluidHandler.BLOCK, rear, Direction.NORTH);
            test.assertTrue(pipe != null, "No pull port behind the forge");
            var preview = pipe.drain(500, SIMULATE);
            test.assertTrue(Tank.isPyrion(preview) && preview.getAmount() == 500, "Pipe did not offer a full batch");
            line.check("simulated drain", 1000, 0, 2, 0, 0);
            level.removeBlock(rear.west(), false);
            insert(test, feed, 3, new ItemStack(HorizonMaterials.SULFUR.get()));
        });
        test.runAfterDelay(435, () -> {
            line.check("broken supply pipe", 1000, 0, 2, 1, 0);
            test.assertTrue(table.data.get(1) == 0 && table.data.get(3) == 500 && crank.crankDirection() != 0,
                    "Expected a powered forge waiting for the disconnected supply");
            level.setBlockAndUpdate(rear.west(), Pyrion.PIPE.get().defaultBlockState());
        });

        // Let the crank expire and any released hammer land before comparing saved work.
        int[] pausedWork = new int[1];
        test.runAfterDelay(480, () -> {
            int work = table.data.get(1);
            test.assertTrue(crank.crankDirection() == 0 && work > 0 && work < 140 && table.data.get(3) == 500, "Expected a partial tidal focus batch");
            line.check("stopped", 500, 500, 2, 1, 0);
            pausedWork[0] = work;
            var registry = level.registryAccess();
            table.loadWithComponents(table.saveWithoutMetadata(registry), registry);
        });
        test.runAfterDelay(492, () -> {
            line.check("restored without power", 500, 500, 2, 1, 0);
            test.assertTrue(table.data.get(1) == pausedWork[0], "Paused work changed across the NBT round trip");
        });
        test.runAfterDelay(650, () -> {
            line.check("first settlement", 500, 0, 1, 0, 2);
            line.takePair();
        });
        test.runAfterDelay(675, () -> {
            line.check("second batch missing sulfur", 500, 0, 1, 0, 0);
            test.assertTrue(table.data.get(1) == 0, "Incomplete second batch accrued work");
            insert(test, feed, 3, new ItemStack(HorizonMaterials.SULFUR.get()));
        });
        test.runAfterDelay(825, () -> {
            line.check("second settlement", 0, 0, 0, 0, 2);
            line.takePair();
        });
        test.runAfterDelay(845, () -> {
            line.checkFuel();
            line.check("idle after both batches", 0, 0, 0, 0, 0);
            test.assertTrue(table.inventory.isEmpty() && table.data.get(1) == 0, "Residual forge inventory or work");
            test.succeed();
        });
    }

    private static void insert(GameTestHelper test, IItemHandler port, int slot, ItemStack stack) {
        test.assertTrue(port.getStackInSlot(slot).isEmpty() && port.insertItem(slot, stack.copy(), true).isEmpty()
                && port.getStackInSlot(slot).isEmpty(), "Simulation rejected or inserted " + stack);
        test.assertTrue(port.insertItem(slot, stack.copy(), false).isEmpty()
                && ItemStack.matches(port.getStackInSlot(slot), stack), "Wrong delivery for " + stack);
    }

    private record Line(GameTestHelper test, Kiln kiln, IFluidHandler tank, ForgingTable table,
                        IItemHandler feed, IItemHandler product) {
        void checkFuel() {
            test.assertTrue(kiln.getItem(0).isEmpty() && ItemStack.matches(kiln.getItem(1), new ItemStack(Items.COAL))
                    && kiln.menuValue(0) == 0, "Expected four crystals and one coal spent");
        }

        void check(String stage, int buffered, int stored, int sets, int sulfur, int output) {
            var fluid = tank.getFluidInTank(0);
            test.assertTrue(kiln.menuValue(2) == 0 && fluid.getAmount() == buffered
                    && (buffered == 0 || Tank.isPyrion(fluid)) && table.data.get(0) == stored,
                    stage + " mB kiln/tank/forge " + kiln.menuValue(2) + "/" + fluid.getAmount() + "/" + table.data.get(0));
            test.assertTrue(feed.getStackInSlot(0).getCount() == sets && feed.getStackInSlot(1).getCount() == sets
                    && feed.getStackInSlot(2).getCount() == sets && feed.getStackInSlot(3).getCount() == sulfur
                    && product.getStackInSlot(OUT).getCount() == output, stage + " changed material or output counts");
        }

        void takePair() {
            var expected = new ItemStack(Pyrion.FOCUS.get(), 2);
            test.assertTrue(ItemStack.matches(product.extractItem(OUT, 64, true), expected)
                    && ItemStack.matches(product.getStackInSlot(OUT), expected), "Simulated pickup changed the focus pair");
            test.assertTrue(ItemStack.matches(product.extractItem(OUT, 64, false), expected)
                    && product.extractItem(OUT, 64, false).isEmpty(), "Missing or duplicated focus pair");
        }
    }
}

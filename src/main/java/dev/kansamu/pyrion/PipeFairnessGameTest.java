package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class PipeFairnessGameTest {
    private static final BlockPos CENTER = new BlockPos(6, 3, 6);

    private static FluidStack fuel(int amount) {
        return new FluidStack(Pyrion.SOURCE.get(), amount);
    }

    private static SteelFurnace furnace(GameTestHelper test, BlockPos source, Direction front, int initial) {
        var root = source.relative(front.getCounterClockWise(), 2).relative(front);
        var block = Pyrion.STEEL_FURNACE.get();
        var state = block.defaultBlockState().setValue(SteelFurnaceBlock.FACING, front);
        test.setBlock(root, state);
        block.setPlacedBy(test.getLevel(), test.absolutePos(root), state, null, ItemStack.EMPTY);
        var furnace = (SteelFurnace) test.getBlockEntity(root);
        furnace.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT, 4));
        furnace.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL, 4));
        if (initial > 0) test.assertTrue(furnace.inlet().fill(fuel(initial), FluidAction.EXECUTE) == initial,
                "Could not prime furnace");
        return furnace;
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 300)
    public static void pushAlternatesWithPersistentRemainder(GameTestHelper test) {
        var left = furnace(test, CENTER, Direction.NORTH, 25);
        var right = furnace(test, CENTER, Direction.SOUTH, 0);
        test.setBlock(CENTER, Pyrion.PIPE.get());
        var level = test.getLevel();
        var pipe = level.getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(CENTER), Direction.UP);
        DriveGameTest.holdCrank(test, left.getBlockPos().west(2));
        DriveGameTest.holdCrank(test, right.getBlockPos().east(2));
        var dose = fuel(SteelFurnace.FLUID_COST);
        test.assertTrue(pipe != null && pipe.fill(dose, FluidAction.EXECUTE) == 125
                && left.data.get(1) == 150 && right.data.get(1) == 0, "Initial partial dose lost priority");
        test.runAfterDelay(130, () -> {
            test.assertTrue(left.inventory.countItem(SteelGear.INGOT.get()) == 1 && left.data.get(1) == 25,
                    "First smelt did not leave 25 mB");
            var saved = left.saveWithoutMetadata(level.registryAccess());
            left.loadWithComponents(saved, level.registryAccess());
            test.assertTrue(pipe.fill(dose, FluidAction.SIMULATE) == 125 && left.data.get(1) == 25
                    && right.data.get(1) == 0, "Preview spent a turn");
            test.assertTrue(pipe.fill(dose, FluidAction.EXECUTE) == 125 && left.data.get(1) == 25
                    && right.data.get(1) == 125, "The remainder monopolized the next batch");
        });
        test.runAfterDelay(260, () -> {
            test.assertTrue(left.inventory.countItem(SteelGear.INGOT.get()) == 1
                    && right.inventory.countItem(SteelGear.INGOT.get()) == 1
                    && left.data.get(1) == 25 && right.data.get(1) == 0, "Expected two ingots and 25 mB");
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test")
    public static void directPullRespectsBothPartialDoses(GameTestHelper test) {
        checkThreeInlets(test, false);
    }

    @GameTest(template = "root_walk_test")
    public static void pipePullRespectsBothPartialDoses(GameTestHelper test) {
        checkThreeInlets(test, true);
    }

    private static void checkThreeInlets(GameTestHelper test, boolean piped) {
        var requester = furnace(test, CENTER, Direction.NORTH, 0);
        var first = furnace(test, CENTER, Direction.SOUTH, 75);
        var second = furnace(test, CENTER.south(3), Direction.NORTH, 50);
        for (int i = 1; i <= 3; i++) test.setBlock(CENTER.south(i), Pyrion.PIPE.get());
        if (piped) test.setBlock(CENTER, Pyrion.PIPE.get());
        var source = piped ? CENTER.above() : CENTER;
        test.setBlock(source, Pyrion.TANK.get());
        var tank = (Tank) test.getBlockEntity(source);
        tank.toggleReserve();
        test.assertTrue(tank.port().fill(fuel(1125), FluidAction.EXECUTE) == 1125
                && tank.port().drain(1125, FluidAction.SIMULATE).getAmount() == 125, "Wrong surplus");
        var level = test.getLevel();
        if (piped) {
            var pipe = level.getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(CENTER), Direction.WEST);
            ((PyrionPipe) pipe).supplyFurnace(requester);
        } else {
            PyrionPipe.supplyFromTank(level, tank, requester);
        }
        test.assertTrue(first.data.get(1) == 125 && second.data.get(1) == 125 && requester.data.get(1) == 0,
                "The first poll skipped a partially funded furnace");
        test.assertTrue(tank.stored().getAmount() == 1000 && tank.port().drain(1, FluidAction.EXECUTE).isEmpty(),
                "Shared pull spent the reserve");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void retiredCellCannotRejoinLiveCache(GameTestHelper test) {
        var base = new BlockPos(2, 2, 2);
        test.setBlock(base, Pyrion.TANK.get());
        test.setBlock(base.above(), Pyrion.TANK.get());
        var bottom = (Tank) test.getBlockEntity(base);
        var old = (Tank) test.getBlockEntity(base.above());
        bottom.toggleReserve();
        test.assertTrue(bottom.port().fill(fuel(Tank.UNIT), FluidAction.EXECUTE) == Tank.UNIT
                && old.stored().isEmpty(), "Expected a full base and empty top");
        test.setBlock(base.above(), Blocks.AIR);
        test.setBlock(base.above(), Pyrion.TANK.get());
        var fresh = (Tank) test.getBlockEntity(base.above());
        old.fillRatio();
        test.assertTrue(old.port().getTankCapacity(0) == 0 && bottom.port().fill(fuel(125), FluidAction.EXECUTE) == 125
                && old.stored().isEmpty() && fresh.stored().getAmount() == 125
                && bottom.stored().getAmount() == Tank.UNIT, "Fill went to a retired tank");
        test.assertTrue(fresh.port().drain(Integer.MAX_VALUE, FluidAction.EXECUTE).getAmount() == 7125
                && bottom.stored().getAmount() == 1000 && fresh.stored().isEmpty(), "Reserve or stock changed");
        test.succeed();
    }
}

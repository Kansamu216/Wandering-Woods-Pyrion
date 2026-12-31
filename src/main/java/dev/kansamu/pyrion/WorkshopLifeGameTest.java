package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopLifeGameTest {
    private static void runKiln(Kiln kiln, int ticks) {
        for (int i = 0; i < ticks; i++) {
            Kiln.tick(kiln.getLevel(), kiln.getBlockPos(), kiln.getBlockState(), kiln);
        }
    }

    @GameTest(template = "root_walk_test")
    public static void secondCrystalResumesAfterTankFillsMidBatch(GameTestHelper test) {
        var level = test.getLevel();
        var core = test.absolutePos(new BlockPos(5, 2, 5));
        var block = Pyrion.CORE.get();
        var state = block.defaultBlockState().setValue(KilnBlock.CELL, KilnBlock.CORE)
                .setValue(KilnBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(core, state);
        block.setPlacedBy(level, core, state, null, ItemStack.EMPTY);
        var kiln = (Kiln) level.getBlockEntity(core);
        level.setBlockAndUpdate(core.east(2), Pyrion.TANK.get().defaultBlockState());
        var tank = ((Tank) level.getBlockEntity(core.east(2))).port();
        kiln.setItem(0, new ItemStack(Pyrion.CRYSTAL.get(), 2));
        kiln.setItem(1, new ItemStack(Items.COAL, 2));

        runKiln(kiln, Kiln.DURATION);
        test.assertTrue(kiln.getItem(0).getCount() == 1 && kiln.getItem(1).getCount() == 1
                && kiln.menuValue(2) == 250 && tank.getFluidInTank(0).isEmpty(),
                "First crystal must yield 250 mB in the kiln before transfer");

        // The first transfer and the next batch's first step share a tick.
        int halfway = Kiln.DURATION / 2;
        runKiln(kiln, halfway);
        test.assertTrue(tank.getFluidInTank(0).getAmount() == 250 && kiln.menuValue(2) == 0
                && kiln.menuValue(0) == halfway, "First transfer interrupted the second batch");

        int topUp = tank.getTankCapacity(0) - 250;
        test.assertTrue(topUp > 0 && tank.fill(new FluidStack(Pyrion.SOURCE.get(), topUp), EXECUTE) == topUp,
                "Could not fill the shared tank during the second batch");
        runKiln(kiln, Kiln.DURATION);
        test.assertTrue(kiln.menuValue(0) == halfway && kiln.menuValue(2) == 0
                && kiln.getItem(0).is(Pyrion.CRYSTAL.get()) && kiln.getItem(0).getCount() == 1
                && kiln.getItem(1).getCount() == 1 && tank.getFluidInTank(0).getAmount() == topUp + 250,
                "Full tank changed progress, stock or output during the pause");

        test.assertTrue(tank.drain(topUp, EXECUTE).getAmount() == topUp, "Could not withdraw the top-up");
        runKiln(kiln, Kiln.DURATION - halfway - 1);
        test.assertTrue(kiln.menuValue(0) == Kiln.DURATION - 1 && kiln.getItem(0).getCount() == 1
                && kiln.menuValue(2) == 0 && tank.getFluidInTank(0).getAmount() == 250,
                "Second batch restarted or settled early");
        runKiln(kiln, 2);
        test.assertTrue(kiln.getItem(0).isEmpty() && kiln.menuValue(2) == 0
                && tank.getFluidInTank(0).getAmount() == 500, "Two crystals must deliver exactly 500 mB");
        runKiln(kiln, Kiln.DURATION);
        test.assertTrue(kiln.menuValue(0) == 0 && kiln.menuValue(2) == 0
                && kiln.getItem(1).is(Items.COAL) && kiln.getItem(1).getCount() == 1
                && tank.getFluidInTank(0).getAmount() == 500, "Empty kiln spent reserve coal or produced extra fluid");
        test.succeed();
    }
}

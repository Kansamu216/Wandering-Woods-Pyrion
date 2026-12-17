package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class TankReloadSurvey {

    @GameTest(template = "root_walk_test", timeoutTicks = 1100)
    public static void unloadMergedTank(GameTestHelper test) {
        var level = test.getLevel();
        var base = new BlockPos(176015, 210, 176015);
        var upper = base.offset(2, 2, 2);
        var pipe = base.below();
        var chunks = java.util.List.of(base, base.east(), base.south(), base.south().east());
        java.util.function.Consumer<Boolean> force = enabled -> {
            for (var p : chunks) level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, enabled);
        };
        force.accept(true);
        for (var pos : BlockPos.betweenClosed(base, upper)) level.removeBlock(pos.immutable(), false);
        for (var pos : BlockPos.betweenClosed(base, upper)) level.setBlockAndUpdate(pos.immutable(), Pyrion.TANK.get().defaultBlockState());
        level.setBlockAndUpdate(pipe, Pyrion.PIPE.get().defaultBlockState());
        var previous = java.util.List.copyOf(Tank.members((Tank) level.getBlockEntity(upper)));
        var old = level.getCapability(Capabilities.FluidHandler.BLOCK, upper, Direction.UP);
        var oldPipe = level.getCapability(Capabilities.FluidHandler.BLOCK, pipe, Direction.DOWN);
        var batch = new FluidStack(Pyrion.SOURCE.get(), 150007);
        test.assertTrue(old != null && oldPipe != null && old.getTankCapacity(0) == 216000
                && old.fill(batch, FluidAction.EXECUTE) == 150007, "Cannot fill at corner");
        test.startSequence().thenExecuteAfter(12, () -> {
            test.assertTrue(oldPipe.drain(6007, FluidAction.SIMULATE).getAmount() == 6007, "Bottom pipe missing");
            force.accept(false);
        }).thenWaitUntil(() -> {
            for (var p : chunks) test.assertTrue(!level.isLoaded(p), "Waiting for unload " + p);
        }).thenExecute(() -> {
            System.out.println("TANK_CHECK unloaded capacity=" + old.getTankCapacity(0) + " pipe=" + oldPipe.drain(1, FluidAction.SIMULATE).getAmount());
            test.assertTrue(old.getTankCapacity(0) == 0 && old.drain(1, FluidAction.EXECUTE).isEmpty()
                    && old.fill(batch, FluidAction.EXECUTE) == 0 && oldPipe.drain(1, FluidAction.EXECUTE).isEmpty(),
                    "Unloaded endpoints moved fluid");
            for (var p : chunks) test.assertTrue(!level.isLoaded(p), "Stale port loaded chunk");
            System.out.println("TANK_CHECK unloaded=4");
        }).thenWaitUntil(() -> {
            for (var tank : previous) test.assertTrue(tank.isRemoved(), "Waiting for removal " + tank.getBlockPos());
        }).thenExecute(() -> {
            System.out.println("TANK_CHECK retired=" + previous.size());
            force.accept(true);
        }).thenExecuteAfter(20, () -> {
            var fresh = (Tank) level.getBlockEntity(upper);
            var outlet = level.getCapability(Capabilities.FluidHandler.BLOCK, pipe, Direction.DOWN);
            System.out.println("TANK_CHECK reused=" + (old == fresh.port()) + " volume=" + fresh.port().getFluidInTank(0).getAmount() + " oldCap=" + old.getTankCapacity(0) + " cells=" + Tank.members(fresh).size());
            test.assertTrue(old != fresh.port() && old.drain(1, FluidAction.EXECUTE).isEmpty()
                    && fresh.port().getFluidInTank(0).getAmount() == 150007, "Reload rebound stale tank or changed volume");
            int sum = 0;
            for (var p : BlockPos.betweenClosed(base, upper)) {
                var cell = (Tank) level.getBlockEntity(p);
                int index = (p.getX() - base.getX()) * 3 + p.getZ() - base.getZ();
                int expected = p.getY() < upper.getY() ? 8000 : 667 + (index < 4 ? 1 : 0);
                test.assertTrue(cell.stored().getAmount() == expected, "Bad share at " + p + " = " + cell.stored().getAmount());
                sum += cell.stored().getAmount();
            }
            test.assertTrue(sum == 150007 && outlet != null && outlet.drain(6007, FluidAction.EXECUTE).getAmount() == 6007
                    && fresh.fillRatio() == 0 && fresh.port().getFluidInTank(0).getAmount() == 144000,
                    "Wrong balance after bottom drain");
            System.out.println("TANK_CHECK cells=27 total=" + sum + " after=144000");
            force.accept(false);
        }).thenSucceed();
    }

    // A forced chunk keeps the two bordering rings loaded. The north-west column
    // lies on that outer edge. Chunks retained for world generation can still
    // hold their previous block entities while inaccessible to fluid handlers.
    @GameTest(template = "root_walk_test", timeoutTicks = 1100)
    public static void drainLoadedCorner(GameTestHelper test) {
        var level = test.getLevel();
        var base = new BlockPos(192015, 210, 192015);
        var upper = base.offset(2, 2, 2);
        var pipe = base.below();
        int chunkX = base.getX() >> 4;
        int chunkZ = base.getZ() >> 4;
        var corners = java.util.List.of(base, base.east(), base.south(), base.south().east());
        java.util.function.Consumer<Boolean> force = enabled -> {
            for (var p : corners) level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, enabled);
        };
        force.accept(true);
        for (var p : BlockPos.betweenClosed(base, upper)) level.removeBlock(p.immutable(), false);
        for (var p : BlockPos.betweenClosed(base, upper)) {
            level.setBlockAndUpdate(p.immutable(), Pyrion.TANK.get().defaultBlockState());
        }
        level.setBlockAndUpdate(pipe, Pyrion.PIPE.get().defaultBlockState());
        var bottom = (Tank) level.getBlockEntity(base);
        var previous = Tank.members(bottom);
        var oldTop = level.getCapability(Capabilities.FluidHandler.BLOCK, upper, Direction.UP);
        var outlet = level.getCapability(Capabilities.FluidHandler.BLOCK, pipe, Direction.DOWN);
        var batch = new FluidStack(Pyrion.SOURCE.get(), 150007);
        test.assertTrue(previous.size() == 27 && oldTop != null && outlet != null
                && oldTop.fill(batch, FluidAction.EXECUTE) == 150007, "Initial fill failed");
        var remote = previous.stream().filter(t -> t.getBlockPos().getX() != base.getX()
                || t.getBlockPos().getZ() != base.getZ()).toList();
        test.startSequence().thenExecuteAfter(15, () -> {
            level.setChunkForced(chunkX - 2, chunkZ - 2, true);
            force.accept(false);
        }).thenWaitUntil(() -> {
            test.assertTrue(!level.isLoaded(base.east()) && !level.isLoaded(base.south())
                    && !level.isLoaded(upper), "Waiting for remote chunks to leave the accessible area");
        }).thenExecute(() -> {
            test.assertTrue(level.isLoaded(base) && !bottom.isRemoved(), "Lost loaded corner");
            System.out.println("TANK_EDGE retired=" + remote.stream().filter(Tank::isRemoved).count());
            int amount = bottom.port().getFluidInTank(0).getAmount();
            System.out.println("TANK_EDGE before=" + amount + " cap=" + bottom.port().getTankCapacity(0));
            test.assertTrue(remote.size() == 24 && amount == 16668 && bottom.port().getTankCapacity(0) == 24000,
                    "Inaccessible cells counted in corner");
            test.assertTrue(oldTop.drain(1, FluidAction.EXECUTE).isEmpty()
                    && outlet.drain(200000, FluidAction.SIMULATE).getAmount() == 16668
                    && outlet.drain(6007, FluidAction.EXECUTE).getAmount() == 6007
                    && bottom.port().getFluidInTank(0).getAmount() == 10661, "Corner drain or simulation failed");
            test.assertTrue(!level.isLoaded(base.east()) && !level.isLoaded(base.south()) && !level.isLoaded(upper),
                    "Pipe pulled remote chunks back in");
            for (var part : remote) {
                test.assertTrue(part.port().getTankCapacity(0) == 0 && part.port().getFluidInTank(0).isEmpty()
                        && part.port().drain(1, FluidAction.EXECUTE).isEmpty()
                        && part.port().fill(batch, FluidAction.EXECUTE) == 0, "Remote cell accessible at " + part.getBlockPos());
            }
            force.accept(true);
            level.setChunkForced(chunkX - 2, chunkZ - 2, false);
        }).thenWaitUntil(() -> test.assertTrue(bottom.port().getTankCapacity(0) == 216000, "Waiting for 27 cells"))
                .thenExecuteAfter(12, () -> {
            var group = Tank.members(bottom);
            for (var part : group) {
                boolean high = part.getBlockPos().getY() == upper.getY();
                test.assertTrue(part.stored().getAmount() == (high ? 0 : 8000)
                        && part.fillRatio() == (high ? 0f : 1f), "Wrong level at " + part.getBlockPos());
            }
            var menu = new TankMenu(1, bottom);
            test.assertTrue(group.size() == 27 && menu.amount() == 144000 && menu.capacity() == 216000
                    && menu.amount() == group.stream().mapToInt(t -> t.stored().getAmount()).sum(), "Wrong menu balance");
            var currentTop = ((Tank) level.getBlockEntity(upper)).port();
            if (currentTop == oldTop) {
                test.assertTrue(oldTop.getTankCapacity(0) == 216000 && oldTop.getFluidInTank(0).getAmount() == 144000,
                        "Resumed top port differs from menu");
            } else {
                test.assertTrue(oldTop.getTankCapacity(0) == 0 && oldTop.drain(1, FluidAction.EXECUTE).isEmpty(),
                        "Replaced top port still active");
            }
            System.out.println("TANK_EDGE drained=6007 restored=" + menu.amount() + " cells=" + group.size());
            force.accept(false);
        }).thenSucceed();
    }
}

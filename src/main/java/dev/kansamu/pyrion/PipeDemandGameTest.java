package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class PipeDemandGameTest {
    private static final BlockPos CENTER = new BlockPos(6, 3, 6);

    private static SteelFurnace place(GameTestHelper test, Direction front) {
        var root = CENTER.relative(front.getCounterClockWise(), 2).relative(front);
        var block = Pyrion.STEEL_FURNACE.get();
        var state = block.defaultBlockState().setValue(SteelFurnaceBlock.CELL, SteelFurnaceBlock.CORE)
                .setValue(SteelFurnaceBlock.FACING, front);
        test.setBlock(root, state);
        block.setPlacedBy(test.getLevel(), test.absolutePos(root), state, null, ItemStack.EMPTY);
        return (SteelFurnace) test.getBlockEntity(root);
    }

    private static IFluidHandler connect(GameTestHelper test) {
        test.setBlock(CENTER, Pyrion.PIPE.get());
        var pipe = test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(CENTER), Direction.UP);
        test.assertTrue(pipe != null, "Missing pipe capability");
        return pipe;
    }

    private static void push(GameTestHelper test, IFluidHandler pipe, SteelFurnace receiver,
            SteelFurnace other, int offered, int expected) {
        var packet = new FluidStack(Pyrion.SOURCE.get(), offered);
        int before = receiver.data.get(1);
        int untouched = other.data.get(1);
        for (int i = 0; i < 3; i++) {
            test.assertTrue(pipe.fill(packet, FluidAction.SIMULATE) == expected && packet.getAmount() == offered
                    && receiver.data.get(1) == before && other.data.get(1) == untouched, "Simulation changed fuel");
        }
        int sent = pipe.fill(packet, FluidAction.EXECUTE);
        test.assertTrue(sent == expected && packet.getAmount() == offered && receiver.data.get(1) == before + sent
                && other.data.get(1) == untouched, "Misrouted or duplicated push of " + offered);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 160)
    public static void idlePartialDoseYieldsUntilFirstIngot(GameTestHelper test) {
        var idle = place(test, Direction.NORTH);
        var active = place(test, Direction.SOUTH);
        var pipe = connect(test);
        idle.inlet().fill(new FluidStack(Pyrion.SOURCE.get(), 100), FluidAction.EXECUTE);
        active.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT));
        active.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL));
        for (int i = 0; i < 5; i++) push(test, pipe, active, idle, 25, 25);
        DriveGameTest.holdCrank(test, active.getBlockPos().east(2));
        test.runAfterDelay(130, () -> {
            test.assertTrue(ItemStack.matches(active.inventory.getItem(SteelFurnace.OUTPUT),
                    new ItemStack(SteelGear.INGOT.get())) && active.data.get(1) == 0 && idle.data.get(1) == 100
                    && active.inventory.getItem(SteelFurnace.IRON).isEmpty()
                    && active.inventory.getItem(SteelFurnace.COAL).isEmpty(), "One ingot must consume exactly 125 mB");
            push(test, pipe, idle, active, 25, 25);
            test.succeed();
        });
    }

    @GameTest(template = "root_walk_test")
    public static void blockedBranchYieldsThenResumes(GameTestHelper test) {
        var active = place(test, Direction.NORTH);
        var blocked = place(test, Direction.SOUTH);
        var pipe = connect(test);
        blocked.inlet().fill(new FluidStack(Pyrion.SOURCE.get(), 100), FluidAction.EXECUTE);
        blocked.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT));
        blocked.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL));
        blocked.inventory.setItem(SteelFurnace.OUTPUT, new ItemStack(SteelGear.INGOT.get(), 64));
        active.inventory.setItem(SteelFurnace.IRON, new ItemStack(SteelGear.INGOT.get(), 16));
        active.inventory.setItem(SteelFurnace.COAL, new ItemStack(RegionalCraft.FLUX.get(), 16));
        for (int i = 0; i < 16; i++) push(test, pipe, active, blocked, 125, 125);
        blocked.inventory.setItem(SteelFurnace.OUTPUT, new ItemStack(RegionalCraft.STEEL.get()));
        active.inventory.setItem(SteelFurnace.COAL, new ItemStack(RegionalCraft.FLUX.get(), 17));
        active.inventory.setItem(SteelFurnace.IRON, new ItemStack(SteelGear.INGOT.get(), 17));
        push(test, pipe, active, blocked, 25, 25);
        blocked.inventory.setItem(SteelFurnace.OUTPUT, ItemStack.EMPTY);
        push(test, pipe, blocked, active, 25, 25);
        test.assertTrue(active.data.get(1) == 2025 && blocked.data.get(1) == 125, "Wrong total after unblocking");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void partialAcceptanceLeavesRemainderForPrecharge(GameTestHelper test) {
        var active = place(test, Direction.NORTH);
        var idle = place(test, Direction.SOUTH);
        var pipe = connect(test);
        active.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT, 32));
        active.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL, 32));
        active.inlet().fill(new FluidStack(Pyrion.SOURCE.get(), 3950), FluidAction.EXECUTE);
        push(test, pipe, active, idle, 250, 50);
        push(test, pipe, idle, active, 200, 200);
        test.assertTrue(active.data.get(1) == 4000 && idle.data.get(1) == 200, "Lost remainder");
        test.succeed();
    }
}

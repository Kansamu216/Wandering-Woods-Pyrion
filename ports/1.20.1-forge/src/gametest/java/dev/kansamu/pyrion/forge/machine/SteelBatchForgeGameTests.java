package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries;
import dev.kansamu.pyrion.forge.machine.kinetics.KineticBlockEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.PYRION_STEEL_INGOT;
import static dev.kansamu.pyrion.forge.machine.SteelFurnaceBlock.*;
import static dev.kansamu.pyrion.forge.machine.WorkshopMachine.*;
import static net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER;
import static net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.*;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SteelBatchForgeGameTests {
    private static final String BATCH = "pyrion_steel_batch_forge";

    private static SteelFurnaceBlockEntity place(GameTestHelper test, Direction front) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(0, 2, 0));
        var state = PYRION_BLAST_FURNACE.defaultBlockState().setValue(FACING, front);
        level.setBlockAndUpdate(root, state);
        PYRION_BLAST_FURNACE.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var furnace = (SteelFurnaceBlockEntity) level.getBlockEntity(root);
        test.assertTrue(furnace.inletReady(), "Incomplete steel frame");
        return furnace;
    }

    private static void power(SteelFurnaceBlockEntity furnace) {
        var level = furnace.getLevel();
        var pos = furnace.getBlockPos().relative(furnace.getBlockState().getValue(FACING).getCounterClockWise(), 2);
        level.setBlockAndUpdate(pos, HAND_CRANK.defaultBlockState());
        var crank = (KineticBlockEntity) level.getBlockEntity(pos);
        crank.crank();
        KineticBlockEntity.serverTick(level, pos, crank.getBlockState(), crank);
    }

    private static void ticks(SteelFurnaceBlockEntity furnace, int count) {
        var level = furnace.getLevel();
        for (int i = 0; i < count; i++) {
            var state = furnace.getBlockState();
            var ticker = state.getTicker(level, PYRION_BLAST_FURNACE_BLOCK_ENTITY);
            ticker.tick(level, furnace.getBlockPos(), state, furnace);
        }
    }

    private static FluidStack fuel(int amount) {
        return new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), amount);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void steelBatchForgeTwoProducts(GameTestHelper test) {
        var furnace = place(test, Direction.NORTH);
        var root = furnace.getBlockPos();
        var level = test.getLevel();
        var hatch = FurnacePorts.items(level.getBlockEntity(root.above(2)), Direction.UP).orElseThrow(AssertionError::new);
        var tray = FurnacePorts.items(furnace, Direction.DOWN).orElseThrow(AssertionError::new);
        test.assertTrue(hatch.insertItem(INPUT, new ItemStack(Items.IRON_INGOT), false).isEmpty()
                && !hatch.isItemValid(AUXILIARY, new ItemStack(STREAK_FLUX.get()))
                && hatch.insertItem(AUXILIARY, new ItemStack(Items.COAL), false).isEmpty(), "Iron/coal pairing");
        var inlet = furnace.inlet();
        test.assertTrue(inlet.fill(fuel(250), SIMULATE) == 250 && furnace.fluidAmount() == 0
                && inlet.fill(fuel(250), EXECUTE) == 250, "Simulated fill mutated storage");
        ticks(furnace, 1);
        test.assertTrue(furnace.progress() == 0, "Unpowered steel");
        power(furnace);
        ticks(furnace, 119);
        test.assertTrue(furnace.progress() == 119 && furnace.fluidAmount() == 250
                && furnace.getItem(OUTPUT).isEmpty() && level.getBlockState(root.above(2)).getValue(LIT), "Early batch");
        ticks(furnace, 1);
        var steel = tray.extractItem(OUTPUT, 64, false);
        test.assertTrue(steel.is(PYRION_STEEL_INGOT) && steel.getCount() == 1 && furnace.fluidAmount() == 125
                && furnace.getItem(INPUT).isEmpty() && furnace.getItem(AUXILIARY).isEmpty(), "Steel settlement");
        hatch.insertItem(AUXILIARY, new ItemStack(STREAK_FLUX.get()), false);
        hatch.insertItem(INPUT, steel, false);
        ticks(furnace, 60);
        furnace.load(furnace.saveWithoutMetadata());
        ticks(furnace, 60);
        var red = tray.extractItem(OUTPUT, 64, false);
        test.assertTrue(red.is(STREAK_STEEL_INGOT.get()) && red.getCount() == 1
                && furnace.fluidAmount() == 0 && furnace.completedBatches() == 2, "Refining across reload");
        level.removeBlock(root.west(2), false);
        level.removeBlock(root, false);
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void steelBatchForgePauseAndSwitch(GameTestHelper test) {
        var furnace = place(test, Direction.NORTH);
        var root = furnace.getBlockPos();
        var level = test.getLevel();
        power(furnace);
        furnace.inventory().setStackInSlot(INPUT, new ItemStack(Items.IRON_INGOT));
        furnace.inventory().setStackInSlot(AUXILIARY, new ItemStack(Items.COAL));
        furnace.inlet().fill(fuel(124), EXECUTE);
        ticks(furnace, 2);
        var source = new FluidTank(1000);
        source.fill(fuel(500), EXECUTE);
        test.assertTrue(furnace.progress() == 0 && furnace.requestedDose() == 1 && furnace.pullDose(source)
                && source.getFluidAmount() == 499 && !furnace.pullDose(source), "Partial dose overdraw");
        ticks(furnace, 12);
        level.removeBlock(root.west(2), false);
        ticks(furnace, 2);
        test.assertTrue(furnace.progress() == 12 && !furnace.getBlockState().getValue(LIT), "Lost paused batch");
        furnace.inventory().setStackInSlot(INPUT, new ItemStack(PYRION_STEEL_INGOT));
        furnace.inventory().setStackInSlot(AUXILIARY, new ItemStack(STREAK_FLUX.get()));
        furnace.inventory().setStackInSlot(OUTPUT, new ItemStack(PYRION_STEEL_INGOT));
        power(furnace);
        ticks(furnace, 2);
        test.assertTrue(furnace.progress() == 0 && furnace.fluidAmount() == 125
                && !furnace.getItem(AUXILIARY).isEmpty(), "Blocked recipe inherited progress or spent fuel");
        level.removeBlock(root.west(2), false);
        level.removeBlock(root, false);
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void steelBatchForgeRotatedPorts(GameTestHelper test) {
        var furnace = place(test, Direction.EAST);
        var root = furnace.getBlockPos();
        var level = test.getLevel();
        var port = level.getBlockEntity(root.west().south());
        var inlet = port.getCapability(FLUID_HANDLER, Direction.SOUTH).orElseThrow(AssertionError::new);
        test.assertTrue(!port.getCapability(FLUID_HANDLER, Direction.WEST).isPresent()
                && !furnace.getCapability(FLUID_HANDLER, null).isPresent()
                && !FurnacePorts.items(furnace, Direction.UP).isPresent()
                && inlet.fill(new FluidStack(Fluids.WATER, 200), EXECUTE) == 0
                && inlet.fill(fuel(4100), EXECUTE) == 4000 && inlet.drain(10, EXECUTE).isEmpty(), "Inlet routing");
        level.removeBlock(root.above(), false);
        test.assertTrue(level.getBlockEntity(root) == null && inlet.fill(fuel(1), EXECUTE) == 0
                && inlet.getFluidInTank(0).isEmpty(), "Detached capability");
        for (int i = 0; i < CELLS; i++) {
            test.assertTrue(!framed(level.getBlockState(location(root, Direction.EAST, i))), "Orphan cell " + i);
        }
        test.succeed();
    }
}

package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.AssemblyTableBlockEntity;
import dev.kansamu.pyrion.forge.machine.ForgingTableBlockEntity;
import dev.kansamu.pyrion.forge.machine.KilnBlockEntity;
import dev.kansamu.pyrion.forge.machine.SteelFurnaceBlockEntity;
import dev.kansamu.pyrion.forge.machine.WorkshopMachine;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionWorkshopMachineFluidGameTests {
    private PyrionWorkshopMachineFluidGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machine_fluids")
    public static void allCoreMachinesExposePersistedForgeFluidHandlers(GameTestHelper test) {
        List<Block> blocks = List.of(
                PyrionForgeMachineRegistries.KILN,
                PyrionForgeMachineRegistries.STEEL_FURNACE,
                PyrionForgeMachineRegistries.FORGING_TABLE,
                PyrionForgeMachineRegistries.ASSEMBLY_TABLE);

        for (int index = 0; index < blocks.size(); index++) {
            BlockPos position = BlockPos.ZERO.offset(index * 2, 0, 0);
            test.setBlock(position, blocks.get(index));
            WorkshopMachine machine = (WorkshopMachine) test.getBlockEntity(position);
            var optional = machine.getCapability(ForgeCapabilities.FLUID_HANDLER, null);
            test.assertTrue(optional.isPresent(), "machine did not expose FLUID_HANDLER " + index);
            IFluidHandler handler = optional.orElse(null);
            test.assertTrue(handler != null, "machine returned a null fluid handler " + index);
            test.assertTrue(handler.getTanks() == 1, "machine must expose one fluid tank " + index);
            test.assertTrue(handler.getTankCapacity(0) == PyrionForgeCapabilities.TANK_CAPACITY,
                    "machine exposed the wrong fluid capacity " + index);

            int simulated = handler.fill(
                    new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), 750),
                    IFluidHandler.FluidAction.SIMULATE);
            test.assertTrue(simulated == 750, "fluid simulation rejected a valid Pyrion fill " + index);
            test.assertTrue(machine.fluidAmount() == 0, "fluid simulation changed machine state " + index);

            int filled = handler.fill(
                    new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), 750),
                    IFluidHandler.FluidAction.EXECUTE);
            test.assertTrue(filled == 750, "machine did not accept valid Pyrion fluid " + index);
            test.assertTrue(machine.fluidAmount() == 750, "machine stored the wrong fluid amount " + index);

            CompoundTag saved = machine.saveWithoutMetadata();
            WorkshopMachine restored = restoredMachine(index, position);
            restored.load(saved);
            test.assertTrue(restored.fluidAmount() == 750,
                    "machine fluid amount did not survive NBT round trip " + index);
            test.assertTrue(restored.fluid().getFluid() == PyrionForgeFluidRegistries.PYRION.get(),
                    "machine fluid identity did not survive NBT round trip " + index);
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machine_fluids")
    public static void workshopMachinePortsRouteItemsAndFluidsByFace(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.KILN);
        WorkshopMachine machine = (WorkshopMachine) test.getBlockEntity(position);

        IItemHandler inputPort = machine.getCapability(
                ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElse(null);
        IItemHandler outputPort = machine.getCapability(
                ForgeCapabilities.ITEM_HANDLER, Direction.DOWN).orElse(null);
        test.assertTrue(inputPort != null && outputPort != null,
                "machine did not expose sided item ports");

        ItemStack input = new ItemStack(PyrionForgeRegistries.UNFIRED_BRICK.get());
        ItemStack rejectedOutput = inputPort.insertItem(WorkshopMachine.OUTPUT, input, true);
        test.assertTrue(rejectedOutput.getCount() == input.getCount(),
                "non-bottom item port accepted output insertion");
        ItemStack inputRemainder = inputPort.insertItem(WorkshopMachine.INPUT, input, false);
        test.assertTrue(inputRemainder.isEmpty(), "input port rejected a valid input");
        test.assertTrue(machine.getItem(WorkshopMachine.INPUT).is(
                PyrionForgeRegistries.UNFIRED_BRICK.get()),
                "input port did not store the input item");

        machine.inventory().setStackInSlot(
                WorkshopMachine.OUTPUT,
                new ItemStack(PyrionForgeRegistries.FIREBRICK.get()));
        ItemStack blockedInputExtraction = outputPort.extractItem(WorkshopMachine.INPUT, 1, false);
        test.assertTrue(blockedInputExtraction.isEmpty(),
                "bottom port extracted an input ingredient");
        ItemStack extracted = outputPort.extractItem(WorkshopMachine.OUTPUT, 1, false);
        test.assertTrue(extracted.is(PyrionForgeRegistries.FIREBRICK.get()),
                "bottom port did not extract the output");

        IFluidHandler fillPort = machine.getCapability(
                ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).orElse(null);
        IFluidHandler drainPort = machine.getCapability(
                ForgeCapabilities.FLUID_HANDLER, Direction.DOWN).orElse(null);
        FluidStack fluid = new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), 500);
        test.assertTrue(fillPort != null && drainPort != null,
                "machine did not expose sided fluid ports");
        test.assertTrue(fillPort.fill(fluid, IFluidHandler.FluidAction.EXECUTE) == 500,
                "non-bottom fluid port did not accept fill");
        test.assertTrue(drainPort.fill(fluid, IFluidHandler.FluidAction.EXECUTE) == 0,
                "bottom fluid port accepted fill");
        test.assertTrue(fillPort.drain(100, IFluidHandler.FluidAction.EXECUTE).isEmpty(),
                "non-bottom fluid port allowed draining");
        test.assertTrue(drainPort.drain(100, IFluidHandler.FluidAction.EXECUTE).getAmount() == 100,
                "bottom fluid port did not drain fluid");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machine_fluids")
    public static void fluidProcessingPlanConsumesAndPersistsItsFluidCost(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        FluidPlanMachine machine = new FluidPlanMachine(position);
        machine.inventory().setStackInSlot(
                WorkshopMachine.INPUT, new ItemStack(Items.CLAY));
        machine.inventory().setStackInSlot(
                WorkshopMachine.AUXILIARY, new ItemStack(Items.COAL));
        machine.fluidHandler().fill(
                new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), 250),
                IFluidHandler.FluidAction.EXECUTE);

        WorkshopMachine.serverTick(test.getLevel(), position,
                PyrionForgeMachineRegistries.KILN.defaultBlockState(), machine);
        CompoundTag saved = machine.saveWithoutMetadata();
        FluidPlanMachine restored = new FluidPlanMachine(position);
        restored.load(saved);
        test.assertTrue(restored.progress() == 1,
                "fluid processing plan did not persist progress");
        test.assertTrue(restored.fluidAmount() == 250,
                "fluid processing plan did not persist its reserved fluid");

        for (int tick = 1; tick < restored.duration(); tick++) {
            WorkshopMachine.serverTick(test.getLevel(), position,
                    PyrionForgeMachineRegistries.KILN.defaultBlockState(), restored);
        }
        test.assertTrue(restored.getItem(WorkshopMachine.OUTPUT).is(Items.BRICK),
                "fluid processing plan did not produce its result");
        test.assertTrue(restored.fluidAmount() == 0,
                "fluid processing plan did not consume its fluid cost");
        test.assertTrue(restored.completedBatches() == 1,
                "fluid processing plan did not record completion");
        test.succeed();
    }

    private static final class FluidPlanMachine extends WorkshopMachine {
        private FluidPlanMachine(BlockPos pos) {
            super(PyrionForgeMachineRegistries.KILN_BLOCK_ENTITY,
                    pos,
                    PyrionForgeMachineRegistries.KILN.defaultBlockState(),
                    Kind.KILN);
        }

        @Override
        protected ProcessingPlan resolveProcessingPlan() {
            return new ProcessingPlan(
                    new ItemStack(Items.BRICK),
                    4,
                    1,
                    1,
                    new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), 250));
        }

        @Override
        protected boolean acceptsInput(ItemStack stack) {
            return stack.is(Items.CLAY);
        }
    }

    private static WorkshopMachine restoredMachine(int index, BlockPos position) {
        return switch (index) {
            case 0 -> new KilnBlockEntity(position, PyrionForgeMachineRegistries.KILN.defaultBlockState());
            case 1 -> new SteelFurnaceBlockEntity(position, PyrionForgeMachineRegistries.STEEL_FURNACE.defaultBlockState());
            case 2 -> new ForgingTableBlockEntity(position, PyrionForgeMachineRegistries.FORGING_TABLE.defaultBlockState());
            case 3 -> new AssemblyTableBlockEntity(position, PyrionForgeMachineRegistries.ASSEMBLY_TABLE.defaultBlockState());
            default -> throw new IllegalArgumentException("unknown machine index " + index);
        };
    }
}

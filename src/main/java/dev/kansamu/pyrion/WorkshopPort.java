package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Identity for fluid networks that discover endpoints via block entities. The controller owns all storage. */
final class WorkshopPort extends BlockEntity {
    WorkshopPort(BlockPos pos, BlockState state) {
        super(Pyrion.WORKSHOP_PORT.get(), pos, state);
    }

    // A pipe may retain its capability after the shell has moved. Bind it to this port's lifetime.
    static IFluidHandler bind(BlockEntity entity, BlockEntity controller, IFluidHandler storage) {
        if (!(entity instanceof WorkshopPort port)) return storage;
        return new Connection(port, port.getBlockState(), controller, controller.getBlockState(), storage);
    }

    // Ignore firing transitions. A change to either endpoint's cell or direction breaks the route.
    private static boolean matches(BlockEntity endpoint, BlockState original) {
        var level = endpoint.getLevel();
        var pos = endpoint.getBlockPos();
        if (level == null || endpoint.isRemoved() || !level.isLoaded(pos)) return false;
        var current = level.getBlockState(pos);
        return current == original || (current.is(original.getBlock()) && current == original.cycle(BlockStateProperties.LIT));
    }

    private record Connection(WorkshopPort port, BlockState shell, BlockEntity controller, BlockState core,
                              IFluidHandler storage) implements IFluidHandler {
        private boolean connected() {
            return matches(port, shell) && matches(controller, core);
        }
        @Override public int getTanks() { return storage.getTanks(); }
        @Override public int getTankCapacity(int tank) { return storage.getTankCapacity(tank); }
        @Override public FluidStack getFluidInTank(int tank) {
            return !connected() ? FluidStack.EMPTY : storage.getFluidInTank(tank);
        }
        @Override public boolean isFluidValid(int tank, FluidStack stack) {
            return connected() && storage.isFluidValid(tank, stack);
        }
        @Override public int fill(FluidStack stack, FluidAction action) {
            return !connected() ? 0 : storage.fill(stack, action);
        }
        @Override public FluidStack drain(FluidStack stack, FluidAction action) {
            return !connected() ? FluidStack.EMPTY : storage.drain(stack, action);
        }
        @Override public FluidStack drain(int amount, FluidAction action) {
            return !connected() ? FluidStack.EMPTY : storage.drain(amount, action);
        }
    }

    static WorkshopPort create(BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof WorkshopFrame frame) {
            return state.getValue(frame.cellProperty()) == frame.backPort() ? new WorkshopPort(pos, state) : null;
        }
        int cell = state.getValue(SteelFurnaceBlock.CELL);
        boolean endpoint = state.getBlock() instanceof KilnBlock ? cell == 0 || cell == 2 || cell == 4
                : cell == SteelFurnaceBlock.PORT;
        return endpoint ? new WorkshopPort(pos, state) : null;
    }
}

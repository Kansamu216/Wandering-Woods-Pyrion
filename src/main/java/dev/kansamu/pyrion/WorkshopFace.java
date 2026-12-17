package dev.kansamu.pyrion;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Physical contact faces in machine-local coordinates. The queried side points out of the shell. */
enum WorkshopFace {
    POWER, FLUID_IN, WATER_IN, FLUID_OUT, FEED, PRODUCT, RETURN, ANVIL, SAILS, MIST_IN, MIST_OUT;

    static final int FORGE_FEED = 2;
    static final int FORGE_TAKE = 1;
    static boolean anvil(int cell, boolean feed) {
        int base = feed ? FORGE_FEED : FORGE_TAKE;
        return cell == base || cell == base + 6;
    }

    static WorkshopFace at(BlockState state, Direction side) {
        var block = state.getBlock();
        if (SailHub.bearing(state)) {
            var axis = state.getValue(SailHub.FRONT);
            if (side == axis) return SAILS;
            return side == axis.getOpposite() ? POWER : MIST_OUT;
        }
        if (block instanceof CondenserBlock) {
            if (state.getValue(CondenserBlock.CELL) > 4 || state.getValue(SailHub.TOP)) return MIST_IN;
            return side == Direction.UP ? null : FLUID_OUT;
        }
        if (block instanceof MechanicalBrewPot pot) return pot.contact(state, side);
        if (!(block instanceof WorkshopFrame || block instanceof KilnBlock || block instanceof SteelFurnaceBlock)) return null;
        var front = state.getValue(WorkshopFrame.FACING);
        if (MechanicalDrive.demand(state, side.getOpposite()) > 0) return POWER;
        if (block instanceof WorkshopFrame frame) {
            int cell = state.getValue(frame.cellProperty());
            if (cell == frame.backPort() && side == front.getOpposite()) {
                return FLUID_IN;
            }
            if (block instanceof AssemblyBlock) return null;
            if (anvil(cell, true) && (side == front || side == Direction.UP)) return FEED;
            if (cell == FORGE_TAKE + 6 && side == Direction.UP) return ANVIL;
            if (anvil(cell, false) && (side == front || side == Direction.DOWN || side == Direction.UP)) return PRODUCT;
            return null;
        }
        int cell = state.getValue(SteelFurnaceBlock.CELL);
        if (cell == FurnacePorts.HATCH && (side == front || side == Direction.UP)) return FEED;
        if (cell == FurnacePorts.TRAY && (side == front || side == Direction.DOWN)) {
            return block instanceof KilnBlock ? RETURN : PRODUCT;
        }
        if (block instanceof SteelFurnaceBlock) {
            return cell == SteelFurnaceBlock.PORT && side == front.getClockWise() ? FLUID_IN : null;
        }
        if (cell == 0 && side == front.getCounterClockWise() || cell == 2 && side == front.getClockWise()
                || cell == 4 && side == front.getOpposite()) return FLUID_OUT;
        return null;
    }
}

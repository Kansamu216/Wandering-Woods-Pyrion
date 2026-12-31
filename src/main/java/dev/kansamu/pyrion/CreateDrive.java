package dev.kansamu.pyrion;

import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Loaded only with Create. A single input bearing lives in the front-right shell cell as seen by the player. */
final class CreateDrive {
    private static Supplier<BlockEntityType<Bearing>> type;

    static void register() {
        CreateKitchen.register();
        CreateWheel.registerSource();
        type = Pyrion.ENTITIES.register("drive_bearing", () -> BlockEntityType.Builder.of(Bearing::new,
                Pyrion.STEEL_FURNACE.get(), Pyrion.FORGING_TABLE.get(), Pyrion.ASSEMBLY_TABLE.get(),
                Pyrion.MECHANICAL_POT.get()).build(null));
    }

    static DriveBlock wheel() { return new CreateWheel(); }
    static SteelFurnaceBlock furnace() { return new Furnace(); }
    static ForgingTableBlock press() { return new Press(); }
    static AssemblyBlock assembler() { return new Assembler(); }
    static MechanicalBrewPot pot() { return new Retort(); }

    private static Direction side(BlockState state) {
        return state.getValue(WorkshopFrame.FACING).getCounterClockWise();
    }

    static boolean isBearing(BlockEntity entity) {
        return entity instanceof Bearing;
    }

    private static boolean socket(BlockState state) {
        return state.getBlock() instanceof Driven && MechanicalDrive.demand(state, side(state).getOpposite()) > 0;
    }

    // A Create pipe is a pull endpoint. It need not expose a fillable tank to its neighbour.
    static boolean pulling(Level level, BlockPos pipePos, Direction towardMachine) {
        var pipe = com.simibubi.create.content.fluids.FluidPropagator.getPipe(level, pipePos);
        if (pipe == null || !pipe.canHaveFlowToward(level.getBlockState(pipePos), towardMachine)) return false;
        var connection = pipe.getConnection(towardMachine);
        return connection != null && connection.comparePressure() < 0;
    }

    static void beforeTurn(Level level, BlockPos pos, BlockState next) {
        var previous = level.getBlockState(pos);
        if (socket(previous) && (!socket(next) || side(previous) != side(next))) {
            level.removeBlockEntity(pos);
        }
    }

    static MechanicalDrive.Line read(Level level, BlockPos port, Direction outward, int demand) {
        if (!level.isLoaded(port) || !(level.getBlockEntity(port) instanceof Bearing bearing)
                || bearing.isRemoved() || side(bearing.getBlockState()) != outward || !bearing.hasNetwork()
                || !port.relative(outward).equals(bearing.source)) return null;
        if (bearing.isOverStressed()) return new MechanicalDrive.Line(0, demand, 0, "overload");
        float speed = bearing.getSpeed();
        if (speed == 0 || !Float.isFinite(speed)) return null;
        return new MechanicalDrive.Line(demand, demand, speed < 0 ? -1 : 1, "running", speed);
    }

    private interface Driven extends IRotate {
        @Override default Direction.Axis getRotationAxis(BlockState state) { return side(state).getAxis(); }
        @Override default boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction direction) {
            return socket(state) && direction == side(state);
        }

        // Rotate the complete machine, including the bearing and all sided capabilities.
        @Override default InteractionResult onWrenched(BlockState state, UseOnContext context) {
            var player = context.getPlayer();
            var level = context.getLevel();
            if (player == null) return InteractionResult.PASS;
            if (player.isSpectator() || !player.mayBuild()) return InteractionResult.FAIL;
            if (level.isClientSide) return InteractionResult.SUCCESS;
            var turn = player.isShiftKeyDown() ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90;
            var result = MachineTurn.apply(level, context.getClickedPos(), player, turn);
            if (result != MachineTurn.Result.OK) WorkshopReading.note(player, Pyrion.WRENCH.get(), context.getClickedPos(), net.minecraft.network.chat.Component.translatable(result.message));
            return InteractionResult.CONSUME;
        }
        @Override default InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
            return onWrenched(state, context);
        }
    }

    private static final class Bearing extends KineticBlockEntity {
        Bearing(BlockPos pos, BlockState state) { super(CreateDrive.type.get(), pos, state); }
        @Override public float calculateStressApplied() {
            var state = getBlockState();
            lastStressApplied = MechanicalDrive.demand(state, side(state).getOpposite());
            return lastStressApplied;
        }
    }

    private static final class Furnace extends SteelFurnaceBlock implements Driven {
        Furnace() { super(SteelFurnaceBlock.settings()); }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return socket(state) ? new Bearing(pos, state) : super.newBlockEntity(pos, state);
        }
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> actual) {
            if (socket(state)) return createTickerHelper(actual, type.get(), (world, pos, cell, bearing) -> bearing.tick());
            return super.getTicker(level, state, actual);
        }
    }

    private static final class Assembler extends AssemblyBlock implements Driven {
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return socket(state) ? new Bearing(pos, state) : super.newBlockEntity(pos, state);
        }
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> actual) {
            if (socket(state)) return createTickerHelper(actual, type.get(), (world, pos, cell, bearing) -> bearing.tick());
            return super.getTicker(level, state, actual);
        }
    }

    private static final class Retort extends MechanicalBrewPot implements Driven {
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return socket(state) ? new Bearing(pos, state) : super.newBlockEntity(pos, state);
        }
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> actual) {
            if (socket(state)) return createTickerHelper(actual, type.get(), (world, pos, cell, bearing) -> bearing.tick());
            return super.getTicker(level, state, actual);
        }
    }

    private static final class Press extends ForgingTableBlock implements Driven {
        Press() { super(); }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return socket(state) ? new Bearing(pos, state) : super.newBlockEntity(pos, state);
        }
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> actual) {
            if (socket(state)) return createTickerHelper(actual, type.get(), (world, pos, cell, bearing) -> bearing.tick());
            return super.getTicker(level, state, actual);
        }
    }

}

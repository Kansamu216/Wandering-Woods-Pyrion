package dev.kansamu.pyrion;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.IRotate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Exposes the water wheel axle to Create while keeping workshop loads on the same budget. */
final class CreateWheel extends DriveBlock implements IRotate {
    static Supplier<BlockEntityType<Source>> type;

    static void registerSource() {
        type = Pyrion.ENTITIES.register("wheel_source",
                () -> BlockEntityType.Builder.of(Source::new, Pyrion.WHEEL.get()).build(null));
    }

    CreateWheel() { super(Kind.WHEEL); }

    @Override public Direction.Axis getRotationAxis(BlockState state) { return axis(state); }

    @Override public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        var adjacent = pos.relative(face);
        if (face.getAxis() != axis(state) || !world.hasChunkAt(adjacent)) return false;
        // The native line already charges direct connections to our own machines.
        return MechanicalDrive.demand(world.getBlockState(adjacent), face) == 0;
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Source(pos, state); }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, CreateWheel.type.get(), (world, pos, cell, wheel) -> wheel.tick());
    }

    static final class Source extends GeneratingKineticBlockEntity implements DriveRotor.Generator {
        private final Rotation rotation = new Rotation();
        private float generated;
        private float reserved;

        Source(BlockPos pos, BlockState state) { super(CreateWheel.type.get(), pos, state); }
        @Override public Rotation rotation() { return rotation; }
        @Override public float getGeneratedSpeed() { return generated; }
        @Override public float calculateAddedStressCapacity() {
            lastCapacityProvided = generated == 0 ? 0 : MechanicalDrive.WHEEL_CAPACITY;
            return lastCapacityProvided;
        }
        @Override public float calculateStressApplied() {
            lastStressApplied = reserved;
            return lastStressApplied;
        }

        @Override public void output(float rpm, float reservedLoad) {
            if (generated == rpm && reserved == reservedLoad) return;
            generated = rpm;
            reserved = reservedLoad;
            updateGeneratedRotation();
            setChanged();
        }

        @Override public void tick() {
            super.tick();
            if (!level.isClientSide && level.getGameTime() % 5 == 0) DriveRotor.update(level, worldPosition, this);
        }

        @Override protected void write(CompoundTag tag, HolderLookup.Provider registry, boolean packet) {
            super.write(tag, registry, packet);
            tag.putFloat("WheelRPM", generated);
            tag.putFloat("WorkshopLoad", reserved);
            rotation.write(tag);
        }

        @Override protected void read(CompoundTag tag, HolderLookup.Provider registry, boolean packet) {
            generated = tag.getFloat("WheelRPM");
            reserved = tag.getFloat("WorkshopLoad");
            rotation.read(tag);
            super.read(tag, registry, packet);
        }
    }
}

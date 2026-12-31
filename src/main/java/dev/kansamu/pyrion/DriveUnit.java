package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class DriveUnit extends BlockEntity implements DriveRotor {
    private long crankedUntil;
    private int spin;
    private Rotation rotation = new Rotation();

    DriveUnit(BlockPos pos, BlockState state) { super(Pyrion.DRIVE_BE.get(), pos, state); }
    @Override public Rotation rotation() { return rotation; }
    void turn(boolean reverse) {
        long now = level.getGameTime();
        int previous = crankDirection();
        spin = reverse ? -1 : 1;
        crankedUntil = now + 10;
        if (previous != spin) {
            // A line scan earlier this tick predates this input. Keep its phase, drop its sync stamp.
            var motion = rotation.motion;
            rotation = new Rotation();
            rotation.motion = motion;
            DriveRotor.update(level, worldPosition, this);
        }
    }

    int crankDirection() { return level.getGameTime() < crankedUntil ? spin : 0; }

    static void tick(Level level, BlockPos pos, BlockState state, DriveUnit unit) {
        long now = level.getGameTime();
        if (now % 5 == 0 || unit.crankedUntil == now) DriveRotor.update(level, pos, unit);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = new CompoundTag();
        rotation.write(tag);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registry) {
        super.loadAdditional(tag, registry);
        // Hand power is transient, including when loading into an existing unit.
        crankedUntil = 0;
        spin = 0;
        rotation.read(tag);
    }
}

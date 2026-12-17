package dev.kansamu.pyrion;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Shared phase for workshop shafts and optional Create generators. */
interface DriveRotor {
    Rotation rotation();
    Level getLevel();

    default float angle(float partial) {
        return rotation().motion.angleAt(RotorClock.time(getLevel(), partial));
    }

    final class Rotation {
        private long lastSync = Long.MIN_VALUE;
        AxleMotion motion = AxleMotion.REST;

        void write(CompoundTag tag) {
            tag.putLong("At", motion.start());
            tag.putFloat("Angle", motion.degrees());
            tag.putFloat("InitialRPM", motion.initialRpm());
            tag.putFloat("TargetRPM", motion.targetRpm());
        }

        void read(CompoundTag tag) {
            motion = new AxleMotion(tag.getLong("At"), tag.getFloat("Angle"),
                    tag.getFloat("InitialRPM"), tag.getFloat("TargetRPM"));
        }
    }

    interface Generator extends DriveRotor {
        void output(float rpm, float reservedLoad);
        boolean isOverStressed();
    }

    static void update(Level level, BlockPos pos, DriveRotor unit) {
        long now = level.getGameTime();
        if (level.isClientSide || unit.rotation().lastSync == now) return;
        var members = new ArrayList<BlockPos>();
        var active = new ArrayList<Generator>();
        var line = MechanicalDrive.trace(level, pos, members, active);
        // Reserve the local machines' share exactly once, split across working wheels.
        int handPower = line.supply() - active.size() * MechanicalDrive.WHEEL_CAPACITY;
        float reserve = active.isEmpty() || !line.running() ? 0 : Math.max(0, line.load() - handPower) / (float) active.size();
        boolean stalled = false;
        for (var member : members) {
            if (level.getBlockEntity(member) instanceof Generator generator) {
                boolean driving = line.running() && active.contains(generator);
                generator.output(driving ? line.rpm() : 0, driving ? reserve : 0);
                if (driving && generator.isOverStressed()) stalled = true;
            }
        }
        float rpm = stalled ? 0 : line.rpm();
        var reference = unit.rotation().motion;
        for (var member : members) {
            if (level.getBlockEntity(member) instanceof DriveRotor part && part.rotation().motion.targetRpm() == rpm) {
                reference = part.rotation().motion;
                break;
            }
        }
        var shared = reference.change(now, rpm, stalled || !line.running() && !line.status().equals("idle"));
        for (var member : members) {
            if (!(level.getBlockEntity(member) instanceof DriveRotor part)) continue;
            var rotation = part.rotation();
            rotation.lastSync = now;
            if (rotation.motion.equals(shared)) continue;
            rotation.motion = shared;
            var state = level.getBlockState(member);
            level.sendBlockUpdated(member, state, state, Block.UPDATE_CLIENTS);
        }
    }
}

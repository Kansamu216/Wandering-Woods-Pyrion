package dev.kansamu.pyrion;

import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Fixed-position sources. WorkshopAudio owns their lifetime and channel budget. */
final class WorkshopLoop extends AbstractSoundInstance {
    enum Kind {
        KILN, BLAST, PRESS, ROTATION, GEARS, WHEEL, SAIL, DEW;

        SoundEvent sound() {
            return switch (this) {
                case KILN -> AudioBank.get("loops.furnace");
                case BLAST -> AudioBank.get("loops.bellows");
                case PRESS -> AudioBank.get("loops.pressrun");
                case ROTATION -> AudioBank.get("loops.rotation");
                case GEARS -> AudioBank.get("loops.gears");
                case WHEEL -> AudioBank.get("loops.waterwheel");
                case SAIL -> AudioBank.get("loops.windcatcher");
                case DEW -> AudioBank.get("loops.dew");
            };
        }
    }

    final BlockEntity part;

    WorkshopLoop(Kind kind, BlockEntity part) {
        super(kind.sound(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.part = part;
        var pos = part.getBlockPos();
        x = pos.getX() + .5;
        y = pos.getY() + .5;
        z = pos.getZ() + .5;
        looping = true;
        volume = switch (kind) {
            case KILN, BLAST, PRESS -> .26f;
            case ROTATION, GEARS -> .15f;
            default -> .21f;
        };
    }

    static Kind kind(BlockEntity part) {
        if (part instanceof Kiln) return Kind.KILN;
        if (part instanceof SteelFurnace) return Kind.BLAST;
        if (part instanceof ForgingTable) return Kind.PRESS;
        if (part instanceof AssemblyTable) return Kind.ROTATION;
        if (part instanceof SailRotor) return part.getBlockState().is(Pyrion.STILL.get()) ? Kind.DEW : Kind.SAIL;
        if (part instanceof DriveRotor && part.getBlockState().getBlock() instanceof DriveBlock block) {
            return switch (block.kind) {
                case WHEEL -> Kind.WHEEL;
                case GEARBOX -> Kind.GEARS;
                case SHAFT -> Kind.ROTATION;
                case CRANK -> null; // Already sounded by the player's turn.
            };
        }
        return null;
    }

    static int direction(BlockEntity part, Kind kind) {
        if (part instanceof WorkshopMachine machine) return machine.working() ? 1 : 0;
        if (part instanceof SailRotor rotor) {
            if (kind == Kind.DEW) return rotor.collecting ? 1 : 0;
            return (int) Math.signum(rotor.step);
        }
        // Stop with the drive command, even while the visual axle coasts.
        return (int) Math.signum(((DriveRotor) part).rotation().motion.targetRpm());
    }
}

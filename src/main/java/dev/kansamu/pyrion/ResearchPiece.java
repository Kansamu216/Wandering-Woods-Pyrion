package dev.kansamu.pyrion;

import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import static dev.kansamu.pyrion.ResearchPlan.Motion;

/** One physical object. Local coordinates use sixteenths of a block, including at table seams. */
final class ResearchPiece {
    final ResearchTable.Top top;
    final int x;
    final int z;
    final Direction facing;
    final ItemStack sample;
    final int radius;
    ResearchSession session;
    private Motion motion = Motion.REST;
    private long started;
    private int duration;
    Vec3 from = Vec3.ZERO;
    Vec3 to = Vec3.ZERO;
    int tint;

    ResearchPiece(ResearchTable.Top top, int x, int z, Direction facing, ItemStack sample) {
        this.top = top;
        this.x = x;
        this.z = z;
        this.facing = facing;
        this.sample = sample;
        radius = radius(sample);
    }

    static int radius(ItemStack item) {
        return item.is(Pyrion.CRYSTAL.get()) || item.getItem() instanceof SpellPage ? 6 : 4;
    }

    Vec3 position() {
        return Vec3.atLowerCornerOf(top.getBlockPos()).add(x / 16.0, 1, z / 16.0);
    }

    float phase(Motion action, float partial) {
        if (motion != action || duration == 0) return 0;
        float elapsed = top.getLevel().getGameTime() - started + partial;
        return elapsed > 0 && elapsed < duration ? elapsed / duration : 0;
    }

    void animate(Motion action, int ticks, long start) {
        motion = action;
        duration = ticks;
        started = start;
        top.sync();
    }

    CompoundTag save(HolderLookup.Provider registries, boolean client) {
        var tag = new CompoundTag();
        tag.put("Item", sample.save(registries));
        tag.putByte("X", (byte) x);
        tag.putByte("Z", (byte) z);
        tag.putByte("Facing", (byte) facing.get2DDataValue());
        if (client && duration > 0 && top.getLevel().getGameTime() < started + duration) {
            tag.putByte("Motion", (byte) motion.ordinal());
            tag.putLong("Start", started);
            tag.putInt("Duration", duration);
            boolean alchemy = motion == Motion.TRACE || motion == Motion.INFUSE;
            if (alchemy) tag.putInt("Tint", tint);
            if (alchemy || motion == Motion.WAVE || motion == Motion.TREE || motion == Motion.VEIN) {
                tag.putDouble("FromX", from.x);
                tag.putDouble("FromZ", from.z);
            }
            if (alchemy || motion == Motion.WAVE) {
                tag.putDouble("ToX", to.x);
                tag.putDouble("ToZ", to.z);
            }
        }
        return tag;
    }

    static ResearchPiece read(ResearchTable.Top top, CompoundTag tag, HolderLookup.Provider registries) {
        var item = ItemStack.parseOptional(registries, tag.getCompound("Item"));
        int x = tag.getByte("X"), z = tag.getByte("Z");
        if (item.isEmpty() || x < 0 || x > 15 || z < 0 || z > 15) return null;
        var piece = new ResearchPiece(top, x, z, Direction.from2DDataValue(tag.getByte("Facing") & 3), item);
        int id = tag.getByte("Motion");
        if (id > 0 && id < Motion.values().length) {
            piece.motion = Motion.values()[id];
            piece.started = tag.getLong("Start");
            piece.duration = tag.getInt("Duration");
            boolean alchemy = piece.motion == Motion.TRACE || piece.motion == Motion.INFUSE;
            if (alchemy) piece.tint = tag.getInt("Tint");
            if (alchemy || piece.motion == Motion.WAVE || piece.motion == Motion.TREE || piece.motion == Motion.VEIN) {
                piece.from = new Vec3(tag.getDouble("FromX"), 0, tag.getDouble("FromZ"));
            }
            if (alchemy || piece.motion == Motion.WAVE) {
                piece.to = new Vec3(tag.getDouble("ToX"), 0, tag.getDouble("ToZ"));
            }
        }
        return piece;
    }
}

package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** One entrance per destination level. Accessed on the server thread. */
final class GroveLanding extends SavedData {
    private static final Factory<GroveLanding> FACTORY = new Factory<>(GroveLanding::new, GroveLanding::load);
    private BlockPos anchor;

    static GroveLanding get(ServerLevel woods) {
        return woods.getDataStorage().computeIfAbsent(FACTORY, "pyrion_grove_landing");
    }

    static GroveLanding load(CompoundTag tag, HolderLookup.Provider registries) {
        var landing = new GroveLanding();
        if (tag.contains("Anchor", Tag.TAG_LONG)) landing.anchor = BlockPos.of(tag.getLong("Anchor"));
        return landing;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (anchor != null) tag.putLong("Anchor", anchor.asLong());
        return tag;
    }

    BlockPos anchor() { return anchor; }

    void claim(BlockPos feet) {
        if (anchor != null) return;
        anchor = feet.immutable();
        setDirty();
    }

    static final int RADIUS = 4;

    BlockPos nearby(ServerLevel level) {
        for (int radius = 0; radius <= RADIUS; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius || dx * dx + dz * dz > RADIUS * RADIUS) continue;
                    var column = anchor.offset(dx, 0, dz);
                    if (!level.getWorldBorder().isWithinBounds(column) || !level.isLoaded(column)) continue;
                    if (GroveTravel.safe(level, column)) return column;
                    if (GroveTravel.safe(level, column.above())) return column.above();
                    if (GroveTravel.safe(level, column.below())) return column.below();
                }
            }
        }
        return null;
    }
}

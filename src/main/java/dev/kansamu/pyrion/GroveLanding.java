package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** One entrance per destination level. Accessed on the server thread. */
final class GroveLanding extends SavedData {
    private static final Factory<GroveLanding> FACTORY = new Factory<>(GroveLanding::new, GroveLanding::load);
    private static final int[] HEIGHTS = {0, -1, 1, -2, 2};
    private BlockPos anchor;
    private BlockPos exit;

    static GroveLanding get(ServerLevel woods) {
        return woods.getDataStorage().computeIfAbsent(FACTORY, "pyrion_grove_landing");
    }

    static GroveLanding load(CompoundTag tag, HolderLookup.Provider registries) {
        var landing = new GroveLanding();
        if (tag.contains("Anchor", Tag.TAG_LONG)) landing.anchor = BlockPos.of(tag.getLong("Anchor"));
        if (tag.contains("Exit", Tag.TAG_LONG)) landing.exit = BlockPos.of(tag.getLong("Exit"));
        return landing;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (anchor != null) tag.putLong("Anchor", anchor.asLong());
        if (exit != null) tag.putLong("Exit", exit.asLong());
        return tag;
    }

    BlockPos anchor() { return anchor; }
    BlockPos exit() { return exit; }

    // Commit both positions together. A failed search must not pin the entire server to a bad site.
    boolean establish(ServerLevel level, BlockPos feet) {
        if (anchor != null && !anchor.equals(feet)) return false;
        if (exit != null) return true;
        if (!level.isLoaded(feet)) return false;
        return buildFrame(level, feet);
    }

    boolean establishCandidate(ServerLevel level, BlockPos feet, BlockPos failedAnchor) {
        if (!level.isLoaded(feet) || !GroveTravel.safe(level, feet)) return false;
        if (failedAnchor == null) return establish(level, feet);
        // Only the exact legacy entry that failed can be replaced.
        return exit == null && failedAnchor.equals(anchor) && buildFrame(level, feet);
    }

    private boolean buildFrame(ServerLevel level, BlockPos feet) {
        // Prefer the middle of the clearing behind the player, leaving the southbound trail open.
        for (int distance = 3; distance <= 10; distance++) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                var across = side.getClockWise();
                for (int i = 0; i <= distance * 2; i++) {
                    int offset = i % 2 == 0 ? i / 2 : -(i + 1) / 2;
                    var base = feet.relative(side, distance).relative(across, offset);
                    for (int dy : HEIGHTS) {
                        var sill = base.above(dy);
                        if (!GroveFrame.tryBuild(level, sill, across)) continue;
                        anchor = feet.immutable();
                        exit = sill;
                        setDirty();
                        return true;
                    }
                }
            }
        }
        return false;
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

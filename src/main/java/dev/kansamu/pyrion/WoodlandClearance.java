package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Read only structure references already available to the decorating chunk. */
final class WoodlandClearance {
    private WoodlandClearance() {}

    static boolean reserved(WorldGenLevel world, BlockPos pos) {
        if (!(world instanceof WorldGenRegion region)) return false;
        if (QuarryTrail.near(pos.getX(), pos.getZ(), 7)) return true;
        if (ResinBend.near(pos.getX(), pos.getZ(), 8)) return true;
        if (HighwoodPlan.onRoad(pos.getX(), pos.getZ(), 6)) return true;
        var chunk = region.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.STRUCTURE_REFERENCES, false);
        if (chunk == null) return false;
        for (var entry : chunk.getAllReferences().entrySet()) {
            if (!entry.getValue().isEmpty() && (entry.getKey() instanceof Boatyard || entry.getKey() instanceof RootPit)) {
                return true;
            }
        }
        return false;
    }
}

package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Read only structure references already available to the decorating chunk. */
final class WoodlandClearance {
    private WoodlandClearance() {}

    static boolean reserved(WorldGenLevel world, BlockPos pos) {
        if (!(world instanceof WorldGenRegion)) return false;
        if (WoodlandBrook.corridor(pos.getX(), pos.getZ())) return true;
        if (ForestSanctuary.near(pos.getX(),pos.getZ(),0)) return true;
        if (CrownStone.within(pos.getX(), pos.getZ(), 26)) return true;
        if (QuarryTrail.near(pos.getX(), pos.getZ(), 7)) return true;
        if (ResinBend.near(pos.getX(), pos.getZ(), 8)) return true;
        if (HighwoodPlan.onRoad(pos.getX(), pos.getZ(), 6)) return true;
        return structure(world, pos);
    }

    static boolean structure(WorldGenLevel world, BlockPos pos) {
        if (!(world instanceof WorldGenRegion region)) return false;
        var chunk = region.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.STRUCTURE_REFERENCES, false);
        if (chunk == null) return false;
        for (var entry : chunk.getAllReferences().entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            if (entry.getKey() instanceof HollowHill) {
                for (long start : entry.getValue()) {
                    var center = new net.minecraft.world.level.ChunkPos(start);
                    int dx = Math.abs(pos.getX() - center.getMiddleBlockX());
                    int dz = Math.abs(pos.getZ() - center.getMiddleBlockZ());
                    if (dx * dx + dz * dz <= 225 || Math.min(dx, dz) <= 3 && Math.max(dx, dz) <= 22) return true;
                }
            }
            if (entry.getKey() instanceof RootPit) {
                for (long start : entry.getValue()) {
                    if (start != QuarryTrail.PIT.toLong() || QuarryTrail.near(pos.getX(), pos.getZ(), 2)) return true;
                }
            }
        }
        return false;
    }
}

package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

final class CanyonGreenhouse {
    private CanyonGreenhouse() {}

    // Sample once when the bud is scheduled. The two panes span the flower and the open plume.
    static int bloomTicks(ServerLevel level, BlockPos orchid, int normalTicks) {
        if (normalTicks <= 1 || level.isOutsideBuildHeight(orchid.above())
                || level.isOutsideBuildHeight(orchid.below())) return normalTicks;
        var source = level.getChunkSource();
        var bed = source.getChunkNow(orchid.getX() >> 4, orchid.getZ() >> 4);
        var glass = Alchemy.GLASS.get();
        if (bed == null || !bed.getBlockState(orchid).is(RegionalCraft.ORCHID.get())
                || !bed.getBlockState(orchid.above()).is(glass)) return normalTicks;

        int delay = normalTicks;
        for (var side : Direction.Plane.HORIZONTAL) {
            var mouth = orchid.relative(side);
            var chunk = source.getChunkNow(mouth.getX() >> 4, mouth.getZ() >> 4);
            if (chunk == null || !chunk.getBlockState(mouth).isAir()
                    || !chunk.getBlockState(mouth.above()).is(glass)
                    || !chunk.getBlockState(mouth.below()).is(HorizonMaterials.STEAM_VENT.get())) continue;
            delay = Math.min(delay, heatedTicks(level.dimension(), mouth.below(), normalTicks));
        }
        return delay;
    }

    static int heatedTicks(ResourceKey<Level> dimension, BlockPos vent, int normalTicks) {
        boolean canyon = dimension == GroveTravel.WOODS
                && RegionMap.at(vent.getX(), vent.getZ()) == RegionMap.Region.CANYON;
        return Math.max(1, normalTicks / (canyon ? 4 : 2));
    }
}

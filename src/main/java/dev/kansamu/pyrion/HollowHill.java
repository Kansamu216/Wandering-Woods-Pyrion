package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/** Choose a dry approach below an existing ridge. Sample only generator heights during placement. */
final class HollowHill extends Structure {
    static final MapCodec<HollowHill> CODEC = simpleCodec(HollowHill::new);
    static final ChunkPos WET_SITE = new ChunkPos(4, 5);
    static final ChunkPos ORE_SITE = new ChunkPos(9, 11);

    HollowHill(StructureSettings settings) { super(settings); }
    @Override public StructureType<?> type() { return RootPit.HILL.get(); }

    static final class Placement extends RandomSpreadStructurePlacement {
        static final MapCodec<Placement> CODEC = MapCodec.unit(Placement::new);
        Placement() { super(8, 4, RandomSpreadType.LINEAR, 714539); }
        @Override public StructurePlacementType<?> type() { return SouthPassage.HILLS.get(); }
        @Override public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
            int cellX = Math.floorDiv(x, spacing()), cellZ = Math.floorDiv(z, spacing());
            if (cellX == 0 && cellZ == 0) return WET_SITE;
            if (cellX == 1 && cellZ == 1) return ORE_SITE;
            return super.getPotentialStructureChunk(seed, x, z);
        }
    }

    private static int ground(GenerationContext context, BlockPos column) {
        return context.chunkGenerator().getBaseHeight(column.getX(), column.getZ(),
                Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
    }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!(context.biomeSource() instanceof WoodlandBiomes)) return Optional.empty();
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        if (RegionMap.interior(x, z) < 30 || Math.hypot(x-FigSite.ARCH.getX(),z-FigSite.ARCH.getZ()) < 45) return Optional.empty();
        if (ForestSanctuary.near(x,z,32) || CrownStone.within(x, z, 55) || HighwoodPlan.onRoad(x, z, 24) || ResinBend.near(x, z, 22) || QuarryTrail.near(x, z, 26)
                || WoodlandAtlas.gorgeWeight(x, z) > .1) return Optional.empty();
        // Keep potential pit footprints clear before structure starts exist.
        for (var placement : new RandomSpreadStructurePlacement[]{new QuarryPlacement()}) {
            for (int dx : new int[]{-4, 4}) for (int dz : new int[]{-4, 4}) {
                var other = placement.getPotentialStructureChunk(context.seed(), chunk.x + dx, chunk.z + dz);
                if (Math.abs(other.x - chunk.x) <= 2 && Math.abs(other.z - chunk.z) <= 2) return Optional.empty();
            }
        }
        var center = new BlockPos(x, 0, z);
        int summit = ground(context, center);
        int sea = context.chunkGenerator().getSeaLevel();
        long shape = RootWalk.siteKey(context.seed(), x, z);
        Direction facing = null;
        int best = 0, base = 0;
        for (var side : Direction.Plane.HORIZONTAL) {
            var mouth = center.relative(side, 12);
            int y = ground(context, mouth);
            int slope = summit - y;
            if (y < sea + 6 || slope < 4 || slope > 17 || slope <= best) continue;
            if (Math.abs(ground(context, mouth.relative(side, 2)) - y) > 3) continue;
            if (ground(context, center.relative(side, 6)) < y + 2) continue;
            if (ground(context, center.relative(side.getClockWise(), 6)) < y + 1
                    || ground(context, center.relative(side.getCounterClockWise(), 6)) < y + 1) continue;
            facing = side;
            base = y;
            best = slope;
        }
        if (facing == null) return Optional.empty();
        boolean wet = chunk.equals(WET_SITE) || (!chunk.equals(ORE_SITE) && (shape & 1) == 0);
        var origin = new BlockPos(x, base, z);
        var piece = new HollowHillPiece(origin, facing, wet, shape);
        return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(piece)));
    }
}

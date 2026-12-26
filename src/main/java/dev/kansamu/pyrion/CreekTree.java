package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/** One potential crossing per reach. The root follows two dry banks, not a chunk boundary. */
final class CreekTree extends Structure {
    static final MapCodec<CreekTree> CODEC = simpleCodec(CreekTree::new);

    private CreekTree(StructureSettings settings) {
        super(settings);
    }

    @Override public StructureType<?> type() { return WoodlandStructures.CREEK_TREE.get(); }

    static final class Placement extends RandomSpreadStructurePlacement {
        static final MapCodec<Placement> CODEC = MapCodec.unit(Placement::new);

        Placement() { super(6, 2, RandomSpreadType.LINEAR, 462019); }

        @Override public StructurePlacementType<?> type() { return SouthPassage.CREEK.get(); }

        @Override public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
            int reach = Math.floorDiv(z, spacing());
            int centerZ = crossingZ(seed, reach);
            int centerX = (int) Math.round(WoodlandAtlas.inletX(centerZ));
            if (WoodlandAtlas.gorgeWeight(centerX, centerZ) > .95
                    && Math.floorDiv(centerX >> 4, spacing()) == Math.floorDiv(x, spacing())) {
                return new ChunkPos(centerX >> 4, centerZ >> 4);
            }
            return super.getPotentialStructureChunk(seed, x, z);
        }
    }

    static int crossingZ(long seed, int reach) {
        if (reach == 1) return 125 + Math.floorMod(RootWalk.siteKey(seed, reach, 462019), 11);
        if (reach == 2) return 230 + Math.floorMod(RootWalk.siteKey(seed, reach, 462019), 15);
        return reach * 96 + 68 + Math.floorMod(RootWalk.siteKey(seed, reach, 462019), 18);
    }

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!(context.biomeSource() instanceof WoodlandBiomes)) return Optional.empty();
        var chunk = context.chunkPos();
        int z = crossingZ(context.seed(), Math.floorDiv(chunk.z, 6));
        int x = (int) Math.round(WoodlandAtlas.inletX(z));
        if ((x >> 4) != chunk.x || (z >> 4) != chunk.z || WoodlandAtlas.gorgeWeight(x, z) <= .95) {
            return Optional.empty();
        }
        var generator = context.chunkGenerator();
        int sea = generator.getSeaLevel();
        if (floor(context, x, z) >= sea) return Optional.empty();
        int side = z < 192 ? -1 : context.random().nextBoolean() ? 1 : -1;
        var trunk = bank(context, x, z, side, 10);
        var toe = bank(context, x, z, -side, 9);
        if (trunk == null || toe == null || Math.abs(trunk.getY() - toe.getY()) > 4) return Optional.empty();
        long shape = RootWalk.siteKey(context.seed(), x, z);
        return Optional.of(new GenerationStub(new BlockPos(x, sea, z), builder ->
                builder.addPiece(new CreekTreePiece(trunk, toe, shape))));
    }

    private static BlockPos bank(GenerationContext context, int x, int z, int side, int offset) {
        int sea = context.chunkGenerator().getSeaLevel();
        // On a tight bend the upstream edge of a thick trunk can sit in midstream.
        for (int dz = -5; dz <= 5; dz++) {
            int shift = (int) Math.round(WoodlandAtlas.inletX(z + dz) - x);
            offset = Math.max(offset, side * shift + 8);
        }
        for (int i = offset; i <= offset + 4; i++) {
            int bx = x + side * i;
            int y = floor(context, bx, z);
            if (y < sea || y > sea + 5 || floor(context, bx - side * 2, z) < sea) continue;
            if (Math.abs(floor(context, bx, z + 2) - y) <= 3 && Math.abs(floor(context, bx, z - 2) - y) <= 3) {
                return new BlockPos(bx, y, z);
            }
        }
        return null;
    }

    private static int floor(GenerationContext context, int x, int z) {
        return context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                context.heightAccessor(), context.randomState());
    }
}

package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Empty husks collect just upwind of the shoots that escaped them. */
final class VeyraDrifts {
    private VeyraDrifts() {}

    static void decorate(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        if (!(world instanceof WorldGenRegion)) return;
        int cx = chunk.getMiddleBlockX(), cz = chunk.getMiddleBlockZ();
        if (cx > -260 || cz < -205 || cz > 380 || RegionMap.at(cx, cz) != RegionMap.Region.VEYRA
                || RegionMap.interior(cx, cz) < 24) return;
        if (cz > RegionMap.snowline(cx) && Math.abs(VeyraRelief.lakeEdge(cx, cz, 0)) > 30) return;

        // Stagger the search windows along the prevailing wind. Only exposed pairs qualify.
        if (chunk.z % 5 != 0 || Math.floorMod(chunk.x - Math.floorDiv(chunk.z, 5), 5) != 3) return;
        long key = RootWalk.siteKey(world.getSeed() ^ 0x57a19L, chunk.x, chunk.z);
        var sapling = HorizonTrees.Species.WINDPLUM.sapling.get().defaultBlockState();
        var husk = Pyrion.FRUIT_HUSK.get().defaultBlockState();
        for (int attempt = 0; attempt < 32; attempt++) {
            int cell = Math.floorMod(key + 37L * attempt, 100);
            int x = chunk.getBlockX(3 + cell % 10), z = chunk.getBlockZ(3 + cell / 10);
            int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
            if (y < 63 || !exposed(world, pos.set(x, y, z))) continue;
            var shoot = pos.immutable();
            int side = (int) ((key >>> attempt) & 1);
            if (!exposed(world, pos.set(x - 1, y, z + side))) continue;
            if (!sapling.canSurvive(world, shoot) || !husk.canSurvive(world, pos)) continue;
            if (world.setBlock(shoot, sapling, Block.UPDATE_CLIENTS)) {
                world.setBlock(pos, husk, Block.UPDATE_CLIENTS);
            }
            return;
        }
    }

    private static boolean exposed(WorldGenLevel world, BlockPos pos) {
        int x = pos.getX(), z = pos.getZ();
        if (world.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) != pos.getY()
                || !world.ensureCanWrite(pos) || !world.isEmptyBlock(pos)) return false;
        var soil = world.getBlockState(pos.below());
        if (!soil.is(Blocks.GRASS_BLOCK) && !soil.is(Blocks.PODZOL) && !soil.is(Blocks.MOSS_BLOCK)) return false;
        if (WoodlandClearance.reserved(world, pos) || FigSite.protectedColumn(world, x, z)
                || ForestSanctuary.near(x, z, 6) || Math.hypot(x + 451, z - 18) < 22) return false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                var ground = world.getBlockState(pos.offset(dx, -1, dz));
                if (ground.is(Blocks.ROOTED_DIRT) || ground.is(Blocks.COARSE_DIRT)
                        || ground.is(Blocks.DIRT_PATH) || ground.hasBlockEntity()
                        || world.getBlockState(pos.offset(dx, 0, dz)).hasBlockEntity()) return false;
            }
        }
        return true;
    }
}

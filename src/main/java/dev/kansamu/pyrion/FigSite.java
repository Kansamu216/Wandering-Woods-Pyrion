package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/** One seeded grove in a 40-block cell. The two passes share the same owner and footprint. */
record FigSite(int x, int z, long seed) {
    private static final int SIZE = 40;
    private static final int SEARCH = 2;

    static FigSite at(long seed, int x, int z) {
        int cx = Math.floorDiv(x, SIZE), cz = Math.floorDiv(z, SIZE);
        long key = RootWalk.siteKey(seed ^ 0x539EB1111A6F56DEL, cx, cz);
        return new FigSite(SIZE * cx + 15 + Math.floorMod(key, 11),
                SIZE * cz + 15 + Math.floorMod(key >>> 16, 11), key);
    }

    private boolean allowed() {
        return !QuarryTrail.near(x, z, 24) && !HighwoodPlan.onRoad(x, z, 21 + SEARCH) && !ResinBend.near(x, z, 22 + SEARCH);
    }

    static boolean protectedColumn(WorldGenLevel world, int x, int z) {
        if (!(world instanceof WorldGenRegion)) return false;
        var site = at(world.getSeed(), x, z);
        int dx = Math.abs(x - site.x), dz = Math.abs(z - site.z);
        // Keep the walk, its outer mineral seam, plum and return lane available.
        return ((dx <= 12 && dz <= 12) || (dx <= 4 && dz <= 15)) && site.allowed();
    }

    // Above the walking lane only the main trunk and mineral arch need headroom.
    static boolean overlaps(WorldGenLevel world, BlockPos pos, int aboveBase) {
        if (aboveBase < 5) return protectedColumn(world, pos.getX(), pos.getZ());
        var site = at(world.getSeed(), pos.getX(), pos.getZ());
        int dx = Math.abs(pos.getX() - site.x);
        int dz = pos.getZ() - site.z;
        return dx <= 5 && (Math.abs(dz) <= 5 || Math.abs(dz - 10) <= 2) && site.allowed();
    }

    // A previous pass may have raised the heightmap to a distant crown. Only descend
    // through air and vegetation. Solid objects, water and artificial floors still veto the site.
    static BlockPos forestFloor(WorldGenLevel world, int x, int z) {
        int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        int floor = Math.max(world.getMinBuildHeight() + 1, y - 48);
        while (y > floor) {
            var below = new BlockPos(x, y - 1, z);
            var block = world.getBlockState(below);
            if (!block.is(net.minecraft.tags.BlockTags.LEAVES) && !TrailGrade.clear(world, below)) break;
            y--;
        }
        return new BlockPos(x, y, z);
    }

    static boolean place(WorldGenLevel world, BlockPos origin, boolean grove) {
        var chunk = new ChunkPos(origin);
        var site = at(world.getSeed(), chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
        if ((site.x >> 4) != chunk.x || (site.z >> 4) != chunk.z || !site.allowed()) return false;
        // A second pass can grow a lone ancient tree where a whole fork did not fit.
        boolean arch = RootWalk.completeArch(world.getSeed(), chunk.x, chunk.z);
        for (int radius = 0; radius <= SEARCH; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = site.x + dx, z = site.z + dz;
                    if ((x >> 4) != chunk.x || (z >> 4) != chunk.z) continue;
                    var foot = forestFloor(world, x, z);
                    if (!TrailGrade.soil(world, foot.below()) || !TrailGrade.clear(world, foot)) continue;
                    if (!world.getBiome(foot).is(Pyrion.id("highwood"))) continue;
                    var random = RandomSource.create(site.seed ^ BlockPos.asLong(dx, 0, dz));
                    if (grove) {
                        if (!RootWalk.build(world, foot, random, arch)) continue;
                    } else {
                        Direction across = Direction.Plane.HORIZONTAL.getRandomDirection(random);
                        var plan = new GroveFeature.Plan(WorkshopTrees.BANNERFIG, foot, across);
                        if (!HighwoodFeature.oldFig(plan, world, random, across) || !plan.fits(world)) continue;
                        plan.apply(world);
                        ApricotBracket.decorate(world, plan, true, across);
                        plan.hangRoots(world, true);
                    }
                    ResinDeck.tryPlace(world, foot, site.seed);
                    FigCicada.decorate(world, foot, true);
                    return true;
                }
            }
        }
        return false;
    }
}

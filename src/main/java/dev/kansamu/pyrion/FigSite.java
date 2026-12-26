package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/** Walks compete with adjacent sites. Other suitable sites can grow a solid, wild fig. */
record FigSite(int x, int z, long seed) {
    private static final int SIZE = 64;
    private static final int INSET = 18;
    private static final int SEARCH = 2;
    static final BlockPos ARCH = new BlockPos(-280,86,232);

    static FigSite at(long seed, int x, int z) {
        int cx = Math.floorDiv(x, SIZE), cz = Math.floorDiv(z, SIZE);
        if (cx == Math.floorDiv(ARCH.getX(),SIZE) && cz == Math.floorDiv(ARCH.getZ(),SIZE)) {
            return new FigSite(ARCH.getX(),ARCH.getZ(),Long.MIN_VALUE);
        }
        long key = RootWalk.siteKey(seed ^ 0x539EB1111A6F56DEL, cx, cz);
        int span = SIZE - 2 * INSET + 1;
        return new FigSite(SIZE * cx + INSET + Math.floorMod(key, span),
                SIZE * cz + INSET + Math.floorMod(key >>> 16, span), key);
    }

    // Rank sites by the same seed in both generation passes, without loading neighbours.
    boolean hasWalk(long worldSeed) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                var other = at(worldSeed, x + dx * SIZE, z + dz * SIZE);
                if (other.seed < seed && other.allowed()) return false;
            }
        }
        return true;
    }

    private boolean allowed() {
        if (CrownStone.within(x, z, 43) || ForestSanctuary.near(x,z,17) || RegionMap.interior(x, z) < 23) return false;
        // The stream corridor is too narrow for the full old fig grove and its mineral walk.
        if (WoodlandAtlas.gorgeWeight(x, z) > .35 && Math.abs(x - WoodlandAtlas.inletX(z)) < 54) return false;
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
        if (grove && !site.hasWalk(world.getSeed())) return false;
        // A second pass can grow a lone ancient tree where a whole fork did not fit.
        boolean arch = site.seed == Long.MIN_VALUE || RootWalk.completeArch(world.getSeed(), chunk.x, chunk.z);
        for (int radius = 0; radius <= SEARCH; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = site.x + dx, z = site.z + dz;
                    if ((x >> 4) != chunk.x || (z >> 4) != chunk.z) continue;
                    var foot = forestFloor(world, x, z);
                    if (!TrailGrade.soil(world, foot.below()) || !TrailGrade.clear(world, foot)) continue;
                    var biome = world.getBiome(foot);
                    if (!biome.is(Pyrion.id("highwood")) && !biome.is(Pyrion.id("banyan_grove"))
                            && !biome.is(Pyrion.id("firefly_wood"))) continue;
                    var random = RandomSource.create(site.seed == Long.MIN_VALUE ? 31 : site.seed ^ BlockPos.asLong(dx, 0, dz));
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

package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** The fork, the fig and the remains of an arch share one sight line. */
final class RootWalk extends Feature<NoneFeatureConfiguration> {
    /** A patch keeps two arches far enough apart that they never stand side by side. */
    private static final int PATCH = 4;

    RootWalk() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        return FigSite.place(context.level(), context.origin(), true);
    }

    /** Landmark entry: the original full arch, kept whole for tests and direct callers. */
    static boolean build(WorldGenLevel world, BlockPos center, RandomSource random) {
        return build(world, center, random, true);
    }

    /** One plot. Without {@code arch} the far end stops at its two banded posts. */
    static boolean build(WorldGenLevel world, BlockPos center, RandomSource random, boolean arch) {
        if (!TrailGrade.soil(world, center.below())) return false;
        int side = random.nextBoolean() ? 1 : -1;
        var fig = new GroveFeature.Plan(WorkshopTrees.BANNERFIG, center, Direction.EAST);
        if (!HighwoodFeature.oldFig(fig, world, random, Direction.EAST, true) || !fig.fits(world)) return false;
        int reach = 8 + random.nextInt(2);
        return layout(world, center, fig, random, side, reach, arch)
                || layout(world, center, fig, random, -side, reach, arch);
    }

    private static boolean layout(WorldGenLevel world, BlockPos center, GroveFeature.Plan fig,
                                  RandomSource random, int side, int reach, boolean arch) {
        var route = new TrailGrade(world, center);
        var plumFoot = route.foot(6 * side, -6);
        if (plumFoot == null) return false;
        var plum = new GroveFeature.Plan(WorkshopTrees.HONEYPLUM, plumFoot, Direction.EAST);
        HighwoodFeature.plum(plum, random, Direction.EAST);
        for (int z = -13; z <= 13; z++) {
            for (int x = 0; x <= 1; x++) {
                if (!route.path(x, z, random.nextInt(6) == 0 ? Blocks.ROOTED_DIRT : Blocks.COARSE_DIRT)) return false;
            }
        }
        // Place each horizontal connector on the preceding row so corners touch by face.
        for (int z = -10; z <= 9; z++) {
            int x = bend(z, reach) * side;
            int next = bend(z + 1, reach) * side;
            for (int a = Math.min(x, next); a <= Math.max(x, next); a++) {
                if (!route.path(a, z, random.nextBoolean() ? Blocks.ROOTED_DIRT : Blocks.COARSE_DIRT)) return false;
            }
        }
        int spurX = side * (reach + 1);
        if (!route.arch(arch) || !route.post(-2, -10, Pyrion.TRAIL_POST.get())
                || !route.post(3, 8, Pyrion.TRAIL_POST.get())
                || !route.post(spurX, 1, Pyrion.SPUR_POST.get())) return false;
        // The single band points to a white mineral seam on the outside of the turn.
        var tuff = route.foot(spurX, -1);
        if (tuff == null || !route.post(spurX, -1, Blocks.TUFF)
                || !route.add(tuff.above(), Blocks.CALCITE)) return false;
        if (!route.outcrop(spurX, 0, Pyrion.RING_ORE.get())) return false;
        if (!plum.fits(world) || fig.intersects(plum) || route.conflicts(fig) || route.conflicts(plum)) return false;
        fig.apply(world);
        plum.apply(world);
        route.apply();
        // Both pockets face the player on the outgoing walk, outside the two clear columns.
        SapKnot.attach(world, center.offset(-1, 1, -3), Direction.NORTH);
        SapKnot.attach(world, center.offset(2, 1, -2), Direction.NORTH);
        RainCache.placeNear(world, center, side, reach, arch, plumFoot);
        ApricotBracket.decorate(world, fig, true, Direction.EAST);
        fig.hangRoots(world, true);
        return true;
    }

    static int bend(int z, int reach) {
        return Math.clamp(Math.min(z + 10, 9 - z), 0, 4) * reach / 4;
    }

    /**
     * The pale arch is the loudest piece of the landmark, so it is kept to one site per 4x4
     * chunk patch: a deterministic chunk of the middle 2x2 plus its diagonal corner as a second
     * chance. Every other fork ends in the two banded posts and lets the hollow fig frame the
     * glade. Pure: the same seed and chunk always answer the same, nothing is loaded or searched
     * and no random sequence is consumed.
     */
    static boolean completeArch(long seed, int chunkX, int chunkZ) {
        int patchX = Math.floorDiv(chunkX, PATCH);
        int patchZ = Math.floorDiv(chunkZ, PATCH);
        int localX = Math.floorMod(chunkX, PATCH);
        int localZ = Math.floorMod(chunkZ, PATCH);
        if (localX < 1 || localX > 2 || localZ < 1 || localZ > 2) return false;
        long key = siteKey(seed, patchX, patchZ);
        int siteX = 1 + (int) (key & 1L);
        int siteZ = 1 + (int) ((key >>> 1) & 1L);
        boolean site = localX == siteX && localZ == siteZ;
        boolean backup = localX == PATCH - 1 - siteX && localZ == PATCH - 1 - siteZ;
        return site || backup;
    }

    /** Pack a patch address into one long so neighbouring patches never share a key. */
    static long siteKey(long seed, int patchX, int patchZ) {
        long address = ((long) patchX << 32) | (patchZ & 0xFFFFFFFFL);
        return mix(seed ^ address);
    }

    private static long mix(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}

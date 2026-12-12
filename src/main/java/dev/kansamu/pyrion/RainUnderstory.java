package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.CaveVinesBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Layered wet understory for highwood: moss, ferns, large ferns, azaleas and a few hanging
 * vines. Everything is sampled around the feature origin only; no chunk is loaded and each
 * column is bounds-checked with {@link WorldGenLevel#ensureCanWrite} before use. The feature
 * is registered once and is listed only in the highwood biome.
 */
final class RainUnderstory extends Feature<NoneFeatureConfiguration> {
    private static final int RADIUS = 4;
    private static final int CELLS = 18; // a soft circle inside the 9x9 square
    private static final int SHADE_HEIGHT = 36;
    private static final int VINE_TRIES = 16;
    private static final ResourceLocation RAIN_CACHE = Pyrion.id("rain_cache");

    RainUnderstory() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        return place(context.level(), context.origin(), context.random());
    }

    static boolean place(WorldGenLevel level, BlockPos origin, RandomSource random) {
        var sites = sites(level, origin);
        if (sites.isEmpty()) return false;
        moss(level, sites, random);
        ferns(level, sites, random);
        largeFern(level, sites, random);
        azaleas(level, sites, random);
        scatter(level, sites, random);
        boolean vine = vine(level, sites, random);
        for (var site : sites) if (site.used) return true;
        return vine;
    }

    /** Find one exposed soil cell per column. Existing plants, trunks, water and roads are left alone. */
    private static List<Site> sites(WorldGenLevel level, BlockPos origin) {
        var sites = new ArrayList<Site>(61);
        int minY = level.getMinBuildHeight() + 1;
        int maxY = level.getMaxBuildHeight() - 2;
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (dx * dx + dz * dz > CELLS) continue;
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                if (level instanceof net.minecraft.server.level.WorldGenRegion
                        && ((x >> 4) != (origin.getX() >> 4) || (z >> 4) != (origin.getZ() >> 4))) continue;
                if (!level.getWorldBorder().isWithinBounds(x, z) || FigSite.protectedColumn(level, x, z)) continue;
                var column = new BlockPos(x, origin.getY(), z);
                if (WoodlandClearance.reserved(level, column)) continue;
                // Each tree canopy has a different height. Search beneath its own leaves,
                // stopping at fluids, built roofs, trunks and every other solid obstruction.
                int top = level instanceof net.minecraft.server.level.WorldGenRegion
                        ? level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, x, z)
                        : origin.getY();
                int bottom = Math.max(minY, top - 48);
                for (int y = Math.min(maxY, top); y >= bottom; y--) {
                    var pos = column.atY(y);
                    var state = level.getBlockState(pos);
                    if (!state.getFluidState().isEmpty()) break;
                    if (state.is(BlockTags.LEAVES)) continue;
                    if (!open(state)) break;
                    var ground = level.getBlockState(pos.below());
                    if (!soil(ground)) continue;
                    if (level.ensureCanWrite(pos) && level.ensureCanWrite(pos.below()) && clear(level, pos)) {
                        sites.add(new Site(pos, shade(level, pos)));
                    }
                    break;
                }
            }
        }
        return sites;
    }

    private static boolean soil(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.PODZOL);
    }

    /** The canopy above a column decides whether the patch is dense or sparse. */
    private static boolean shade(WorldGenLevel level, BlockPos pos) {
        int max = Math.min(level.getMaxBuildHeight() - 1, pos.getY() + SHADE_HEIGHT);
        for (int y = pos.getY() + 1; y <= max; y++) {
            if (level.getBlockState(pos.atY(y)).is(BlockTags.LEAVES)) return true;
        }
        return false;
    }

    /** One empty block of shoulder beside a coarse/rooted dirt trail, plus one clear ring at a cache. */
    private static boolean clear(WorldGenLevel level, BlockPos pos) {
        return !trail(level, pos, 1) && !cache(level, pos);
    }

    private static boolean trail(WorldGenLevel level, BlockPos pos, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                var ground = level.getBlockState(pos.offset(dx, -1, dz));
                if (ground.is(Blocks.COARSE_DIRT) || ground.is(Blocks.ROOTED_DIRT)) return true;
            }
        }
        return false;
    }

    private static boolean cache(WorldGenLevel level, BlockPos pos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (isCache(level.getBlockState(pos.offset(dx, dy, dz)))) return true;
                }
            }
        }
        return false;
    }

    private static boolean isCache(BlockState state) {
        return state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST)
                || RAIN_CACHE.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    private static void moss(WorldGenLevel level, List<Site> sites, RandomSource random) {
        for (int blob = 0; blob < 2; blob++) {
            Site center = unused(sites, random, true);
            if (center == null) return;
            boolean first = true;
            for (Site site : sites) {
                if (site.used || distance(site, center) > 1) continue;
                if (random.nextFloat() > (site.shade ? 0.65F : 0.45F)) continue;
                if (!mossGround(level, site)) continue;
                site.used = true;
                if (first || random.nextFloat() < 0.5F) carpet(level, site);
                first = false;
            }
        }
    }

    private static boolean mossGround(WorldGenLevel level, Site site) {
        var ground = level.getBlockState(site.pos.below());
        if (!soil(ground) || !ground.getFluidState().isEmpty() || ground.hasBlockEntity()) return false;
        return level.setBlock(site.pos.below(), Blocks.MOSS_BLOCK.defaultBlockState(), 2);
    }

    private static boolean carpet(WorldGenLevel level, Site site) {
        if (!open(level.getBlockState(site.pos))) return false;
        var state = Blocks.MOSS_CARPET.defaultBlockState();
        if (!state.canSurvive(level, site.pos)) return false;
        return level.setBlock(site.pos, state, 2);
    }

    private static void ferns(WorldGenLevel level, List<Site> sites, RandomSource random) {
        for (int blob = 0; blob < 2; blob++) {
            Site center = unused(sites, random, true);
            if (center == null) return;
            plant(level, center, Blocks.FERN);
            for (Site site : sites) {
                if (site.used || distance(site, center) > 1) continue;
                if (random.nextFloat() <= (site.shade ? 0.55F : 0.25F)) plant(level, site, Blocks.FERN);
            }
        }
    }

    private static void largeFern(WorldGenLevel level, List<Site> sites, RandomSource random) {
        Site site = unused(sites, random, false);
        if (site == null || !open(level.getBlockState(site.pos))) return;
        var upper = site.pos.above();
        if (!level.getBlockState(upper).isAir()) return;
        var lower = Blocks.LARGE_FERN.defaultBlockState();
        if (!lower.canSurvive(level, site.pos)) return;
        level.setBlock(site.pos, lower, 2);
        level.setBlock(upper, lower.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 2);
        site.used = true;
    }

    private static void azaleas(WorldGenLevel level, List<Site> sites, RandomSource random) {
        Site center = unused(sites, random, true);
        if (center == null) return;
        plant(level, center, Blocks.AZALEA);
        for (Site site : sites) {
            if (site.used || distance(site, center) > 1) continue;
            if (random.nextFloat() <= (site.shade ? 0.6F : 0.25F)) plant(level, site, Blocks.AZALEA);
        }
        for (Site site : sites) {
            if (!site.used && distance(site, center) <= 1 && plant(level, site, Blocks.FLOWERING_AZALEA)) return;
        }
        Site flower = unused(sites, random, false);
        if (flower != null) plant(level, flower, Blocks.FLOWERING_AZALEA);
    }

    private static void scatter(WorldGenLevel level, List<Site> sites, RandomSource random) {
        for (Site site : sites) {
            if (site.used || random.nextFloat() > (site.shade ? 0.18F : 0.05F)) continue;
            if (random.nextBoolean()) plant(level, site, Blocks.FERN);
            else if (carpet(level, site)) site.used = true;
        }
    }

    private static boolean plant(WorldGenLevel level, Site site, Block block) {
        if (site.used || !open(level.getBlockState(site.pos))) return false;
        var state = block.defaultBlockState();
        if (!state.canSurvive(level, site.pos)) return false;
        if (!level.setBlock(site.pos, state, 2)) return false;
        site.used = true;
        return true;
    }

    /** Air, or the short grass already scattered by the biome, is low ground cover we may replace. */
    private static boolean open(BlockState state) {
        return state.isAir() || state.is(Blocks.SHORT_GRASS);
    }

    private static Site unused(List<Site> sites, RandomSource random, boolean shade) {
        int start = random.nextInt(sites.size());
        Site fallback = null;
        for (int i = 0; i < sites.size(); i++) {
            Site site = sites.get((start + i) % sites.size());
            if (site.used) continue;
            if (site.shade == shade) return site;
            if (fallback == null) fallback = site;
        }
        return fallback;
    }

    private static int distance(Site a, Site b) {
        return Math.max(Math.abs(a.pos.getX() - b.pos.getX()), Math.abs(a.pos.getZ() - b.pos.getZ()));
    }

    /** One strand per patch, always hanging from a bannerfig leaf or a bannerfig branch. */
    private static boolean vine(WorldGenLevel level, List<Site> sites, RandomSource random) {
        int start = random.nextInt(sites.size());
        for (int i = 0; i < VINE_TRIES; i++) {
            Site site = sites.get((start + i) % sites.size());
            if (trail(level, site.pos, 1) || cache(level, site.pos)) continue;
            Anchor anchor = anchor(level, site.pos);
            if (anchor == null) continue;
            int floor = site.pos.getY() - 1;
            if (anchor.leaf ? hangVine(level, anchor.pos, floor, random)
                    : hangCaveVine(level, anchor.pos, floor, random)) return true;
        }
        return false;
    }

    private static Anchor anchor(WorldGenLevel level, BlockPos site) {
        int max = Math.min(level.getMaxBuildHeight() - 1, site.getY() + SHADE_HEIGHT);
        for (int y = site.getY() + 4; y <= max; y++) {
            var pos = site.atY(y);
            var state = level.getBlockState(pos);
            if (state.is(WorkshopTrees.BANNERFIG.leaves.get())) {
                if (level.getBlockState(pos.below()).isAir()) return new Anchor(pos, true);
                continue;
            }
            if (state.is(WorkshopTrees.BANNERFIG.log.get())) {
                if (level.getBlockState(pos.below()).isAir()) return new Anchor(pos, false);
                continue;
            }
            if (!state.isAir() && !state.canBeReplaced()) return null;
        }
        return null;
    }

    /**
     * A vanilla vine may hang below leaves only because the top block is also attached to a
     * neighbour face; every body block copies that face and is held by the vine above it.
     * The length stops at four blocks and never enters the three-block path headroom.
     */
    static boolean hangVine(WorldGenLevel level, BlockPos leaf, int floorY, RandomSource random) {
        BlockPos top = leaf.below();
        if (!level.getBlockState(top).isAir()) return false;
        if (!VineBlock.isAcceptableNeighbour(level, leaf, Direction.DOWN)) return false;
        Direction side = null;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (VineBlock.isAcceptableNeighbour(level, top.relative(direction), direction)) {
                side = direction;
                break;
            }
        }
        int max = Math.min(4, top.getY() - floorY - 3);
        if (max < 1) return false;
        int length = side == null ? 1 : 1 + random.nextInt(max);
        for (int i = 0; i < length; i++) if (!level.getBlockState(top.below(i)).isAir()) return false;
        var head = Blocks.VINE.defaultBlockState().setValue(VineBlock.UP, true);
        if (side != null) head = head.setValue(VineBlock.getPropertyForFace(side), true);
        level.setBlock(top, head, 2);
        if (side != null) {
            var body = Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(side), true);
            for (int i = 1; i < length; i++) level.setBlock(top.below(i), body, 2);
        }
        return true;
    }

    /** Cave vines need a full face; a bannerfig branch is the natural anchor for their berries. */
    static boolean hangCaveVine(WorldGenLevel level, BlockPos log, int floorY, RandomSource random) {
        BlockPos top = log.below();
        if (!level.getBlockState(top).isAir()) return false;
        if (!Blocks.CAVE_VINES_PLANT.defaultBlockState().canSurvive(level, top)) return false;
        int max = Math.min(4, top.getY() - floorY - 3);
        if (max < 1) return false;
        int length = 1 + random.nextInt(max);
        for (int i = 0; i < length; i++) if (!level.getBlockState(top.below(i)).isAir()) return false;
        var body = Blocks.CAVE_VINES_PLANT.defaultBlockState();
        for (int i = 0; i < length - 1; i++) level.setBlock(top.below(i), body, 2);
        var tip = Blocks.CAVE_VINES.defaultBlockState()
                .setValue(CaveVinesBlock.AGE, CaveVinesBlock.MAX_AGE)
                .setValue(CaveVines.BERRIES, random.nextInt(3) == 0);
        level.setBlock(top.below(length - 1), tip, 2);
        return true;
    }

    private record Anchor(BlockPos pos, boolean leaf) {}

    private static final class Site {
        private final BlockPos pos;
        private final boolean shade;
        private boolean used;

        private Site(BlockPos pos, boolean shade) {
            this.pos = pos;
            this.shade = shade;
        }
    }
}

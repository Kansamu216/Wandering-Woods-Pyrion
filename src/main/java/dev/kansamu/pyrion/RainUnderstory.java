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
 * Layered wet understory for the forest: moss, ferns, large ferns, azaleas and a few hanging
 * vines. Everything is sampled around the feature origin only; no chunk is loaded and each
 * column is bounds-checked with {@link WorldGenLevel#ensureCanWrite} before use.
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
        figFringe(level, sites);
        orchardFringe(level, sites);
        shoreline(level, sites);
        rootFringe(level, sites);
        moss(level, sites, random);
        ferns(level, sites, random);
        // A clipped patch or a second pass through an existing thicket may have
        // only a handful of open sites. Keep those gaps low and passable.
        if (sites.size() >= 12) largeFern(level, sites, random);
        if (sites.size() >= 20) azaleas(level, sites, random);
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
                int lowestLeaf = Integer.MAX_VALUE;
                for (int y = Math.min(maxY, top); y >= bottom; y--) {
                    var pos = column.atY(y);
                    var state = level.getBlockState(pos);
                    if (!state.getFluidState().isEmpty()) break;
                    if (state.is(BlockTags.LEAVES)) {
                        lowestLeaf = y;
                        continue;
                    }
                    if (!open(state)) break;
                    var ground = level.getBlockState(pos.below());
                    if (!soil(ground)) continue;
                    if (level.ensureCanWrite(pos) && level.ensureCanWrite(pos.below()) && clear(level, pos)
                            && !resinAccess(level, pos)) {
                        // Reuse leaves seen on the way down. An origin below the canopy still needs the upward check.
                        boolean shaded = lowestLeaf <= y + SHADE_HEIGHT || shade(level, pos);
                        sites.add(new Site(pos, shaded, ForestFloor.bed(level.getSeed(), x, z)));
                    }
                    break;
                }
            }
        }
        return sites;
    }

    private static void orchardFringe(WorldGenLevel level, List<Site> sites) {
        var plum = WorkshopTrees.HONEYPLUM.log.get();
        var willow = WorkshopTrees.SILVERWILLOW.log.get();
        for (var site : sites) {
            if (site.used) continue;
            var pos = site.pos;
            for (var side : Direction.Plane.HORIZONTAL) {
                var neighbor = pos.relative(side);
                if ((neighbor.getX() >> 4) != (pos.getX() >> 4) || (neighbor.getZ() >> 4) != (pos.getZ() >> 4)) continue;
                var trunk = level.getBlockState(neighbor);
                if (site.shade && trunk.is(BlockTags.LOGS) && !trunk.is(plum)
                        && !trunk.is(WorkshopTrees.BANNERFIG.log.get()) && level.getBlockState(neighbor.above()).is(trunk.getBlock())) {
                    site.root = true;
                }
                if (trunk.is(willow) && openWaterBeside(level, pos)) {
                    site.used = carpet(level, site);
                    break;
                }
                if (trunk.is(plum)) {
                    // Pick one golden accent per trunk. Leave the other sides to the surrounding forest.
                    long seed = level.getSeed() ^ net.minecraft.util.Mth.getSeed(neighbor);
                    if (side.getOpposite() == Direction.from2DDataValue((int) (seed & 3))) {
                        plant(level, site, Blocks.DANDELION);
                        break;
                    }
                }
            }
        }
    }

    // One sheltered trunk per patch. The cap can be collected and studied, the two
    // lower companions leave the other sides open. Never place on the trunk itself.
    private static void rootFringe(WorldGenLevel level, List<Site> sites) {
        Site root = null;
        for (Site site : sites) {
            if (site.used || !site.root) continue;
            if (root == null || site.bed > root.bed) root = site;
        }
        if (root == null) return;
        boolean wet = root.bed > .12;
        Block accent = wet ? ForestFlora.HONEY_CAP.block.get() : root.bed < -.22
                ? ForestFlora.RUST_FROND.block.get() : WorkshopTrees.FAN_FERN.get();
        if (!plant(level, root, accent)) return;
        int placed = 0;
        for (Site site : sites) {
            if (site.used || !site.shade || site.root || site.pos.distManhattan(root.pos) != 1) continue;
            if (wet && placed == 0) site.used = carpet(level, site);
            else plant(level, site, wet ? WorkshopTrees.FAN_FERN.get() : Blocks.FERN);
            if (site.used && ++placed == 2) break;
        }
    }

    // Work only inside the existing trail-, structure- and soil-checked candidate list.
    private static void figFringe(WorldGenLevel level, List<Site> sites) {
        var trunk = WorkshopTrees.BANNERFIG.log.get();
        for (var site : sites) {
            if (!site.shade) continue;
            boolean besideRoot = false;
            for (var side : Direction.Plane.HORIZONTAL) {
                if (level.getBlockState(site.pos.relative(side)).is(trunk)) {
                    besideRoot = true;
                    break;
                }
            }
            if (!besideRoot) continue;
            int x = site.pos.getX(), z = site.pos.getZ();
            double damp = ForestFloor.drift(level.getSeed(), x, z);
            if (damp < -.5) continue;
            long fleck = RootWalk.siteKey(level.getSeed() ^ 0x73e1L, x, z);
            if ((fleck & 3) == 0) continue;
            if (damp > .54) plant(level, site, ForestFlora.WOVEN_PALM.block.get());
            else if ((fleck & 4) == 0) plant(level, site, WorkshopTrees.FAN_FERN.get());
            else site.used = carpet(level, site);
        }
    }

    // Select a short stretch of bank per patch. Only the existing screened sites are writable.
    private static void shoreline(WorldGenLevel level, List<Site> sites) {
        for (var site : sites) {
            if (site.used) continue;
            var pos = site.pos;
            if ((RootWalk.siteKey(level.getSeed() ^ 0xb208L, pos.getX(), pos.getZ()) & 3) == 0) continue;
            if (!openWaterBeside(level, pos)) continue;
            double damp = ForestFloor.drift(level.getSeed(), pos.getX(), pos.getZ());
            if (damp < -.42) continue;
            if (site.shade) plant(level, site, damp > .25 ? WorkshopTrees.FAN_FERN.get() : Blocks.FERN);
            else if (damp > .08) plant(level, site, ForestFlora.RIVER_RUSH.block.get());
            else site.used = carpet(level, site);
        }
    }

    private static boolean openWaterBeside(WorldGenLevel level, BlockPos pos) {
        for (var side : Direction.Plane.HORIZONTAL) {
            var bank = pos.relative(side);
            if ((bank.getX() >> 4) != (pos.getX() >> 4) || (bank.getZ() >> 4) != (pos.getZ() >> 4)) continue;
            var water = level.getBlockState(bank.below());
            if (water.is(Blocks.WATER) && water.getFluidState().isSource() && level.getBlockState(bank).isAir()) {
                return true;
            }
        }
        return false;
    }

    static boolean resinAccess(WorldGenLevel level, BlockPos pos) {
        var knot = Pyrion.SAP_KNOT.get();
        if (level.getBlockState(pos.above()).is(knot)) return true;
        for (var side : Direction.Plane.HORIZONTAL) {
            var neighbor = pos.relative(side);
            if (level.getBlockState(neighbor).is(knot) || level.getBlockState(neighbor.above()).is(knot)) return true;
        }
        return false;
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
        int clusters = sites.size() < 24 ? 1 : 2;
        for (int blob = 0; blob < clusters; blob++) {
            Site center = unused(sites, random, true);
            if (center == null) return;
            boolean first = true;
            for (Site site : sites) {
                if (site.used || distance(site, center) > 1) continue;
                if (Math.abs(site.pos.getY() - center.pos.getY()) > 1) continue;
                if (random.nextFloat() > (site.shade ? .67 : .34) + .26 * site.bed) continue;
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
        int clusters = sites.size() < 24 ? 1 : 2;
        for (int blob = 0; blob < clusters; blob++) {
            Site center = unused(sites, random, true);
            if (center == null) return;
            plant(level, center, Blocks.FERN);
            for (Site site : sites) {
                if (site.used || distance(site, center) > 1) continue;
                if (Math.abs(site.pos.getY() - center.pos.getY()) > 1) continue;
                if (random.nextFloat() <= (site.shade ? .58 : .23) + .21 * site.bed) {
                    plant(level, site, site.shade && site.bed > .48 ? WorkshopTrees.FAN_FERN.get() : Blocks.FERN);
                }
            }
        }
    }

    private static void largeFern(WorldGenLevel level, List<Site> sites, RandomSource random) {
        Site site = unused(sites, random, true);
        if (site == null || (!site.shade && site.bed < -.18) || !open(level.getBlockState(site.pos))) return;
        var upper = site.pos.above();
        if (!level.ensureCanWrite(upper) || !level.getBlockState(upper).isAir()) return;
        var lower = Blocks.LARGE_FERN.defaultBlockState();
        if (!lower.canSurvive(level, site.pos)) return;
        level.setBlock(site.pos, lower, 2);
        level.setBlock(upper, lower.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), 2);
        site.used = true;
    }

    private static void azaleas(WorldGenLevel level, List<Site> sites, RandomSource random) {
        // Keep the solid shrubs in short pairs. Prefer the transition from shade to light.
        // Sites are in x/z order. Consecutive entries can form a pair without a second terrain scan.
        int start = random.nextInt(sites.size() - 1);
        Site center = null, flower = null;
        for (int i = 0; i < sites.size() - 1; i++) {
            int j = (start + i) % (sites.size() - 1);
            Site a = sites.get(j), b = sites.get(j + 1);
            if (a.used || b.used || !a.shade && !b.shade || a.pos.distManhattan(b.pos) != 1) continue;
            center = a.shade ? a : b;
            flower = center == a ? b : a;
            if (!flower.shade) break;
        }
        if (center != null && plant(level, center, Blocks.AZALEA)) plant(level, flower, Blocks.FLOWERING_AZALEA);
    }

    private static void scatter(WorldGenLevel level, List<Site> sites, RandomSource random) {
        for (Site site : sites) {
            if (site.used || random.nextFloat() > (site.shade ? .20 : .04) + .08 * site.bed) continue;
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
        for (int i = 0; i < Math.min(VINE_TRIES, sites.size()); i++) {
            Site site = sites.get((start + i) % sites.size());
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
        private final double bed;
        private boolean root, used;

        private Site(BlockPos pos, boolean shade, double bed) {
            this.pos = pos;
            this.shade = shade;
            this.bed = bed;
        }
    }
}

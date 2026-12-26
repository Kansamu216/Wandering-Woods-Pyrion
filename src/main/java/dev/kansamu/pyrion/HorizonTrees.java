package dev.kansamu.pyrion;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

final class HorizonTrees extends Feature<NoneFeatureConfiguration> {
    enum Species {
        WINDPLUM("windplum", MapColor.TERRACOTTA_PINK, MapColor.TERRACOTTA_PURPLE, 1.6F),
        SNOWCEDAR("snowcedar", MapColor.TERRACOTTA_WHITE, MapColor.TERRACOTTA_CYAN, 1.9F),
        BRINEWOOD("brinewood", MapColor.TERRACOTTA_CYAN, MapColor.COLOR_GREEN, 2.3F),
        EMBERTHORN("emberthorn", MapColor.TERRACOTTA_ORANGE, MapColor.TERRACOTTA_RED, 2.7F);

        final String id;
        final DeferredBlock<RotatedPillarBlock> log;
        final DeferredBlock<Block> planks;
        final DeferredBlock<LeavesBlock> leaves;
        final DeferredBlock<SaplingBlock> sapling;

        Species(String id, MapColor timber, MapColor foliage, float hardness) {
            this.id = id;
            var key = ResourceKey.<ConfiguredFeature<?, ?>>create(Registries.CONFIGURED_FEATURE, Pyrion.id(id));
            var grower = new TreeGrower(Pyrion.id(id).toString(), Optional.empty(), Optional.of(key), Optional.empty());
            log = Pyrion.BLOCKS.register(id + "_log", () -> new RotatedPillarBlock(
                    Properties.ofFullCopy(Blocks.OAK_LOG).mapColor(timber).strength(hardness)));
            planks = Pyrion.BLOCKS.registerSimpleBlock(id + "_planks",
                    Properties.ofFullCopy(Blocks.OAK_PLANKS).mapColor(timber).strength(hardness, 3.0F));
            leaves = Pyrion.BLOCKS.register(id + "_leaves", () -> new LeavesBlock(
                    Properties.ofFullCopy(Blocks.OAK_LEAVES).mapColor(foliage)));
            sapling = Pyrion.BLOCKS.register(id + "_sapling", () -> new SaplingBlock(grower, Properties.ofFullCopy(Blocks.OAK_SAPLING)) {
                @Override protected boolean mayPlaceOn(BlockState soil, BlockGetter world, BlockPos pos) {
                    return super.mayPlaceOn(soil, world, pos) || nativeSoil(soil);
                }
            });
        }

        boolean nativeSoil(BlockState soil) {
            return switch (this) {
                case WINDPLUM -> soil.is(Pyrion.GOLDEN_SOD.get());
                case SNOWCEDAR -> soil.is(Blocks.SNOW_BLOCK) || soil.is(Pyrion.FROST_GNEISS.get());
                case BRINEWOOD -> soil.is(BlockTags.SAND) || soil.is(Blocks.MUD) || soil.is(Pyrion.SHELLSTONE.get());
                case EMBERTHORN -> soil.is(BlockTags.SAND) || soil.is(Blocks.GRAVEL) || soil.is(Blocks.BASALT)
                        || soil.is(BlockTags.TERRACOTTA) || soil.is(HorizonMaterials.RED_SHALE.get());
            };
        }
    }

    private final Species species;

    private HorizonTrees(Species species) {
        super(NoneFeatureConfiguration.CODEC);
        this.species = species;
    }

    static void register() {
        Tidewillow.register();
        for (var tree : Species.values()) {
            GroveFeature.TYPES.register(tree.id, () -> new HorizonTrees(tree));
            Pyrion.ITEMS.registerSimpleBlockItem(tree.sapling);
            Pyrion.ITEMS.registerSimpleBlockItem(tree.log);
            Pyrion.ITEMS.registerSimpleBlockItem(tree.planks);
            Pyrion.ITEMS.registerSimpleBlockItem(tree.leaves);
        }
    }

    static void display(CreativeModeTab.Output output) {
        Tidewillow.display(output);
        for (var tree : Species.values()) {
            output.accept(tree.sapling.get());
            output.accept(tree.log.get());
            output.accept(tree.planks.get());
            output.accept(tree.leaves.get());
        }
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (!species.sapling.get().defaultBlockState().canSurvive(context.level(), context.origin())) return false;
        return grow(context.level(), context.origin(), species, context.random().nextLong());
    }

    /** The regional decorator chooses the substrate and supplies the first free cell above it. */
    static boolean grow(WorldGenLevel world, BlockPos base, Species tree, long key) {
        var plan = new Plan(tree, base.immutable(), Direction.from2DDataValue((int) (key & 3)));
        int variation = (int) (key >>> 8 & 3);
        int side = (variation & 2) == 0 ? 1 : -1;
        switch (tree) {
            case WINDPLUM -> plan.windplum(3 + (variation & 1), side);
            case SNOWCEDAR -> plan.snowcedar(9 + variation);
            case BRINEWOOD -> plan.brinewood(world, 5 + (variation & 1));
            case EMBERTHORN -> plan.emberthorn(1 + (variation & 1), side);
        }
        return plan.place(world);
    }

    private static final class Plan {
        private final Species tree;
        private final BlockPos base;
        private final Direction along;
        private final Map<BlockPos, BlockState> parts = new LinkedHashMap<>();
        private final Set<BlockPos> crown = new LinkedHashSet<>();

        Plan(Species tree, BlockPos base, Direction along) {
            this.tree = tree;
            this.base = base;
            this.along = along;
        }

        BlockPos at(int x, int y, int z) {
            return base.relative(along, x).relative(along.getClockWise(), z).above(y);
        }

        void upright(int x, int bottom, int top, int z) {
            for (int y = bottom; y <= top; y++) parts.put(at(x, y, z), tree.log.get().defaultBlockState());
        }

        void limb(BlockPos pos, Direction dir) {
            parts.put(pos, tree.log.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, dir.getAxis()));
        }

        void spray(int x, int y, int z, int rx, int rz) {
            for (int dx = -rx; dx <= rx; dx++) {
                for (int dz = -rz; dz <= rz; dz++) {
                    if (Math.abs(dx) == rx && Math.abs(dz) == rz) continue;
                    int px = x + dx, pz = z + dz;
                    if (px * px + pz * pz <= 9) crown.add(at(px, y, pz));
                }
            }
        }

        void windplum(int bend, int side) {
            upright(0, 0, bend, 0);
            limb(at(1, bend, 0), along);
            upright(1, bend + 1, bend + 2, 0);
            limb(at(2, bend + 2, 0), along);
            limb(at(0, bend, side), along.getClockWise());
            spray(0, bend, side, 1, 1);
            spray(1, bend + 1, side, 2, 1);
            spray(1, bend + 2, 0, 2, 2);
            spray(2, bend + 3, 0, 1, 1);
            crown.add(at(2, bend + 3, -2 * side));
        }

        void snowcedar(int height) {
            upright(0, 0, height - 1, 0);
            for (int y = height - 1; y >= 3; y -= 2) {
                int radius = Math.min(3, (height - y) / 3 + 1);
                spray(0, y, 0, radius, radius);
                if (radius > 1) spray(0, y + 1, 0, radius - 1, radius - 1);
            }
            crown.add(base.above(height));
            crown.add(base.above(height + 1));
        }

        void brinewood(WorldGenLevel world, int height) {
            upright(0, 0, height, 0);
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                limb(base.above(height - 1).relative(dir), dir);
                limb(base.above(height - 1).relative(dir, 2), dir);
                crown.add(base.above(height - 2).relative(dir, 3));
                // Let each prop root meet the bank or descend through a shallow tide pool.
                BlockPos foot = base.relative(dir, 2);
                if (!world.ensureCanWrite(foot)) continue;
                if (world.getBlockState(foot).isFaceSturdy(world, foot, Direction.UP)) foot = foot.above();
                else if (world.getBlockState(foot.below()).is(Blocks.WATER)) foot = foot.below();
                if (!world.getBlockState(foot.below()).isFaceSturdy(world, foot.below(), Direction.UP)) continue;
                limb(base.above(2).relative(dir), dir);
                parts.put(base.above().relative(dir), tree.log.get().defaultBlockState());
                limb(base.above().relative(dir, 2), dir);
                for (BlockPos p = foot; p.getY() <= base.getY(); p = p.above()) {
                    parts.put(p, tree.log.get().defaultBlockState());
                }
            }
            spray(0, height - 1, 0, 3, 3);
            spray(0, height, 0, 2, 2);
            spray(0, height + 1, 0, 1, 1);
        }

        void emberthorn(int fork, int side) {
            upright(0, 0, fork, 0);
            for (int sign : new int[]{-1, 1}) {
                int tip = fork + (sign == side ? 2 : 1);
                limb(at(sign, fork, 0), along);
                upright(sign, fork + 1, tip, 0);
                limb(at(sign * 2, tip, 0), along);
                spray(sign * 2, tip, 0, 1, 1);
                spray(sign * 2, tip + 1, 0, 1, 1);
            }
            limb(at(0, fork, side), along.getClockWise());
            spray(0, fork + 1, side * 2, 1, 1);
        }

        boolean place(WorldGenLevel world) {
            for (BlockPos p : parts.keySet()) {
                if (world.isOutsideBuildHeight(p) || !world.ensureCanWrite(p)) return false;
                BlockState current = world.getBlockState(p);
                if (tree == Species.BRINEWOOD && p.getY() <= base.getY() + 1 && current.is(Blocks.WATER)) continue;
                if (!open(current)) return false;
            }
            crown.removeAll(parts.keySet());
            int minimumSize = parts.size() + crown.size() / 2;
            attachLeaves(world, parts, crown, tree.leaves.get().defaultBlockState(), Plan::open);
            if (parts.size() < minimumSize) return false;
            parts.forEach((pos, state) -> world.setBlock(pos, state, Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE));
            return true;
        }

        static boolean open(BlockState state) {
            return state.isAir() || state.is(Blocks.SNOW) || state.is(Blocks.SHORT_GRASS)
                    || state.is(BlockTags.REPLACEABLE_BY_TREES) && !state.is(BlockTags.LEAVES);
        }
    }

    // Flood outwards from connected wood. Clipped crowns still have a valid decay distance.
    static void attachLeaves(WorldGenLevel world, Map<BlockPos, BlockState> parts, Set<BlockPos> crown,
                             BlockState foliage, Predicate<BlockState> open) {
        var frontier = new ArrayDeque<>(parts.keySet());
        for (int distance = 1; distance <= 6 && !frontier.isEmpty(); distance++) {
            var leaf = foliage.setValue(LeavesBlock.DISTANCE, distance);
            for (int n = frontier.size(); n > 0; n--) {
                var center = frontier.removeFirst();
                for (var dir : Direction.values()) {
                    BlockPos p = center.relative(dir);
                    if (!crown.remove(p) || world.isOutsideBuildHeight(p) || !world.ensureCanWrite(p)) continue;
                    if (!open.test(world.getBlockState(p))) continue;
                    parts.put(p, leaf);
                    frontier.addLast(p);
                }
            }
        }
    }
}

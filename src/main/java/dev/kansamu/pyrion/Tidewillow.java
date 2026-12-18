package dev.kansamu.pyrion;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

/** Current-bent wood with tiers of buoyant foliage. All growth, including planted sprouts, stays submerged. */
final class Tidewillow {
    static final int MIN_HEIGHT = 6;
    // The top spray adds one layer above the tip of the trunk.
    static final int CROWN_RISE = 1;

    static final DeferredBlock<RotatedPillarBlock> LOG = Pyrion.BLOCKS.register("tidewillow_log",
            () -> new RotatedPillarBlock(Properties.ofFullCopy(Blocks.OAK_LOG).mapColor(MapColor.COLOR_BLUE)));
    static final DeferredBlock<Block> PLANKS = Pyrion.BLOCKS.registerSimpleBlock("tidewillow_planks",
            Properties.ofFullCopy(Blocks.OAK_PLANKS).mapColor(MapColor.TERRACOTTA_CYAN));
    static final DeferredBlock<LeavesBlock> LEAVES = Pyrion.BLOCKS.register("tidewillow_leaves",
            () -> new LeavesBlock(Properties.ofFullCopy(Blocks.OAK_LEAVES).mapColor(MapColor.COLOR_CYAN)));
    static final DeferredBlock<TideTassel> SPROUT = Pyrion.BLOCKS.register("tidewillow_sapling",
            () -> new TideTassel(Properties.ofFullCopy(Blocks.OAK_SAPLING).lightLevel(state ->
                    state.getValue(TideTassel.HANGING) ? 12 : 5)));

    static void register() {
        Pyrion.ITEMS.registerSimpleBlockItem(LOG);
        Pyrion.ITEMS.registerSimpleBlockItem(PLANKS);
        Pyrion.ITEMS.registerSimpleBlockItem(LEAVES);
        Pyrion.ITEMS.registerSimpleBlockItem(SPROUT);
    }

    static void display(CreativeModeTab.Output output) {
        output.accept(SPROUT.get());
        output.accept(LOG.get());
        output.accept(PLANKS.get());
        output.accept(LEAVES.get());
    }

    private final Map<BlockPos, BlockState> wood = new LinkedHashMap<>();
    private final Set<BlockPos> crown = new LinkedHashSet<>();
    private final RandomSource random;

    private Tidewillow(RandomSource random) {
        this.random = random;
    }

    static boolean bed(BlockState state) {
        return state.is(BlockTags.SAND) || state.is(BlockTags.DIRT) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.CLAY) || state.is(Pyrion.TIDE_STONE.get()) || state.is(Pyrion.SHELLSTONE.get());
    }

    static boolean water(BlockState state) {
        return state.is(Blocks.WATER) && state.getFluidState().isSource();
    }

    static boolean grow(WorldGenLevel world, BlockPos base, int height, RandomSource random) {
        if (height < MIN_HEIGHT || !bed(world.getBlockState(base.below()))) return false;
        var tree = new Tidewillow(random);
        tree.shape(world, base, height);
        for (var p : tree.wood.keySet()) {
            if (world.isOutsideBuildHeight(p) || !world.ensureCanWrite(p)) return false;
            var state = world.getBlockState(p);
            if (p.equals(base) && state.is(SPROUT.get()) && !state.getValue(TideTassel.HANGING)) continue;
            if (!water(state)) return false;
        }
        tree.crown.removeAll(tree.wood.keySet());
        int minSize = tree.wood.size() + tree.crown.size() / 2;
        var leaf = LEAVES.get().defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true);
        HorizonTrees.attachLeaves(world, tree.wood, tree.crown, leaf, Tidewillow::water);
        if (tree.wood.size() < minSize) return false;
        tree.place(world);
        return true;
    }

    private BlockPos extend(BlockPos from, Direction direction, int length) {
        var log = LOG.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, direction.getAxis());
        for (int i = 0; i < length; i++) {
            from = from.relative(direction);
            wood.put(from, log);
        }
        return from;
    }

    private void shape(WorldGenLevel world, BlockPos base, int height) {
        Direction current = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        int bend = height / 3;
        BlockPos joint = extend(base.below(), Direction.UP, bend + 1);
        BlockPos elbow = extend(joint, current, 1);
        extend(elbow, Direction.UP, height - bend);
        // Outlying feet only form where they can actually grip the seabed.
        for (Direction d : Direction.Plane.HORIZONTAL) {
            var foot = base.relative(d, 2);
            if (!world.ensureCanWrite(foot)) continue;
            int drop = 0;
            while (drop < 4 && water(world.getBlockState(foot.below(drop + 1)))) drop++;
            if (!bed(world.getBlockState(foot.below(drop + 1))) || !water(world.getBlockState(foot.below(drop)))) continue;
            int knee = Math.min(bend, 2 + random.nextInt(3));
            var root = extend(base.above(knee), d, 1);
            root = extend(root, Direction.DOWN, 1);
            extend(extend(root, d, 1), Direction.DOWN, knee - 1 + drop);
        }
        int limbs = height >= 12 ? 5 : 3;
        Direction d = current.getCounterClockWise();
        for (int i = 0; i < limbs; i++, d = d.getClockWise()) {
            int level = bend + 1 + i * (height - bend - 2) / limbs;
            int reach = height >= 11 ? 2 + random.nextInt(2) : 2;
            if (d == current) reach = 2;
            var branch = extend(elbow.above(level - bend), d, reach - 1);
            branch = extend(branch, Direction.UP, 1 + random.nextInt(2));
            var tip = extend(branch, d, 1);
            spray(tip, d, height > 9 ? 2 : 1);
        }
        spray(elbow.above(height - bend), current, 2);
    }

    private void spray(BlockPos tip, Direction d, int radius) {
        for (int a = -radius; a <= radius; a++) {
            for (int b = -radius; b <= radius; b++) {
                int edge = a * a + b * b;
                if (edge > radius * radius + random.nextInt(3)) continue;
                var p = tip.relative(d, a).relative(d.getClockWise(), b);
                crown.add(p);
                if (edge <= 1 || edge <= 2 && random.nextBoolean()) crown.add(p.above());
                if (edge >= radius * radius && random.nextBoolean()) {
                    int fringe = 1 + random.nextInt(3);
                    for (int y = 1; y <= fringe; y++) crown.add(p.below(y));
                }
            }
        }
    }

    private void place(WorldGenLevel world) {
        wood.forEach((pos, state) -> world.setBlock(pos, state, Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE));
        var bud = SPROUT.get().defaultBlockState().setValue(TideTassel.HANGING, true);
        int count = 0;
        for (var entry : wood.entrySet()) {
            if (!entry.getValue().is(LEAVES.get())) continue;
            var p = entry.getKey().below();
            if ((count > 0 && random.nextInt(6) != 0) || !water(world.getBlockState(p))) continue;
            world.setBlock(p, bud, Block.UPDATE_CLIENTS);
            if (++count == 9) break;
        }
    }
}

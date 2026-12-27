package dev.kansamu.pyrion.forge.tree;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;

import dev.kansamu.pyrion.shared.PyrionIds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeTreeEcologyGameTests {
    @GameTest(template = "empty", batch = "pyrion_tree_ecology")
    public static void pyrionTreeStonewoodOnlyRollsOnce(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var player = test.makeMockSurvivalPlayer();
        var wood = STONEWOOD.get();
        var item = (BlockItem) wood.asItem();
        var pick = new ItemStack(Items.IRON_PICKAXE);
        var silk = pick.copy();
        silk.enchant(Enchantments.SILK_TOUCH, 1);
        var fortune = pick.copy();
        fortune.enchant(Enchantments.BLOCK_FORTUNE, 3);
        var faces = Direction.values();
        for (var tool : List.of(pick, silk, fortune, ItemStack.EMPTY)) {
            var stack = naturalDrop(test, pos, tool);
            for (int i = 0; i < 32; i++) {
                boolean automatic = i % 2 == 0;
                var face = faces[i % faces.length];
                var hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
                var context = automatic ? new DirectionalPlaceContext(level, pos, Direction.DOWN, stack, face)
                        : new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, hit);
                test.assertTrue(item.place(context).consumesAction() && stack.isEmpty(), "Could not place stonewood");
                var state = level.getBlockState(pos);
                test.assertTrue(state.is(wood) && state.getValue(RotatedPillarBlock.AXIS) == face.getAxis()
                        && state.getValue(Stonewood.PLACED),
                        "Placement lost its axis or restored the natural wood state");
                var drops = Block.getDrops(state, level, pos, null, automatic ? null : player, tool);
                test.assertTrue(drops.size() == 1 && ItemStack.matches(drops.get(0), new ItemStack(item)),
                        "Replaced stonewood produced extra drops with " + tool);
                stack = drops.get(0);
                level.removeBlock(pos, false);
            }
        }
        level.setBlockAndUpdate(pos, wood.defaultBlockState());
        var placed = level.getBlockState(pos);
        test.assertTrue(placed.is(wood) && placed.getValue(Stonewood.PLACED)
                && Block.getDrops(placed, level, pos, null, null, pick).size() == 1,
                "Direct placement restored the natural roll");
        level.removeBlock(pos, false);
        test.succeed();
    }

    // Use a fixed random stream so every tool sees the same natural blocks, including a successful heart roll.
    private static ItemStack naturalDrop(GameTestHelper test, BlockPos pos, ItemStack tool) {
        var level = test.getLevel();
        var wood = STONEWOOD.get();
        var natural = wood.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        var table = level.getServer().getLootData().getLootTable(wood.getLootTable());
        var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.BLOCK_STATE, natural)
                .withParameter(LootContextParams.TOOL, tool)
                .create(LootContextParamSets.BLOCK);
        var random = RandomSource.create(42);

        var stack = ItemStack.EMPTY;
        for (int i = 0; i < 64; i++) {
            long seed = random.nextLong();
            var drops = table.getRandomItems(params, seed);
            boolean heart = RandomSource.create(seed).nextFloat() < .25f;
            test.assertTrue(drops.size() == (heart ? 2 : 1) && ItemStack.matches(drops.get(0), new ItemStack(wood)),
                    "Natural stonewood lost its block or changed the heart chance with " + tool);
            if (heart) {
                test.assertTrue(ItemStack.matches(drops.get(1), new ItemStack(STREAK_HEART.get())),
                        "Expected a single streak heart");
                stack = drops.get(0);
            }
        }
        test.assertTrue(!stack.isEmpty(), "No natural heart roll");
        return stack;
    }

    @GameTest(template = "empty", batch = "pyrion_tree_ecology")
    public static void pyrionTreeLeafLootAndDecay(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(0, 7, 0));
        var silk = new ItemStack(Items.IRON_AXE);
        silk.enchant(Enchantments.SILK_TOUCH, 1);
        test.assertTrue(TreeSpecies.values().length == 13, "Missing species");
        for (var tree : TreeSpecies.values()) {
            var leaf = tree.leaves.get().defaultBlockState();
            var bud = tree.sapling.get().defaultBlockState();
            var log = tree.log.get().defaultBlockState();
            test.assertTrue(leaf.is(BlockTags.LEAVES) && log.is(BlockTags.LOGS) && bud.is(BlockTags.SAPLINGS), tree.name());
            test.assertTrue(Block.getDrops(bud, level, pos, null).get(0).is(bud.getBlock().asItem()), "Sapling " + tree);
            for (var tool : List.of(silk, new ItemStack(Items.SHEARS))) {
                var drops = Block.getDrops(leaf, level, pos, null, null, tool);
                test.assertTrue(drops.size() == 1 && drops.get(0).is(tree.leaves.get().asItem()), "Leaves " + tree);
            }
            var table = level.getServer().getLootData().getLootTable(tree.leaves.get().getLootTable());
            float[] chances = {.08f, .1f, .125f, .16f, .2f};
            for (int fortune = 0; fortune < chances.length; fortune++) {
                var tool = new ItemStack(Items.IRON_AXE);
                if (fortune > 0) tool.enchant(Enchantments.BLOCK_FORTUNE, fortune);
                var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                        .withParameter(LootContextParams.BLOCK_STATE, leaf).withParameter(LootContextParams.TOOL, tool)
                        .create(LootContextParamSets.BLOCK);
                var stream = RandomSource.create(815);
                for (int i = 0; i < 64; i++) {
                    long seed = stream.nextLong();
                    var drops = table.getRandomItems(params, seed);
                    boolean hit = RandomSource.create(seed).nextFloat() < chances[fortune];
                    test.assertTrue(hit ? drops.size() == 1 && drops.get(0).is(tree.sapling.get().asItem())
                            : drops.isEmpty(), "Fortune " + fortune + " for " + tree);
                }
            }
            level.setBlockAndUpdate(pos.below(), log);
            level.setBlockAndUpdate(pos, leaf);
            leaf.tick(level, pos, level.random);
            test.assertTrue(level.getBlockState(pos).getValue(LeavesBlock.DISTANCE) == 1, "Support " + tree);
            level.removeBlock(pos.below(), false);
            level.getBlockState(pos).tick(level, pos, level.random);
            level.getBlockState(pos).randomTick(level, pos, level.random);
            test.assertTrue(level.isEmptyBlock(pos), "Decay " + tree);
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_tree_ecology")
    public static void pyrionTreeAllSaplingShapes(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(BlockPos.ZERO).atY(level.getMaxBuildHeight() - 72);
        for (var tree : TreeSpecies.values()) {
            int radius = tree == TreeSpecies.CLOUDCROWN || tree == TreeSpecies.REDHEART ? 11 : 7;
            int height = tree == TreeSpecies.CLOUDCROWN ? 49 : 19;
            var area = BlockPos.betweenClosed(root.offset(-radius, -5, -radius), root.offset(radius, height, radius));
            for (var p : area) test.assertTrue(level.isEmptyBlock(p), "Tree test requires open space for " + tree + " at " + p + " found " + level.getBlockState(p));
            try {
                if (tree == TreeSpecies.TIDEWILLOW) {
                    underwater(test, root);
                    continue;
                }
                var soil = switch (tree) {
                    case SNOWCEDAR -> Blocks.SNOW_BLOCK;
                    case BRINEWOOD -> Blocks.SAND;
                    case EMBERTHORN -> Blocks.BASALT;
                    default -> Blocks.DIRT;
                };
                for (var p : BlockPos.betweenClosed(root.offset(-1,-1,-1), root.offset(1,-1,1))) {
                    level.setBlockAndUpdate(p, soil.defaultBlockState());
                }
                var bud = (SaplingBlock) tree.sapling.get();
                var random = RandomSource.create(815);
                test.assertTrue(bud.defaultBlockState().canSurvive(level, root), "Soil " + tree);
                level.setBlockAndUpdate(root, bud.defaultBlockState());
                bud.performBonemeal(level, random, root, level.getBlockState(root));
                test.assertTrue(level.getBlockState(root).getValue(SaplingBlock.STAGE) == 1, "Stage " + tree);
                bud.performBonemeal(level, random, root, level.getBlockState(root));
                test.assertTrue(level.getBlockState(root).is(tree.log.get()), "Trunk " + tree);
                int leaves = 0;
                for (var p : area) {
                    var state = level.getBlockState(p);
                    if (!state.is(tree.leaves.get())) continue;
                    test.assertTrue(state.getValue(LeavesBlock.DISTANCE) < 7 && !state.getValue(LeavesBlock.PERSISTENT),
                            "Detached or persistent crown " + tree);
                    leaves++;
                }
                test.assertTrue(leaves > 0, "No crown " + tree);
            } finally {
                for (var p : area) {
                    if (!level.isEmptyBlock(p)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 18);
                }
            }
        }
        test.succeed();
    }

    private static void underwater(GameTestHelper test, BlockPos root) {
        var level = test.getLevel();
        var bud = (TideTassel) TIDEWILLOW_SAPLING.get();
        var random = RandomSource.create(47);
        level.setBlockAndUpdate(root.below(), Blocks.SAND.defaultBlockState());
        level.setBlockAndUpdate(root, bud.defaultBlockState());
        test.assertTrue(!bud.isValidBonemealTarget(level, root, level.getBlockState(root), false), "Dry growth");
        for (var p : BlockPos.betweenClosed(root.offset(-5,0,-5), root.offset(5,9,5))) {
            if (!p.equals(root)) level.setBlock(p, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlockAndUpdate(root.above(2), Blocks.GLASS.defaultBlockState());
        bud.performBonemeal(level, random, root, level.getBlockState(root));
        test.assertTrue(level.getBlockState(root).is(bud) && level.getBlockState(root.above(2)).is(Blocks.GLASS),
                "Blocked sapling overwrote the tank");
        level.setBlockAndUpdate(root.above(2), Blocks.WATER.defaultBlockState());
        bud.performBonemeal(level, random, root, level.getBlockState(root));
        test.assertTrue(level.getBlockState(root).is(TIDEWILLOW_LOG.get()), "Underwater sapling did not grow");
        int buds = 0;
        for (var p : BlockPos.betweenClosed(root.offset(-5,0,-5), root.offset(5,9,5))) {
            var state = level.getBlockState(p);
            if (state.is(TIDEWILLOW_LEAVES.get())) {
                test.assertTrue(state.getFluidState().isSource() && state.getValue(BlockStateProperties.DISTANCE) < 7,
                        "Detached or dry underwater crown");
            }
            if (state.is(bud)) {
                test.assertTrue(state.getValue(TideTassel.HANGING) && state.canSurvive(level, p), "Detached tassel");
                test.assertTrue(!bud.isValidBonemealTarget(level, p, state, false), "Hanging propagule grew in the crown");
                test.assertTrue(Block.getDrops(state, level, p, null).stream().anyMatch(stack -> stack.is(bud.asItem())),
                        "Missing propagule drop");
                buds++;
            }
        }
        test.assertTrue(buds > 0, "No propagules");
    }
}

package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopTreeGameTest {
    @GameTest(template = "tree_test")
    public static void growRedheart(GameTestHelper test) {
        grow(test, WorkshopTrees.REDHEART);
    }

    @GameTest(template = "tree_test")
    public static void growJadevein(GameTestHelper test) {
        grow(test, WorkshopTrees.JADEVEIN);
    }

    private static void grow(GameTestHelper test, WorkshopTrees tree) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(9, 2, 9));
        level.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
        SaplingBlock sapling = tree.sapling.get();
        level.setBlockAndUpdate(pos, sapling.defaultBlockState());
        var random = RandomSource.create(815);
        sapling.performBonemeal(level, random, pos, level.getBlockState(pos));
        test.assertTrue(level.getBlockState(pos).getValue(BlockStateProperties.STAGE) == 1, "Sapling stage one");
        sapling.performBonemeal(level, random, pos, level.getBlockState(pos));
        test.assertTrue(level.getBlockState(pos).is(tree.log.get()), "Tree grower should produce its own trunk");
        if (tree == WorkshopTrees.REDHEART) {
            int fork = level.isEmptyBlock(pos.above(2)) ? 2 : 3;
            var start = pos.above(fork);
            test.assertTrue(level.isEmptyBlock(start), "Open wind eye above fork");
            boolean curved = false;
            for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                if (!level.getBlockState(start.relative(direction, 2)).is(tree.log.get())) continue;
                var opening = start.relative(direction).above();
                for (int z = -2; z <= 2; z++) {
                    test.assertTrue(level.isEmptyBlock(opening.relative(direction.getClockWise(), z)), "Blocked wind passage");
                }
                int join = fork + 3;
                while (join <= fork + 5 && !level.getBlockState(pos.above(join).relative(direction, join - fork - 1)).is(tree.log.get())) join++;
                test.assertTrue(join <= fork + 5, "Arch must close above the opening");
                curved = true;
            }
            test.assertTrue(curved, "Wind eye bends in the direction of the crown");
        } else {
            var lights = BlockPos.betweenClosedStream(pos.offset(-3, 1, -3), pos.offset(3, 11, 3))
                    .filter(p -> level.getBlockState(p).is(WorkshopTrees.TASSEL.get())).map(BlockPos::immutable).toList();
            test.assertTrue(lights.size() == 3, "Three amber tassels");
            var light = lights.getFirst();
            test.assertTrue(level.getBlockState(light.above()).is(tree.log.get()), "Supported tassel");
            level.removeBlock(light.above(), false);
            test.assertTrue(level.isEmptyBlock(light), "No floating tassel");
        }
        var leaf = BlockPos.betweenClosedStream(pos.offset(-3, 1, -3), pos.offset(3, 12, 3))
                .filter(p -> level.getBlockState(p).is(tree.leaves.get())).findFirst().orElseThrow().immutable();
        var state = level.getBlockState(leaf);
        var drops = Block.getDrops(state, level, leaf, null, null, new ItemStack(Items.SHEARS));
        test.assertTrue(drops.size() == 1 && drops.getFirst().is(tree.leaves.get().asItem()), "Shears collect matching leaves");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void timberRecipes(GameTestHelper test) {
        for (var tree : List.of(WorkshopTrees.REDHEART, WorkshopTrees.JADEVEIN)) {
            var planks = craft(test, 1, new ItemStack(tree.log.get()));
            test.assertTrue(planks.is(tree.planks.get().asItem()) && planks.getCount() == 4, "Log yields four matching planks");
        }
        var board = new ItemStack(WorkshopTrees.REDHEART.planks.get());
        var grips = craft(test, 1, board, new ItemStack(Items.STRING), board.copy());
        test.assertTrue(grips.is(WorkshopTrees.GRIP.get()) && grips.getCount() == 4, "Wrapped grip recipe");
        test.assertTrue(craft(test, 1, board, board.copy()).is(Items.STICK), "Two planks still make sticks");
        var jade = new ItemStack(WorkshopTrees.JADEVEIN.planks.get());
        var glass = new ItemStack(Blocks.GLASS);
        test.assertTrue(craft(test, 3, jade, jade, jade, glass, ItemStack.EMPTY, glass, jade, jade, jade)
                .is(Pyrion.TANK.get().asItem()), "Jadevein tank");
        var brick = new ItemStack(Blocks.BRICKS);
        test.assertTrue(craft(test, 3, brick, new ItemStack(Blocks.SANDSTONE), brick, brick,
                new ItemStack(Blocks.FURNACE), brick, jade, jade, jade).is(Pyrion.CORE.get().asItem()), "Jadevein kiln");
        var crystal = new ItemStack(Pyrion.CRYSTAL.get());
        test.assertTrue(craft(test, 3, crystal, brick, crystal, brick, new ItemStack(Blocks.BLAST_FURNACE),
                brick, jade, jade, jade).is(Pyrion.STEEL_FURNACE.get().asItem()), "Jadevein steel furnace");
        test.succeed();
    }

    private static ItemStack craft(GameTestHelper test, int width, ItemStack... materials) {
        var input = CraftingInput.of(width, materials.length / width, List.of(materials));
        var level = test.getLevel();
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .orElseThrow().value().assemble(input, level.registryAccess());
    }
}

package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@link PyrionConcentration} 的确定性契约测试：位置无关、负区块映射、连续性、值域与去重。
 */
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class PyrionConcentrationGameTest {
    private static final int GRID = 9;
    private static final int SPAN = 21;
    private static final long OTHER_SEED = 4242424242L;

    @GameTest(template = "root_walk_test")
    public static void compassFindsRichAirOrALocalPeak(GameTestHelper test) {
        var level = test.getLevel();
        var input = CraftingInput.of(3, 3, java.util.List.of(
                ItemStack.EMPTY, new ItemStack(Items.COPPER_INGOT), ItemStack.EMPTY,
                new ItemStack(WorkshopTrees.REDHEART.planks.get()), new ItemStack(Pyrion.CRYSTAL.get()),
                new ItemStack(WorkshopTrees.REDHEART.planks.get()),
                ItemStack.EMPTY, new ItemStack(Items.COPPER_INGOT), ItemStack.EMPTY));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        test.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input, level.registryAccess())
                .is(Pyrion.COMPASS.get()), "Missing early compass recipe");

        String dimension = level.dimension().location().toString();
        int radius = PyrionCompass.RADIUS;
        for (int i = -4; i <= 4; i++) {
            var origin = new ChunkPos(i * 13, -i * 7 - 1);
            var fix = PyrionCompass.survey(level, origin);
            var target = fix.target();
            int distance = origin.distanceSquared(target);
            int value = PyrionConcentration.sample(level.getSeed(), dimension, target.x, target.z);
            test.assertTrue(distance <= radius * radius && fix.rich() == (value >= PyrionCompass.RICH),
                    "Invalid compass reading at " + origin);
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    int d = x * x + z * z;
                    if (d > radius * radius) continue;
                    int nearby = PyrionConcentration.sample(level.getSeed(), dimension, origin.x + x, origin.z + z);
                    if (fix.rich() && nearby < PyrionCompass.RICH) continue;
                    test.assertTrue(fix.rich() ? d >= distance : nearby <= value,
                            "Compass overlooked a better destination near " + origin);
                }
            }
            if (fix.rich()) test.assertTrue(PyrionCompass.survey(level, target).arrived(), "Rich air must stop the needle");
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void totemReadsWithoutConsumingOrTravelling(GameTestHelper test) {
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var stack = Pyrion.TOTEM.get().getDefaultInstance();
        player.setItemInHand(hand, stack);
        var before = player.position();
        var result = stack.use(test.getLevel(), player, hand);
        test.assertTrue(result.getResult().consumesAction() && result.getObject() == stack
                && stack.getCount() == 1 && player.position().equals(before), "Totem reading changed player or item");
        player.setShiftKeyDown(true);
        test.assertTrue(stack.use(test.getLevel(), player, hand).getResult() == net.minecraft.world.InteractionResult.PASS,
                "Sneak in the overworld must not trigger a reading");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void sameChunkIgnoresPositionAndHeight(GameTestHelper test) {
        var level = test.getLevel();
        long seed = level.getSeed();
        String dimension = dimensionOf(level);
        int chunkX = 3;
        int chunkZ = -2;
        int expected = PyrionConcentration.sample(seed, dimension, chunkX, chunkZ);

        for (int offsetX = 0; offsetX < 16; offsetX += 5) {
            for (int offsetZ = 0; offsetZ < 16; offsetZ += 5) {
                for (int y : new int[] {-60, 0, 63, 120, 200, 320}) {
                    var pos = new BlockPos(chunkX * 16 + offsetX, y, chunkZ * 16 + offsetZ);
                    test.assertTrue(PyrionConcentration.at(level, pos) == expected,
                            "Every position and height in a chunk must share concentration at " + pos
                                    + ": expected " + expected);
                }
            }
        }

        // 远处坐标未加载也能得到结果，说明 at 只做纯计算，不访问区块。
        var far = new BlockPos(-3_000_000, 64, 2_500_000);
        test.assertTrue(PyrionConcentration.at(level, far)
                        == PyrionConcentration.sample(seed, dimension, far.getX() >> 4, far.getZ() >> 4),
                "Unloaded far chunk must still be answered from seed and dimension only");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void negativeChunksMapCorrectly(GameTestHelper test) {
        var level = test.getLevel();
        long seed = level.getSeed();
        String dimension = dimensionOf(level);

        // 跨原点：区块 -1 覆盖 -16..-1，区块 0 覆盖 0..15，区块 -2 从 -17 开始。
        assertChunkCell(test, level, new BlockPos(-1, 64, -1), seed, dimension);
        assertChunkCell(test, level, new BlockPos(-16, 70, -16), seed, dimension);
        assertChunkCell(test, level, new BlockPos(0, 70, 0), seed, dimension);
        assertChunkCell(test, level, new BlockPos(15, 70, 15), seed, dimension);
        assertChunkCell(test, level, new BlockPos(16, 70, 16), seed, dimension);
        assertChunkCell(test, level, new BlockPos(-17, 70, -17), seed, dimension);
        assertChunkCell(test, level, new BlockPos(-1, 70, 8), seed, dimension);
        assertChunkCell(test, level, new BlockPos(8, 70, -1), seed, dimension);

        // 负坐标必须落在真实区块上，而不是被截断到第 0 区块。
        int[][] negativeGrid = grid(seed, dimension, -6, -6, GRID);
        int[][] positiveGrid = grid(seed, dimension, 2, 2, GRID);
        for (int dx = 0; dx < GRID; dx++) {
            for (int dz = 0; dz < GRID; dz++) {
                test.assertTrue(negativeGrid[dx][dz] >= PyrionConcentration.MIN
                                && negativeGrid[dx][dz] <= PyrionConcentration.MAX,
                        "Negative-origin grid must stay in 50..150 but was " + negativeGrid[dx][dz]);
            }
        }
        test.assertTrue(differing(negativeGrid, positiveGrid) >= GRID,
                "Negative chunks must not collapse onto the positive grid, differed in "
                        + differing(negativeGrid, positiveGrid) + " cells");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void adjacentChunksStayContinuous(GameTestHelper test) {
        var level = test.getLevel();
        long seed = level.getSeed();
        String dimension = dimensionOf(level);
        int[][] values = grid(seed, dimension, -10, -10, SPAN);
        for (int dx = 0; dx < SPAN - 1; dx++) {
            for (int dz = 0; dz < SPAN - 1; dz++) {
                int here = values[dx][dz];
                int east = values[dx + 1][dz];
                int south = values[dx][dz + 1];
                test.assertTrue(Math.abs(east - here) <= 25,
                        "Adjacent east chunk must not jump more than 25: " + here + " -> " + east);
                test.assertTrue(Math.abs(south - here) <= 25,
                        "Adjacent south chunk must not jump more than 25: " + here + " -> " + south);
            }
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void rangeAndRepeatabilityHold(GameTestHelper test) {
        var level = test.getLevel();
        long seed = level.getSeed();
        String dimension = dimensionOf(level);

        test.assertTrue(PyrionConcentration.MIN == 50 && PyrionConcentration.MAX == 150,
                "Trial range must stay 50..150");
        test.assertTrue(PyrionConcentration.BASELINE == 100, "Baseline production must read 100");
        test.assertTrue(PyrionConcentration.GRID_STEP == 4, "Interpolation grid must be 4 chunks wide");

        int[][] first = grid(seed, dimension, -8, -8, 17);
        int[][] second = grid(seed, dimension, -8, -8, 17);
        for (int dx = 0; dx < 17; dx++) {
            for (int dz = 0; dz < 17; dz++) {
                int value = first[dx][dz];
                test.assertTrue(value >= PyrionConcentration.MIN && value <= PyrionConcentration.MAX,
                        "Concentration must stay within 50..150 but was " + value);
                test.assertTrue(value == second[dx][dz],
                        "Repeated sampling must agree: " + value + " vs " + second[dx][dz]);
            }
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void seedsAndDimensionsSpreadDifferently(GameTestHelper test) {
        var level = test.getLevel();
        long seed = level.getSeed();
        String dimension = dimensionOf(level);

        int[][] base = grid(seed, dimension, -5, -5, 11);
        int[][] otherSeed = grid(seed ^ OTHER_SEED, dimension, -5, -5, 11);
        int[][] otherDimension = grid(seed, dimension + "_variant", -5, -5, 11);

        // 只比较整片网格，单点相同是允许的。
        test.assertTrue(differing(base, otherSeed) >= 11,
                "A different seed must reshape most of the grid, differed in "
                        + differing(base, otherSeed) + " cells");
        test.assertTrue(differing(base, otherDimension) >= 11,
                "A different dimension must reshape most of the grid, differed in "
                        + differing(base, otherDimension) + " cells");
        test.assertTrue(differing(otherSeed, otherDimension) >= 11,
                "Seed and dimension variants must not collapse into one distribution, differed in "
                        + differing(otherSeed, otherDimension) + " cells");
        test.succeed();
    }

    private static void assertChunkCell(GameTestHelper test, ServerLevel level, BlockPos pos,
            long seed, String dimension) {
        int expected = PyrionConcentration.sample(seed, dimension, pos.getX() >> 4, pos.getZ() >> 4);
        test.assertTrue(PyrionConcentration.at(level, pos) == expected,
                "Chunk mapping must match block coordinates at " + pos + ": expected " + expected
                        + " but was " + PyrionConcentration.at(level, pos));
    }

    private static String dimensionOf(ServerLevel level) {
        return level.dimension().location().toString();
    }

    private static int[][] grid(long seed, String dimension, int originChunkX, int originChunkZ, int size) {
        int[][] values = new int[size][size];
        for (int dx = 0; dx < size; dx++) {
            for (int dz = 0; dz < size; dz++) {
                values[dx][dz] = PyrionConcentration.sample(seed, dimension, originChunkX + dx, originChunkZ + dz);
            }
        }
        return values;
    }

    private static int differing(int[][] left, int[][] right) {
        int count = 0;
        for (int dx = 0; dx < left.length; dx++) {
            for (int dz = 0; dz < left[dx].length; dz++) {
                if (left[dx][dz] != right[dx][dz]) {
                    count++;
                }
            }
        }
        return count;
    }
}

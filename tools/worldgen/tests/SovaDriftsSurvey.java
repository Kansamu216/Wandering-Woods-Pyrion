package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SovaDriftsSurvey {
    @GameTest(template = "tree_test")
    public static void windIceKeepsResourcesAndFooting(GameTestHelper test) {
        var world = test.getLevel();
        var p = test.absolutePos(new BlockPos(5, 3, 5));
        var chunk = new ChunkPos(p);
        world.setBlock(p.below(), Pyrion.FROST_GNEISS.get().defaultBlockState(), 2);
        world.setBlock(p, Blocks.SNOW_BLOCK.defaultBlockState(), 2);
        world.setBlock(p.above(), Blocks.SNOW.defaultBlockState(), 2);
        test.assertTrue(SovaWindIce.clear(world, chunk, p, 3)
                && !SovaWindIce.clear(world, new ChunkPos(chunk.x + 1, chunk.z), p, 3), "Chunk boundary");
        for (var obstacle : new Block[]{Pyrion.RESIN_ICE.get(), Blocks.BARREL, Blocks.WATER, Blocks.SPRUCE_LOG}) {
            world.setBlock(p.above(3), obstacle.defaultBlockState(), 2);
            test.assertTrue(!SovaWindIce.clear(world, chunk, p, 3)
                    && world.getBlockState(p.above(3)).is(obstacle), "Occupied fin at " + p);
        }
        world.setBlock(p.above(3), Blocks.AIR.defaultBlockState(), 2);
        world.setBlock(p.below(), Blocks.AIR.defaultBlockState(), 2);
        test.assertTrue(!SovaWindIce.clear(world, chunk, p, 3), "Unsupported blade");
        for (int peak = 6; peak <= 9; peak++) {
            int packed = 0;
            for (int u = -2; u <= 4; u++) {
                for (int v = -1; v <= 3; v++) {
                    if (v == 2) continue;
                    int height = SovaWindIce.profile(u, v, peak, -1L);
                    for (int dy = 1; dy <= height; dy++) {
                        var block = SovaWindIce.layer(u == 0 && v == 0, height, dy);
                        test.assertTrue(block != Blocks.BLUE_ICE && block != Pyrion.RESIN_ICE.get(), "Rare ice");
                        if (block == Blocks.PACKED_ICE) packed++;
                    }
                }
            }
            test.assertTrue(packed == peak - 2, "Packed ice budget " + packed);
        }
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void supportedScreeOnly(GameTestHelper test) {
        var world = test.getLevel();
        var p = test.absolutePos(new BlockPos(5, 4, 5));
        world.setBlock(p, Blocks.SNOW_BLOCK.defaultBlockState(), 2);
        world.setBlock(p.below(), Blocks.AIR.defaultBlockState(), 2);
        test.assertTrue(!SovaDrifts.place(world, p, true, false), "Unsupported crest");
        world.setBlock(p.below(), Pyrion.FROST_GNEISS.get().defaultBlockState(), 2);
        for (var obstacle : new Block[]{Pyrion.RESIN_ICE.get(), Blocks.BARREL, Blocks.WATER}) {
            world.setBlock(p.above(), obstacle.defaultBlockState(), 2);
            test.assertTrue(!SovaDrifts.place(world, p, true, false)
                    && world.getBlockState(p).is(Blocks.SNOW_BLOCK) && world.getBlockState(p.above()).is(obstacle),
                    "Occupied column changed at " + p);
        }
        world.setBlock(p.above(), Blocks.SNOW.defaultBlockState(), 2);
        test.assertTrue(SovaDrifts.place(world, p, true, false)
                && world.getBlockState(p).is(Pyrion.FROST_SCREE.get())
                && world.getBlockState(p.above()).is(Pyrion.FROST_SCREE.get())
                && world.isEmptyBlock(p.above(2)), "Missing supported one-step crest");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void moraineLeavesSnowBetweenStreaks(GameTestHelper test) {
        int rocks = 0, adjacent = 0;
        for (int z = 1664; z < 1712; z++) {
            boolean last = false;
            for (int x = -1524; x < -1476; x++) {
                double river = Horizons.iceDistance(x, z);
                double face = SovaDrifts.exposure(729123L, x, 104, z, river, .55, .25);
                double lee = SovaDrifts.exposure(729123L, x, 104, z, river, .55, -.25);
                test.assertTrue(face > lee, "Windward and sheltered faces reversed");
                boolean rock = river >= 30 && face >= .53;
                if (rock) rocks++;
                if (last && rock) adjacent++;
                last = rock;
            }
        }
        test.assertTrue(rocks > 50 && rocks < 1152 && adjacent > rocks / 2,
                "Scattered noise or continuous paving: " + rocks + "/" + adjacent);
        test.succeed();
    }
}

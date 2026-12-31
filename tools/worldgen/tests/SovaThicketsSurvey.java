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
public final class SovaThicketsSurvey {
    @GameTest(template = "tree_test")
    public static void frostberryPockets(GameTestHelper test) {
        var world = test.getLevel();
        var p = test.absolutePos(new BlockPos(5, 4, 5));
        var plant = HorizonMaterials.FROSTBERRY.get().defaultBlockState();
        for (var soil : new Block[]{Blocks.SNOW_BLOCK, Pyrion.FROST_SCREE.get(), Pyrion.FROST_GNEISS.get(), Blocks.DIRT}) {
            world.setBlock(p.below(), soil.defaultBlockState(), 2);
            test.assertTrue(plant.canSurvive(world, p), "Missing frostberry substrate " + soil);
        }
        world.setBlock(p.below(2), Pyrion.FROST_GNEISS.get().defaultBlockState(), 2);
        var chunk = new ChunkPos(p);
        test.assertTrue(!SovaThickets.open(world, new ChunkPos(chunk.x + 1, chunk.z), p), "Cross-chunk shrub");
        for (var obstacle : new Block[]{HorizonMaterials.RIME_BELL.get(), Blocks.BARREL, Pyrion.RESIN_ICE.get()}) {
            world.setBlock(p, obstacle.defaultBlockState(), 2);
            test.assertTrue(!SovaThickets.bough(world, chunk, p, 32L) && world.getBlockState(p).is(obstacle),
                    "Branch displaced " + obstacle);
        }
        int patches = 0;
        for (var center : new BlockPos[]{new BlockPos(-1446, 85, 1671), new BlockPos(-1382, 133, 1881),
                new BlockPos(-1339, 102, 1785), new BlockPos(-1304, 132, 2025)}) {
            int count = 0;
            for (int x = center.getX() - 16; x < center.getX() + 16; x++) {
                for (int z = center.getZ() - 16; z < center.getZ() + 16; z++) {
                    double patch = SovaThickets.cover(729123L, x, center.getY(), z);
                    if (SovaThickets.fruit(patch, RootWalk.siteKey(729123L ^ 0x7548L, x, z))) count++;
                }
            }
            if (count >= 6 && count < 256) patches++;
        }
        test.assertTrue(patches >= 3, "Frostberry spread " + patches);
        test.succeed();
    }
}

package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CanyonWindGameTest {
    @GameTest(template = "tree_test")
    public static void spiresStayInsideTheirChunk(GameTestHelper test) {
        for (int sample = 0; sample < 64; sample++) {
            long key = RootWalk.siteKey(729123, sample, -sample);
            boolean[] occupied = new boolean[256];
            for (int v = -6; v <= 6; v++) for (int u = -6; u <= 6; u++) {
                int i = CanyonWind.index(key, u, v);
                test.assertTrue(i >= 16 && i < 240 && (i & 15) > 0 && (i & 15) < 15
                        && !occupied[i], "Clipped or folded stone footprint");
                occupied[i] = true;
                if (CanyonWind.trace(u, v)) {
                    test.assertTrue(CanyonWind.rise(key, u, v) == 0, "Sealed harvesting pocket");
                }
            }
            int h = CanyonWind.rise(key, -2, -1);
            test.assertTrue(h >= 10 && h <= 13 && CanyonWind.layer(h, h, h, -2) == Pyrion.CINDER_BRECCIA.get()
                    && CanyonWind.layer(h, h - 1, h - 1, -2) == Blocks.WHITE_TERRACOTTA
                    && CanyonWind.layer(h, h - 2, h - 2, -2) == Blocks.YELLOW_TERRACOTTA, "Lost cap strata");
        }
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void spiresRejectUnsupportedOrOccupiedColumns(GameTestHelper test) {
        var world = test.getLevel();
        var base = test.absolutePos(new BlockPos(8, 5, 8));
        world.setBlock(base, HorizonMaterials.RED_SHALE.get().defaultBlockState(), 2);
        world.setBlock(base.below(), Blocks.AIR.defaultBlockState(), 2);
        test.assertFalse(CanyonWind.clear(world, base.mutable(), 4), "Unsupported shale");
        world.setBlock(base.below(), Blocks.STONE.defaultBlockState(), 2);
        test.assertTrue(CanyonWind.clear(world, base.mutable(), 4), "Missed dry bench");
        world.setBlock(base.above(4), HorizonMaterials.STONEWOOD.get().defaultBlockState(), 2);
        test.assertFalse(CanyonWind.clear(world, base.mutable(), 4), "Covered fossil");
        world.setBlock(base.above(4), Blocks.AIR.defaultBlockState(), 2);
        world.setBlock(base.above(), Blocks.WATER.defaultBlockState(), 2);
        test.assertFalse(CanyonWind.clear(world, base.mutable(), 4), "Invaded pool");
        test.succeed();
    }
}

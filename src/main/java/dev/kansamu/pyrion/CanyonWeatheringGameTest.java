package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CanyonWeatheringGameTest {
    @GameTest(template = "tree_test")
    public static void weatheringLeavesRoutesAndPoolWallsOpen(GameTestHelper test) {
        for (int x = -426; x <= -366; x++) {
            int dx = x + 352;
            int z = 2450 + (int) Math.round(17 * Math.sin(dx / 46.0) + 6 * Math.sin(dx / 17.0));
            for (int offset = -3; offset <= 3; offset++) {
                test.assertFalse(CanyonWeathering.open(x, z + offset), "Reached furnace approach");
            }
        }
        test.assertFalse(CanyonWeathering.open(-352, 2456), "Reached vent");
        test.assertFalse(CanyonWeathering.open(-692, 2373), "Reached seam entrance");
        test.assertFalse(CanyonWeathering.open(-831, 1973), "Reached kiln flue");
        test.assertTrue(CanyonWeathering.open(-836, 1982), "Lost kiln scree");
        test.assertTrue(ThermalCanyon.bankMoisture(-830, 1952, 65) < 0, "Pool wall exposed");
        test.assertTrue(ThermalCanyon.bankMoisture(-833, 1952, 65) > .9
                && ThermalCanyon.bankMoisture(-833, 1952, 75) == 0, "Humidity crossed a cliff");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void brecciaStopsAtOreWaterAndExistingGrowth(GameTestHelper test) {
        var level = test.getLevel();
        var top = test.absolutePos(new BlockPos(8, 6, 8));
        var shale = HorizonMaterials.RED_SHALE.get().defaultBlockState();
        for (Block stop : new Block[]{HorizonMaterials.SULFUR_CRUST.get(), HorizonMaterials.SINTER.get(),
                Blocks.IRON_ORE, Blocks.WATER, Blocks.AIR}) {
            level.setBlock(top, shale, 2);
            level.setBlock(top.below(), stop.defaultBlockState(), 2);
            level.setBlock(top.below(2), shale, 2);
            CanyonWeathering.crust(level, top.mutable(), 5, .4);
            test.assertTrue(level.getBlockState(top).is(Pyrion.CINDER_BRECCIA.get())
                    && level.getBlockState(top.below()).is(stop)
                    && level.getBlockState(top.below(2)).is(shale.getBlock()), "Crust crossed " + stop);
        }
        level.setBlock(top, shale, 2);
        level.setBlock(top.above(), HorizonMaterials.SUN_SPIKE.get().defaultBlockState(), 2);
        CanyonWeathering.crust(level, top.mutable(), 2, .7);
        test.assertTrue(level.getBlockState(top).is(shale.getBlock())
                && level.getBlockState(top.above()).is(HorizonMaterials.SUN_SPIKE.get()), "Buried existing growth");
        test.succeed();
    }
}

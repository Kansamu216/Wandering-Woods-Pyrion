package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CanyonGreenhouseGameTest {
    @GameTest(template = "tree_test")
    public static void greenhouseNeedsOpenVentAndContinuousRoof(GameTestHelper test) {
        var level = test.getLevel();
        var flower = test.absolutePos(new BlockPos(5, 3, 5));
        var mouth = flower.east();
        var glass = Alchemy.GLASS.get().defaultBlockState();
        var vent = HorizonMaterials.STEAM_VENT.get().defaultBlockState();
        level.setBlockAndUpdate(flower.below(), Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(flower, RegionalCraft.ORCHID.get().defaultBlockState().setValue(CrystalOrchid.SAMPLE, 1));
        level.setBlockAndUpdate(mouth.below(), vent);
        level.setBlockAndUpdate(mouth, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(flower.above(), glass);
        level.setBlockAndUpdate(mouth.above(), Blocks.GLASS.defaultBlockState());
        test.assertTrue(CanyonGreenhouse.bloomTicks(level, flower, 401) == 401, "Incomplete roof heated the bud");
        level.setBlockAndUpdate(mouth.above(), glass);
        test.assertTrue(CanyonGreenhouse.bloomTicks(level, flower, 400) == 200, "Open vent did not heat the bud");
        level.setBlockAndUpdate(mouth, Blocks.STONE.defaultBlockState());
        test.assertTrue(CanyonGreenhouse.bloomTicks(level, flower, 400) == 400, "Blocked vent supplied heat");
        level.setBlockAndUpdate(mouth, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(mouth.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        test.assertTrue(CanyonGreenhouse.bloomTicks(level, flower, 400) == 400, "Magma replaced a vent");
        level.setBlockAndUpdate(mouth.below(), vent);
        level.setBlockAndUpdate(flower.west().below(), vent);
        level.setBlockAndUpdate(flower.west(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(flower.west().above(), glass);
        test.assertTrue(CanyonGreenhouse.bloomTicks(level, flower, 400) == 200
                && !level.getBlockState(flower).getValue(CrystalOrchid.OPEN), "Heat stacked or opened the bud directly");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void greenhouseHeatDependsOnVentRegion(GameTestHelper test) {
        var canyon = new BlockPos(-600, 80, 2000);
        test.assertTrue(CanyonGreenhouse.heatedTicks(GroveTravel.WOODS, canyon, 400) == 100, "Missing canyon bonus");
        test.assertTrue(CanyonGreenhouse.heatedTicks(Level.OVERWORLD, canyon, 400) == 200
                && CanyonGreenhouse.heatedTicks(GroveTravel.WOODS, BlockPos.ZERO, 400) == 200,
                "Canyon bonus leaked outside the region");
        test.assertTrue(CanyonGreenhouse.heatedTicks(GroveTravel.WOODS, canyon, 2) == 1, "Zero tick delay");
        var level = test.getLevel();
        var remote = new BlockPos(29000000, 80, 29000000);
        var source = level.getChunkSource();
        test.assertTrue(source.getChunkNow(remote.getX() >> 4, remote.getZ() >> 4) == null
                && CanyonGreenhouse.bloomTicks(level, remote, 401) == 401
                && source.getChunkNow(remote.getX() >> 4, remote.getZ() >> 4) == null,
                "Unloaded bed changed delay or loaded its chunk");
        test.succeed();
    }
}

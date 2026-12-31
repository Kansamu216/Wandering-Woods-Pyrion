package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class HorizonFringeSurvey {
    @GameTest(template = "tree_test")
    public static void junctionsAndExclusions(GameTestHelper test) {
        for (var region : RegionMap.Region.values()) {
            for (var protectedBlock : new net.minecraft.world.level.block.Block[]{
                    Pyrion.RESIN_ICE.get(), Pyrion.GOLDEN_SOD.get(), Blocks.WATER, Blocks.DIAMOND_ORE,
                    HorizonMaterials.STEAM_VENT.get(), HorizonMaterials.SULFUR_CRUST.get(),
                    HorizonMaterials.SHELL_BRICKS.get(), Blocks.DIRT_PATH}) {
                test.assertTrue(!HorizonFringe.nativeFloor(region, protectedBlock.defaultBlockState()),
                        "Unsafe surface replacement " + protectedBlock);
            }
        }
        for (var trial : LossaTrials.SITES) {
            test.assertTrue(HorizonFringe.protectedSite(trial.center.getX(), trial.center.getZ()),
                    "Unprotected trial " + trial);
        }
        test.assertTrue(HorizonFringe.protectedSite(-692, 2373), "Exposed canyon seam");
        // Forest / wind / ice, forest / ice / sea, ice / sea / canyon.
        for (int[] point : new int[][]{{-487,286}, {-505,781}, {-532,1354}}) {
            var regions = java.util.EnumSet.noneOf(RegionMap.Region.class);
            for (int x = point[0] - 8; x <= point[0] + 8; x++) {
                for (int z = point[1] - 8; z <= point[1] + 8; z++) {
                    var home = RegionMap.at(x, z);
                    regions.add(home);
                    test.assertTrue(HorizonFringe.near((x & ~15) + 8, (z & ~15) + 8), "Skipped junction chunk");
                    if (point[1] == 1354) {
                        test.assertTrue(HorizonFringe.divide(729123L, home, x, z), "Disconnected estuary");
                    }
                }
            }
            test.assertTrue(regions.size() == 3, "Invalid junction sample " + regions);
        }
        test.succeed();
    }

    @GameTest(template = "tree_test", timeoutTicks = 600)
    public static void coastalSnowAndChunkEdges(GameTestHelper test) {
        NaturalWorld.enable(test);
        var level = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        test.assertTrue(HorizonFringe.protectedSite(Lossa.X, Lossa.Z)
                && HorizonFringe.protectedSite(ElanTrail.WINDOW, ElanTrail.z(ElanTrail.WINDOW))
                && HorizonFringe.protectedSite(SovaIceway.channel(1580), 1580), "Unprotected route");
        // Compare skipped chunks with individual columns across all seven surveyed margins.
        int[][] windows = {{-528,-48}, {288,720}, {-544,560}, {-992,864},
                {-1120,1984}, {-336,2048}, {-512,1088}};
        for (var edge : windows) {
            for (int x = edge[0] - 96; x < edge[0] + 96; x += 16) {
                for (int z = edge[1] - 96; z < edge[1] + 96; z += 16) {
                    if (HorizonFringe.near(x + 8, z + 8)) continue;
                    for (int i = 0; i < 256; i++) {
                        int px = x + (i & 15), pz = z + (i >> 4);
                        var home = RegionMap.at(px, pz);
                        if (HorizonFringe.depth(home, px, pz) < HorizonFringe.width(home)) {
                            test.fail("Clipped fringe at " + px + "," + pz);
                            return;
                        }
                    }
                }
            }
        }
        int snow = 0, exposed = 0, remnants = 0, joins = 0;
        for (int cx = -33; cx <= -32; cx++) {
            for (int cz = 67; cz <= 68; cz++) level.getChunk(cx, cz);
        }
        var pos = new BlockPos.MutableBlockPos();
        for (int x = -528; x < -496; x++) {
            boolean previous = false;
            for (int z = 1072; z < 1104; z++) {
                int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
                var floor = level.getBlockState(pos.set(x, y, z));
                if (floor.is(Blocks.SNOW)) floor = level.getBlockState(pos.set(x, --y, z));
                boolean inland = RegionMap.at(x, z) == RegionMap.Region.SOVA;
                if (inland && floor.is(Blocks.SNOW_BLOCK)) snow++;
                if (inland && floor.is(Pyrion.FROST_GNEISS.get()) && level.isEmptyBlock(pos.set(x, y + 1, z))) exposed++;
                boolean drift = !inland && floor.is(Blocks.SNOW_BLOCK);
                if (drift) remnants++;
                if (previous && drift) joins++;
                previous = drift;
            }
        }
        String report = "FRINGE seed=" + level.getSeed() + " snow=" + snow + " exposed=" + exposed
                + " remnants=" + remnants + " joins=" + joins;
        System.out.println(report);
        if (level.getSeed() == 0) test.assertTrue(snow >= 80 && exposed >= 8 && remnants >= 8 && joins >= 3, report);
        test.succeed();
    }
}

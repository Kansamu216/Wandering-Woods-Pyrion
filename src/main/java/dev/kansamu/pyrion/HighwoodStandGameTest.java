package dev.kansamu.pyrion;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class HighwoodStandGameTest {
    @GameTest(template = "tree_test")
    public static void continuousStandHeightsAndMix(GameTestHelper test) {
        for (long seed : new long[]{729123L, 42L}) {
            int high = 0, low = 0, thinned = 0, recovered = 0;
            double adjacent = 0, distant = 0;
            // Sample both sides of ten chunk boundaries, away from the protected clearings.
            for (int x = 175; x < 320; x += 16) {
                for (int z = 100; z < 260; z += 2) {
                    var stand = HighwoodStand.at(seed, x, z);
                    var next = HighwoodStand.at(seed, x + 1, z);
                    var far = HighwoodStand.at(seed, x + 40, z);
                    adjacent += Math.abs(stand.rise() - next.rise());
                    distant += Math.abs(stand.rise() - far.rise());
                    int top = stand.height(12, 8, 4);
                    if (top >= 14 && stand.cover() > 1) high++;
                    if (top <= 10 && stand.cover() < 1) low++;
                    test.assertTrue(top >= 8 && top <= 16 && Math.abs(top - next.height(12, 8, 4)) <= 2
                            && stand.height(6, 6, 3) >= 6 && stand.height(8, 8, 2) >= 8,
                            "Abrupt rise or low branches at " + x + "," + z);
                    boolean fig = stand.grows(seed, x, z, WorkshopTrees.BANNERFIG);
                    boolean pine = stand.grows(seed, x, z, WorkshopTrees.COPPERPINE);
                    if (!fig && ForestFloor.grows(seed, x, z, WorkshopTrees.BANNERFIG)) thinned++;
                    if (pine && !ForestFloor.grows(seed, x, z, WorkshopTrees.COPPERPINE)) recovered++;
                    if (ForestFloor.canopy(seed, x, z) == 0) {
                        test.assertFalse(fig || pine || stand.grows(seed, x, z, WorkshopTrees.INKPLUME),
                                "Filled a natural clearing");
                    }
                }
            }
            test.assertTrue(high > 0 && low > 0 && adjacent * 4 < distant && thinned > 0 && recovered > 0,
                    "Missing stand transition or species variation for seed " + seed);
        }
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void protectedSitesKeepOriginalTrees(GameTestHelper test) {
        long seed = 729123L;
        for (int z = 0; z <= HighwoodPlan.TRAIL_END; z += 4) {
            for (int offset : new int[]{-12, 0, 12}) {
                int x = HighwoodPlan.roadX(z) + offset;
                var stand = HighwoodStand.at(seed, x, z);
                test.assertTrue(stand.equals(HighwoodStand.ORIGINAL) && stand.cover() == 1
                        && stand.height(13, 8, 4) == 13
                        && stand.grows(seed, x, z, WorkshopTrees.BANNERFIG)
                        == ForestFloor.grows(seed, x, z, WorkshopTrees.BANNERFIG),
                        "Changed roadside canopy at " + x + "," + z);
            }
        }
        for (var site : new net.minecraft.core.BlockPos[]{FigSite.ARCH, CrownStone.SITE,
                new net.minecraft.core.BlockPos(WoodlandArch.X, 0, WoodlandArch.Z),
                new net.minecraft.core.BlockPos(QuarryTrail.X, 0, QuarryTrail.Z)}) {
            test.assertTrue(HighwoodStand.at(seed, site.getX(), site.getZ()).equals(HighwoodStand.ORIGINAL),
                    "Changed landmark canopy at " + site);
        }
        test.succeed();
    }
}

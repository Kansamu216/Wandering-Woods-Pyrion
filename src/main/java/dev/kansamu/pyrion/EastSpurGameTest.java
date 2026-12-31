package dev.kansamu.pyrion;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class EastSpurGameTest {
    // The woodland router interpolates four-block cells, including the last column before a seam.
    private static double row(int x, int z) {
        int start = x & ~3;
        return Mth.lerp((x - start) * .25, ForestRelief.eastSpur(start, z, 84),
                ForestRelief.eastSpur(start + 4, z, 84));
    }

    private static double changeAt(int x, int z) {
        int start = z & ~3;
        return Mth.lerp((z - start) * .25, row(x, start), row(x, start + 4));
    }

    // On a one-step-per-block ramp, a change in rounded offset interrupts the stair run.
    private static int longestRun(int x, int z, int dx, int dz, int length) {
        int longest = 0, run = 0;
        long previous = Math.round(changeAt(x, z));
        for (int i = 1; i <= length; i++) {
            long next = Math.round(changeAt(x + dx * i, z + dz * i));
            run = next == previous ? run + 1 : 0;
            longest = Math.max(longest, run);
            previous = next;
        }
        return longest;
    }

    @GameTest(template = "tree_test")
    public static void foldsInterruptBothSurveyedRamps(GameTestHelper test) {
        test.assertTrue(longestRun(59, 162, 0, 1, 15) <= 8, "Unbroken south-facing slope");
        test.assertTrue(longestRun(38, 100, 1, 0, 10) <= 6, "Unbroken slope east of the fork");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void innerBankSoftensBothSurveyedSlopes(GameTestHelper test) {
        // The previous ridge steepened both the eastward climb and the southward descent.
        for (int z = 159; z <= 164; z++) {
            test.assertTrue(changeAt(40, z) < changeAt(32, z), "Steepened eastward climb");
        }
        for (int x = 39; x <= 41; x++) {
            test.assertTrue(changeAt(x, 164) < changeAt(x, 174), "Steepened southward descent");
        }
        for (int z = 155; z <= 180; z++) {
            for (int x = 24; x <= 42; x++) {
                test.assertTrue(Math.abs(changeAt(x, z)) < .8, "Oversized inner ridge");
            }
        }
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void eastSpurTapersBeforePathsAndOldEdges(GameTestHelper test) {
        double high = 0, low = 0;
        for (int z = 76; z <= 200; z++) {
            for (int x = -8; x <= 112; x++) {
                double change = changeAt(x, z);
                if (HighwoodPlan.onRoad(x, z, 7) || QuarryTrail.near(x, z, 9) || ResinBend.near(x, z, 8)) {
                    test.assertTrue(change == 0, "Spur reached a route or pit");
                }
                if ((x & 15) == 0 || (x & 15) == 15 || (z & 15) == 0 || (z & 15) == 15) {
                    test.assertTrue(Math.abs(change) < 1, "Abrupt relief at a chunk boundary");
                }
                test.assertTrue(ForestRelief.eastSpur(x, z, 72) == 0, "Changed low ground");
                high = Math.max(high, change);
                low = Math.min(low, change);
            }
        }
        test.assertTrue(high > 1 && high < 2 && low < -1 && low > -2, "Missing ridge or wash");
        test.succeed();
    }
}

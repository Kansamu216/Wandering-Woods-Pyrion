package dev.kansamu.pyrion;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WestSpringGameTest {
    @GameTest(template = "root_walk_test")
    public static void springKeepsItsBasinAndSpreadsTheSouthClimb(GameTestHelper test) {
        for (double natural : new double[]{68, 92, 108}) {
            for (int x = -220; x <= -216; x++) {
                for (int z = 341; z <= 353; z++) {
                    test.assertTrue(ForestSanctuary.grade(x, z, natural) == 76.5,
                            "Spring or cache foundation shifted at " + x + ", " + z);
                }
            }
            for (int i = -34; i <= 34; i++) {
                for (int side : new int[]{-1, 1}) {
                    test.assertTrue(ForestSanctuary.grade(-218 + i, 350 + side * 34, natural) == natural
                            && ForestSanctuary.grade(-218 + side * 38, 350 + i, natural) == natural,
                            "Spring grade reaches its clipping boundary");
                }
            }
        }
        // Legacy z=351 heights on a constant 92 hill, at the seven edge1 seam failures.
        int[] columns = {-236, -202, -201, -200, -199, -198, -197};
        int[] legacy = {84, 80, 80, 81, 82, 84, 86};
        for (int i = 0; i < columns.length; i++) {
            int next = (int) ForestSanctuary.grade(columns[i], 352, 92);
            test.assertTrue(Math.abs(next - legacy[i]) <= 2, "Spring seam cliff at x=" + columns[i]);
        }
        // Hold the surrounding hill constant to isolate the grade from seed-dependent relief.
        int previous = (int) ForestSanctuary.grade(-218, 360, 92);
        int steep = 0;
        for (int z = 361; z <= 380; z++) {
            int top = (int) ForestSanctuary.grade(-218, z, 92);
            steep = top - previous >= 2 ? steep + 1 : 0;
            test.assertTrue(steep < 3, "Repeated double steps on the south bank at z=" + z);
            previous = top;
        }
        test.assertTrue(previous >= 90, "South approach failed to rejoin the hill");
        test.succeed();
    }
}

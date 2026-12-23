package dev.kansamu.pyrion;

import dev.kansamu.boss.AttackExchange.Result;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaPressureGameTest {
    private static final Vec3 Z = new Vec3(0, 0, 1);

    private static LossaFootwork read(int sign) {
        var read = new LossaFootwork();
        for (int i = 0; i <= 24; i++) {
            double y = i <= 12 ? (i - 12) * sign * .15 : (i - 12) * .15;
            read.observe(i, 1, new Vec3(0, y, 0), 0);
            if (i == 0 || i == 12) read.warning(Z, 10);
        }
        return read;
    }

    @GameTest(template = "kiln_test")
    public static void duetChangesOnRepeatedEscapeOnly(GameTestHelper test) {
        var same = read(1);
        var alternate = read(-1);
        test.assertTrue(same.depth() == 1 && alternate.depth() == 0, "Lost direction history");
        test.assertTrue(LossaDuet.interceptJets(Move.TAIL_SWEEP, false, Result.MISSED, same, 5)
                && !LossaDuet.interceptJets(Move.TAIL_SWEEP, false, Result.MISSED, alternate, 5),
                "Identical position and velocity should not erase the first dodge");
        test.assertFalse(LossaDuet.interceptJets(Move.TAIL_SWEEP, true, Result.MISSED, same, 5)
                || LossaDuet.interceptJets(Move.TAIL_SWEEP, false, Result.PARRIED, same, 5)
                || LossaDuet.interceptJets(Move.PAS, false, Result.MISSED, same, 5),
                "Counter replaced parry, paired phrase or last sweep");
        same.observe(25, 2, new Vec3(0, 1.8, 0), 0);
        test.assertTrue(same.lead(Z, 2).equals(Vec3.ZERO) && same.depth() == 0, "Inherited a swimmer's escape");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void eelPredictsInLaneCoordinatesAndForgets(GameTestHelper test) {
        var read = new LossaFootwork();
        for (int i = 0; i <= 24; i++) {
            read.observe(i, 1, new Vec3(.2 * i, 0, 0), 0);
            if (i == 0 || i == 12) read.warning(Z, 9);
        }
        test.assertTrue(read.strafe() == 1 && read.lead(Z.reverse(), 2).x == -2, "Side did not rotate with lane");
        for (int i = 25; i <= 466; i++) read.observe(i, 1, new Vec3(4.8, 0, 0), 0);
        test.assertTrue(read.strafe() == 0 && read.lead(Z, 2).equals(Vec3.ZERO), "Stale lane");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void eelRemembersDashExitAcrossSweep(GameTestHelper test) {
        var read = new LossaFootwork();
        for (int i = 0; i <= 80; i++) {
            read.observe(i, 1, new Vec3(Math.min(14, i) * .2, 0, 0), 0);
            if (i == 0) read.warnDash(Z);
            if (i == 28) read.warning(Z, 18);
        }
        test.assertTrue(read.intercept(Z.reverse(), 1.75).x == -1.75 && read.strafe() == 0,
                "Lost exit lane or polluted fan read");
        read.observe(82, 1, Vec3.ZERO, 0);
        test.assertTrue(read.intercept(Z, 2).equals(Vec3.ZERO), "Unseen movement used as evidence");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void eelSweepMatchesSlopingRim(GameTestHelper test) {
        for (int sign : new int[]{-1, 1}) {
            var read = new LossaFootwork();
            var offset = new Vec3(0, 4 * sign, 8);
            for (int i = 0; i < 14; i++) read.observe(i, 1, offset, offset.y);
            var lane = LossaEel.fanAxis(offset, Z, read);
            var rim = lane.scale(8);
            test.assertTrue(lane.y == .5 * sign && LossaEel.swept(rim, lane, 25), "Visible edge missed");
            test.assertFalse(LossaEel.swept(Z.scale(8), lane, 25) || LossaEel.swept(rim, lane, 20)
                    || LossaEel.swept(rim, lane, 31), "Hit old plane, windup or afterglow");
        }
        test.succeed();
    }
}

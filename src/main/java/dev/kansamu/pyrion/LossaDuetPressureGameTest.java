package dev.kansamu.pyrion;

import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaDuetPressureGameTest {
    private static final Vec3 LANE = new Vec3(0, 0, 6);

    private static Vec3 arc(double angle) {
        return new Vec3(6 * Math.sin(angle), 0, 6 * Math.cos(angle));
    }

    @GameTest(template = "kiln_test")
    public static void orbitReadsTheArenaAcrossCasterSwaps(GameTestHelper test) {
        for (int sign : new int[]{-1, 1}) {
            var read = new LossaDuet.WakeRead();
            for (int t = 0; t < 12; t++) read.observe(t, 1, arc((t - 12) * sign * .025));
            test.assertFalse(read.orbit(), "Short turn counted as an orbit");
            read.observe(12, 1, LANE);
            var lead = read.lead(LANE, 16);
            test.assertTrue(read.orbit() && LANE.add(lead).distanceTo(arc(sign * .4)) < .01,
                    "Changed banks or led the wrong side of the circle");
            var muzzle = new Vec3(0, 0, -6);
            var predicted = LANE.add(read.lead(LANE, 17)).subtract(muzzle).normalize().scale(30);
            var swimmer = arc(sign * .025 * 17).subtract(muzzle);
            test.assertTrue(LossaDuet.bladeHits(predicted, 7, swimmer)
                    && !LossaDuet.bladeHits(new Vec3(0, 0, 30), 7, swimmer)
                    && !LossaDuet.bladeHits(predicted, 7, swimmer.add(0, 1, 0)),
                    "Missed orbit or clipped the vertical escape");
            test.assertTrue(read.interceptBlade(Move.WATER_BLADES, 0, false, 64)
                    && read.interceptBlade(Move.WATER_BLADES, 1, false, 64)
                    && !read.interceptBlade(Move.WATER_BLADES, 1, true, 64)
                    && !read.interceptBlade(Move.WATER_BLADES, 2, false, 64)
                    && !read.interceptBlade(Move.WATER_BLADES, 0, false, 15)
                    && !read.interceptBlade(Move.SHORT_VOLLEY, 0, false, 64), "Lost the relief blade or parry");
            test.assertTrue(read.redirect(LossaDance.CUT) && read.redirect(LossaDance.RETURN)
                    && !read.redirect(LossaDance.TURN) && !read.redirect(LossaDance.SWELL), "Replaced an opening beat");
            read.observe(13, 1, arc(-sign * .025));
            test.assertFalse(read.orbit(), "Reversal did not shake the lead");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void verticalReadsExpireOnSwitchOrDiscontinuity(GameTestHelper test) {
        for (int sign : new int[]{-1, 1}) {
            for (int mode = 0; mode < 3; mode++) {
                var read = new LossaDuet.WakeRead();
                for (int i = 0; i <= 9; i++) read.observe(i, 3, LANE.add(0, (i - 9) * sign * .15, 0));
                test.assertTrue(read.changingDepth() && Math.abs(read.lead(LANE, 16).y - sign * 2.4) < .001,
                        "Sustained dive or ascent ignored");
                read.observe(mode == 0 ? 12 : 10, mode == 1 ? 4 : 3, LANE.add(0, sign * (mode == 2 ? 4 : .15), 0));
                test.assertFalse(read.redirect(LossaDance.CUT) || read.changingDepth(), "Stale depth after discontinuity");
            }
            var read = new LossaDuet.WakeRead();
            for (int i = 0; i <= 24; i++) read.observe(i, 1, LANE.add(0, sign * 7, 0));
            test.assertTrue(read.redirect(LossaDance.RETURN) && !read.redirect(LossaDance.CUT)
                    && !read.interceptBlade(Move.WATER_BLADES, 0, false, 64), "Stationary depth invented motion");
            read.reset();
            test.assertFalse(read.redirect(LossaDance.RETURN), "Shield break retained the old lane");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void bankedReunionWarnsOnceAndLeavesAnExit(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 4, 2));
        var boss = LossaTrials.MARLIN.type().create(world);
        boss.anchor(center);
        boss.configureDuo(true);
        boss.begin(Move.REPRISE);
        var cue = LossaDance.RETURN;
        var lane = center.getCenter().add(0, 7, 12);
        var ordinary = LossaDance.lock(cue, center.getCenter(), lane, false);
        LossaDance.perform(boss, world, lane, cue.warning(), true);
        var origin = boss.bladePoint(0);
        var normal = boss.bladePoint(1);
        var delta = lane.subtract(origin);
        test.assertTrue(normal.y > .5 && normal.y < .8 && Math.abs(normal.length() - 1) < .001
                && origin.distanceTo(ordinary.origin()) <= 4.001, "Missing bank or shifted too far");
        for (int age = cue.warning()+1; age < cue.impact(); age++) {
            LossaDance.perform(boss, world, lane.add(-6, -5, 0), age, false);
            test.assertTrue(origin.equals(boss.bladePoint(0)) && normal.equals(boss.bladePoint(1))
                    && !LossaDance.touches(cue, age, normal, delta), "Re-aimed or struck during warning");
        }
        boolean caught = false;
        for (int age = cue.impact(); age < cue.end(); age++) {
            caught |= LossaDance.touches(cue, age, normal, delta);
            test.assertFalse(LossaDance.touches(cue, age, ordinary.normal(), lane.subtract(ordinary.origin()))
                    || LossaDance.touches(cue, age, normal, delta.add(normal.scale(2))), "Lost normal exit");
        }
        test.assertTrue(caught, "Outside route was safe throughout the return");
        // Exercise float precision deterministically, even when GameTest spawns near zero.
        var far = new BlockPos(12_693_241, 42, -12_693_241);
        boss.anchor(far);
        boss.begin(Move.REPRISE);
        var point = far.getCenter().add(3.125, -1.5, -.375);
        boss.bladePoint(0, point);
        boss.bladePoint(1, normal);
        test.assertTrue(boss.bladePoint(0).equals(point) && boss.bladePoint(1).equals(normal),
                "Distant dance warning lost its sub-block offset or normal");
        test.succeed();
    }
}

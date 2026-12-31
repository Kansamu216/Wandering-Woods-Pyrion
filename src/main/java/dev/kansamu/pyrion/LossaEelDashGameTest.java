package dev.kansamu.pyrion;

import dev.kansamu.boss.Space3;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaEelDashGameTest {
    private static final Vec3 OUT = new Vec3(0, 0, 10);
    private static final Vec3 BACK = OUT.reverse();

    private static LossaEel.DashExit firstPass(boolean interrupted) {
        var exit = new LossaEel.DashExit();
        var read = new LossaFootwork();
        for (int t = 0; t < Move.AIM.ticks; t++) {
            if (interrupted && t == LossaEel.LOCK + 1) read.reset();
            else read.observe(t, 1, OUT.add(.11 * Math.max(0, t - LossaEel.LOCK), 0, 0), 0);
            exit.observe(Move.AIM, t, 1, read, OUT);
            if (t == LossaEel.LOCK) exit.lock(t, 1, read, OUT);
        }
        return exit;
    }

    private static LossaFootwork reacquire(LossaEel.DashExit exit, int id, int start) {
        var read = new LossaFootwork();
        for (int t = start; t <= start + LossaEel.LOCK; t++) {
            read.observe(t, id, BACK, 0);
            exit.observe(Move.AIM, t, id, read, BACK);
        }
        return read;
    }

    private static boolean crosses(Vec3 lane, Vec3 player) {
        var end = lane.normalize().scale(lane.length() + 3.6);
        var delta = player.subtract(end);
        return Space3.swept(delta.x, delta.y, delta.z, -end.x, -end.y, -end.z, LossaEel.RUSH.clearance());
    }

    @GameTest(template = "kiln_test")
    public static void repeatedSideIsCoveredButReversalEscapes(GameTestHelper test) {
        var exit = firstPass(false);
        var read = reacquire(exit, 1, 392);
        var lane = BACK.add(exit.lead(BACK, 1, read));
        var repeated = BACK.add(-2.1, 0, 0);
        test.assertTrue(!crosses(BACK, repeated) && crosses(lane, repeated), "Lost completed exit across dive");
        test.assertFalse(crosses(lane, BACK.add(2.1, 0, 0)) || crosses(lane, BACK.add(0, 2.1, 0)),
                "No way out of the warned lane");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void incompleteExpiredAndOtherSwimmerExitsAreIgnored(GameTestHelper test) {
        var partial = firstPass(true);
        var expired = firstPass(false);
        var changed = firstPass(false);
        test.assertTrue(partial.lead(BACK, 1, reacquire(partial, 1, 392)).lengthSqr() == 0
                && expired.lead(BACK, 1, reacquire(expired, 1, 600)).lengthSqr() == 0
                && changed.lead(BACK, 2, reacquire(changed, 2, 392)).lengthSqr() == 0
                && changed.lead(BACK, 1, reacquire(changed, 1, 420)).lengthSqr() == 0,
                "Unseen, stale or inherited exit");
        test.succeed();
    }
}

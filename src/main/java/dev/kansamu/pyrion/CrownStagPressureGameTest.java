package dev.kansamu.pyrion;

import dev.kansamu.boss.CombatRead;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.StagMove.*;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CrownStagPressureGameTest {
    private static final CombatRead.Habit STILL = new CombatRead.Habit(0, 0, 0, 0);

    @GameTest(template = "kiln_test")
    public static void stagCircleOrHold(GameTestHelper test) {
        var circle = new Pressure();
        var still = new Pressure();
        var read = new CombatRead();
        var fixed = new CombatRead();
        for (int t = 0; t <= 20; t++) {
            double a = .085 * t;
            circle.observe(1, t, 3, read.observeTarget(t, 0, 0, 3*Math.sin(a), 3*Math.cos(a), false, false));
            still.observe(1, t, 3, fixed.observeTarget(t, .1*t, 0, 0, 3, false, false));
        }
        var response = circle.choose(1, 20, false, 3, SWEEP, IDLE);
        test.assertTrue(response != null && response.move() == STAMP && response.strategy().equals("stag-flank")
                && still.choose(1, 20, false, 3, SWEEP, IDLE) == null, "Mistook own movement for an orbit");
        test.assertTrue(circle.choose(1, 20, true, 3, SWEEP, IDLE).move() == ECHO, "Lost evolved stomp");
        for (var protectedMove : new StagMove[]{BLOOM, SOW, TIDE, RENEW, REND, STAGGER, EVOLVE}) {
            test.assertTrue(circle.choose(1, 20, true, 3, protectedMove, IDLE) == null, "Replaced " + protectedMove);
        }
        circle.observe(2, 21, 3, STILL);
        test.assertTrue(circle.choose(2, 21, false, 3, SWEEP, IDLE) == null, "Inherited another player's orbit");
        test.succeed();
    }

    private static Pressure circuit(double radius, double rate) {
        var pressure = new Pressure();
        var read = new CombatRead();
        for (int t = 0; t <= 36; t++) {
            double a = rate * (t - 36);
            pressure.observe(1, t, radius, read.observeTarget(t, 0, 0,
                    radius * Math.sin(a), radius * Math.cos(a), false, false));
        }
        return pressure;
    }

    // Replay the real lock and swept-antler geometry. The player can reverse once the feet plant.
    private static boolean catchesRunner(float lead, double rate, boolean reverse) {
        float facing = lead;
        int lock = SWEEP.impact - 8;
        for (int age = 1; age < SWEEP.impact + 4; age++) {
            double angle = rate * (reverse && age > lock ? 2 * lock - age : age);
            facing = SWEEP.steer(age, facing, (float)angle + lead);
            if (age >= SWEEP.impact && SWEEP.connects(SWEEP.cues(age).getFirst(), age,
                    2.3 * Math.sin(angle), 2.3 * Math.cos(angle), 0, facing)) return true;
        }
        return false;
    }

    @GameTest(template = "kiln_test")
    public static void stagInterceptsCommittedOrbit(GameTestHelper test) {
        for (int side : new int[]{-1, 1}) {
            double rate = side * .12;
            var pressure = circuit(2.3, rate);
            var cut = pressure.choose(1, 36, false, 2.3, SWEEP, STAMP);
            test.assertTrue(cut != null && cut.move() == SWEEP && cut.strategy().equals("stag-orbit")
                    && cut.lead() * side > 0 && Math.abs(cut.lead()) <= .92f, "Bad sweep lead");
            test.assertTrue(!catchesRunner(0, rate, false) && catchesRunner(cut.lead(), rate, false)
                    && !catchesRunner(cut.lead(), rate, true), "Orbit lead missed or tracked a reversal");
            test.assertTrue(SWEEP.steer(SWEEP.impact - 8, cut.lead(), -cut.lead()) == cut.lead(),
                    "Sweeping after lock");
            var wide = circuit(6, side * .045);
            test.assertTrue(wide.choose(1, 36, false, 6, HEAVY, SWEEP).move() == CHARGE
                    && wide.choose(1, 36, true, 6, HEAVY, SWEEP).move() == FORK,
                    "Ignored a circuit outside antler reach");
            pressure.observe(1, 37, 2.3, new CombatRead.Habit(0, -.8 * side, 0, 0, -.25 * side));
            var reversed = pressure.choose(1, 37, false, 2.3, SWEEP, STAMP);
            test.assertTrue(reversed == null || reversed.lead() == 0, "Reused a reversed lead");
            wide.observe(2, 37, 6, STILL);
            test.assertTrue(wide.choose(2, 37, false, 6, HEAVY, SWEEP) == null, "Shared a circuit");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void stagPinsPlantedMeleeWithWarnedLanding(GameTestHelper test) {
        var pressure = new Pressure();
        for (int t = 0; t <= 25; t++) {
            pressure.observe(1, t, 3, STILL);
            if (t == 6) pressure.melee(1, t);
        }
        test.assertTrue(pressure.choose(1, 25, false, 3, SWEEP, IDLE) == null, "One hit drew a leap");
        pressure.melee(1, 25);
        var pin = pressure.choose(1, 25, false, 3, SWEEP, IDLE);
        test.assertTrue(pin != null && pin.move() == BOUND && pin.strategy().equals("stag-pin")
                && pin.lead() == 0, "Planted attacks got a lone sweep");
        var landing = BOUND.cues(BOUND.secondHit()).getFirst();
        test.assertTrue(landing.impact() - landing.warning() == 19 && BOUND.steer(28, 0, 1) == 0
                && BOUND.connects(landing, landing.impact(), 0, -.65, 0, 0)
                && !BOUND.connects(landing, landing.impact(), 0, -.65, 1, 0), "No fair jump over landing");
        for (var move : new StagMove[]{BLOOM, SOW, TIDE, ECHO, RENEW, REND, STAGGER, EVOLVE}) {
            test.assertTrue(pressure.choose(1, 25, true, 3, move, SWEEP) == null, "Pin displaced " + move);
        }
        pressure.observe(1, 27, 3, STILL);
        test.assertTrue(pressure.choose(1, 27, false, 3, SWEEP, IDLE) == null, "Pinned through lost sight");

        var cooldown = new Pressure();
        cooldown.committed(25, pin);
        cooldown.committed(94, null);
        for (int t = 95; t <= 125; t++) {
            cooldown.observe(2, t, 3, STILL);
            if (t == 101 || t == 117) cooldown.melee(2, t);
            if (t == 124) test.assertTrue(cooldown.choose(2, t, false, 3, HEAVY, STAMP) == null,
                    "Target switch bypassed the response cooldown");
        }
        var next = cooldown.choose(2, 125, false, 3, HEAVY, STAMP);
        test.assertTrue(next != null && next.move() == BOUND, "Fresh pressure did not return at 100 ticks");
        test.succeed();
    }

    private static Pressure guardedSwings(boolean secondBlock, boolean secondHit) {
        var pressure = new Pressure();
        var read = new CombatRead();
        for (int t = 0; t <= 24; t++) {
            boolean guard = t >= 2 && t <= 7 || secondBlock && t >= 14 && t <= 19;
            pressure.observe(1, t, 3, read.observeTarget(t, 0, 0, 0, 3, guard, false));
            if (t == 9 || secondHit && t == 21) pressure.melee(1, t);
        }
        return pressure;
    }

    @GameTest(template = "kiln_test")
    public static void stagReadsTwoGuardedSwings(GameTestHelper test) {
        var pressure = guardedSwings(true, true);
        var response = pressure.choose(1, 24, false, 3, HEAVY, STAMP);
        test.assertTrue(response != null && response.move() == BOUND && response.strategy().equals("stag-guard")
                && response.lead() == 0, "Repeated guard and melee got a blockable sweep");
        var once = guardedSwings(false, true).choose(1, 24, false, 3, HEAVY, STAMP);
        test.assertTrue(once != null && once.strategy().equals("stag-pin")
                && guardedSwings(true, false).choose(1, 24, false, 3, HEAVY, STAMP) == null,
                "One guarded strike counted twice");
        for (var move : new StagMove[]{BLOOM, SOW, TIDE, ECHO, EVOLVE, RENEW, REND, STAGGER}) {
            test.assertTrue(pressure.choose(1, 24, true, 3, move, STAMP) == null, "Guard displaced " + move);
        }
        pressure.observe(2, 25, 3, STILL);
        test.assertTrue(pressure.choose(2, 25, false, 3, HEAVY, STAMP) == null, "Inherited guarded hits");
        var stale = guardedSwings(true, true);
        for (int t = 25; t <= 50; t++) stale.observe(1, t, 3, STILL);
        test.assertTrue(stale.choose(1, 50, false, 3, HEAVY, STAMP) == null, "Guard read never expired");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void stagReadsSlowShieldCircuits(GameTestHelper test) {
        for (int side : new int[]{-1, 1}) {
            var pressure = new Pressure();
            var read = new CombatRead();
            for (int t = 0; t <= 60; t++) {
                double a = side * .016 * t;
                pressure.observe(1, t, 3, read.observeTarget(t, 0, 0, 3*Math.sin(a), 3*Math.cos(a), true, false));
                if (t == 30) test.assertTrue(pressure.choose(1, t, false, 3, HEAVY, IDLE) == null,
                        "Short shield sidestep drew a leap");
            }
            var cut = pressure.choose(1, 60, false, 3, HEAVY, IDLE);
            test.assertTrue(cut != null && cut.move() == BOUND && cut.strategy().equals("stag-wheel"),
                    "Slow one-sided circle bypassed the close response");
            float facing = cut.lead();
            boolean caught = false;
            for (int age = 1; age < BOUND.secondHit() + 7; age++) {
                double bearing = side * .016 * age;
                facing = BOUND.steer(age, facing, (float)bearing + cut.lead());
                if (age < BOUND.secondHit()) continue;
                var wave = BOUND.cues(age).getFirst();
                double x = 3 * Math.sin(bearing) - BOUND.travel(age) * Math.sin(facing);
                double z = 3 * Math.cos(bearing) - BOUND.travel(age) * Math.cos(facing);
                caught |= BOUND.connects(wave, age, x, z, 0, facing);
                test.assertTrue(!BOUND.connects(wave, age, x, z, 1, facing), "Jump failed on slow circuit");
            }
            test.assertTrue(caught, "Landing never crossed the shield circuit");
            pressure.observe(1, 61, 3, new CombatRead.Habit(0, -.2 * side, 0, 0, -.05 * side));
            test.assertTrue(pressure.choose(1, 61, false, 3, HEAVY, IDLE) == null, "Ignored reversed circle");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void stagLandingStaysOnMarkedGround(GameTestHelper test) {
        var first = BOUND.cues(BOUND.impact).getFirst();
        int hit = BOUND.secondHit();
        var land = BOUND.cues(hit).getFirst();
        test.assertTrue(BossBalance.hit(BOUND, first) == BossBalance.Hit.NORMAL
                && BossBalance.hit(BOUND, land) == BossBalance.Hit.UNBLOCKABLE
                && land.warning() < LAND_LOCK && hit - LAND_LOCK >= 11, "Lost shield or takeoff window");
        float mark = BOUND.travel(LAND_LOCK) + BOUND.landingOffset(LAND_LOCK);
        for (int age = LAND_LOCK; age < land.end(); age++) {
            test.assertTrue(BOUND.steer(age, .4f, -1) == .4f
                    && Math.abs(BOUND.travel(age) + BOUND.landingOffset(age) - mark) < .0001,
                    "Retargeted after takeoff");
            if (age < hit) continue;
            var wave = BOUND.cues(age).getFirst();
            var area = (dev.kansamu.boss.Pattern.Arc)wave.shape();
            double edge = mark + area.outer() - BOUND.travel(age);
            test.assertTrue(BOUND.connects(wave, age, 0, edge - .04, 0, 0)
                    && !BOUND.connects(wave, age, 0, edge + .04, 0, 0)
                    && !BOUND.connects(wave, age, 0, edge - .04, 1, 0),
                    "Sliding hooves moved the wave or removed the jump exit");
        }
        test.succeed();
    }

    private static Pressure exits(int first, int second) {
        var pressure = new Pressure();
        for (int t = 0; t < 16; t++) {
            int side = t < 6 ? first : t < 10 ? 0 : second;
            pressure.observe(7, t, 8, side == 0 ? STILL : new CombatRead.Habit(.9, 0, 0, 0, side * .16));
        }
        return pressure;
    }

    @GameTest(template = "kiln_test")
    public static void stagCutoffRequiresTwoDistinctExits(GameTestHelper test) {
        var running = new Pressure();
        for (int t = 0; t < 16; t++) running.observe(7, t, 8, new CombatRead.Habit(.9, 0, 0, 0, .16));
        test.assertTrue(running.choose(7, 15, true, 8, CHARGE, SWEEP) == null, "One run counted twice");
        for (int side : new int[]{-1, 1}) {
            var repeated = exits(side, side);
            var cut = repeated.choose(7, 15, true, 8, CHARGE, SWEEP);
            test.assertTrue(cut != null && cut.move() == FORK && cut.lead()*side > 0
                    && cut.strategy().equals("stag-cutoff"), "Did not lead the repeated exit");
            test.assertTrue(exits(-side, side).choose(7, 15, true, 8, CHARGE, SWEEP) == null
                    && exits(0, side).choose(7, 15, true, 8, CHARGE, SWEEP) == null,
                    "Predicted from alternating or single exits");
            for (var move : new StagMove[]{FORK, CHARGE}) {
                int lock = move.impact - 8;
                test.assertTrue(move.steer(lock - 1, cut.lead(), 0) != cut.lead()
                        && move.steer(lock, cut.lead(), 0) == cut.lead()
                        && move.steer(move.impact, cut.lead(), 0) == cut.lead(), "Changed lock on " + move);
            }
            repeated.observe(7, 17, 8, STILL);
            test.assertTrue(repeated.choose(7, 17, true, 8, CHARGE, SWEEP) == null, "Remembered through lost sight");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void stagPressureNeedsFreshHitsAndInterveningCast(GameTestHelper test) {
        var pressure = new Pressure();
        for (int t = 0; t <= 12; t++) {
            pressure.observe(1, t, 3, STILL);
            if (t == 0) pressure.melee(1, t);
            pressure.melee(2, t);
        }
        test.assertTrue(pressure.choose(1, 12, false, 3, HEAVY, IDLE) == null, "Shared hit evidence");
        pressure.melee(1, 12);
        var press = pressure.choose(1, 12, false, 3, HEAVY, IDLE);
        test.assertTrue(press != null && press.move() == SWEEP && press.strategy().equals("stag-press"),
                "No pressure on sustained melee");
        pressure.committed(12, press);
        for (int t = 13; t <= 112; t++) {
            pressure.observe(1, t, 3, STILL);
            if (t % 12 == 0) pressure.melee(1, t);
        }
        test.assertTrue(pressure.choose(1, 112, false, 3, HEAVY, IDLE) == null, "Chained two responses");
        pressure.committed(112, null);
        for (int t = 113; t <= 133; t++) {
            pressure.observe(1, t, 3, STILL);
            if (t == 132) test.assertTrue(pressure.choose(1, t, false, 3, HEAVY, IDLE) != null,
                    "Pressure did not return after a normal cast");
        }
        test.assertTrue(pressure.choose(1, 133, false, 3, HEAVY, IDLE) == null, "Reused stale melee hits");
        test.succeed();
    }
}

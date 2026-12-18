package dev.kansamu.pyrion;

import dev.kansamu.boss.Space3;
import dev.kansamu.pyrion.LossaGuardian.Kind;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaGuardGameTest {
    @GameTest(template = "kiln_test")
    public static void inclinedWavesLeaveEscapeRoutes(GameTestHelper test) {
        var toward = new Vec3(3, 4, 0);
        var pull = LossaGuardCombat.undertow(toward, Vec3.ZERO);
        test.assertTrue(pull.dot(toward) > 0 && pull.length() < .1, "Missing gentle three-dimensional current");
        test.assertTrue(LossaGuardCombat.undertow(toward, toward.scale(-.02)).equals(Vec3.ZERO)
                && LossaGuardCombat.undertow(toward.scale(2), Vec3.ZERO).equals(Vec3.ZERO),
                "Current caught a swimmer escaping or outside the shield's reach");

        var first = Space3.forward(37, LossaGuardCombat.wavePitch(9));
        var second = Space3.forward(37, LossaGuardCombat.wavePitch(28));
        var up = first.local(0, 8, 0);
        var down = second.local(0, 8, 0);
        var rising = LossaGuardCombat.waveAt(9, true);
        var falling = LossaGuardCombat.waveAt(28, true);
        test.assertTrue(up.y() > 0 && down.y() < 0 && rising.pulse() != falling.pulse()
                && first.hits(rising, 9, up.x(), up.y(), up.z()) && !first.hits(rising, 9, down.x(), down.y(), down.z())
                && second.hits(falling, 28, down.x(), down.y(), down.z()) && !second.hits(falling, 28, up.x(), up.y(), up.z()),
                "The two shield strikes should threaten opposite inclines");
        test.assertTrue(LossaGuardCombat.waveAt(18, false).hits(18, 24, 0, 0), "Outer ring fell short of the arena edge");
        test.succeed();
    }

    @GameTest(template = "kiln_test", timeoutTicks = 125)
    public static void guardCollectsItsThrownHalberd(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 48, 2));
        var guard = LossaTrials.type(Kind.GUARD).create(level);
        guard.setPos(center.getCenter());
        guard.anchor(center);
        var combat = (LossaGuardCombat)guard.behavior;
        guard.cycle = 1;
        guard.begin(Move.WAVE);
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        diver.setPos(center.getCenter().add(9, 6, 0));
        var target = diver.getBoundingBox().getCenter().subtract(guard.getBoundingBox().getCenter());
        var bearing = target.normalize();
        double distance = target.length() + 1.5;
        long start = level.getGameTime();
        test.onEachTick(() -> {
            int age = (int)(level.getGameTime() - start) - Move.WAVE.ticks;
            guard.engage(level, diver);
            if (age == LossaGuardCombat.LOCK) {
                test.assertTrue(guard.move() == Move.THROW && Math.abs(guard.reach() - distance) < .001,
                        "Second cycle failed to lock the long throw, move=" + guard.move() + " reach=" + guard.reach() + " target=" + distance);
                diver.setPos(center.north(6).getCenter());
            }
            if (age == 33) {
                var blade = bearing.scale((distance + LossaGuardCombat.HELD_TIP) * .5);
                test.assertTrue(combat.halberdHits(blade) && !combat.halberdHits(blade.add(0, 0, 1))
                        && !combat.halberdHits(bearing.scale(2)), "Thrown blade tracked a dodge or damaged its wake");
            }
            if (age == LossaGuardCombat.LAND + 1) {
                test.assertFalse(combat.halberdHits(bearing.scale(distance)), "Stationary blade still deals damage");
            }
            if (guard.move() == Move.PURSUIT) {
                guard.setPos(guard.position().add(guard.getDeltaMovement()));
                float tip = LossaGuardCombat.tip(Move.PURSUIT, guard.elapsed(0) + 1, guard.reach());
                var point = guard.position().add(bearing.scale(tip));
                test.assertTrue(point.distanceToSqr(center.getCenter().add(bearing.scale(distance))) < .001,
                        "Pursuit dragged the suspended halberd or changed bearing");
            }
            if (age == Move.THROW.ticks + Move.PURSUIT.ticks) {
                var landing = center.getCenter().add(bearing.scale(distance - LossaGuardCombat.HELD_TIP));
                test.assertTrue(guard.move() == Move.RECOVER && guard.position().distanceToSqr(landing) < .001,
                        "Guard missed the catch or skipped the counterattack window");
                test.succeed();
            }
        });
    }
}

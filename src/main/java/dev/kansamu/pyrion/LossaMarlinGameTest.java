package dev.kansamu.pyrion;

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
public final class LossaMarlinGameTest {
    @GameTest(template = "kiln_test")
    public static void billAndBreach(GameTestHelper test) {
        var up = new Vec3(0, 1, 0);
        var rise = up.scale(1.32);
        test.assertTrue(LossaMarlin.hits(up.scale(4), rise, up)
                && LossaMarlin.hits(up.scale(-1.2), rise, up), "Gap in the rising thrust");
        test.assertFalse(LossaMarlin.hits(new Vec3(1.2, 3, 0), rise, up)
                || LossaMarlin.hits(up.scale(-3), rise, up), "Hit outside the swept bill and body");
        var arc = new LossaMarlin.Breach(new Vec3(0, Lossa.SEA - 18, 0), new Vec3(.25, 1.2, 0), 15);
        test.assertTrue(arc.point(15).y == Lossa.SEA && arc.point(24).y > Lossa.SEA + 4
                && arc.point(33).y == Lossa.SEA, "Breach missed the waterline or apex");
        test.assertTrue(arc.point(Move.BREACH.ticks).y == Lossa.SEA - 5, "Recovery began in the air");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void diveLocksAndReefStuns(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 2, 2));
        var marlin = LossaTrials.type(Kind.MARLIN).create(world);
        marlin.setPos(center.getCenter());
        marlin.anchor(center);
        var action = new LossaMarlin(marlin);
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        diver.setPos(center.getCenter().add(2, 0, 0));
        marlin.cycle = 1;
        test.assertTrue(action.nextMove() == Move.DIVE, "Missing alternate dive");
        marlin.begin(Move.DIVE);
        action.engage(world, diver, 0, new Vec3(2, 0, 0));
        test.assertTrue(marlin.getDeltaMovement().y < 0, "Dive did not get under the diver");
        action.engage(world, diver, 24, new Vec3(1, 7, 0));
        var bearing = marlin.heading;
        action.engage(world, diver, 34, new Vec3(0, 3, -4));
        test.assertTrue(bearing.y > .9 && marlin.heading.equals(bearing), "Rise tracked a late dodge");
        marlin.begin(Move.DASH);
        action.afterMove(world, marlin.getBoundingBox().getCenter(), true);
        test.assertTrue(marlin.move() == Move.STUN, "Reef failed to break the thrust");
        action.engage(world, diver, 1, Vec3.ZERO);
        test.assertTrue(marlin.getDeltaMovement().dot(bearing) < 0, "No recoil after collision");
        action.engage(world, diver, 9, Vec3.ZERO);
        test.assertTrue(marlin.getDeltaMovement().lengthSqr() < .00001, "Recoil cut into the stagger window");
        test.succeed();
    }
}

package dev.kansamu.pyrion;

import dev.kansamu.pyrion.LossaGuardian.Move;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaGuardPressureGameTest {
    private static final Vec3 CLOSE = new Vec3(0, 0, 2);

    private static LossaGuardian guard(GameTestHelper test) {
        var boss = LossaTrials.type(LossaGuardian.Kind.GUARD).create(test.getLevel());
        var center = test.absolutePos(new BlockPos(2, 8, 2));
        boss.setPos(center.getCenter());
        boss.anchor(center);
        boss.setYRot(0);
        test.assertTrue(boss.behavior.nextMove() == Move.SHELL, "Skipped opening shield");
        boss.begin(Move.SHELL);
        return boss;
    }

    private static Move read(GameTestHelper test, LossaGuardian boss, Player diver, int ticks, IntFunction<Vec3> path) {
        for (int i = 0; i < ticks; i++) boss.behavior.engage(test.getLevel(), diver, i, path.apply(i));
        return boss.behavior.nextMove();
    }

    @GameTest(template = "kiln_test")
    public static void guardDistinguishesSwimmingFromHolding(GameTestHelper test) {
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        var spot = new Vec3(0, 0, 3.6);
        test.assertTrue(read(test, guard(test), diver, 12, i -> spot.add((i - 11) * .11, 0, 0)) == Move.WAVE,
                "Crossing a spot counted as camping");
        test.assertTrue(read(test, guard(test), diver, 11, i -> spot) == Move.WAVE, "Premature station read");
        test.assertTrue(read(test, guard(test), diver, 12, i -> spot) == Move.CLEAVE, "Ignored camping");
        test.assertTrue(read(test, guard(test), diver, 10, i -> CLOSE) == Move.RIPOSTE, "Ignored hugging");
        test.assertTrue(read(test, guard(test), diver, 6, i -> spot.add(0, i * .1, 0)) == Move.UPPERCUT, "Ignored rise");
        test.assertTrue(read(test, guard(test), diver, 6, i -> spot.add(0, -i * .1, 0)) == Move.CLEAVE, "Ignored dive");
        test.assertTrue(read(test, guard(test), diver, 8, i -> new Vec3(0, 0, 6 + i * .15)) == Move.THROW,
                "Ignored sustained range");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void guardForgetsSwappedTargetsBeforeCommit(GameTestHelper test) {
        var first = test.makeMockPlayer(GameType.SURVIVAL);
        var second = test.makeMockPlayer(GameType.SURVIVAL);
        var boss = guard(test);
        test.assertTrue(read(test, boss, first, 9, i -> CLOSE) == Move.WAVE, "Early close counter");
        test.assertTrue(read(test, boss, second, 1, i -> CLOSE) == Move.WAVE, "Inherited close ticks");
        test.assertTrue(read(test, boss, second, 9, i -> CLOSE) == Move.RIPOSTE, "Lost fresh read");
        test.assertTrue(boss.behavior.nextMove(first) == Move.WAVE, "Transferred counter at cast");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void guardCommitsToOneDepthAgainstEitherOrbit(GameTestHelper test) {
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        var other = test.makeMockPlayer(GameType.SURVIVAL);
        int lock = LossaGuardCombat.TIDE_LOCK;
        for (int sign : new int[]{-1, 1}) {
            var boss = guard(test);
            var combat = (LossaGuardCombat) boss.behavior;
            var spot = CLOSE.add(0, -.75, 0);
            read(test, boss, diver, lock, i -> spot.yRot(i * sign * .05f));
            test.assertTrue(!combat.levelWave(), "Early depth lock");
            combat.engage(test.getLevel(), diver, lock, spot.yRot(lock * sign * .05f));
            test.assertTrue(combat.levelWave(), "Missed steady orbit");
            for (int i = lock + 1; i < Move.SHELL.ticks; i++)
                combat.engage(test.getLevel(), other, i, CLOSE.add(0, 1, 0));
            test.assertTrue(combat.nextMove(other) == Move.WAVE, "Redirected after the warning");
            boss.begin(Move.WAVE);
            var ring = LossaGuardCombat.waveAt(1, false);
            test.assertTrue(combat.levelHits(ring, 1, spot.yRot(sign * 2f))
                    && !combat.levelHits(ring, 1, spot.add(0, 1.25, 0))
                    && !combat.levelHits(ring, 1, spot.add(0, -1.25, 0))
                    && !combat.levelHits(ring, 1, spot.scale(2).add(0, .75, 0)), "Wrong ring or escape depth");
            test.assertTrue(combat.nextMove() == Move.RECOVER, "Chained opening pressure");
            boss.cycle = 1;
            boss.begin(Move.PRESS);
            combat.engage(test.getLevel(), diver, 0, CLOSE);
            test.assertTrue(!combat.levelWave() && combat.nextMove(diver) == Move.TIDECALL, "Delayed core");
        }
        var turn = guard(test);
        read(test, turn, diver, lock + 1, i -> CLOSE.yRot(Math.abs(i - lock + 3) * .05f));
        test.assertTrue(turn.behavior.nextMove(diver) == Move.RIPOSTE, "Ignored reversal before lock");
        var swap = guard(test);
        read(test, swap, diver, lock, i -> CLOSE.yRot(i * .05f));
        swap.behavior.engage(test.getLevel(), other, lock, CLOSE.yRot(lock * .05f));
        test.assertTrue(!((LossaGuardCombat) swap.behavior).levelWave(), "Inherited another diver's orbit");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void guardLeavesRoomBeforeTheRing(GameTestHelper test) {
        var boss = guard(test);
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        boss.behavior.engage(test.getLevel(), diver, 0, CLOSE);
        test.assertTrue(boss.getDeltaMovement().z < 0 && LossaGuardCombat.undertow(CLOSE, Vec3.ZERO).equals(Vec3.ZERO),
                "Shield closed over a nearby diver");
        boss.behavior.engage(test.getLevel(), diver, LossaGuardCombat.TIDE_LOCK, CLOSE);
        test.assertTrue(boss.getDeltaMovement().equals(Vec3.ZERO), "Shield moved at lock");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void guardReadsSustainedBlocksOnly(GameTestHelper test) {
        int lock = LossaGuardCombat.TIDE_LOCK;
        for (int held : new int[]{8, 9}) {
            var diver = test.makeMockPlayer(GameType.SURVIVAL);
            var boss = guard(test);
            int start = lock + 1 - held;
            read(test, boss, diver, start, i -> CLOSE);
            var shield = new ItemStack(Items.SHIELD);
            diver.setItemInHand(InteractionHand.OFF_HAND, shield);
            shield.use(test.getLevel(), diver, InteractionHand.OFF_HAND);
            for (int i = 0; i < 6; i++) diver.tick();
            test.assertTrue(diver.isBlocking(), "Shield never became active");
            for (int i = start; i <= lock; i++) boss.behavior.engage(test.getLevel(), diver, i, CLOSE);
            test.assertTrue(boss.behavior.nextMove(diver) == (held == 9 ? Move.WAVE : Move.RIPOSTE),
                    "Failed to distinguish a sustained shield from a short block");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void guardWarnsAgainWhenADiverSettlesBelowTheFirstRing(GameTestHelper test) {
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        var other = test.makeMockPlayer(GameType.SURVIVAL);
        var boss = guard(test);
        var combat = (LossaGuardCombat) boss.behavior;
        boss.setHealth(boss.getMaxHealth() / 2);
        boss.cycle = 1;
        boss.begin(Move.TIDECALL);
        boss.cycle++;
        boss.begin(Move.PRESS);
        read(test, boss, diver, Move.PRESS.ticks, i -> CLOSE);
        boss.begin(combat.nextMove(diver));
        test.assertTrue(boss.move() == Move.SHELL && !combat.levelWave(), "Skipped the shield tell after a break");
        read(test, boss, diver, Move.SHELL.ticks, i -> CLOSE);
        test.assertTrue(combat.levelWave() && combat.nextMove(diver) == Move.WAVE, "Lost close pressure during windup");
        boss.begin(Move.WAVE);
        int second = LossaGuardian.RING_TICKS;
        int lock = LossaGuardCombat.SECOND_LOCK;
        var below = CLOSE.add(0, -3, 0);
        for (int i = 0; i < lock; i++) combat.engage(test.getLevel(), diver, i, CLOSE);
        test.assertTrue(second - lock >= 15 && boss.bladePoint(3).x == 1, "Early or short return warning");
        combat.engage(test.getLevel(), diver, lock, below);
        combat.engage(test.getLevel(), other, lock + 1, CLOSE);
        var first = LossaGuardCombat.waveAt(lock, true);
        var outer = new Vec3(0, 0, 4);
        test.assertTrue(combat.levelHits(first, lock, outer) && !combat.levelHits(first, lock, outer.add(0, -3, 0)),
                "Return tell moved the outgoing ring");
        int hit = second + 1;
        var ring = LossaGuardCombat.waveAt(hit, true);
        test.assertTrue(boss.bladePoint(3).x == 2 && combat.levelHits(ring, hit, below)
                && !combat.levelHits(ring, hit, below.add(0, 1.25, 0))
                && !combat.levelHits(ring, hit, below.add(0, -1.25, 0))
                && !combat.levelHits(ring, hit, below.add(0, 0, 3)), "Return tracked a dodge or hit outside its ring");
        test.assertTrue(combat.nextMove(other) == Move.RESET, "Chained a thrust after the counter");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void guardChecksShieldAndOrbitBeforeLeavingPress(GameTestHelper test) {
        for (int mode = 0; mode < 3; mode++) {
            var diver = test.makeMockPlayer(GameType.SURVIVAL);
            var boss = guard(test);
            boss.cycle = 1;
            boss.begin(Move.TIDECALL);
            boss.begin(Move.PRESS);
            if (mode == 1) {
                var shield = new ItemStack(Items.SHIELD);
                diver.setItemInHand(InteractionHand.OFF_HAND, shield);
                shield.use(test.getLevel(), diver, InteractionHand.OFF_HAND);
                for (int i = 0; i < 6; i++) diver.tick();
            }
            var spot = new Vec3(0, 0, 3.2);
            boolean orbit = mode == 2;
            read(test, boss, diver, Move.PRESS.ticks, i -> orbit ? spot.yRot(i * .05f) : spot.add(0, 0, i * .08));
            var move = boss.behavior.nextMove(diver);
            test.assertTrue(move == (mode == 0 ? Move.SWEEP : Move.SHELL), "Incorrect approach response " + mode);
            if (move == Move.SHELL) {
                boss.begin(move);
                var other = test.makeMockPlayer(GameType.SURVIVAL);
                read(test, boss, other, LossaGuardCombat.TIDE_LOCK + 1, i -> spot);
                test.assertTrue(!((LossaGuardCombat) boss.behavior).levelWave(), "Transferred pressure to a new target");
            }
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void guardLocksOnceAndYieldsToBothTides(GameTestHelper test) {
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        var boss = guard(test);
        var combat = boss.behavior;
        read(test, boss, diver, 10, i -> CLOSE);
        boss.begin(combat.nextMove(diver));
        test.assertTrue(boss.move() == Move.RIPOSTE, "Missing committed riposte");
        combat.engage(test.getLevel(), diver, 0, CLOSE);
        combat.engage(test.getLevel(), diver, 3, CLOSE);
        var locked = boss.heading;
        combat.engage(test.getLevel(), diver, 4, new Vec3(2, 0, 0));
        test.assertTrue(boss.heading.equals(locked) && combat.nextMove() == Move.RECOVER, "Redirected or chained");
        boss.cycle = 1;
        boss.begin(Move.PRESS);
        test.assertTrue(read(test, boss, diver, 15, i -> CLOSE) == Move.TIDECALL, "Delayed first tide");
        boss.begin(Move.TIDECALL);
        combat.engage(test.getLevel(), diver, 0, CLOSE);
        boss.begin(Move.PRESS);
        test.assertTrue(read(test, boss, diver, 15, i -> CLOSE) == Move.SWEEP, "Counter on consecutive cycles");
        boss.begin(Move.BROKEN);
        test.assertTrue(combat.nextMove() == Move.PRESS, "Changed opening exit");
        boss.cycle = 3;
        boss.begin(Move.PRESS);
        test.assertTrue(read(test, boss, diver, 15, i -> CLOSE) == Move.TIDECALL, "Delayed repeat tide");
        boss.begin(Move.RUPTURE);
        test.assertTrue(combat.nextMove() == Move.TIDECALL, "Skipped fracture tide");
        test.succeed();
    }
}

package dev.kansamu.pyrion;

import dev.kansamu.pyrion.LossaGuardian.Kind;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaEelChargeGameTest {
    private static LossaGuardian guardian(GameTestHelper test) {
        var at = test.absolutePos(new BlockPos(2, 5, 2));
        var boss = LossaTrials.type(Kind.EEL).create(test.getLevel());
        boss.setPos(at.getCenter());
        boss.anchor(at);
        ((LossaEel)boss.behavior).updateSpine();
        return boss;
    }

    private static Player swimmer(GameTestHelper test, LossaGuardian boss) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(boss.position().add(1, 0, 0));
        test.getLevel().setBlockAndUpdate(player.blockPosition(), Blocks.WATER.defaultBlockState());
        test.getLevel().setBlockAndUpdate(player.blockPosition().above(), Blocks.WATER.defaultBlockState());
        player.baseTick();
        return player;
    }

    private static void enter(LossaGuardian boss, Player player, Move move) {
        boss.begin(move);
        boss.behavior.engage((net.minecraft.server.level.ServerLevel)boss.level(), player, 0, Vec3.ZERO);
    }

    @GameTest(template = "kiln_test")
    public static void accessiblePlateAndRodLockTogether(GameTestHelper test) {
        var boss = guardian(test);
        var eel = (LossaEel)boss.behavior;
        var player = swimmer(test, boss);
        var eye = player.getEyePosition();
        for (int i : new int[]{2, 6, 10, 14}) {
            var link = eel.links[i];
            link.setPos(eye.add(i - 2, -link.getBbHeight() * .5, 0));
        }
        var rod = eye.add(12, 0, 0);
        boss.setHealth(boss.getMaxHealth() * .55f);
        boss.begin(Move.CHARGE);
        int near = eel.approachNode(player);
        boss.electrodes(eel.circuit(rod, near));
        test.assertTrue(near == 2 && Integer.bitCount(boss.electrodes()) == 2
                && eel.activeNode(2) && eel.activeNode(14) && !eel.activeNode(10),
                "A distant rod stole both sockets");
        test.assertTrue(Integer.bitCount(eel.circuit(rod, 14)) == 2 && eel.circuit(Vec3.ZERO, near) == -1,
                "Shared nearest socket or absent rod removed a counter");
        player.setPos(player.position().add(8, 0, 0));
        eel.engage(test.getLevel(), player, 8, Vec3.ZERO);
        test.assertTrue(eel.activeNode(2) && !eel.activeNode(10), "Retargeted during the reaction delay");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void missesExtendOnlyTheNextTellForThisSwimmer(GameTestHelper test) {
        var boss = guardian(test);
        var player = swimmer(test, boss);
        for (int extra : new int[]{0, 12, 24, 24}) {
            enter(boss, player, Move.CHARGE);
            test.assertTrue(boss.elapsed(8) == 8 && boss.elapsed(34 + extra) == 34
                    && boss.elapsed(59 + extra) == 59 && boss.elapsed(60 + extra) == 60,
                    "Incorrect reaction or escape window at extension " + extra);
            enter(boss, player, Move.SHOCK);
        }
        var other = swimmer(test, boss);
        enter(boss, other, Move.CHARGE);
        test.assertTrue(boss.elapsed(60) == 60, "Another swimmer inherited the retry");
        enter(boss, other, Move.SHOCK);
        enter(boss, other, Move.CHARGE);
        test.assertTrue(boss.elapsed(60) < 60, "Missing retry");
        ((LossaEel)boss.behavior).ground();
        enter(boss, other, Move.CHARGE);
        test.assertTrue(boss.elapsed(60) == 60, "Grounding left a retry active");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void dischargeClosesRadialExitButLeavesDepthOpen(GameTestHelper test) {
        var boss = guardian(test);
        var eel = (LossaEel)boss.behavior;
        var player = swimmer(test, boss);
        var head = boss.getBoundingBox().getCenter();
        enter(boss, player, Move.CHARGE);
        boss.bladePoint(3, head.add(0, 0, 12));
        for (int i : new int[]{2, 6, 10, 14}) eel.links[i].setPos(head.add(-i, 0, 0));
        var radial = new Vec3(8, 0, 0);
        int lock = Move.CHARGE.ticks - LossaEel.FORK_WARNING;
        eel.engage(test.getLevel(), player, lock - 1, radial);
        test.assertTrue(eel.fork() == null && !eel.inDischarge(radial), "Early fork");
        eel.engage(test.getLevel(), player, lock, radial);
        var frozen = eel.fork();
        test.assertTrue(frozen != null && frozen.end().distanceToSqr(new Vec3(14, 0, 0)) < 1e-6,
                "No radial tell at 26 ticks");
        eel.engage(test.getLevel(), player, lock + 1, new Vec3(0, 8, 0));
        enter(boss, player, Move.SHOCK);
        test.assertTrue(frozen.equals(eel.fork()) && eel.inDischarge(radial)
                && eel.inDischarge(radial.add(0, 1.84, 0)), "Charge followed the exit or missed its edge");
        test.assertFalse(eel.inDischarge(radial.add(0, 1.86, 0)) || eel.inDischarge(new Vec3(14.01, 0, 0))
                || eel.inDischarge(radial.add(0, 0, -2)), "No escape above, beside or past the fork");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void rodLocksOneReturnBranchOutsideTheHead(GameTestHelper test) {
        var boss = guardian(test);
        var eel = (LossaEel)boss.behavior;
        var player = swimmer(test, boss);
        var rod = new Vec3(8, 0, -10);
        var exit = new Vec3(8, 0, 0);
        boss.bladePoint(3, boss.getBoundingBox().getCenter().add(rod));
        boss.begin(Move.REBOUND);
        eel.engage(test.getLevel(), player, 0, exit);
        var fork = eel.fork();
        test.assertTrue(fork != null && fork.start().distanceToSqr(rod) < .001 && !LossaEel.inRebound(exit)
                && eel.inReturnField(exit), "Rod missed a stationary swimmer outside the head");
        eel.engage(test.getLevel(), player, 19, exit.add(0, 3, 0));
        test.assertTrue(fork.equals(eel.fork()) && !LossaEel.REBOUND.live(19) && LossaEel.REBOUND.live(20)
                && !LossaEel.REBOUND.live(26), "Retargeted during the tell or changed the hit window");
        test.assertTrue(eel.inReturnField(exit.add(0, 1.69, 0)) && !eel.inReturnField(exit.add(0, 1.71, 0))
                && !eel.inReturnField(exit.add(2, 0, 0)) && !eel.inReturnField(exit.add(0, 0, 5.01)),
                "Return rails and escape routes disagree");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void groundingCancelsForkAndLegacyArenaStaysClear(GameTestHelper test) {
        var boss = guardian(test);
        var eel = (LossaEel)boss.behavior;
        var player = swimmer(test, boss);
        int lock = Move.CHARGE.ticks - LossaEel.FORK_WARNING;
        var aim = new Vec3(5, 0, 0);
        enter(boss, player, Move.CHARGE);
        eel.engage(test.getLevel(), player, lock, aim);
        test.assertTrue(eel.fork() == null, "Phantom branch without a rod");
        enter(boss, player, Move.CHARGE);
        boss.bladePoint(3, boss.getBoundingBox().getCenter().add(0, 0, 10));
        eel.engage(test.getLevel(), player, lock, aim);
        test.assertTrue(eel.fork() != null && eel.links[2].hurt(test.getLevel().damageSources().playerAttack(player), 6)
                && boss.move() == Move.RECOVER && eel.fork() == null && boss.bladePoint(5).equals(Vec3.ZERO),
                "Successful grounding left a discharge armed");
        test.succeed();
    }

    @GameTest(template = "kiln_test", timeoutTicks = 105)
    public static void lastRetryTickStillNeedsASecondDirectCounter(GameTestHelper test) {
        var boss = guardian(test);
        var eel = (LossaEel)boss.behavior;
        var player = swimmer(test, boss);
        var hit = test.getLevel().damageSources().playerAttack(player);
        boss.setHealth(boss.getMaxHealth() * .55f);
        enter(boss, player, Move.CHARGE);
        test.assertTrue(eel.links[2].hurt(hit, 6) && eel.grounded && !eel.carapaceBroken,
                "First counter skipped the second circuit");
        boss.setHealth(boss.getMaxHealth() * .22f);
        for (int i = 0; i < 2; i++) {
            enter(boss, player, Move.CHARGE);
            enter(boss, player, Move.SHOCK);
        }
        enter(boss, player, Move.CHARGE);
        boss.electrodes((1 << 6) | (1 << 14));
        long start = test.getLevel().getGameTime();
        test.onEachTick(() -> {
            long age = test.getLevel().getGameTime() - start;
            if (age == 0) return;
            boss.engage(test.getLevel(), player);
            test.assertTrue(boss.move() == Move.CHARGE && boss.getHealth() == 176 && !eel.carapaceBroken,
                    "Retry expired early or bypassed the floor at " + age);
            if (age != 83) return;
            test.assertFalse(boss.hurt(hit, 1000) || eel.links[2].hurt(hit, 1000), "Head or dark plate grounded");
            test.assertTrue(eel.links[6].hurt(hit, 6) && eel.carapaceBroken && boss.move() == Move.RECOVER
                    && boss.getHealth() == 32, "Last tick failed to release the second gate");
            test.succeed();
        });
    }
}

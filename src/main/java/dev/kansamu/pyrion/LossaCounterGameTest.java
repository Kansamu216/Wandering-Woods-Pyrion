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
public final class LossaCounterGameTest {
    private static LossaGuardian guardian(GameTestHelper test, Kind kind) {
        var center = test.absolutePos(new BlockPos(2, 5, 2));
        var boss = LossaTrials.type(kind).create(test.getLevel());
        boss.setPos(center.getCenter());
        boss.anchor(center);
        return boss;
    }

    private static Player swimmer(GameTestHelper test, Vec3 at) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(at.add(0, -player.getBbHeight() * .5, 0));
        test.getLevel().setBlockAndUpdate(player.blockPosition(), Blocks.WATER.defaultBlockState());
        test.getLevel().setBlockAndUpdate(player.blockPosition().above(), Blocks.WATER.defaultBlockState());
        player.baseTick();
        return player;
    }

    @GameTest(template = "kiln_test", timeoutTicks = 195)
    public static void coreCreditsOnlyAcceptedHitsAndPausesBeforeRecoil(GameTestHelper test) {
        var world = test.getLevel();
        var guard = guardian(test, Kind.GUARD);
        var combat = (LossaGuardCombat)guard.behavior;
        var tide = combat.tide;
        guard.begin(Move.TIDECALL);
        var body = guard.getBoundingBox().getCenter();
        var behind = body.add(tide.flow().scale(2));
        var first = swimmer(test, behind);
        var second = swimmer(test, behind);
        var front = swimmer(test, body.subtract(tide.flow().scale(2)));
        var core = tide.parts[0];
        long start = world.getGameTime();
        test.onEachTick(() -> {
            int age = (int)(world.getGameTime() - start);
            guard.engage(world, first);
            tide.positionCore();
            if (age == LossaTide.OPEN) {
                test.assertFalse(core.hurt(world.damageSources().playerAttack(front), 6) || guard.contributed(front),
                        "A frontal strike earned core credit");
                test.assertTrue(core.hurt(world.damageSources().playerAttack(first), 6) && guard.contributed(first),
                        "The first core hit did not count as a contribution");
                test.assertTrue(core.hurt(world.damageSources().playerAttack(second), 6) && !guard.contributed(second)
                        && guard.move() == Move.TIDECALL, "Duplicate contact counted during core cooldown");
            }
            int broken = age - LossaTide.OPEN - 8;
            if (broken == 0) {
                test.assertTrue(core.hurt(world.damageSources().playerAttack(second), 6) && guard.contributed(second)
                        && guard.move() == Move.BROKEN && !core.isPickable(), "Missing break or finisher credit");
                float after = guard.getHealth();
                test.assertTrue(!guard.hurt(world.damageSources().playerAttack(second), 6)
                        && guard.getHealth() == after, "Finishing contact also damaged the body");
            }
            if (broken >= 0 && broken < LossaTide.BREAK_PAUSE) {
                test.assertTrue(guard.getDeltaMovement().lengthSqr() == 0, "Recoil started during the break pause");
            }
            if (broken == LossaTide.BREAK_PAUSE) {
                test.assertTrue(guard.getDeltaMovement().dot(tide.flow()) > 0, "Missing downstream recoil");
            }
            if (broken == Move.BROKEN.ticks) {
                test.assertTrue(guard.move() == Move.PRESS, "Broken guard skipped its recovery");
                test.succeed();
            }
        });
    }

    @GameTest(template = "kiln_test")
    public static void guardMustObserveANewFlankAfterBreak(GameTestHelper test) {
        var guard = guardian(test, Kind.GUARD);
        var combat = (LossaGuardCombat)guard.behavior;
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        guard.cycle = 1;
        guard.setYRot(0);
        var back = new Vec3(0, 0, -2);
        guard.begin(Move.TIDECALL);
        guard.begin(Move.BROKEN);
        for (int i = 0; i < Move.BROKEN.ticks; i++) combat.engage(test.getLevel(), player, i, back);
        guard.begin(Move.PRESS);
        combat.engage(test.getLevel(), player, 0, back);
        test.assertTrue(combat.nextMove() == Move.SWEEP, "Sheltered swimmer inherited a counter");
        for (int i = 1; i <= 4; i++) combat.engage(test.getLevel(), player, i, back);
        test.assertTrue(combat.nextMove() == Move.RIPOSTE, "A fresh flank did not trigger a shield turn");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void anyOneElectrodeBreaksTheSameCharge(GameTestHelper test) {
        for (int index : new int[]{2, 6, 10, 14}) {
            var boss = guardian(test, Kind.EEL);
            var eel = (LossaEel)boss.behavior;
            var diver = swimmer(test, boss.getBoundingBox().getCenter().add(2, 0, 0));
            boss.begin(Move.CHARGE);
            eel.updateSpine();
            test.assertTrue(eel.links[index].hurt(test.getLevel().damageSources().playerAttack(diver), 4),
                    "Charge contact missed at " + index);
            eel.updateSpine();
            test.assertTrue(boss.move() == Move.RECOVER && eel.interrupted() && eel.nextMove() == Move.COIL
                    && boss.getHealth() < boss.getMaxHealth() * .78f && boss.getHealth() > boss.getMaxHealth() * .76f,
                    "Electrode required another hit or scheduled a discharge at " + index);
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void riftGroundingAndFieldEdges(GameTestHelper test) {
        var a = new Vec3(-12, 0, 0);
        var b = new Vec3(12, 0, 0);
        test.assertTrue(LossaRift.crossed(a, b, new Vec3(0, 2.64, 0))
                && !LossaRift.crossed(a, b, new Vec3(0, 2.66, 0)), "Conductor missed a swept collision");
        test.assertTrue(LossaRift.conducts(a, b, new Vec3(0, 1.59, 0))
                && !LossaRift.conducts(a, b, new Vec3(0, 1.61, 0))
                && LossaRift.conducts(a, b, b.add(0, 0, 5.49))
                && !LossaRift.conducts(a, b, b.add(0, 0, 5.51)), "Conductor signal and hit volume diverged");
        var boss = guardian(test, Kind.EEL);
        var eel = (LossaEel)boss.behavior;
        eel.ground();
        eel.ground();
        test.assertTrue(!eel.carapaceBroken, "An early counter skipped the lower circuit");
        boss.setHealth(boss.getMaxHealth() * .55f);
        test.assertTrue(Math.abs(eel.damageLimit() - .33f * boss.getMaxHealth()) < .001, "Final gate absent");
        eel.ground();
        test.assertTrue(eel.carapaceBroken && eel.damageLimit() >= boss.getHealth(), "Second grounding failed");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void circuitLocksOnlyTheTwoLiveElectrodes(GameTestHelper test) {
        var boss = guardian(test, Kind.EEL);
        var eel = (LossaEel)boss.behavior;
        boss.begin(Move.CHARGE);
        var head = boss.getBoundingBox().getCenter();
        eel.updateSpine();
        for (int i : new int[]{2, 6, 10, 14}) {
            var link = eel.links[i];
            link.setPos(head.add(i, -link.getBbHeight() * .5, 0));
        }
        var rod = head.add(7, 0, 0);
        test.assertTrue(eel.circuit(rod) == -1, "First circuit should have four sockets");
        boss.setHealth(boss.getMaxHealth() * .55f);
        boss.electrodes(eel.circuit(rod));
        test.assertTrue(eel.activeNode(6) && eel.activeNode(10) && !eel.activeNode(2) && !eel.activeNode(14),
                "Active plates did not match the rod");
        var player = swimmer(test, head.add(1, 0, 0));
        var strike = test.getLevel().damageSources().playerAttack(player);
        test.assertTrue(!eel.links[2].hurt(strike, 6) && boss.move() == Move.CHARGE, "Dark plate grounded the eel");
        test.assertTrue(eel.links[6].hurt(strike, 6) && eel.grounded && boss.move() == Move.RECOVER,
                "Live plate failed to ground at the floor");
        test.assertTrue(eel.circuit(Vec3.ZERO) == -1, "Legacy arena lost a counter");
        boss.begin(Move.SHOCK);
        boss.bladePoint(3, rod);
        test.assertTrue(eel.nextMove() == Move.REBOUND && !LossaEel.REBOUND.live(19) && LossaEel.REBOUND.live(20)
                && !LossaEel.REBOUND.live(26) && LossaEel.inRebound(new Vec3(0, 7, 0))
                && !LossaEel.inRebound(new Vec3(0, 7.01, 0)), "Rebound diverged from the tell");
        boss.bladePoint(3, Vec3.ZERO);
        test.assertTrue(eel.nextMove() == Move.RECOVER, "Phantom rod triggered a rebound");
        test.succeed();
    }

    @GameTest(template = "kiln_test", timeoutTicks = 205)
    public static void failedChargeDischargesThenLocksTheDive(GameTestHelper test) {
        var world = test.getLevel();
        var boss = guardian(test, Kind.EEL);
        var eel = (LossaEel)boss.behavior;
        var head = boss.getBoundingBox().getCenter();
        var diver = swimmer(test, head.add(2, 0, 0));
        boss.begin(Move.CHARGE);
        eel.updateSpine();
        var anchors = new Vec3[] {boss.linkOffset(2), boss.linkOffset(6), boss.linkOffset(10), boss.linkOffset(14)};
        // Isolate one electrode from the head and the other two volumes.
        var target = eel.links[6];
        target.setPos(head.add(8, -target.getBbHeight() * .5, 0));
        test.assertTrue(eel.inDischarge(new Vec3(8, 3.24, 0)) && !eel.inDischarge(new Vec3(8, 3.26, 0)),
                "Electrode boundary diverged from its warning");
        test.assertTrue(eel.inDischarge(new Vec3(0, 4.74, 0)) && !eel.inDischarge(new Vec3(0, 8, 0)),
                "Head discharge lost its vertical escape");
        long start = world.getGameTime();
        test.onEachTick(() -> {
            int age = (int)(world.getGameTime() - start);
            boss.engage(world, diver);
            eel.updateSpine();
            if (age < Move.CHARGE.ticks + Move.SHOCK.ticks) {
                for (int i = 0; i < anchors.length; i++) {
                    test.assertTrue(boss.linkOffset(2 + 4 * i).distanceToSqr(anchors[i]) < 1e-8,
                            "Counter target moved during charge or discharge");
                }
            }
            if (age < Move.CHARGE.ticks) test.assertTrue(boss.move() == Move.CHARGE, "Discharged before the counter deadline");
            if (age == Move.CHARGE.ticks) test.assertTrue(boss.move() == Move.SHOCK, "Failed charge did not fire");
            int dive = age - Move.CHARGE.ticks - Move.SHOCK.ticks;
            if (dive == 0) {
                test.assertTrue(boss.move() == Move.RECOVER && !eel.interrupted(), "Shock reported a successful counter");
                boss.setHealth(boss.getMaxHealth() * .45f);
                boss.cycle = 1;
                boss.begin(Move.SWIM);
                test.assertTrue(eel.nextMove() == Move.ABYSS, "Wounded eel skipped the dive");
                boss.begin(eel.nextMove());
                eel.engage(world, diver, 0, diver.position().subtract(head));
            }
            if (dive == Move.ABYSS.ticks - 3) {
                test.assertTrue(boss.move() == Move.ABYSS && boss.getDeltaMovement().lengthSqr() == 0,
                        "No pause at depth before ascent");
            }
            int aim = dive - Move.ABYSS.ticks;
            if (aim == 0) {
                test.assertTrue(boss.move() == Move.AIM, "No ascent warning");
                diver.setPos(head.add(9, 3, 0));
            }
            if (aim == LossaEel.LOCK) diver.setPos(head.add(-9, 0, 0));
            if (aim == Move.AIM.ticks) {
                test.assertTrue(boss.move() == Move.DASH && boss.getDeltaMovement().x > 0 && boss.heading.y > 0,
                        "Dive tracked a dodge after lock");
                test.succeed();
            }
        });
    }
}

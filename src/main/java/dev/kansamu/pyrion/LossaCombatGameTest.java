package dev.kansamu.pyrion;

import dev.kansamu.pyrion.LossaGuardian.Kind;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaCombatGameTest {
    private static LossaGuardian guardian(GameTestHelper test, Kind kind, BlockPos center) {
        var boss = LossaTrials.type(kind).create(test.getLevel());
        boss.setPos(center.getCenter());
        boss.anchor(center);
        return boss;
    }

    @GameTest(template = "kiln_test", timeoutTicks = 140)
    public static void diverCanDodgeAndInterrupt(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 2, 2));
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        var source = level.damageSources().playerAttack(diver);
        var marlin = guardian(test, Kind.MARLIN, center);
        var guard = guardian(test, Kind.GUARD, center);
        var eel = guardian(test, Kind.EEL, center);
        for (var woodland : java.util.List.of(CrownStag.attributes(), ForgeGolem.attributes())) {
            for (var boss : java.util.List.of(marlin, guard, eel)) {
                test.assertTrue(boss.getMaxHealth() > woodland.getValue(Attributes.MAX_HEALTH)
                        && boss.getArmorValue() > woodland.getValue(Attributes.ARMOR),
                        boss.kind() + " fell below the woodland tier");
            }
        }
        marlin.setHealth(marlin.getMaxHealth() / 2);
        level.setBlockAndUpdate(center.east(2), Blocks.WATER.defaultBlockState());
        diver.setPos(center.east(2).getBottomCenter());
        diver.baseTick();
        diver.setPos(center.east(marlin.radius() + 1).getCenter());
        test.assertFalse(marlin.hurt(source, 5), "Damage from outside the trial");
        diver.setPos(center.east(2).getBottomCenter());

        long start = level.getGameTime();
        test.onEachTick(() -> {
            int age = (int)(level.getGameTime() - start);
            marlin.engage(level, diver);
            guard.engage(level, diver);
            // Exercise the final turn independently of the depth and travel of the new opening dive.
            if (age == Move.SWIM.ticks) eel.begin(Move.HUNT);
            eel.engage(level, diver);
            switch (age) {
                case 40 -> {
                    test.assertTrue(marlin.move() == Move.AIM && guard.move() == Move.SHELL && eel.move() == Move.HUNT,
                            "Missing distinct opening warnings");
                }
                case 51 -> {
                    guard.setYRot(-90);
                    test.assertTrue(guard.hurt(source, 10) && guard.getHealth() >= guard.getMaxHealth() - 2, "Shield failed to brace");
                    guard.invulnerableTime = 0;
                    float health = guard.getHealth();
                    guard.setYRot(90);
                    test.assertTrue(guard.hurt(source, 10) && guard.getHealth() < health - 6, "Raised shield protected the back");
                    guard.setYRot(-90);
                }
                case 55 -> diver.setPos(center.north(2).getCenter());
                case 68 -> {
                    var attack = marlin.getDeltaMovement();
                    test.assertTrue(marlin.move() == Move.DASH && attack.x > 0 && Math.abs(attack.z) < .01,
                            "Thrust followed a dodge after aim locked");
                    diver.setPos(center.east(2).getBottomCenter());
                }
                case 82, 94 -> {
                    test.assertTrue(marlin.move() == Move.AIM && eel.move() == Move.CHARGE, "Missing follow-up or charge");
                    eel.invulnerableTime = 0;
                    if (age == 82) {
                        test.assertTrue(eel.hurt(source, 5) && eel.move() == Move.CHARGE, "Striking the head interrupted charge");
                    } else {
                        test.assertTrue(((LossaEel)eel.behavior).links[2].hurt(source, 5) && eel.move() == Move.RECOVER,
                                "Electrode counter did not connect");
                    }
                }
                case 115 -> {
                    test.assertTrue(eel.move() == Move.RECOVER, "Interrupted eel still discharged");
                    float health = guard.getHealth();
                    guard.invulnerableTime = 0;
                    test.assertTrue(guard.move() == Move.RECOVER && guard.hurt(source, 10) && guard.getHealth() < health - 10,
                            "Healthy guard did not lower its shield after the wave");
                    test.succeed();
                }
            }
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 210)
    public static void guardLocksShortThrustAfterTwoWaves(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 2, 2));
        var guard = guardian(test, Kind.GUARD, center);
        var combat = (LossaGuardCombat)guard.behavior;
        guard.setHealth(guard.getMaxHealth() / 2);
        // Start in the second phase, as on a reload after the fracture animation.
        var state = new CompoundTag();
        guard.addAdditionalSaveData(state);
        state.putBoolean("SluiceBreached", true);
        guard.readAdditionalSaveData(state);
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        diver.setPos(center.getCenter().add(9, 4, 0));
        var bearing = diver.getBoundingBox().getCenter().subtract(guard.getBoundingBox().getCenter()).normalize();
        var blade = bearing.scale(2.9);
        long start = level.getGameTime();
        test.onEachTick(() -> {
            int age = (int)(level.getGameTime() - start);
            guard.engage(level, diver);
            if (guard.move() == Move.DASH) guard.setPos(guard.position().add(guard.getDeltaMovement()));
            switch (age) {
                case 95 -> test.assertTrue(guard.move() == Move.WAVE, "Guard skipped the second wave");
                case 130 -> {
                    test.assertTrue(guard.move() == Move.AIM && guard.guardPitch() < 0 && guard.getXRot() == 0,
                            "Guard should aim its halberd upward and stay upright");
                    diver.setPos(center.north(3).getCenter());
                }
                case 149, 157 -> test.assertFalse(combat.halberdHits(blade), "Damage outside the thrust window");
                case 150, 156 -> test.assertTrue(guard.move() == Move.DASH && combat.halberdHits(blade)
                        && !combat.halberdHits(blade.add(0, 0, 1)) && !combat.halberdHits(bearing.scale(3.5))
                        && !combat.halberdHits(blade.reverse()), "Thrust missed its locked bearing or hit outside the blade");
                case 160 -> {
                    var landing = center.getCenter().add(bearing.scale(4));
                    test.assertTrue(guard.move() == Move.RECOVER && guard.position().distanceToSqr(landing) < .001,
                            "Guard followed the diver to the edge or missed recovery");
                }
                case 193 -> {
                    test.assertTrue(guard.move() == Move.RECOVER && guard.getDeltaMovement().equals(Vec3.ZERO),
                            "Guard cut short the counterattack window");
                    test.succeed();
                }
            }
        });
    }

    @GameTest(template = "kiln_test")
    public static void eelConductsThroughItsBody(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 5, 2));
        var boss = guardian(test, Kind.EEL, center);
        var eel = (LossaEel)boss.behavior;
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        level.setBlockAndUpdate(center.east(2), Blocks.WATER.defaultBlockState());
        diver.setPos(center.east(2).getBottomCenter());
        diver.baseTick();
        boss.setId(300);
        eel.updateSpine();
        var previous = boss.getBoundingBox().getCenter();
        int nodes = 0;
        for (int i = 0; i < LossaEel.LINKS; i++) {
            var link = boss.getParts()[i];
            var point = link.getBoundingBox().getCenter();
            test.assertTrue(link.getId() == 301 + i && link.isPickable(), "Missing targetable segment");
            test.assertTrue(Math.abs(point.distanceTo(previous) - LossaEel.PITCH) < .01, "Discontinuous eel spine");
            previous = point;
            if (LossaEel.node(i)) {
                nodes++;
                test.assertTrue(eel.inDischarge(boss.linkOffset(i)), "Live node has no shock");
            }
        }
        test.assertTrue(nodes == 4 && !eel.inDischarge(new Vec3(0, 8, 0)), "Missing vertical escape route");
        var source = level.damageSources().playerAttack(diver);
        boss.begin(Move.CHARGE);
        test.assertTrue(eel.links[1].hurt(source, 4) && boss.move() == Move.CHARGE, "Ordinary hit cancelled charge");
        boss.invulnerableTime = 0;
        test.assertTrue(boss.hurt(source, 6) && boss.move() == Move.CHARGE, "Body hits bypassed the electrodes");
        boss.invulnerableTime = 0;
        boss.begin(Move.CHARGE);
        test.assertTrue(eel.links[2].hurt(source, 4) && boss.move() == Move.RECOVER, "Weak node did not interrupt charge");
        boss.cycle = 1;
        boss.begin(Move.SWIM);
        test.assertTrue(eel.nextMove() == Move.COIL, "Expected circling approach");
        boss.setHealth(90);
        test.assertTrue(eel.nextMove() == Move.ABYSS, "Missing wounded dive");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void waveHasVerticalClearance(GameTestHelper test) {
        var ring = LossaGuardCombat.waveAt(9, false);
        test.assertTrue(ring.hits(9, 8, 0, 0) && !ring.hits(9, 2, 0, 0)
                && !ring.hits(9, 8, 0, 2) && !ring.hits(9, 8, 0, -2), "Wave must leave water above and below clear");
        test.assertTrue(LossaGuardCombat.waveAt(28, false) == null && LossaGuardCombat.waveAt(28, true).pulse() == 1,
                "Only the wounded guard should send a second pulse");
        test.succeed();
    }
}

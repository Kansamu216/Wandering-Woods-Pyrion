package dev.kansamu.pyrion;

import dev.kansamu.boss.Space3;
import dev.kansamu.pyrion.LossaGuardian.Kind;
import dev.kansamu.pyrion.LossaGuardian.Move;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaGuardGameTest {
    @GameTest(template = "kiln_test", timeoutTicks = 410)
    public static void breakTheTideOrPayForStandingPillars(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 5, 2));
        var guard = LossaTrials.type(Kind.GUARD).create(level);
        guard.setPos(center.getCenter());
        guard.anchor(center);
        guard.cycle = 2;
        var combat = (LossaGuardCombat)guard.behavior;
        var tide = combat.tide;
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        level.setBlockAndUpdate(center.east(2), Blocks.WATER.defaultBlockState());
        diver.setPos(center.east(2).getBottomCenter());
        diver.baseTick();
        var source = level.damageSources().playerAttack(diver);
        test.assertTrue(combat.nextMove() == Move.TIDECALL && guard.getParts().length == 3,
                "Third approach did not wake the ruins");
        guard.begin(Move.TIDECALL);
        tide.bind(diver);
        test.assertFalse(tide.cores[0].isPickable(), "Submerged pearl could be attacked before surfacing");
        long start = level.getGameTime();
        test.onEachTick(() -> {
            int age = (int)(level.getGameTime() - start);
            guard.engage(level, diver);
            if (age == LossaTide.RISE) {
                test.assertTrue(tide.firingPort(age) == 0 && guard.boltDirection().lengthSqr() > .99,
                        "First pearl failed to lock on");
                for (int i = 0; i < 3; i++) {
                    var core = tide.cores[i];
                    test.assertTrue(core.getId() == guard.getId() + i + 1 && core.isPickable()
                            && core.getBoundingBox().getCenter().distanceToSqr(tide.stone(i)) < .001,
                            "Pillar target and model disagree");
                    test.assertTrue(core.hurt(source, 6) && !core.hurt(source, 6), "Pearl shattered twice");
                    test.assertTrue(tide.firingPort(age + i * LossaTide.PERIOD) == -1, "Broken pillar can still fire");
                }
                test.assertTrue(guard.move() == Move.BROKEN && !tide.bound(diver) && guard.boltDirection().equals(Vec3.ZERO)
                        && guard.getHealth() == guard.getMaxHealth(), "Interrupt failed or damaged the parent");
                guard.setHealth(100);
                guard.begin(Move.TIDECALL);
                tide.bind(diver);
            }
            if (age == 2 * LossaTide.RISE) {
                test.assertTrue(tide.cores[0].hurt(source, 3) && tide.intact(0) && tide.cores[0].hurt(source, 3)
                        && !tide.intact(0) && Integer.bitCount(guard.pillars()) == 2, "Partial damage did not accumulate");
                guard.begin(Move.FLOOD);
                combat.engage(level, diver, 0, Vec3.ZERO);
                test.assertTrue(guard.getHealth() == 116 && !tide.bound(diver) && diver.getHealth() < diver.getMaxHealth()
                        && guard.pillars() == 0, "Partial flood paid out twice or missed its victim");
                guard.begin(Move.TIDECALL);
            }
            if (age == 2 * LossaTide.RISE + Move.TIDECALL.ticks) {
                test.assertTrue(guard.move() == Move.FLOOD && guard.getHealth() == 140
                        && !tide.cores[1].isPickable(), "Deadline failed to release all three pillars");
                guard.begin(Move.TIDECALL);
                guard.begin(Move.SWIM);
                test.assertTrue(guard.pillars() == 0, "Abandoned trial left active targets");
                test.succeed();
            }
        });
    }

    @GameTest(template = "kiln_test")
    public static void floodFollowsDiversThroughShieldsAndHurtCooldown(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 5, 2));
        var guard = LossaTrials.type(Kind.GUARD).create(level);
        guard.setPos(center.getCenter());
        guard.anchor(center);
        guard.begin(Move.TIDECALL);
        var tide = ((LossaGuardCombat)guard.behavior).tide;
        var swimmer = test.makeMockPlayer(GameType.SURVIVAL);
        var defender = test.makeMockPlayer(GameType.SURVIVAL);
        var observer = test.makeMockPlayer(GameType.SURVIVAL);
        var reference = test.makeMockPlayer(GameType.SURVIVAL);
        reference.hurt(level.damageSources().mobAttack(guard), 9);
        float damage = reference.getMaxHealth() - reference.getHealth();
        test.assertTrue(damage > 0, "Expected a damaging difficulty");
        level.setBlockAndUpdate(center.north(), Blocks.WATER.defaultBlockState());
        for (var player : List.of(swimmer, defender)) {
            player.setPos(center.north().getBottomCenter());
            player.baseTick();
            test.assertTrue(guard.participant(player), "Diver did not enter the trial");
            tide.bind(player);
        }
        var shield = new ItemStack(Items.SHIELD);
        swimmer.setItemInHand(InteractionHand.OFF_HAND, shield);
        shield.use(level, swimmer, InteractionHand.OFF_HAND);
        for (int tick = 0; tick < 6; tick++) swimmer.tick();
        swimmer.setPos(center.north(guard.radius() + 3).getCenter());
        swimmer.baseTick();
        swimmer.setYHeadRot(0);
        test.assertTrue(!guard.participant(swimmer) && tide.bound(swimmer) && !tide.bound(observer),
                "Leaving the water broke the countdown or marked a bystander");
        test.assertTrue(swimmer.isBlocking(), "Shield was not fully raised");
        defender.hurt(level.damageSources().generic(), 2);
        var steel = new ItemStack(PyrionShield.STEEL.get());
        defender.setItemInHand(InteractionHand.OFF_HAND, steel);
        steel.use(level, defender, InteractionHand.OFF_HAND);
        defender.setYHeadRot(0);
        test.assertTrue(defender.invulnerableTime > 10 && defender.isUsingItem(), "Missing parry or hurt cooldown");
        float swimmerHealth = swimmer.getHealth();
        float defenderHealth = defender.getHealth();
        guard.pillars(1);
        guard.begin(Move.FLOOD);
        test.assertTrue(swimmerHealth - swimmer.getHealth() == damage, "Retreating shield user escaped the tide");
        test.assertTrue(defenderHealth - defender.getHealth() == damage, "Parry or hurt cooldown absorbed the tide");
        test.assertTrue(observer.getHealth() == observer.getMaxHealth(), "Flood hit a bystander");
        test.succeed();
    }

    @GameTest(template = "kiln_test", batch = "lossa_pearl")
    public static void swimBehindPearlAndRedirectShot(GameTestHelper test) {
        var world = test.getLevel();
        // The port is 18 blocks from the altar. Keep the shot above neighbouring fixtures and their barriers.
        var center = test.absolutePos(new BlockPos(2, 48, 2));
        var guard = LossaTrials.type(Kind.GUARD).create(world);
        guard.setPos(center.getCenter());
        guard.anchor(center);
        var tide = ((LossaGuardCombat)guard.behavior).tide;
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        var bearing = tide.stone(0).subtract(tide.port(0)).normalize();
        var cover = tide.stone(0).add(bearing.scale(3)).add(0, -diver.getBbHeight() / 2, 0);
        world.setBlockAndUpdate(BlockPos.containing(cover), Blocks.WATER.defaultBlockState());
        diver.setPos(cover);
        diver.baseTick();
        var speed = diver.getAttribute(NeoForgeMod.SWIM_SPEED);
        double initial = speed.getValue();
        LossaTide.current(diver, guard);
        double normal = speed.getValue();
        guard.begin(Move.TIDECALL);
        LossaTide.current(diver, guard);
        LossaTide.current(diver, guard);
        test.assertTrue(normal > initial && speed.getValue() > normal
                && Math.abs(speed.getValue() - initial - 1) < .001, "Current failed to change or stacked");
        test.runAfterDelay(LossaTide.RISE, () -> {
            test.assertTrue(tide.cores[0].isPickable(), "Pearl still submerged at lock");
            tide.channel(world, diver, LossaTide.RISE);
            for (int t = 0; t < LossaTide.PERIOD - LossaTide.RELEASE; t++) {
                tide.advanceBolt(world, List.of(diver), 0, t);
            }
            test.assertTrue(!tide.intact(0) && tide.intact(1) && tide.intact(2)
                    && diver.getHealth() == diver.getMaxHealth(), "The pearl failed to intercept its own gun");
            tide.cores[1].hurt(world.damageSources().playerAttack(diver), 10);
            int next = LossaTide.RISE + LossaTide.PERIOD;
            tide.channel(world, diver, next);
            test.assertTrue(tide.firingPort(next) == 2 && guard.boltDirection().lengthSqr() > .99,
                    "Surviving gun skipped the next volley");
            diver.setPos(center.east(30).getCenter());
            LossaTide.current(diver, guard);
            test.assertTrue(speed.getValue() == initial, "Current leaked outside the arena");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void sentinelSwitchesAttackPlanes(GameTestHelper test) {
        var world = test.getLevel();
        var guard = LossaTrials.type(Kind.GUARD).create(world);
        var center = test.absolutePos(BlockPos.ZERO);
        guard.setPos(center.getCenter());
        guard.anchor(center);
        guard.cycle = 1;
        guard.begin(Move.PRESS);
        var combat = (LossaGuardCombat)guard.behavior;
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        combat.engage(world, diver, 1, new Vec3(0, 6, 3));
        test.assertTrue(guard.getDeltaMovement().y > 0 && combat.nextMove() == Move.THROW, "Missing high pursuit");
        combat.engage(world, diver, 2, new Vec3(0, 0, 3));
        test.assertTrue(combat.nextMove() == Move.SWEEP, "Guard ignored a nearby target");
        guard.begin(Move.SWEEP);
        test.assertTrue(combat.nextMove() == Move.RESET, "Early sweep skipped its opening");
        guard.setHealth(guard.getMaxHealth() / 2);
        test.assertTrue(combat.nextMove() == Move.CLEAVE, "Missing low-health follow-up");
        Vec3 flank = new Vec3(2, 0, 2), above = new Vec3(0, 2, 2);
        for (var move : List.of(Move.SWEEP, Move.CLEAVE)) {
            boolean sideHit = false, highHit = false;
            for (int age = LossaGuardCombat.CUT_START; age <= LossaGuardCombat.CUT_END; age++) {
                sideHit |= LossaGuardCombat.cutHits(move, 0, age, flank);
                highHit |= LossaGuardCombat.cutHits(move, 0, age, above);
            }
            test.assertTrue(sideHit == (move == Move.SWEEP) && highHit == (move == Move.CLEAVE),
                    "Wrong dodge plane for " + move);
        }
        test.succeed();
    }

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

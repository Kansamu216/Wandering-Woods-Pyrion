package dev.kansamu.pyrion;

import dev.kansamu.boss.Space3;
import dev.kansamu.pyrion.LossaGuardian.Kind;
import dev.kansamu.pyrion.LossaGuardian.Move;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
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
    @GameTest(template = "kiln_test", timeoutTicks = 450)
    public static void breakTheMovingWakeOrFaceTheFlood(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 5, 2));
        var guard = LossaTrials.type(Kind.GUARD).create(level);
        guard.setPos(center.getCenter());
        guard.anchor(center);
        guard.cycle = 1;
        var combat = (LossaGuardCombat)guard.behavior;
        var tide = combat.tide;
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        var source = level.damageSources().playerAttack(diver);
        test.assertTrue(combat.nextMove() == Move.TIDECALL && guard.getParts().length == 1, "Missing dorsal core");
        guard.begin(Move.TIDECALL);
        tide.bind(diver);
        var core = tide.parts[0];
        test.assertFalse(core.isPickable(), "Core could be attacked before the back opened");
        long start = level.getGameTime();
        test.onEachTick(() -> {
            int age = (int)(level.getGameTime() - start);
            guard.engage(level, diver);
            guard.setPos(guard.position().add(guard.getDeltaMovement()));
            tide.positionCore();
            var body = guard.getBoundingBox().getCenter();
            if (age == LossaTide.OPEN - 1) test.assertFalse(core.isPickable(), "Early hit window");
            if (age == LossaTide.OPEN) {
                test.assertTrue(core.getId() == guard.getId() + 1 && core.isPickable()
                        && core.getBoundingBox().getCenter().distanceToSqr(tide.coreCenter(1)) < .001,
                        "Back plate and hit target disagree");
                dive(level, diver, body.subtract(tide.flow().scale(2)));
                test.assertFalse(core.hurt(source, 13), "Struck the dorsal core through the shield");
                dive(level, diver, body.add(tide.flow().scale(2)));
                test.assertTrue(core.hurt(source, 6) && guard.hurt(source, 6)
                        && guard.move() == Move.TIDECALL, "One swing hit both the core and the body");
            }
            if (age == LossaTide.OPEN + 8) {
                test.assertTrue(guard.hurt(source, 6) && !core.isPickable() && guard.move() == Move.BROKEN
                        && !tide.bound(diver), "Failed to break on a second hit");
                float after = guard.getHealth();
                test.assertTrue(after >= guard.getMaxHealth() * .74f && after <= guard.getMaxHealth() * .77f
                        && !guard.hurt(source, 6) && guard.getHealth() == after, "Missing or duplicate core damage");
                guard.begin(Move.TIDECALL);
            }
            if (age == LossaTide.OPEN + 8 + Move.TIDECALL.ticks) {
                test.assertTrue(guard.move() == Move.FLOOD && guard.getHealth() >= guard.getMaxHealth() * .74f
                        && guard.getHealth() <= guard.getMaxHealth() * .77f && !core.isPickable(),
                        "Tide deadline, health or part cleanup was wrong");
                guard.begin(Move.SWIM);
                test.assertFalse(tide.bound(diver), "An abandoned tide still owned a player");
                test.succeed();
            }
        });
    }

    @GameTest(template = "kiln_test")
    public static void coreStopsAtFractureAndCannotPrepayRoofSeal(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 6, 2));
        var guard = LossaTrials.type(Kind.GUARD).create(world);
        guard.setPos(center.getCenter());
        guard.anchor(center);
        var tide = ((LossaGuardCombat)guard.behavior).tide;
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        var source = world.damageSources().playerAttack(diver);
        guard.cycle = 1;
        guard.begin(Move.TIDECALL);
        guard.setHealth(guard.getMaxHealth() * .6f);
        dive(world, diver, guard.getBoundingBox().getCenter().add(tide.flow().scale(2)));
        test.assertTrue(tide.strikeCoreAt(source, 12, diver, LossaTide.OPEN)
                && guard.getHealth() == guard.getMaxHealth() / 2 && guard.damageLimit() == 0
                && !tide.strikeCoreAt(source, 12, diver, LossaTide.OPEN), "Core bypassed the fracture");
        guard.engage(world, diver);
        test.assertTrue(guard.move() == Move.RUPTURE && tide.sealed(), "Early break prepaid the roof seal");
        guard.begin(Move.SWIM);
        test.assertTrue(!guard.hurt(source, 1000) && tide.due(), "Interrupted transition bypassed or stuck the seal");
        dive(world, diver, guard.getBoundingBox().getCenter().add(tide.flow().scale(2)));
        breakSluice(test, guard, diver);
        guard.cycle++;
        test.assertFalse(tide.due(), "No ordinary combo after a successful break");
        guard.cycle++;
        test.assertTrue(tide.due(), "Second tide waited more than one ordinary combo");
        guard.begin(Move.TIDECALL);
        guard.setHealth(1);
        test.assertTrue(tide.strikeCoreAt(source, 12, diver, LossaTide.OPEN) && guard.isDeadOrDying()
                && guard.getKillCredit() == diver && guard.contributed(diver)
                && !tide.strikeCoreAt(source, 12, diver, LossaTide.OPEN), "Lethal break lost credit or repeated");
        test.succeed();
    }

    // Stationary loot and supply surveys advance the attack clock without ticking the world.
    static void breakSluice(GameTestHelper test, LossaGuardian guard, Player diver) {
        var tide = ((LossaGuardCombat)guard.behavior).tide;
        test.assertTrue(tide.sealed(), "Expected a sealed roof breach");
        var feet = diver.position();
        guard.begin(Move.TIDECALL);
        diver.setPos(guard.getBoundingBox().getCenter().add(tide.flow().scale(2)).add(0, -diver.getBbHeight() * .5, 0));
        diver.baseTick();
        var source = guard.damageSources().playerAttack(diver);
        test.assertTrue(guard.participant(diver) && tide.strikeCoreAt(source, 12, diver, LossaTide.OPEN)
                && guard.move() == Move.BROKEN && !tide.sealed(), "Survey failed to break the roof tide");
        diver.setPos(feet);
        diver.baseTick();
    }

    @GameTest(template = "kiln_test", timeoutTicks = 440)
    public static void roofTideRequiresAFullBreakAfterFlood(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 7, 2));
        var guard = LossaTrials.type(Kind.GUARD).create(world);
        guard.setPos(center.getCenter());
        guard.anchor(center);
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        var source = world.damageSources().playerAttack(diver);
        var combat = (LossaGuardCombat)guard.behavior;
        var tide = combat.tide;
        float half = guard.getMaxHealth() / 2;
        guard.setHealth(half);
        guard.engage(world, diver);
        test.assertTrue(tide.sealed(), "Fracture did not protect the guard");
        guard.begin(Move.TIDECALL);
        int retry = Move.TIDECALL.ticks + Move.FLOOD.ticks + Move.RESET.ticks + Move.PRESS.ticks;
        long start = world.getGameTime();
        test.onEachTick(() -> {
            int age = (int)(world.getGameTime() - start);
            guard.engage(world, diver);
            var body = guard.getBoundingBox().getCenter();
            if (age == LossaTide.OPEN || age == retry + LossaTide.OPEN) {
                dive(world, diver, body.subtract(tide.flow().scale(2)));
                guard.hurt(source, 1000);
                test.assertTrue(guard.getHealth() == half && tide.sealed(), "Frontal damage bypassed the seal");
                dive(world, diver, body.add(tide.flow().scale(2)));
                test.assertTrue(guard.hurt(source, 6) && guard.move() == Move.TIDECALL && tide.sealed(),
                        "Core progress leaked across tides or retry was unavailable");
            }
            if (age == Move.TIDECALL.ticks) {
                guard.invulnerableTime = 0;
                guard.hurt(source, 1000);
                test.assertTrue(guard.move() == Move.FLOOD && guard.getHealth() == half && tide.sealed(),
                        "Timeout unlocked the seal");
                var loaded = LossaTrials.type(Kind.GUARD).create(world);
                loaded.load(guard.saveWithoutId(new CompoundTag()));
                test.assertTrue(((LossaGuardCombat)loaded.behavior).tide.sealed(), "Reload skipped the seal");
            }
            if (age == retry + LossaTide.OPEN + 12) {
                test.assertTrue(tide.parts[0].hurt(source, 6) && !tide.sealed() && guard.move() == Move.BROKEN,
                        "Second iron hit did not unlock the guard");
                test.assertTrue(guard.getHealth() >= half * .48f && guard.getHealth() <= half * .54f,
                        "Roof core did not remove a quarter of maximum health");
            }
            if (age == retry + LossaTide.OPEN + 13) {
                float before = guard.getHealth();
                test.assertTrue(guard.hurt(source, 10) && guard.getHealth() < before - 25, "Missing break bonus");
                var loaded = LossaTrials.type(Kind.GUARD).create(world);
                loaded.load(guard.saveWithoutId(new CompoundTag()));
                test.assertTrue(loaded.breached() && !((LossaGuardCombat)loaded.behavior).tide.sealed(),
                        "Reload lost the successful break");
                test.succeed();
            }
        });
    }

    private static void dive(ServerLevel world, Player player, Vec3 at) {
        player.setPos(at.add(0, -player.getBbHeight() * .5, 0));
        world.setBlockAndUpdate(player.blockPosition(), Blocks.WATER.defaultBlockState());
        player.baseTick();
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
        reference.hurt(level.damageSources().mobAttack(guard), LossaTide.FLOOD_DAMAGE);
        float damage = Math.min(19, reference.getMaxHealth() - reference.getHealth());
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
        guard.begin(Move.FLOOD);
        test.assertTrue(swimmerHealth - swimmer.getHealth() == damage, "Retreating shield user escaped the tide");
        test.assertTrue(defenderHealth - defender.getHealth() == Math.min(defenderHealth, damage), "Parry or hurt cooldown absorbed the tide");
        test.assertTrue(observer.getHealth() == observer.getMaxHealth(), "Flood hit a bystander");
        test.succeed();
    }

    @GameTest(template = "kiln_test", timeoutTicks = 290)
    public static void shieldSplitsOnceAndCarriesTheWakeDown(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 5, 2));
        var guard = LossaTrials.type(Kind.GUARD).create(world);
        guard.setPos(center.getCenter());
        guard.anchor(center);
        var tide = ((LossaGuardCombat)guard.behavior).tide;
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        var source = world.damageSources().playerAttack(diver);
        dive(world, diver, center.getCenter().add(0, 0, 2));
        var speed = diver.getAttribute(NeoForgeMod.SWIM_SPEED);
        double initial = speed.getValue();
        LossaTide.current(diver, guard);
        double normal = speed.getValue();
        guard.begin(Move.TIDECALL);
        LossaTide.current(diver, guard);
        LossaTide.current(diver, guard);
        test.assertTrue(normal > initial && speed.getValue() > normal
                && Math.abs(speed.getValue() - initial - 1) < .001, "Current failed to change or stacked");
        var axis = tide.flow();
        test.assertTrue(axis.y == 0 && tide.sheltered(axis.scale(3)) && !tide.sheltered(axis.scale(-3))
                && tide.push(axis.scale(3), Vec3.ZERO).equals(Vec3.ZERO)
                && tide.push(axis.scale(-3), Vec3.ZERO).dot(axis) > 0, "Flow did not split around the shield");
        test.assertTrue(tide.sheltered(axis.scale(3).add(0, 2.7, 0))
                && !tide.sheltered(axis.scale(3).add(0, 2.8, 0))
                && tide.sheltered(axis.scale(7.6)) && !tide.sheltered(axis.scale(7.7)),
                "The wake should span 5.5 blocks at its widest and extend 9 blocks from the shield");
        guard.begin(Move.PRESS);
        guard.hurt(source, 1000);
        test.assertTrue(guard.getHealth() == guard.getMaxHealth() / 2, "Large hit skipped transition");
        long start = world.getGameTime();
        test.onEachTick(() -> {
            guard.engage(world, diver);
            guard.setPos(guard.position().add(guard.getDeltaMovement()));
            int age = (int)(world.getGameTime() - start);
            if (age == 42) {
                test.assertTrue(guard.breached() && guard.move() == Move.RUPTURE && !guard.hurt(source, 14),
                        "Shield fracture should have its own invulnerable animation");
                test.assertTrue(tide.flow().y < -.6 && tide.gate().y > center.getY() + 10, "No overhead breach");
            }
            if (age == 265) {
                var delta = guard.getBoundingBox().getCenter().subtract(center.getCenter());
                test.assertTrue(guard.move() == Move.TIDECALL && delta.y < -1 && delta.dot(tide.flow()) > 2,
                        "Broken shield stayed fixed during the second tide");
                var back = tide.flow().scale(2.2);
                dive(world, diver, guard.getBoundingBox().getCenter().add(back));
                test.assertTrue(tide.sheltered(back) && guard.hurt(source, 13) && guard.move() == Move.BROKEN,
                        "The moving shelter did not carry the weak point");
                diver.setPos(center.east(30).getCenter());
                LossaTide.current(diver, guard);
                test.assertTrue(speed.getValue() == initial, "Current leaked outside the arena");
                test.succeed();
            }
        });
    }

    @GameTest(template = "kiln_test")
    public static void guardReadsTheAttackPlaneAndTurnsToBash(GameTestHelper test) {
        var world = test.getLevel();
        var guard = LossaTrials.type(Kind.GUARD).create(world);
        guard.anchor(test.absolutePos(BlockPos.ZERO));
        guard.cycle = 1;
        guard.setYRot(0);
        var combat = (LossaGuardCombat)guard.behavior;
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        guard.begin(Move.TIDECALL);
        guard.begin(Move.PRESS);
        for (int tick = 0; tick < 7; tick++) combat.engage(world, diver, tick, new Vec3(0, 2, 2));
        test.assertTrue(combat.nextMove() == Move.UPPERCUT, "No response to repeated high approaches");
        for (int tick = 0; tick < 7; tick++) combat.engage(world, diver, tick, new Vec3(0, 0, -2));
        test.assertTrue(combat.nextMove() == Move.RIPOSTE, "No response to flanking");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void sentinelSwitchesAttackPlanes(GameTestHelper test) {
        var world = test.getLevel();
        var guard = LossaTrials.type(Kind.GUARD).create(world);
        var center = test.absolutePos(BlockPos.ZERO);
        guard.setPos(center.getCenter());
        guard.anchor(center);
        guard.cycle = 1;
        guard.begin(Move.TIDECALL);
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

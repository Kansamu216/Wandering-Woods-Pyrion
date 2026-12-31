package dev.kansamu.pyrion;

import dev.kansamu.boss.CombatDirector.Intent;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
public final class LossaDuoGameTest {
    private static LossaGuardian marlin(GameTestHelper test, BlockPos center, int slot) {
        var boss = LossaTrials.MARLIN.type().create(test.getLevel());
        boss.setUUID(LossaTrials.MARLIN.guardianId(slot));
        boss.anchor(center);
        boss.configureDuo(false);
        boss.setPos(center.getCenter().add(slot == 0 ? -7 : 7, 0, 0));
        return boss;
    }

    @GameTest(template = "kiln_test")
    public static void marlinPairSharesChallenge(GameTestHelper test) {
        var center = test.absolutePos(new BlockPos(2, 5, 2));
        var first = marlin(test, center, 0);
        var second = marlin(test, center, 1);
        test.assertTrue(first.duoSlot() == 0 && second.duoSlot() == 1, "Pair identities swapped");
        test.assertTrue(first.getName().equals(LossaTrials.duoName(0)) && second.getName().equals(LossaTrials.duoName(1))
                && !first.getName().equals(second.getName()), "Twins must have distinct names tied to their slots");
        test.assertTrue(first.getMaxHealth() == 240 && second.getMaxHealth() == 240, "Duo health mismatch");
        test.assertTrue(!first.getBoundingBox().intersects(second.getBoundingBox()), "Pair spawn positions overlap");
        test.assertFalse(LossaTrials.MARLIN.type().create(test.getLevel()).duo(), "Unrelated marlin joined the trial");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void marlinPairLocksEnragesAndResets(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 2, 2));
        var first = marlin(test, center, 0);
        var second = marlin(test, center, 1);
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        level.setBlockAndUpdate(center, Blocks.WATER.defaultBlockState());
        diver.setPos(center.getBottomCenter());
        diver.baseTick();
        var source = level.damageSources().playerAttack(diver);
        try {
            test.assertTrue(level.addFreshEntity(first), "Cannot register first marlin");
            test.assertFalse(first.hurt(source, 1000), "Unloaded companion allowed a solo kill");
            test.assertTrue(level.addFreshEntity(second), "Cannot register second marlin");
            first.setHealth(37);
            second.setHealth(10);
            test.assertTrue(second.participant(diver), "Diver must be submerged inside the arena");
            test.assertTrue(LossaTrials.companion(level, second) == first, "Partner missing from the loaded arena");
            test.assertTrue(second.hurt(source, 10), "First underwater hit was rejected");
            test.assertTrue(second.getHealth() > 1 && second.getHealth() < 10 && !second.duoLocked(),
                    "Expected armor to reduce the first hit, health=" + second.getHealth());
            second.invulnerableTime = 0;
            second.setDeltaMovement(1, 0, 0);
            test.assertTrue(second.hurt(source, 1000) && second.isAlive() && second.getHealth() == 1
                    && second.duoLocked() && second.getDeltaMovement().equals(Vec3.ZERO), "Failed to arrest lethal hit");
            second.invulnerableTime = 0;
            second.heal(30);
            test.assertTrue(second.getHealth() == 1 && !second.hurt(source, 1000), "Disabled marlin still takes healing or hits");
            test.assertTrue(first.duoEnraged() && first.getAttributeValue(Attributes.ATTACK_DAMAGE) == 21
                    && first.move() == Move.WAVE && first.behavior.nextMove() == Move.PRESS
                    && first.duoWindow() == 15 * 20 && first.duoWindowEnd() == second.duoWindowEnd(),
                    "Missing frenzy or shared 15-second deadline");
            for (var boss : new LossaGuardian[]{first, second}) {
                var copy = LossaTrials.MARLIN.type().create(level);
                copy.load(boss.saveWithoutId(new CompoundTag()));
                test.assertTrue(copy.getName().equals(boss.getName()), "Reload changed the marlin's name");
                test.assertTrue(copy.getHealth() == boss.getHealth() && copy.downSlot() == 1
                        && copy.duoSlot() == boss.duoSlot() && copy.duoWindowEnd() == boss.duoWindowEnd()
                        && copy.move() == boss.move(), "Reload changed role, health, action or timer");
                boss.duoPhase(1, level.getGameTime());
            }
            test.assertFalse(first.hurt(source, 1000), "A late hit won the challenge");
            test.assertTrue(!second.duoLocked() && !first.duoEnraged() && first.getHealth() == 37
                    && second.getHealth() == 240 && first.getAttributeValue(Attributes.ATTACK_DAMAGE) == 14
                    && second.duoWindow() == 0, "Expiry did not revive exactly the disabled fish");
            test.assertTrue(first.hurt(source, 1000) && first.duoLocked() && second.duoEnraged(),
                    "Roles could not reverse after a timeout");
        } finally {
            first.discard();
            second.discard();
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void duetAlternatesSupportAndExtension(GameTestHelper test) {
        var first = LossaStroke.sample(Move.PAS,12,0,12,0);
        var second = LossaStroke.sample(Move.PAS,12,1,12,0);
        var swap = LossaStroke.sample(Move.PAS,86,0,86,0);
        test.assertTrue(first.body().x()>.25 && second.body().x()<-.45 && swap.body().x()<-.45,
                "Leader did not exchange support on the second catch");
        var high = LossaStroke.sample(Move.PAS,38,0,38,0);
        var longLine = LossaStroke.sample(Move.PAS,38,1,38,0);
        test.assertTrue(high.inside().knee()>1.6 && longLine.outside().thigh()>.85
                && longLine.outside().knee()<.15, "Release collapsed into marching legs");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void duetReadsGuardAndCommitsOnce(GameTestHelper test) {
        var center = test.absolutePos(new BlockPos(2,2,2));
        var dancer = marlin(test,center,0);
        dancer.configureDuo(true);
        dancer.setPos(center.getCenter().add(0,0,1.5));
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        diver.setPos(center.getCenter());
        var combat = ((LossaMarlin)dancer.behavior).duet.combat;
        test.assertTrue(MinecraftCombat.inReach(dancer,diver),"Close player out of reach");
        var shield = new ItemStack(Items.SHIELD);
        diver.setItemInHand(InteractionHand.OFF_HAND,shield);
        shield.use(test.getLevel(),diver,InteractionHand.OFF_HAND);
        for (int tick=0;tick<25;tick++) {
            diver.setDeltaMovement(Vec3.ZERO);
            diver.tick();
            diver.setPos(center.getCenter());
            test.assertTrue(combat.observe(dancer,diver,tick),"Fixture lost line of sight at "+tick);
            if (tick>=6) test.assertTrue(diver.isBlocking(),"Guard lowered early at "+tick);
        }
        var intent=combat.commit(24,80);
        test.assertTrue(intent==Intent.FLUSH && LossaDuet.branch(Move.TAIL_SWEEP,intent,false)==Move.SPIRAL,
                "Continuous guard did not draw an aimed jet, got "+intent);
        test.assertTrue(LossaDuet.branch(Move.TAIL_SWEEP,intent,true)==Move.TAIL_SWEEP
                && LossaDuet.branch(Move.PAS,intent,false)==Move.PAS,"Variant replaced a required beat");
        diver.stopUsingItem();
        diver.setPos(center.getCenter().add(0,0,-5));
        combat.observe(dancer,diver,25);
        test.assertTrue(!MinecraftCombat.inReach(dancer,diver) && combat.commit(25,80)==intent,
                "Mid-cast retarget or wrong reach");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void duetGuardWithoutExtensions(GameTestHelper test) {
        checkGuard(test, player -> {}, false);
    }

    public static void checkGuard(GameTestHelper test, java.util.function.Consumer<net.minecraft.world.entity.player.Player> setup, boolean enhanced) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(2,2,2));
        var first = marlin(test,center,0);
        var second = marlin(test,center,1);
        first.configureDuo(true);
        second.configureDuo(true);
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        world.setBlockAndUpdate(center,Blocks.WATER.defaultBlockState());
        diver.setPos(center.getBottomCenter());
        diver.baseTick();
        setup.accept(diver);
        var hit=world.damageSources().playerAttack(diver);
        try {
            test.assertTrue(world.addFreshEntity(first) && world.addFreshEntity(second),"Missing pair");
            var team = ((LossaMarlin)first.behavior).duet.combat;
            first.begin(Move.TAIL_SWEEP);
            float start=first.getHealth();
            test.assertTrue(first.hurt(hit,10),"Normal hit failed");
            float normal=start-first.getHealth();
            // Resolve the real shield event on the other body. The contact is
            // supplied directly because mock players are not in world.players().
            second.setPos(diver.position().add(0,0,2));
            second.begin(Move.TAIL_SWEEP);
            var shield=new ItemStack(PyrionShield.STEEL.get());
            diver.setItemInHand(InteractionHand.OFF_HAND,shield);
            shield.use(world,diver,InteractionHand.OFF_HAND);
            diver.setYHeadRot(0);
            float beforeGuard=diver.getHealth();
            second.resolveContact(diver,world.damageSources().mobAttack(second),LossaDuet.TAIL,BossBalance.Hit.HEAVY);
            test.assertTrue(diver.getHealth()==beforeGuard && shield.getDamageValue()==0
                    && second.move()==Move.TAIL_SWEEP,"Perfect guard failed or interrupted the dancer");
            diver.stopUsingItem();
            var id=diver.getUUID();
            long now=world.getGameTime();
            test.assertTrue(team.windows.protectedAt(id,now+9)==enhanced && !team.windows.protectedAt(id,now+10),
                    "Incorrect contact protection");
            float health=diver.getHealth();
            first.hitPlayer(diver,world.damageSources().mobAttack(first),8,BossBalance.Hit.HEAVY);
            test.assertTrue((diver.getHealth()==health)==enhanced,"Wrong companion hit result");
            if (!enhanced) test.assertTrue(team.windows.protectedAt(id,now+7) && !team.windows.protectedAt(id,now+8),
                    "Missing basic contact spacing");
            test.assertFalse(first.hurt(hit,1),"Hurt cooldown was bypassed");
            start=second.getHealth();
            test.assertTrue(second.hurt(hit,10) && first.move()==Move.TAIL_SWEEP, "Failed companion attack");
            float dealt=start-second.getHealth();
            test.assertTrue(enhanced ? dealt > normal*1.25f : Math.abs(dealt-normal)<.001f,
                    "Unexpected damage after rejected hit: "+dealt+" normal "+normal);
            first.invulnerableTime=0;
            start=first.getHealth();
            test.assertTrue(first.hurt(hit,10) && Math.abs(start-first.getHealth()-normal)<.001f,
                    "Repeat attack gained an extra counter");
        } finally {
            first.discard();
            second.discard();
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void marlinDuetTradesPlaces(GameTestHelper test) {
        for (int i = 0; i < LossaDuet.PERIOD; i++) {
            var left = LossaDuet.part(0, i);
            var right = LossaDuet.part(1, i);
            test.assertTrue(left == LossaDuet.part(1, i + LossaDuet.PERIOD)
                    && right == LossaDuet.part(0, i + LossaDuet.PERIOD), "Asymmetric role swap");
            test.assertTrue(i < LossaDuet.OPEN ? left == Move.PAS && right == Move.PAS
                    : i >= LossaDuet.GATHER ? left == Move.REPRISE && right == Move.REPRISE
                    : left == Move.WATER_BLADES && right == (i < LossaDuet.SOLO ? Move.SPIRAL : Move.TAIL_SWEEP),
                    "Unexpected contact attack");
        }
        for (int slot = 0; slot < 2; slot++) {
            for (int i = 1; i <= 2 * LossaDuet.PERIOD; i++) {
                var here = LossaDuet.path(slot, i);
                var before = here.subtract(LossaDuet.path(slot, i - 1));
                var after = LossaDuet.path(slot, i + 1).subtract(here);
                test.assertTrue(here.distanceTo(LossaDuet.path(1-slot, i)) > 1.0 && before.length() > .018
                        && before.length() < .95 && after.subtract(before).length() < .12, "Path discontinuity at " + i);
            }
        }
        for (var cue : new dev.kansamu.boss.Cue[]{LossaDance.SWELL, LossaDance.CUT}) {
            int t = cue.impact() - 1;
            test.assertTrue(LossaDuet.path(0,t).distanceTo(LossaDuet.path(1,t)) < 2,
                    "Spirits failed to meet before the wave");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void spiritsHoldHandsDuringTheTurn(GameTestHelper test) {
        for (Move move : new Move[]{Move.PAS,Move.REPRISE}) {
            int joined = 0;
            for (int f = 0; f < move.ticks * 3; f++) {
                float age = f / 3f;
                if (LossaStroke.grip(move,age) < 1) continue;
                float tick = (move == Move.PAS ? 0 : LossaDuet.GATHER) + age;
                var hands = new Vec3[2];
                for (int slot=0;slot<2;slot++) {
                    var point = LossaDuet.path(slot,tick);
                    var delta = LossaDuet.path(1-slot,tick).subtract(point);
                    float yaw = LossaDuet.facing(LossaDuet.look(slot,tick));
                    float bank = slot == 0 ? 21 : -16;
                    var pose = LossaStroke.sample(move,age,slot,tick,bank).join(move,age,delta,yaw,3,bank);
                    hands[slot] = point.add(pose.palm(yaw,3,bank));
                }
                test.assertTrue(hands[0].distanceTo(hands[1]) < .003,"Grip gap at "+tick);
                joined++;
            }
            test.assertTrue(joined >= (move == Move.PAS ? 54 : 27),"Contact cut short");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void danceCoversCenterAndCanBeDodged(GameTestHelper test) {
        int[] counts = new int[4];
        var inside = new Vec3(0, 0, 3);
        for (int t = 0; t < LossaDuet.OPEN; t++) {
            var cue = LossaDance.beat(Move.PAS, t);
            if (cue == null) continue;
            var normal = LossaDance.normal(cue, inside);
            if (LossaDance.touches(cue, t, normal, inside)) counts[cue.pulse()]++;
            test.assertFalse(LossaDance.touches(cue, t, normal, inside.add(normal.scale(2))),
                    "Announced escape lane is unsafe");
        }
        for (int hits : counts) test.assertTrue(hits > 0, "A motionless diver escaped a whole beat");
        var up = new Vec3(0, 1, 0);
        test.assertTrue(!LossaDance.touches(LossaDance.SWELL, 24, up, Vec3.ZERO)
                && LossaDance.touches(LossaDance.SWELL, 25, up, Vec3.ZERO)
                && !LossaDance.touches(LossaDance.TURN, 49, up, Vec3.ZERO)
                && LossaDance.touches(LossaDance.RETURN, 49, up, Vec3.ZERO),
                "Missing windup, inner gap or closing wave");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void twinStrokesAndSpouts(GameTestHelper test) {
        for (int i = 0; i < LossaDuet.COUNT; i++) {
            int fire = LossaDuet.fire(i);
            test.assertTrue(LossaStroke.drive(Move.WATER_BLADES, fire - 2, 0) > .5
                    && LossaStroke.drive(Move.WATER_BLADES, fire, 0) < -.25,
                    "Water blade missed the casting beat");
        }
        for (int age = 47; age < 79; age++) {
            var cue = LossaDance.beat(Move.PAS, age);
            for (int slot = 0; slot < 2; slot++) {
                var fish = LossaDuet.path(slot, age);
                test.assertTrue(LossaDance.touches(cue, age, new Vec3(0, 1, 0), fish),
                        "Inner edge lost contact with its swimmer");
            }
        }
        for (int i=0;i<3;i++) for(int age=0;age<=56;age++) {
            float t=LossaJets.time(age,i);
            var section=LossaJets.section(t);
            test.assertTrue(section.core()==(t>18 && t<38) && (section.ring()!=null)==(t>=32 && t<48),
                    "Jet core/foam lifetime");
            test.assertTrue(section.core()==LossaJets.touches(t,Vec3.ZERO),"Invisible jet core");
            if (section.ring()!=null) {
                var ring=section.ring();
                test.assertTrue(section.contains(new Vec3(ring.outer()-.05,0,0))
                        && !section.contains(new Vec3(ring.outer()+.05,0,0)),"Outside jet foam");
                if(!section.core()) test.assertFalse(section.contains(new Vec3(ring.inner()-.05,0,0)),"Unsafe cleared ring");
            }
        }
        test.assertTrue(LossaJets.time(26, 2) == LossaJets.RISE
                && !LossaJets.touches(17, Vec3.ZERO) && LossaJets.touches(24, new Vec3(.5, 2, 0))
                && !LossaJets.touches(24, new Vec3(1.8, 0, 0))
                && LossaJets.touches(41, new Vec3(LossaJets.radius(41), 0, 0))
                && !LossaJets.touches(41, Vec3.ZERO) && !LossaJets.touches(41, new Vec3(2, 2, 0))
                && !LossaJets.touches(48, new Vec3(3, 0, 0)), "Spout warning or escape gap wrong");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void marlinsShareHealthAndUpgradeOldFight(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(2, 2, 2));
        var first = marlin(test, center, 0);
        var second = marlin(test, center, 1);
        for (var fish : java.util.List.of(first, second)) {
            fish.setHealth(fish == first ? 120 : 90);
            var tag = fish.saveWithoutId(new CompoundTag());
            tag.remove("SharedLife");
            fish.load(tag);
        }
        first.reconcileLife(second);
        second.reconcileLife(first);
        test.assertTrue(first.getBbHeight() == 1.8f && first.getBbWidth() == .9f, "Wrong spirit hitbox");
        test.assertTrue(first.getHealth() == 210 && second.getHealth() == 210 && first.sharedLife()
                && second.getMaxHealth() == 840, "Failed to merge the two legacy health pools exactly once");
        first.configureDuo(true);
        second.configureDuo(true);
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        world.setBlockAndUpdate(center, Blocks.WATER.defaultBlockState());
        diver.setPos(center.getBottomCenter());
        diver.baseTick();
        var hit = world.damageSources().playerAttack(diver);
        try {
            test.assertTrue(world.addFreshEntity(first) && world.addFreshEntity(second), "Missing pair");
            test.assertTrue(first.hurt(hit, 30) && first.getHealth() < 840 && first.getHealth() == second.getHealth(),
                    "Leader damage not shared");
            float hp = first.getHealth();
            test.assertTrue(second.hurt(hit, 30) && first.getHealth() < hp && first.getHealth() == second.getHealth(),
                    "Partner damage not shared");
            first.heal(5);
            test.assertTrue(first.getHealth() == second.getHealth() && first.downSlot() < 0
                    && second.damageLimit() == Float.MAX_VALUE, "Unexpected health gate or split healing");
            var copy = LossaTrials.MARLIN.type().create(world);
            copy.load(second.saveWithoutId(new CompoundTag()));
            test.assertTrue(copy.sharedLife() && copy.getHealth() == first.getHealth(), "Reload reset linked health");
            for (var fish : java.util.List.of(first, second)) {
                fish.setHealth(635);
                fish.invulnerableTime = 0;
                fish.begin(Move.PAS);
            }
            first.hurt(hit, 20);
            test.assertTrue(first.getHealth() == 630 && second.getHealth() == 630 && first.ward() > 0
                    && first.ward() == second.ward() && first.move() == Move.PAS, "Shield disrupted duet or failed to form");
            float ward = first.ward();
            first.invulnerableTime = 0;
            first.hurt(hit, 12);
            test.assertTrue(second.ward() < ward && second.marked() == 0 && first.getHealth() == 630, "Direct hit bypassed ward");
            var older = second.saveWithoutId(new CompoundTag());
            copy.load(older);
            test.assertTrue(copy.ward() == first.ward() && copy.marked() == 0, "Lost ward progress on reload");
            second.hurt(hit, 12);
            test.assertTrue(first.ward() == 0 && second.ward() == 0 && first.getHealth() == 462
                    && first.move() == Move.REFLOW && second.move() == Move.REFLOW
                    && first.outgoing() == Move.PAS && !first.counterOpen() && second.contributed(diver),
                    "Switch did not release both dancers or credited no hit");
            var snapshot = first.saveWithoutId(new CompoundTag());
            var restored = LossaTrials.MARLIN.type().create(world);
            snapshot.getCompound("DuetReflow").putLong("Start",world.getGameTime()-LossaDuetReflow.OPEN);
            restored.load(snapshot);
            restored.reconcileLife(copy);
            test.assertTrue(restored.counterOpen() && copy.counterOpen() && copy.ward()==0
                    && copy.elapsed(0)==LossaDuetReflow.OPEN && restored.outgoing()==Move.SWIM,
                    "Split save lost the counter, restarted it or restored a hazard");
            snapshot.getCompound("DuetReflow").putLong("Start",world.getGameTime()-Move.REFLOW.ticks);
            restored.load(snapshot);
            test.assertTrue(restored.ward()==0 && restored.move()==Move.SWIM && !restored.counterOpen(),
                    "Expired return rearmed on load");
            second.invulnerableTime = 0;
            second.hurt(hit, 12);
            test.assertTrue(first.getHealth() < 462 && first.ward() == 0 && second.outgoing()==Move.PAS,
                    "Repeated hit rearmed the break");
            float normal = 462-first.getHealth();
            // Re-enter at the first open tick via the actual NBT path and compare equal melee hits.
            snapshot.getCompound("DuetReflow").putLong("Start",world.getGameTime()-LossaDuetReflow.OPEN);
            restored.load(snapshot);
            restored.setPos(diver.position().add(0,0,2));
            restored.invulnerableTime = 0;
            float before = second.getHealth();
            test.assertTrue(restored.hurt(hit,12) && before-restored.getHealth()>normal*1.25
                    && restored.elapsed(0)==LossaDuetReflow.OPEN && second.getHealth()==restored.getHealth(),
                    "Melee counter not paid to the shared pool or refreshed the clock");
            for (var fish : java.util.List.of(first, second)) {
                fish.configureDuo(true);
                fish.setHealth(635);
                fish.invulnerableTime = 0;
            }
            first.hurt(hit, 18);
            for (int i = 0; i < 8 && first.ward() > 0; i++) {
                first.invulnerableTime = 0;
                first.hurt(hit, 16);
            }
            test.assertTrue(first.ward() > 0 && second.ward() == first.ward() && first.move()!=Move.REFLOW
                    && second.move()!=Move.REFLOW, "A single target bypassed the tide link");
            first.invulnerableTime = 0;
            first.hurt(hit, 1000);
            test.assertTrue(first.getHealth() == 630 && first.ward() > 0, "One-hit bypassed the link");
            second.invulnerableTime = 0;
            second.hurt(hit, 10);
            test.assertTrue(first.ward() == 0 && second.ward() == 0 && first.move()==Move.REFLOW,
                    "Switching failed to open the shared counter");
        } finally {
            first.discard();
            second.discard();
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test", timeoutTicks = 180)
    public static void duetReflowCarriesOnlyLaunchedBlades(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(2,2,2));
        var first = marlin(test,center,0);
        var second = marlin(test,center,1);
        var diver = test.makeMockPlayer(GameType.SURVIVAL);
        diver.setPos(center.getBottomCenter());
        first.configureDuo(true);
        second.configureDuo(true);
        first.begin(Move.WATER_BLADES);
        second.begin(Move.TAIL_SWEEP);
        first.setPos(center.getCenter().add(-13,5,0));
        var dance = ((LossaMarlin)first.behavior).duet;
        int cut = LossaDuet.fire(0)+2;
        var origin = diver.getBoundingBox().getCenter().add(0,0,-4);
        var path = new Vec3(0,0,25);
        first.bladePoint(0,origin);
        first.bladePoint(1,path);
        first.bladePoint(2,diver.position()); // warned but not released
        test.runAfterDelay(cut, () -> {
            LossaDuet.breakWard(second,first,diver);
            test.assertTrue(first.outgoing()==Move.WATER_BLADES && first.cutAge()==cut
                    && second.outgoing()==Move.TAIL_SWEEP, "Interrupted the wrong beat");
            float hp = diver.getHealth();
            test.assertTrue(dance.contactBlade(diver,0,first.cutAge()-LossaDuet.fire(0),
                    first.bladePoint(0),LossaBlade.ray(first.bladePoint(1))) && diver.getHealth()<hp,
                    "In-flight blade lost its original line or no longer deals damage");
            test.assertFalse(dance.contactBlade(diver,0,2,origin,LossaBlade.ray(path)),
                    "Returning blade double-hit the same swimmer");
        });
        for (int i=1; i<=Move.REFLOW.ticks; i++) {
            int age = i;
            test.runAfterDelay(cut+i, () -> {
                for (var boss : java.util.List.of(second,first)) {
                    boss.engage(world,diver);
                    boss.setPos(boss.position().add(boss.getDeltaMovement()));
                    if (age==Move.REFLOW.ticks) {
                        test.assertTrue(boss.move()==Move.PAS && boss.elapsed(0)==0
                                && LossaDance.beat(boss.move(),0)==null,"Skipped the fresh windup");
                        continue;
                    }
                    test.assertTrue(boss.move()==Move.REFLOW && boss.elapsed(0)==age
                            && boss.counterOpen()==(age>=46 && age<88), "Counter desynced at "+age);
                    if (boss.counterOpen()) test.assertTrue(MinecraftCombat.inReach(boss,diver),
                            "Stationary diver cannot reach dancer at "+age);
                }
                if (age==12) test.assertTrue(first.bladePoint(3).equals(Vec3.ZERO)
                        && first.bladePoint(1).equals(path),"Released a cancelled blade or retargeted a live one");
                if (age==Move.REFLOW.ticks) test.succeed();
            });
        }
    }

    @GameTest(template = "kiln_test")
    public static void duetReflowReadsAsOpenHands(GameTestHelper test) {
        for (int slot=0;slot<2;slot++) {
            Vec3 last = null;
            for (int frame=0;frame<=Move.REFLOW.ticks*3;frame++) {
                float age = frame/3f;
                var pose = LossaStroke.sample(Move.REFLOW,age,slot,age,0);
                var palm = pose.palm(0,0,0);
                if (LossaDuetReflow.open(age)) test.assertTrue(palm.distanceTo(pose.freePalm(0,0,0))>1.48
                        && LossaDance.beat(Move.REFLOW,age)==null,"Closed arms or active strike at "+age);
                if (last!=null) test.assertTrue(palm.distanceTo(last)<.08,"Hand snapped at "+age);
                last = palm;
            }
            var next = LossaStroke.sample(Move.PAS,0,slot,Move.REFLOW.ticks,0);
            test.assertTrue(last.distanceTo(next.palm(0,0,0))<.01,"Hand jumped at the restart");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void duetCameraFollowsBothLanes(GameTestHelper test) {
        for (int phase = 0; phase < LossaDuet.PERIOD; phase++) {
            int start = phase < LossaDuet.OPEN ? 0 : phase < LossaDuet.SOLO ? LossaDuet.OPEN
                    : phase < LossaDuet.GATHER ? phase - (phase - LossaDuet.SOLO) % Move.WATER_BLADES.ticks
                    : LossaDuet.GATHER;
            for (int slot = 0; slot < 2; slot++) {
                Move move = LossaDuet.part(slot, phase);
                float age = phase - start + .5f;
                var first = LossaDuetCamera.sample(move, slot, age, 3, 24, 1);
                var other = LossaDuetCamera.sample(LossaDuet.part(1-slot, phase + LossaDuet.PERIOD),
                        1-slot, age, 3, 24, 1);
                var off = LossaDuetCamera.sample(move, slot, age, 3, 24, 0);
                test.assertTrue(off.pitch() == 0 && off.roll() == 0, "Camera accessibility setting ignored");
                if (LossaDance.paired(move)) {
                    if (slot == 1) test.assertTrue(first.pitch() == 0 && first.roll() == 0, "Paired cue doubled");
                } else {
                    test.assertTrue(first.pitch() == other.pitch() && first.roll() == other.roll(), "Lost a camera lane");
                    if (move == Move.WATER_BLADES && age == 14.5f || move == Move.SPIRAL && age == 18.5f
                            || move == Move.TAIL_SWEEP && age == 56.5f)
                        test.assertTrue(first.pitch() > 0, "Missing solo pulse");
                }
            }
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void bladesFollowTheVisibleCrest(GameTestHelper test) {
        for (var axis : new Vec3[]{new Vec3(0, 0, 1), new Vec3(3, 4, -5).normalize(), new Vec3(0, 1, 0)}) {
            var path = axis.scale(22);
            var side = LossaDuet.across(axis);
            var up = axis.cross(side);
            for (int sign : new int[]{-1, 1}) {
                var sample = axis.scale(12);
                test.assertFalse(LossaDuet.bladeHits(path, 7, sample.add(side.scale(sign * 1.2))),
                        "Hit outside the visible crescent");
                test.assertFalse(LossaDuet.bladeHits(path, 7, sample.add(side.scale(sign * .581))),
                        "Hit past the lateral edge");
                test.assertTrue(LossaDuet.bladeHits(path, 7, sample.add(side.scale(sign * .579))),
                        "Skipped the swept tip");
                test.assertFalse(LossaDuet.bladeHits(path, 7, sample.add(up.scale(sign * .25))),
                        "Hit above or below the blade");
            }
            test.assertFalse(LossaDuet.bladeHits(path, -1, Vec3.ZERO)
                    || LossaDuet.bladeHits(path, 0, side.scale(.57).add(axis.scale(.05)))
                    || LossaDuet.bladeHits(axis.scale(11.9), 7, axis.scale(12))
                    || LossaDuet.bladeHits(Vec3.ZERO, 0, Vec3.ZERO), "Windup, widening or clipping mismatch");
            test.assertTrue(LossaDuet.bladeHits(path, 0, axis.scale(.01)), "Missed release");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void marlinBladesAndSweepHaveEscapeRoutes(GameTestHelper test) {
        var axis = new Vec3(0, 0, 1);
        var path = axis.scale(22);
        test.assertTrue(LossaDuet.COUNT == 3 && LossaDuet.fire(1) - LossaDuet.fire(0) == 11
                && LossaDuet.fire(2) - LossaDuet.fire(1) == 11, "Broken blade cadence");
        test.assertTrue(LossaDuet.bladeHits(path, 7, axis.scale(12))
                && LossaDuet.bladeHits(path, 7, axis.scale(13.1)), "Fast blade skipped an intermediate position");
        test.assertFalse(LossaDuet.bladeHits(path, 7, new Vec3(2.4, 0, 12))
                || LossaDuet.bladeHits(path, 7, new Vec3(0, 1.5, 12))
                || LossaDuet.bladeHits(path, 7, axis.scale(15))
                || LossaDuet.bladeHits(axis.scale(11), 7, axis.scale(12)), "Blade hit outside its path");
        test.assertTrue(LossaDuet.tailHits(61, axis, axis.scale(4)), "Tail missed its announced fan");
        test.assertFalse(LossaDuet.tailHits(52, axis, axis.scale(4)) || LossaDuet.tailHits(61, axis, axis.scale(-4))
                || LossaDuet.tailHits(61, axis, new Vec3(0, 2, 4)), "Tail ignored windup, blind spot or depth");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void marlinBillStopsBeforeBodyContact(GameTestHelper test) {
        var center = test.absolutePos(new BlockPos(2, 5, 2));
        var attacker = marlin(test, center, 0);
        var axis = new Vec3(1, 0, 0);
        attacker.heading = axis;
        attacker.begin(Move.DASH);
        var offset = axis.scale(4.25);
        attacker.behavior.engage(test.getLevel(), test.makeMockPlayer(GameType.SURVIVAL), 6, offset);
        var step = attacker.getDeltaMovement();
        test.assertTrue(Math.abs(offset.subtract(step).length() - LossaDuet.SPACE) < .001
                && LossaMarlin.hits(offset.subtract(step), step, axis), "Bill cannot hit without camera overlap");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void marlinSurgesLeaveVerticalEscape(GameTestHelper test) {
        var ring = LossaMarlin.surge(10);
        var next = LossaMarlin.surge(10 + LossaGuardian.RING_TICKS);
        test.assertTrue(!LossaMarlin.surge(4).live(4) && ring.hits(10, 7, 0, 0)
                && !ring.hits(10, 7, 0, 2) && !ring.hits(10, 0, 0, 0)
                && ring.pulse() != next.pulse(), "Wrong warning, ring geometry or hit cooldown");
        test.succeed();
    }
}

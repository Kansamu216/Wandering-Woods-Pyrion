package dev.kansamu.pyrion;

import dev.kansamu.boss.Encounter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.BossBalance.Hit.*;
import static dev.kansamu.pyrion.WardenMove.*;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class BossBalanceGameTest {
    private static final float STAG_MAX = 320;
    private static final float STAG_EVOLVE = STAG_MAX * .60f;
    private static final float STAG_ROOT = STAG_MAX * .40f;
    private static final float STAG_HEAL = STAG_MAX * .24f;
    private static final float STAG_RENEWED = STAG_ROOT + STAG_HEAL;

    @GameTest(template = "kiln_test")
    public static void crownSeedsAndHollowBloom(GameTestHelper test) {
        var bloom=StagMove.BLOOM;
        var first=StagMove.CANOPY.getFirst();
        var outer=StagMove.CANOPY.getLast();
        test.assertTrue(StagMove.choose(false,1,4)==bloom && StagMove.choose(true,1,4)==StagMove.SOW,
                "New casts never selected");
        test.assertTrue(bloom.connects(first,28,0,4.75,0,0) && !bloom.connects(first,28,0,4.85,0,0)
                && !bloom.connects(outer,55,0,4.75,0,0) && bloom.connects(outer,55,0,4.85,0,0)
                && !bloom.connects(outer,60,0,5,0,0),"Bloom reversed its openings");
        var fight=StagMove.create();
        fight.cast(StagMove.SOW,0,0);
        var cast=fight.frame();
        int mask=0;
        for (var cue:StagMove.SEEDS) {
            int lane=cue.pulse();
            double x=StagMove.seedX(lane),z=StagMove.seedZ(lane);
            int hit=cue.impact();
            test.assertTrue(!StagMove.tread(lane,17,0,x,z,0)
                    && StagMove.tread(lane,hit-1,mask,x,z,0)
                    && !StagMove.tread(lane,hit,mask,x,z,0)
                    && !StagMove.tread(lane,hit-1,mask,x,z,2),"Seed counter window");
            mask|=1<<lane;
            test.assertFalse(StagMove.tread(lane,hit-1,mask,x,z,0),"Seed was claimed twice");
            test.assertTrue(StagMove.SOW.connects(cue,hit,z,-x,0,(float)Math.PI/2)
                    && !StagMove.SOW.connects(cue,hit,z+2.6,-x,0,(float)Math.PI/2),"Seed burst orientation");
            if (lane==1) test.assertTrue(fight.interrupt(cast,hit-1,StagMove.STAGGER)
                    && !fight.interrupt(cast,hit-1,StagMove.STAGGER),"Interruption repeated");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void crownRootSlamAndJump(GameTestHelper test) {
        var rend=StagMove.REND;
        var slam=StagMove.ROOT_SLAM;
        test.assertTrue(StagMove.RENEW.rootTime(StagMove.RENEW.duration())==rend.rootTime(0)
                && StagMove.ROOT_TELL.impact()==rend.rootTime(rend.impact)
                && StagMove.RENEW.cues(99).isEmpty(),"Warning detached from damage");
        test.assertTrue(!rend.connects(slam,18,3,0,0,0) && rend.connects(slam,19,6.24,0,1.2,0)
                && !rend.connects(slam,19,6.26,0,0,0) && !rend.connects(slam,23,0,0,0,0),
                "First impact escaped its warning");
        var fight=StagMove.create();
        // A failed renewal re-arms the 40% gate in the evolved phase.
        fight.restore(1);
        test.assertTrue(fight.cast(rend,0,0), "Failed to start the retaliation");
        var p=UUID.randomUUID();
        var outside=UUID.randomUUID();
        int close=0, retreat=0, jump=0;
        for(int age=0;age<rend.duration();age++) {
            fight.advance(age, STAG_RENEWED / STAG_MAX);
            test.assertTrue(fight.frame().move() == rend, "Double stomp interrupted at tick " + age);
            for(var cue:rend.cues(age)) {
                test.assertTrue(BossBalance.hit(rend,cue)==UNBLOCKABLE,"Shield bypass lost");
                if(rend.connects(cue,age,0,3,0,0) && fight.contact(cue.pulse(),p)) close++;
                if(rend.connects(cue,age,7,0,0,0) && fight.contact(cue.pulse(),outside)) retreat++;
                double height=age>=54 && age<=60 ? .8 : 0;
                if(rend.connects(cue,age,7,0,height,0)) jump++;
                test.assertFalse(rend.connects(cue,age,14.1,0,0,0),"Wave exceeded final ring");
            }
        }
        test.assertTrue(close==2 && retreat==1 && jump==0 && rend.braced(67) && !rend.braced(68),
                "Expected two contacts at the feet, one outside and none on a jump");
        test.succeed();
    }

    private static CrownStag rootingStag(GameTestHelper test, Player player) {
        var world = test.getLevel();
        var stag = new CrownStag(WoodlandFauna.STAG.get(), world);
        stag.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(CrownStone.SITE.north(8)));
        player.setPos(stag.position().add(0, 0, 2));
        long now = world.getGameTime();
        test.assertTrue(stag.getMaxHealth() == STAG_MAX && stag.damageLimit() == STAG_MAX - STAG_EVOLVE,
                "Incorrect starting health or evolution gate");
        stag.setHealth(STAG_EVOLVE);
        stag.advanceFight(world, now - StagMove.EVOLVE.duration() - 1);
        test.assertTrue(stag.move() == StagMove.EVOLVE, "Missing evolution at 60% health");
        stag.advanceFight(world, now - 1);
        test.assertTrue(stag.move() == StagMove.IDLE && stag.damageLimit() == STAG_EVOLVE - STAG_ROOT,
                "Incorrect floor after evolution");
        stag.setHealth(STAG_ROOT);
        stag.advanceFight(world, now);
        test.assertTrue(stag.move() == StagMove.RENEW && stag.damageLimit() == 0, "Missing renewal at 40% health");
        return stag;
    }

    @GameTest(template = "kiln_test")
    public static void crownReloadAnnouncesOnlyUnspentStomps(GameTestHelper test) {
        var world = test.getLevel();
        long now = world.getGameTime();
        var stag = rootingStag(test, test.makeMockPlayer(GameType.SURVIVAL));
        stag.advanceFight(world, now + StagMove.RENEW.duration());
        var data = new net.minecraft.nbt.CompoundTag();
        stag.addAdditionalSaveData(data);
        for (int beat = 1; beat <= 3; beat++) {
            var copy = new CrownStag(WoodlandFauna.STAG.get(), world);
            copy.readAdditionalSaveData(data);
            copy.resumeStomp(now);
            test.assertTrue(Math.abs(copy.getHealth() - STAG_RENEWED) < .001f
                    && Math.abs(copy.damageLimit() - STAG_HEAL) < .001f, "Reload repeated the heal or lost the floor");
            if (beat == 3) {
                test.assertTrue(copy.move() == StagMove.IDLE, "Replayed a spent wave");
                break;
            }
            int warning = beat == 1 ? 0 : StagMove.RESET_HOOVES;
            test.assertTrue(copy.move() == StagMove.REND && copy.elapsed(0) == warning, "Lost warning " + beat);
            // Shift the original world clock back by the elapsed time at each impact.
            data.putInt("CrownStomp", 1);
            copy.readAdditionalSaveData(data);
            copy.resumeStomp(now - (beat == 1 ? StagMove.REND.impact : StagMove.REBOUND));
            copy.addAdditionalSaveData(data);
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void crownRenewalHealsOnce(GameTestHelper test) {
        var world = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var stag = rootingStag(test, player);
        var melee = world.damageSources().playerAttack(player);
        for (int hit = 0; hit < 3; hit++) {
            test.assertFalse(stag.hurt(melee, 12), "Heavy hit weakened renewal");
        }
        var snowball = new Snowball(world, player);
        test.assertFalse(stag.hurt(world.damageSources().thrown(snowball, player), 12),
                "Ordinary projectile weakened renewal");
        long end = world.getGameTime() + StagMove.RENEW.duration();
        stag.advanceFight(world, end - 1);
        test.assertTrue(stag.move() == StagMove.RENEW && stag.brokenRoots() == 0 && stag.getHealth() == STAG_ROOT,
                "Renewal changed before the deadline");
        stag.advanceFight(world, end);
        stag.advanceFight(world, end + 1);
        test.assertTrue(stag.move() == StagMove.REND && Math.abs(stag.getHealth() - STAG_RENEWED) < .001f,
                "Renewal must restore exactly 24% of maximum health once");
        test.assertTrue(stag.hurt(melee, 500) && stag.getHealth() == STAG_ROOT && stag.damageLimit() == 0,
                "Retaliation must take damage down to the 40% floor");
        long retry = end + StagMove.REND.duration();
        stag.invulnerableTime = 0;
        stag.advanceFight(world, retry - 1);
        test.assertTrue(stag.move() == StagMove.REND && !stag.hurt(melee, 500) && stag.getHealth() == STAG_ROOT,
                "Burst cancelled the double stomp or pierced the floor");
        stag.advanceFight(world, retry);
        test.assertTrue(stag.move() == StagMove.RENEW && stag.damageLimit() == 0 && !stag.hurt(melee, 6),
                "Missing protected retry after the double stomp");
        stag.advanceFight(world, retry + StagMove.RENEW.duration() - 1);
        test.assertTrue(stag.move() == StagMove.RENEW && stag.getHealth() == STAG_ROOT, "Retry healed early");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void crownFruitStopsHealing(GameTestHelper test) {
        var world = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var stag = rootingStag(test, player);
        var fruit = new Snowball(world, player);
        fruit.setItem(new ItemStack(Pyrion.RESONANT_FRUIT.get()));
        var thrown = world.damageSources().thrown(fruit, player);
        test.assertTrue(stag.hurt(thrown, 0) && stag.move() == StagMove.STAGGER
                && stag.isAlive() && stag.getHealth() <= STAG_ROOT - STAG_MAX * .275f,
                "Thrown fruit failed to stagger and wound the stag");
        float wounded = stag.getHealth();
        test.assertFalse(stag.hurt(thrown, 0), "Fruit triggered twice");
        long now = world.getGameTime();
        stag.advanceFight(world, now + StagMove.STAGGER.duration());
        stag.advanceFight(world, now + StagMove.RENEW.duration());
        test.assertTrue(stag.move() == StagMove.IDLE && stag.getHealth() == wounded && stag.damageLimit() > 0,
                "Interrupted renewal healed or locked the next phase");
        var saved = new net.minecraft.nbt.CompoundTag();
        stag.addAdditionalSaveData(saved);
        var restored = new CrownStag(WoodlandFauna.STAG.get(), world);
        restored.setPos(stag.position());
        restored.readAdditionalSaveData(saved);
        restored.advanceFight(world, now + StagMove.RENEW.duration() + 1);
        test.assertTrue(restored.move() == StagMove.IDLE && restored.getHealth() == wounded
                && restored.damageLimit() == Float.MAX_VALUE
                && restored.hurt(world.damageSources().playerAttack(player), 6) && restored.getHealth() < wounded,
                "Reload reinstated the floor after a successful fruit break");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void openingFollowsTheRootWave(GameTestHelper test) {
        var tide = StagMove.TIDE;
        for (int age=tide.impact; age<68; age++) {
            var cue = tide.cues(age).getFirst();
            double radius = StagMove.tideRadius(age)+.6;
            float facing = 1.17f;
            for (int lane=0; lane<StagMove.FLOWER_PATHS; lane++) {
                double path = facing + StagMove.pathAngle(lane);
                for (double offset : new double[]{-1.7,-1.4,0,1.4,1.7}) {
                    double a = path + Math.asin(offset/radius);
                    boolean hit = tide.connects(cue,age,radius*Math.sin(a),radius*Math.cos(a),0,facing);
                    test.assertTrue(hit == (Math.abs(offset)>1.55), "Root opening drifted away from the flowers");
                }
            }
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void pressurePlateNeedsFootContact(GameTestHelper test) {
        var valve = CrownStone.FLOOR_CENTER.east(6);
        var feet = net.minecraft.world.phys.Vec3.atBottomCenterOf(valve);
        test.assertTrue(ForgeCourt.onValve(valve,feet.add(1,0,0)), "Missed edge of pressure plate");
        test.assertTrue(!ForgeCourt.onValve(valve,feet.add(0,1,0)), "Pressed from above");
        test.assertTrue(!ForgeCourt.onValve(valve,feet.add(1,0,1)), "Pressed outside plate");
        test.succeed();
    }

    private static Player raise(GameTestHelper test, ItemStack shield, int ticks) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(test.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1)).getCenter());
        player.setItemInHand(InteractionHand.OFF_HAND, shield);
        shield.use(test.getLevel(), player, InteractionHand.OFF_HAND);
        for (int i = 0; i < ticks; i++) player.tick();
        player.setYHeadRot(0);
        test.assertTrue(player.getTicksUsingItem() == ticks, "Shield was not raised");
        return player;
    }

    @GameTest(template = "kiln_test")
    public static void actualShieldDamageWindow(GameTestHelper test) {
        var attacker = test.makeMockPlayer(GameType.SURVIVAL);
        var source = test.getLevel().damageSources().playerAttack(attacker);
        var fight = WardenMove.create();
        var cue = CROSS.combo.beats().getFirst().cue();
        long now = test.getLevel().getGameTime();
        for (int ticks : new int[]{0, 4, 5, 12}) {
            var shield = new ItemStack(PyrionShield.STEEL.get());
            var player = raise(test, shield, ticks);
            attacker.setPos(player.position().add(0, 0, 2));
            var balance = new BossBalance(fight, strength -> {});
            fight.restore(1);
            fight.cast(CROSS, now - cue.impact(), 0);
            test.assertTrue(balance.contact(player, cue), "No contact");
            float before = player.getHealth();
            boolean landed = PyrionShield.strike(player, source, 6, NORMAL, balance);
            test.assertTrue(!landed && before == player.getHealth(), "Unprotected raise tick " + ticks);
            test.assertTrue(balance.points(now) == (ticks < 5 ? 1 : 0)
                    && shield.getDamageValue() == (ticks < 5 ? 0 : 7), "Parry boundary " + ticks);
        }
        var rear = raise(test, new ItemStack(PyrionShield.STEEL.get()), 0);
        attacker.setPos(rear.position().add(0, 0, -2));
        test.assertTrue(rear.hurt(source, 6), "Shield blocked a back hit");
        for (var item : List.of(Items.SHIELD, PyrionShield.STEEL.get(), PyrionShield.DRIVEN.get())) {
            var defender = raise(test, new ItemStack(item), 6);
            attacker.setPos(defender.position().add(0, 0, 2));
            var balance = new BossBalance(fight, strength -> {});
            test.assertTrue(PyrionShield.strike(defender, source, 6, UNBLOCKABLE, balance), "Blocked a slam");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void poweredParryAndEmptyFallback(GameTestHelper test) {
        var attacker = test.makeMockPlayer(GameType.SURVIVAL);
        var shield = GearModule.with(new ItemStack(PyrionShield.DRIVEN.get()), new ItemStack(InlayCore.AMPLIFY.get()));
        var tank = new FluidTank(25);
        tank.fill(new FluidStack(Pyrion.SOURCE.get(), 25), IFluidHandler.FluidAction.EXECUTE);
        GearCharge.refill(shield, tank);
        var player = raise(test, shield, 0);
        attacker.setPos(player.position().add(0, 0, 2));
        long now = test.getLevel().getGameTime();
        var fight = StagMove.create();
        var move = StagMove.ECHO;
        var stamp = move.cues(move.impact).getFirst();
        var balance = new BossBalance(fight, strength -> {});
        fight.cast(move, now - move.impact, 0);
        test.assertTrue(!player.hurt(test.getLevel().damageSources().mobProjectile(attacker, attacker), 6)
                && GearCharge.stored(shield) == 25, "Ranged hit spent recoil fuel");
        var source = test.getLevel().damageSources().playerAttack(attacker);
        test.assertTrue(balance.contact(player, stamp) && !PyrionShield.strike(player, source, 6, NORMAL, balance)
                && balance.points(now) == 2 && GearCharge.stored(shield) == 0, "Powered parry failed");
        balance.reset();
        fight.restore(1);
        fight.cast(move, now - move.impact, 0);
        test.assertTrue(balance.contact(player, stamp) && !PyrionShield.strike(player, source, 6, NORMAL, balance)
                && balance.points(now) == 1 && shield.getDamageValue() == 0, "Empty shield lost parry");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void parriesBelongToTheBeat(GameTestHelper test) {
        var first = test.makeMockPlayer(GameType.SURVIVAL);
        var second = test.makeMockPlayer(GameType.SURVIVAL);
        second.setUUID(UUID.randomUUID());
        var fight = WardenMove.create();
        var responses = new ArrayList<Integer>();
        long now = test.getLevel().getGameTime();
        var balance = new BossBalance(fight, strength -> {
            responses.add(strength);
            if (strength == BossBalance.LIMIT)
                test.assertTrue(fight.interrupt(fight.frame(), now, EXPOSED), "Missed the interrupt");
        });
        var opener = RUSH.combo.beats().getFirst().cue();
        var backhand = RUSH.combo.beats().get(1).cue();
        fight.cast(RUSH, now - backhand.impact(), 0);
        test.assertTrue(balance.contact(first, opener), "First contact");
        balance.parry(first, NORMAL, false);
        balance.parry(first, HEAVY, true);
        test.assertTrue(!balance.contact(first, opener) && balance.contact(second, opener), "Contact ownership");
        balance.parry(second, NORMAL, true);
        test.assertTrue(balance.points(now + 99) == 2 && balance.points(now + 100) == 1
                && balance.points(now + 140) == 0, "Driven bonus or decay");
        var cast = fight.frame();
        test.assertTrue(balance.contact(first, backhand), "Second cut lost");
        balance.parry(first, NORMAL, false);
        test.assertTrue(responses.equals(List.of(1, 2, 3)) && balance.points(now) == 0
                && fight.frame().move() == EXPOSED && !fight.interrupt(cast, now, FLASH), "Combo survived the break");
        fight.advance(now + 41, 1);
        test.assertTrue(fight.frame().move() == EXPOSED, "Window closed early");
        fight.advance(now + 42, 1);
        test.assertTrue(fight.frame().move() == IDLE, "Window failed to close");

        var cross = CROSS.combo.beats();
        test.assertTrue(BossBalance.hit(CROSS, cross.getFirst()) == NORMAL
                && BossBalance.hit(CROSS, cross.getLast()) == HEAVY
                && BossBalance.hit(VAULT, VAULT.combo.beats().getFirst()) == UNBLOCKABLE, "Forge hit types");
        test.assertTrue(CROSS.gather(cross.getFirst(), 5) == 0
                && CROSS.gather(cross.getLast(), cross.getLast().cue().impact()-7) == 1, "Heavy wind-up");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void shieldAndRootCountersAreIndependent(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var fight = StagMove.create();
        long now = test.getLevel().getGameTime();
        var balance = new BossBalance(fight, strength -> {
            if (strength == BossBalance.LIMIT)
                test.assertTrue(fight.interrupt(fight.frame(), now, StagMove.STAGGER), "Heavy parry failed");
        });
        var echo = StagMove.ECHO;
        var stamp = echo.cues(echo.impact).getFirst();
        var rebound = echo.cues(StagMove.REBOUND).getFirst();
        var secondHit = BossBalance.hit(echo, rebound);
        test.assertTrue(BossBalance.hit(echo, stamp) == NORMAL && secondHit == HEAVY
                && BossBalance.hit(StagMove.BOUND, StagMove.BOUND.cues(39).getFirst()) == UNBLOCKABLE, "Stag hit types");
        for (var move : List.of(StagMove.HEAVY, StagMove.CHARGE, StagMove.BUCK)) {
            int impact = move == StagMove.BUCK ? move.secondHit() : move.impact;
            var cue = move.cues(impact).getFirst();
            test.assertTrue(cue.live(impact) && BossBalance.hit(move, cue) == HEAVY, "Missing heavy hit for " + move);
        }
        fight.cast(echo, now - rebound.impact(), 0);
        test.assertTrue(balance.contact(player, rebound), "Missing rebound");
        balance.parry(player, secondHit, false);
        test.assertTrue(fight.frame().move() == StagMove.STAGGER && balance.points(now) == 0, "Heavy did not break");
        fight.advance(now + 55, 1);
        test.assertTrue(fight.frame().move() == StagMove.IDLE, "Stag window failed to close");
        fight.restore(1);
        fight.cast(echo, now - stamp.impact(), 0);
        test.assertTrue(balance.contact(player, stamp), "Missing stamp");
        balance.parry(player, NORMAL, true);
        test.assertTrue(balance.points(now) == 2 && fight.pressure() == 0, "Parry broke roots");
        fight.advance(now, (double)STAG_ROOT / STAG_MAX);
        test.assertTrue(fight.frame().move() == StagMove.RENEW, "Parry prevented the 40% renewal");
        balance.reset();
        test.assertTrue(fight.pressure() == 0 && balance.points(now) == 0, "Phase retained parry progress");
        test.assertTrue(fight.counter(StagMove.ROOT_BIND, now, 1) == Encounter.Counter.BROKEN
                && fight.frame().move() == StagMove.STAGGER, "One fruit must break the channel");
        test.succeed();
    }
}

package dev.kansamu.pyrion;

import dev.kansamu.boss.Encounter;
import dev.kansamu.boss.Pattern;
import dev.kansamu.fx.FxBudget;
import dev.kansamu.fx.FxFields;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.WardenMove.*;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WardenValveGameTest {
    @GameTest(template = "kiln_test")
    public static void lastValveTickBeatsIgnition(GameTestHelper test) {
        var fight = WardenMove.create();
        var plate = new WardenValve();
        long start = 103;
        fight.cast(INFUSE,start,.75f);
        int first = IGNITION-ForgeCourt.HOLD_TICKS;
        for (int age=first;age<IGNITION;age++) {
            fight.advance(start+age,1);
            boolean opened = plate.sample(fight,start+age,17);
            test.assertTrue(opened == (age==IGNITION-1) && plate.canFinish(age), "Last possible hold lost a tick");
        }
        long opened = start+IGNITION-1;
        test.assertTrue(fight.frame().move()==VALVE_BREAK && fight.frame().yaw()==.75f
                && fight.counter(VENT,opened,1)==Encounter.Counter.MISSED, "Melee overwrote the valve break");
        fight.advance(opened+EXPOSED.duration(),1);
        test.assertTrue(fight.frame().move()==VALVE_BREAK && VALVE_BREAK.ventPose(EXPOSED.duration())==1
                && VALVE_BREAK.counterDamage(6)==16.5f && VALVE_BREAK.ventDamage(555)>120, "Return trip consumed the plate reward");
        fight.advance(opened+VALVE_BREAK.duration()-1,1);
        test.assertTrue(fight.frame().move()==VALVE_BREAK, "Closed early");
        fight.advance(opened+VALVE_BREAK.duration(),1);
        test.assertTrue(fight.frame().move()==IDLE && fight.frame().move().counterDamage(6)==6, "Bonus leaked");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void oneOperatorMustHoldContinuously(GameTestHelper test) {
        var fight = WardenMove.create();
        var plate = new WardenValve();
        fight.cast(INFUSE,0,0);
        for (int t=0;t<11;t++) plate.sample(fight,t,3);
        test.assertTrue(!plate.sample(fight,10,3) && plate.held()==11, "Counted a duplicate tick");
        test.assertTrue(!plate.sample(fight,11,7) && plate.held()==1, "Inherited another player's hold");
        plate.sample(fight,12,-1);
        test.assertTrue(plate.held()==0, "Leaving the plate kept pressure");
        plate.sample(fight,13,7);
        plate.sample(fight,15,7);
        test.assertTrue(plate.held()==1, "Missing sample did not break continuity");
        for (int age=IGNITION-11;age<=IGNITION;age++) {
            test.assertTrue(!plate.sample(fight,age,7) && !plate.canFinish(age), "Late hold cancelled the surge");
        }
        test.assertTrue(fight.frame().move()==INFUSE && INFUSE.combo.active(IGNITION).cue().live(IGNITION),
                "Failed hold consumed the blast");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void partialPlateCannotUpgradeMeleeOrSkipPhase(GameTestHelper test) {
        var fight = WardenMove.create();
        var plate = new WardenValve();
        fight.cast(INFUSE,0,0);
        test.assertTrue(fight.counter(VENT,0,1)==Encounter.Counter.WEAKENED
                && fight.counter(VENT,8,1)==Encounter.Counter.MISSED
                && fight.counter(VENT,9,1)==Encounter.Counter.WEAKENED, "Melee cooldown changed");
        for (int t=7;t<18;t++) plate.sample(fight,t,2);
        test.assertTrue(strikeVent(fight,18,0,-3)==Encounter.Counter.BROKEN
                && !plate.sample(fight,18,2) && fight.frame().move()==EXPOSED
                && EXPOSED.counterDamage(6)==13.5f && EXPOSED.ventDamage(555)>88, "Partial plate changed the third hit");
        plate.reset();
        fight.advance(60,1);
        test.assertTrue(fight.cast(INFUSE,60,0), "Melee stagger did not end");
        for (int t=60;t<72;t++) plate.sample(fight,t,2);
        test.assertTrue(fight.frame().move()==VALVE_BREAK, "Fresh hold failed");
        fight.advance(72,2.0/3);
        test.assertTrue(fight.frame().move()==UNSEAL && !plate.sample(fight,72,2)
                && fight.frame().move().counterDamage(6)==6, "Stagger survived the phase gate");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void frontHitsCannotVentAndRetryNeedsFreshPressure(GameTestHelper test) {
        var fight = WardenMove.create();
        fight.restore(2);
        fight.cast(INFUSE,0,0);
        for (int age=0;age<IGNITION;age++) {
            strikeVent(fight,age,0,3);
            test.assertTrue(fight.frame().move()==INFUSE, "Front spam broke the casing");
        }
        test.assertTrue(fight.pressure()==2 && strikeVent(fight,IGNITION,0,-3)==Encounter.Counter.MISSED,
                "Ignition accepted a late rear hit");
        long retry = INFUSE.duration();
        fight.advance(retry,.2);
        test.assertTrue(fight.cast(INFUSE,retry,(float)Math.PI/2) && fight.pressure()==0, "Stale pressure");
        test.assertTrue(strikeVent(fight,retry,3,0)==Encounter.Counter.WEAKENED
                && strikeVent(fight,retry+9,3,0)==Encounter.Counter.WEAKENED
                && strikeVent(fight,retry+18,3,0)==Encounter.Counter.MISSED
                && strikeVent(fight,retry+19,-3,0)==Encounter.Counter.BROKEN, "Rotated rear opening");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void finalFloorSurvivesReloadButAllowsGuardCounter(GameTestHelper test) {
        var world = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var golem = new ForgeGolem(WoodlandFauna.GOLEM.get(),world);
        var origin = Vec3.atBottomCenterOf(CrownStone.FLOOR_CENTER);
        golem.setPos(origin);
        player.setPos(origin.add(0,0,3));
        var source = world.damageSources().playerAttack(player);
        var tag = new CompoundTag();
        golem.setHealth(185);
        golem.addAdditionalSaveData(tag);
        tag.putInt("ForgePhase",2);
        tag.remove("ForgeVented");
        golem.readAdditionalSaveData(tag);
        test.assertTrue(golem.hurt(source,500) && golem.getHealth()==111 && golem.infusionDue(3), "Burst skipped the pressure lock");
        golem.addAdditionalSaveData(tag);
        golem.readAdditionalSaveData(tag);
        test.assertTrue(golem.damageLimit()==0 && !golem.hurt(source,500)
                && golem.beginAttack(GUARD,player,world.getGameTime(),0)
                && !golem.hurt(source,6), "Reload or frontal hit opened guard");
        player.setPos(origin.add(0,0,-3));
        test.assertTrue(golem.hurt(source,6) && golem.move()==EXPOSED && golem.isAlive() && golem.getHealth()<30,
                "Rear counter was blocked at the floor");
        golem.addAdditionalSaveData(tag);
        golem.readAdditionalSaveData(tag);
        test.assertTrue(golem.move()==IDLE && golem.damageLimit()==golem.getHealth(), "Lost completed vent");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void pressureCadenceAndImpactBudget(GameTestHelper test) {
        var world = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var golem = new ForgeGolem(WoodlandFauna.GOLEM.get(),world);
        var tag = new CompoundTag();
        golem.addAdditionalSaveData(tag);
        test.assertTrue(golem.getMaxHealth()==555 && golem.damageLimit()==185 && !golem.infusionDue(3),
                "Missing first phase or free opening valve");
        tag.putInt("ForgeStep",2);
        golem.readAdditionalSaveData(tag);
        test.assertTrue(golem.infusionDue(10) && !golem.infusionDue(11), "Early valve out of reach");
        tag.putInt("ForgePhase",1);
        tag.putBoolean("ForgeVented",true);
        tag.putInt("ForgeStep",3);
        golem.readAdditionalSaveData(tag);
        test.assertTrue(!golem.infusionDue(3) && golem.beginAttack(QUICK,player,world.getGameTime(),0)
                && golem.infusionDue(3), "Repeat valve did not follow four moves");
        test.assertTrue(Math.abs(QUICK.strikeDamage(QUICK.combo.beats().getFirst().cue())-11.96f)<.001f
                && GUARD.strikeDamage(GUARD.combo.beats().getFirst().cue())==18
                && UNSEAL.strikeDamage(UNSEAL.combo.beats().getFirst().cue())<15
                && IDLE.ventDamage(555)==0, "Strike cap or normal damage changed");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void forgePrintsTrackDamageWindows(GameTestHelper test) {
        for (var move : new WardenMove[]{PRESS,REHEAT,CHASE,REACH,LOW,TEMPER,INFUSE,ECLIPSE}) {
            for (var beat : move.combo.beats()) {
                var cue = beat.cue();
                if (move.swings(beat) || beat.kind()==Edge.THRUST) continue;
                test.assertTrue(ForgeFields.marked(move,beat), "Missing print for "+move);
                if (ForgeFields.radial(beat.kind())) {
                    var arc=(Pattern.Arc)cue.shape();
                    test.assertTrue(ForgeFields.toothRadius(arc,1)-.43>=arc.inner(),
                            "Heat entered the safe opening");
                }
                if (move==PRESS || move==REHEAT) {
                    test.assertTrue(piston(cue,cue.warning())==0 && piston(cue,cue.impact()-7)==1
                            && piston(cue,cue.impact()-4)==1 && piston(cue,cue.impact())==0,
                            "Piston did not pause before impact");
                }
                var budget = new FxBudget(384);
                for (int age : new int[]{cue.warning()-1,cue.warning(),cue.impact()-1,cue.impact(),cue.end(),cue.impact()+11}) {
                    budget.reset(4);
                    var fx = ForgeFields.strike(beat,age,budget);
                    int[] vertices = new int[2];
                    fx.flush((point,u,v,paint) -> {
                        test.assertTrue(Double.isFinite(point.length()), "Non-finite forge geometry");
                        vertices[paint.material()==FxFields.Material.STAMP ? 0 : 1]++;
                    });
                    test.assertTrue(fx.pixel() && (vertices[0]>0)==cue.visible(age)
                            && (vertices[1]>0)==(age>=cue.impact() && age<cue.impact()+11)
                            && vertices[1]%24==0, "Mistimed print or partial shard for "+move+" at "+age);
                }
            }
        }
        test.succeed();
    }
}

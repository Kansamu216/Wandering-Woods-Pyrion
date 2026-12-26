package dev.kansamu.pyrion;

import dev.kansamu.boss.CombatRead;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.ForgeTactics.Pressure.*;
import static dev.kansamu.pyrion.WardenMove.*;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ForgePressureGameTest {
    private static final CombatRead.Habit STILL = new CombatRead.Habit(0,0,0,0);

    private static CombatRead.Habit strafe(int direction) {
        var read=new CombatRead();
        for (int i=0;i<8;i++) read.observeTarget(i,0,0,direction*.2*i,4,false,false);
        return read.observeTarget(8,0,0,direction*1.6,4,false,false);
    }

    @GameTest(template = "kiln_test")
    public static void forgeReadsActualSwingIntervals(GameTestHelper test) {
        var ai=new ForgeTactics();
        ai.watch(7);
        ai.cut(7,12);
        ai.cut(7,28);
        ai.cut(8,44);
        test.assertTrue(ai.pressure(7,44,1,3,false,STILL,CROSS)==null,"Predicted an input");
        ai.cut(7,44);
        test.assertTrue(ai.pressure(7,50,1,3,false,STILL,CROSS)==RHYTHM
                && ai.pressure(7,50,1,3,false,STILL,INFUSE)==null
                && ai.pressure(7,69,1,3,false,STILL,CROSS)==null,"Rhythm or cooldown");
        ai.cut(7,78);
        test.assertTrue(ai.pressure(7,79,1,3,false,STILL,CROSS)==null,"Stale swing tempo");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void forgeReadsRepeatedSide(GameTestHelper test) {
        var ai=new ForgeTactics();
        var right=strafe(1);
        ai.watch(7);
        ai.impact(7,right);
        var orbit=new CombatRead.Habit(0,.9,0,0,.18);
        var reverse=new CombatRead.Habit(0,-.9,0,0,-.18);
        float lead=ForgeTactics.sweepLead(LOW,4,orbit);
        test.assertTrue(lead>0 && lead<=.52f && ForgeTactics.sweepLead(LOW,4,reverse)==-lead
                && ForgeTactics.sweepLead(LOW,4,right)==0
                && ForgeTactics.sweepLead(GUARD,4,orbit)==0 && LOW.steer(12,lead,-1)==lead,
                "Spin failed to commit to the orbit's exit");
        ai.finish(7,QUICK,50,false);
        var base=ai.choose(1,1,4,QUICK,right,false,true,80,7,60);
        test.assertTrue(base==CROSS && ai.pressure(7,60,1,4,false,right,base)==FLANK,
                "Matching strafe did not change the opening");
        test.assertTrue(ai.pressure(7,60,1,4,false,strafe(-1),base)==null
                && ai.pressure(8,60,1,4,false,right,base)==null
                && ai.pressure(7,60,1,5.26,false,right,base)==null
                && ai.pressure(7,290,1,4,false,right,base)==null, "Wrong side, target, reach or expiry");
        ai.retainTarget(7);
        test.assertTrue(ai.pressure(7,61,1,4,false,right,base)==FLANK,"Sidestep erased the same target");
        ai.retainTarget(8);
        ai.watch(7);
        test.assertTrue(ai.pressure(7,61,1,4,false,right,base)==null,"Returning target inherited a read");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void forgePunishesRearCommitment(GameTestHelper test) {
        var ai=new ForgeTactics();
        ai.watch(7);
        ai.rearHit(7,20);
        ai.rearHit(7,20);
        ai.rearHit(8,27);
        test.assertTrue(ai.pressure(7,28,1,3,true,STILL,QUICK)==null,"Single or shared rear hit");
        ai.rearHit(7,32);
        test.assertTrue(ai.pressure(7,40,1,3,true,STILL,QUICK)==REAR
                && ai.pressure(7,40,1,3,false,STILL,QUICK)==null
                && ai.pressure(7,40,1,3,true,STILL,INFUSE)==null
                && ai.pressure(7,40,1,3,true,STILL,GUARD)==null
                && ai.pressure(7,65,1,3,true,STILL,QUICK)==null, "Rear commitment or protected opening");
        var beat=REAR.move.combo.beats().getFirst();
        test.assertTrue(REAR.move.steer(8,0,3)==0 && REAR.move.connects(beat,19,0,-3,0,0)
                && !REAR.move.connects(beat,18,0,-3,0,0) && !REAR.move.connects(beat,19,0,3,0,0),
                "Rear tell or locked facing changed");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void forgeBreaksDodgePatternOnce(GameTestHelper test) {
        var ai=new ForgeTactics();
        var retreat=new CombatRead.Habit(2,0,0,0);
        ai.watch(7);
        ai.finish(7,CROSS,50,false);
        test.assertTrue(ai.pressure(7,51,1,4,false,STILL,QUICK)==null,"Reacted to a single miss");
        ai.finish(7,QUICK,90,false);
        test.assertTrue(ai.pressure(7,95,1,4,false,STILL,CROSS)==SWEEP
                && ai.pressure(7,95,1,8,false,retreat,RUSH)==LEAP
                && ai.pressure(7,95,0,8,false,retreat,RUSH)==null
                && ai.pressure(7,95,1,8,false,STILL,RUSH)==null
                && ai.pressure(7,95,1,10.01,false,retreat,RUSH)==null, "Dodge response range or phase");
        ai.finish(7,CROSS,140,true);
        test.assertTrue(ai.pressure(7,141,1,4,false,STILL,QUICK)==null,"Hit retained misses");
        ai.watch(-1);
        ai.finish(7,VAULT,200,false);
        ai.watch(7);
        ai.finish(7,QUICK,240,false);
        test.assertTrue(ai.pressure(7,241,1,4,false,STILL,CROSS)==null,"Response fed another response");
        test.succeed();
    }
}

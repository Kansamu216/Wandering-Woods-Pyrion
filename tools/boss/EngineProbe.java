package dev.kansamu.pyrion;

import dev.kansamu.boss.Encounter;
import dev.kansamu.boss.BodyMotion;
import dev.kansamu.boss.RigMotion;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.CombatRead;
import dev.kansamu.boss.AttackExchange;
import dev.kansamu.boss.CombatDirector;
import dev.kansamu.boss.CombatDirector.Intent;
import dev.kansamu.boss.CombatWindows;
import dev.kansamu.boss.Pattern;
import java.util.List;
import java.util.UUID;
import static dev.kansamu.pyrion.WardenMove.*;

public final class EngineProbe {
    private static void tactics() {
        var ai=new ForgeTactics();
        var volley=ai.volley(8);
        var other=ai.volley(9);
        int tick=0;
        for (float fraction:new float[]{.5f,.4f,.3f,.2f,.2f}) {
            assert Math.abs(volley.multiplier(tick)-fraction)<.00001;
            assert other.multiplier(tick)==.5f;
            volley.hit(tick);
            tick+=20;
        }
        assert volley.multiplier(159)==.2f && volley.multiplier(160)==.5f;
        ai.ranged(8,100);
        other.hit(100);
        ai.struck(8,110);
        assert ai.volley(8).multiplier(111)==.5f && ai.volley(9).multiplier(111)==.4f;
        assert !ai.pursuing(8,111);
        ai.forgetExpired(180);
        assert ai.volley(9).multiplier(180)==.5f;
        var read=new CombatRead();
        for (int i=0;i<15;i++) {
            var still=read.observeTarget(i,i*.2,i*.15,0,7,false,false);
            assert Math.abs(still.retreat())<.001 && Math.abs(still.orbit())<.001;
        }
        var strafe=new CombatRead.Habit(0,0,0,0,.22);
        float single=ForgeTactics.aimShot(CINDER,0,12,strafe);
        float twin=ForgeTactics.aimShot(SPLIT,0,12,strafe);
        assert single>twin && twin>0;
        assert Math.abs(12*Math.tan(twin)+splitOffset(12)-.22*15)<.01;
        assert ForgeTactics.aimShot(CINDER,0,12,new CombatRead.Habit(0,0,0,0,-.22))<0;
        var aim=ForgeSalvo.aimedWave(0,18,0);
        assert ForgeSalvo.hits(aim,18,0,0) && !ForgeSalvo.hits(0,18,0,0);
        assert !ForgeSalvo.hits(aim,18,0,5);
        assert !ForgeSalvo.canPrime(REACH,2,8) && ForgeSalvo.canPrime(REACH,14,8);
        assert !ForgeSalvo.canPrime(REACH,14,2) && !ForgeSalvo.canPrime(FLASH,3,10);
        assert ai.choose(2,2,15,IDLE,strafe,false,true,20,4,50)==SPLIT;
        ai.finish(4,SPLIT,51,false);
        assert ai.choose(2,2,15,IDLE,strafe,false,true,20,4,52)==CINDER;
        assert ai.choose(2,2,15,IDLE,strafe,false,true,20,5,52)==SPLIT;
        assert ai.choose(2,2,15,IDLE,strafe,false,true,20,4,291)==SPLIT;
        ai.missileHit(8,300);
        assert ai.choose(2,2,9,IDLE,strafe,false,true,20,8,301)==VAULT;
        assert ai.choose(2,2,9,IDLE,strafe,false,true,20,8,360)
                ==ai.choose(2,2,9,IDLE,strafe,false,true,20,9,301);
        for (int t=1;t<=15;t++) {
            float travel=RUSH.advance(t,4.7f)-RUSH.advance(t-1,4.7f);
            assert travel>=0 && travel<.6f;
        }
        for (var move:WardenMove.values()) {
            if (move.ignition()<0) continue;
            assert move.boost(move.ignition())>0 && move.boost(move.duration())==0;
        }
        var calm=new CombatRead.Habit(0,0,0,0);
        ai=new ForgeTactics();
        ai.ranged(8,20);
        assert ai.pursuing(8,109) && !ai.pursuing(9,109) && !ai.pursuing(8,110);
        assert ai.choose(1,2,9,IDLE,calm,false,true,91,8,25)==RUSH;
        assert ai.choose(1,2,12,IDLE,calm,false,true,91,8,25)==REACH;
        assert ai.choose(1,2,18,IDLE,calm,false,true,91,8,25)==CINDER;
        assert ai.choose(1,2,3,IDLE,calm,false,true,29,8,25)==TEMPER;
        ai.opened(IDLE,61);
        assert ai.reply(QUICK,1,18,0,3,0,calm,8,40)==IDLE;
        ai.struck(8,41);
        assert ai.reply(QUICK,1,20,0,3,0,calm,9,42)==IDLE;
        assert ai.reply(QUICK,1,20,0,3,0,calm,8,42)==FLASH;
        ai.flashed(1,42);
        assert ai.reply(QUICK,1,20,0,3,0,calm,8,43)==IDLE;
        for (int roll=0;roll<100;roll++) {
            assert ai.choose(0,2,3,IDLE,calm,false,true,roll,8,160)!=FLASH;
            assert ai.choose(1,2,3,IDLE,calm,false,true,roll,8,160)!=FLASH;
            assert ai.choose(2,2,3,IDLE,calm,false,true,roll,8,160)!=FLASH;
        }
    }
    enum TestMove implements Encounter.Move {
        REST, SHIFT, BEAM;
        public int duration() { return 12; }
    }
    private static void rig() {
        var start=new RigMotion.Angles(0,0,(float)Math.toRadians(179));
        var end=new RigMotion.Angles(0,0,(float)Math.toRadians(-179));
        var middle=RigMotion.blend(start,end,.5f);
        assert Math.abs(Math.abs(middle.z())-Math.PI)<.00001;
        var spin=new RigMotion.Angles(.2f,(float)(2*Math.PI+.1),-.3f);
        var rest=new RigMotion.Angles(.2f,.1f,-.3f);
        var m=RigMotion.blend(rest,spin,.4f);
        assert Math.abs(m.y()-.1)<.00001 && Math.abs(m.x()-.2)<.00001 && Math.abs(m.z()+.3)<.00001;
        for (int i=0;i<=240;i++) {
            double d=i*.1;
            var bend=RigMotion.reach(11,10,d);
            assert Math.abs(Math.hypot(11+10*Math.cos(bend.elbow()),10*Math.sin(bend.elbow()))
                    -Math.clamp(d,1,21))<1e-6;
            assert Double.isFinite(bend.shoulder());
        }
        var move=new Curve.Track(0,0,4,1,10,0);
        for(int i=0;i<=60;i++) {
            float t=i/3f;
            float sample=RigMotion.follow(move,t,1.5f,.18f);
            if (i%2==0) assert sample==RigMotion.follow(move,(i/2)*20f/30,1.5f,.18f);
            assert sample==RigMotion.follow(move,(i*2)*20f/120,1.5f,.18f);
            assert RigMotion.weight(t,0,10)>=0 && RigMotion.weight(t,0,10)<=1;
        }
        System.out.println("RigMotion passed: quaternion seam, turns, IK reach and secondary motion");
    }

    private static void bodyMotion() {
        for (int fps:new int[]{30,60,120}) {
            var rig=new BodyMotion(2,2);
            // The same contact holds through translation, turning, a clip change and a second render pass.
            for(int i=0;i<=fps;i++) {
                double time=20.0*i/fps;
                float heading=(float)(time*.021);
                double x=8000000+time*.016,z=-7000000+time*.01;
                var clip=time<6 ? IDLE : QUICK;
                rig.begin(clip,time,4,x,z,heading,1f/16);
                var a=rig.joint(0,clip==IDLE ? 0 : 4,0,0,0,0,clip==IDLE ? 3.10f : -3.10f);
                var b=rig.joint(1,0,clip==IDLE ? 2 : -1,0,.3f,0,0);
                var foot=rig.foot(0,3,0,1,.2f,0,false,20);
                rig.foot(1,-3,3,0,0,0,true,20);
                assert Math.abs(x+(foot.x()*Math.cos(heading)+foot.z()*Math.sin(heading))/16-8000000-3./16)<1e-5;
                assert Math.abs(z+(foot.z()*Math.cos(heading)-foot.x()*Math.sin(heading))/16+7000000-1./16)<1e-5;
                assert Math.abs(foot.yaw()+heading-.2)<1e-5;
                assert rig.support().weight()==1 && rig.support().x()==foot.x();
                assert Math.abs(a.rotation().z())>=3.09;
                if(time>=6 && time<7) assert a.x()<1.5 && b.y()>1;
                if(time>=10) assert a.x()==4 && b.y()==-1;
                rig.begin(clip,time,4,x,z,heading,1f/16);
                assert rig.joint(0,0,0,0,0,0,0).equals(a);
                assert rig.foot(0,3,0,1,.2f,0,false,20).equals(foot);
            }
            rig.begin(QUICK,21,4,8000000.4,-7000000,.31f,1f/16);
            rig.foot(0,1,3,0,0,0,true,20);
            rig.foot(1,-1,4,0,0,0,true,20);
            assert rig.support().weight()==0;
            rig.begin(QUICK,22,4,0,0,0,1f/16);
            assert rig.foot(0,1,0,0,0,0,false,20).x()==1;
            rig.begin(IDLE,1,4,0,0,0,1f/16);
            assert rig.joint(0,9,0,0,0,0,0).x()==9;
        }
        for(int i=-100;i<=100;i++){
            float u=i*.01f;
            var step=BodyMotion.stride(u,.55f,20);
            assert Math.abs(step.forward()-BodyMotion.stride(u+1,.55f,20).forward())<.0001f;
            if(u>=0 && u<=.55f) assert Math.abs(step.forward()+20*u-5.5f)<.00001f && step.lift()==0;
        }
        System.out.println("BodyMotion passed: 30/60/120 fps, world anchors, support, handoff, duplicate pass and seek");
    }

    private static void director() {
        var ai = new CombatDirector();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        for (int i=0;i<18;i++) ai.observe(i,a,0,0,0,1,5,true,false,false,true);
        var decision = ai.commit(17,16);
        assert decision.intent()==Intent.FLUSH;
        for (int i=18;i<33;i++) {
            ai.observe(i,a,0,0,0,1+(i-17)*.22,5,false,false,false,true);
            assert ai.commit(i,16)==decision;
        }
        ai.observe(33,a,0,0,0,4.5,5,false,false,false,true);
        assert ai.commit(33,10).intent()==Intent.INTERCEPT;
        assert Math.abs(ai.lead(33,10,1.35).y()-1.35)<.00001;
        for (int i=34;i<=43;i++) ai.observe(i,a,0,0,0,4.5+(i-33)*.2,5,false,false,false,true);
        assert ai.commit(43,10).intent()==Intent.BASE;
        for (int i=44;i<=53;i++) ai.observe(i,a,0,0,0,6.5,5+(i-43)*.28,false,false,false,true);
        assert ai.commit(53,10).intent()==Intent.PURSUE;
        assert ai.lead(53,4,1.35).z()>.9;
        ai.observe(54,b,0,0,1,2,3,true,false,true,true);
        assert ai.lead(54,10,1.35).equals(CombatDirector.Lead.NONE);
        ai.forget();
        assert ai.lead(55,7,1.35).equals(CombatDirector.Lead.NONE);
        ai.reset();
        for (int i=0;i<20;i++) ai.observe(i,a,i*.35,0,0,0,4,false,false,true,true);
        assert ai.commit(19,1).intent()==Intent.CLOSE;
        ai.observe(20,a,0,0,15,0,4,true,false,false,true);
        assert ai.commit(20,1).intent()==Intent.BASE;
        for (int i=21;i<38;i++) ai.observe(i,a,0,0,15,0,4,false,true,false,true);
        assert ai.commit(37,10).intent()==Intent.PURSUE;

        var exchange=new AttackExchange<StagMove>();
        exchange.begin(a,StagMove.SWEEP,12);
        exchange.landed(b);
        assert exchange.finish(a,StagMove.SWEEP,12)==AttackExchange.Result.MISSED;
        exchange.begin(b,StagMove.CHARGE,24);
        exchange.parried(b);
        exchange.landed(b);
        assert exchange.finish(b,StagMove.CHARGE,24)==AttackExchange.Result.PARRIED;
        exchange.begin(a,StagMove.CHARGE,36);
        assert exchange.finish(b,StagMove.CHARGE,36)==AttackExchange.Result.NONE;
        exchange.begin(a,StagMove.SWEEP,48);
        assert exchange.finish(a,StagMove.SWEEP,47)==AttackExchange.Result.NONE;
        var still=new CombatRead.Habit(0,0,0,0);
        assert StagMove.adjust(StagMove.HEAVY,StagMove.SWEEP,3.5,still,1)==StagMove.STAMP;
        assert StagMove.adjust(StagMove.TIDE,StagMove.SWEEP,3.5,still,1)==StagMove.TIDE;
        assert StagMove.adjust(StagMove.HEAVY,StagMove.CHARGE,4,still,0)==StagMove.HEAVY;

        var windows = new CombatWindows();
        windows.contact(a,100,10,26);
        windows.contact(b,100,8,0);
        assert windows.protectedAt(a,109) && !windows.protectedAt(a,110);
        assert !windows.canCounter(b,100) && !windows.protectedAt(b,108);
        windows.contact(a,111,8,0);
        assert windows.canCounter(a,125) && !windows.canCounter(a,126);
        windows.spent(a);
        assert !windows.canCounter(a,112) && windows.protectedAt(a,112);
        windows.reset();
        assert !windows.protectedAt(a,112);
        System.out.println("CombatDirector passed: commitment, spacing, vertical swim, target switch, parry");
    }

    public static void main(String[] args) {
        director();
        rig();
        bodyMotion();
        tactics();
        var fight = new Encounter<>(TestMove.REST, List.of(new Encounter.Threshold<>(.75,TestMove.SHIFT),
                new Encounter.Threshold<>(.25,TestMove.SHIFT)));
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        assert fight.cast(TestMove.BEAM,10,0);
        assert !fight.cast(TestMove.BEAM,11,0);
        assert fight.contact(0,a) && !fight.contact(0,a) && fight.contact(0,b);
        var initial=fight.frame();
        assert fight.steer(initial,.42f) && fight.frame().start()==10 && !fight.contact(0,a);
        assert !fight.steer(initial,.28f) && !fight.steer(fight.frame(),Float.NaN);
        assert fight.contact(1,a) && !fight.contact(0,b);
        assert fight.advance(12,.2) && !fight.advance(12,.2);
        assert fight.frame().phase()==1 && fight.frame().transforming() && !fight.contact(0,a);
        assert fight.frame().age(15,.5f)==3.5f;
        fight.advance(24,.2);
        assert fight.frame().phase()==2 && fight.frame().start()==24;
        fight.restore(2);
        fight.advance(26,.9);
        assert fight.frame().move()==TestMove.REST && fight.frame().phase()==2;
        var stag = StagMove.create();
        assert stag.cast(StagMove.CHARGE,0,90);
        stag.advance(23,.5);
        assert stag.frame().move()==StagMove.EVOLVE;
        stag.advance(77,.45);
        assert stag.frame().move()==StagMove.IDLE && stag.frame().phase()==1;
        var rule = StagMove.ROOT_BIND;
        assert stag.counter(rule,78,3)==Encounter.Counter.MISSED;
        stag.advance(79,48.0/160);
        assert stag.frame().move()==StagMove.RENEW;
        assert stag.counter(rule,79,1)==Encounter.Counter.WEAKENED;
        assert stag.counter(rule,88,1)==Encounter.Counter.MISSED;
        assert stag.counter(rule,89,1)==Encounter.Counter.WEAKENED;
        assert stag.counter(rule,99,1)==Encounter.Counter.BROKEN;
        assert stag.frame().move()==StagMove.STAGGER && stag.pressure()==0;
        stag.advance(154,.2);
        assert stag.frame().move()==StagMove.IDLE && stag.nextThreshold()==0;
        stag.restore(1);
        stag.advance(1000,.3);
        assert stag.counter(rule,1098,1)==Encounter.Counter.WEAKENED;
        assert stag.counter(rule,1099,3)==Encounter.Counter.BROKEN;
        assert stag.counter(rule,1099,3)==Encounter.Counter.MISSED;
        stag.restore(1);
        stag.advance(2000,.3);
        assert stag.counter(rule,2100,3)==Encounter.Counter.MISSED;
        stag.advance(2100,.3);
        assert stag.frame().move()==StagMove.IDLE;
        stag.advance(2101,1);
        stag.advance(2102,.01);
        assert stag.frame().phase()==2 && stag.frame().move()==StagMove.IDLE;
        assert StagMove.choose(true,0,12)==StagMove.FORK;
        assert StagMove.choose(true,2,3)==StagMove.TIDE;
        assert !StagMove.CHARGE.cues(23).getFirst().hits(23,0,12,0);
        assert StagMove.CHARGE.cues(23).getFirst().hits(23,0,1,0);
        var roots=StagMove.FORK.cues(30);
        assert roots.stream().anyMatch(c -> c.hits(30,0,8,0));
        assert roots.stream().noneMatch(c -> c.hits(30,2,9,0) || c.hits(29,0,8,0));
        assert StagMove.SWEEP.cues(14).getFirst().hits(14,0,3,0);
        assert !StagMove.SWEEP.cues(14).getFirst().hits(14,0,-3,0);
        for (var move : StagMove.values()) {
            for (int t=0;t<move.duration();t++) for (var cue : move.cues(t)) {
                assert cue.end() <= move.duration();
                cue.shape().trace((x,z,u,v) -> { assert Double.isFinite(x+z+u+v); });
                if (move==StagMove.TIDE) assert !cue.hits(t,0,3.4,0);
                if (move.stomp()) assert !cue.hits(t,0,3,1);
            }
        }
        assert StagMove.choose(true,4,5) == StagMove.ECHO;
        var echo = StagMove.create();
        assert echo.cast(StagMove.ECHO,0,0);
        int waves = 0;
        for (int tick=0;tick<StagMove.ECHO.duration();tick++) {
            var wave = StagMove.ECHO.cues(tick).getFirst();
            if (wave.hits(tick,0,3,0) && echo.contact(wave.pulse(),a)) waves++;
            if (tick>=32 && tick<48) assert !wave.live(tick);
        }
        assert waves==2;
        var quiet=new CombatRead.Habit(0,0,0,0);
        var antlers=StagMove.SWEEP;
        assert antlers.finish(false,19,0,3,0,quiet)==antlers;
        assert antlers.finish(true,19,0,3,0,quiet)==StagMove.RETURN;
        assert antlers.finish(true,19,0,6,0,quiet)==StagMove.BOUND;
        assert antlers.finish(true,19,0,-3,0,quiet)==StagMove.BUCK;
        assert antlers.finish(true,19,3,0,0,quiet)==antlers;
        assert antlers.finish(true,20,0,3,0,quiet)==antlers;
        assert StagMove.CHARGE.steer(3,0,2)>0 && StagMove.CHARGE.steer(15,0,2)==0;
        assert StagMove.BOUND.steer(24,0,2)>0 && StagMove.BOUND.steer(28,0,2)==0;
        assert StagMove.BOUND.airborne(33)==1 && StagMove.BOUND.airborne(39)==0;
        for (var variant: List.of(StagMove.RETURN,StagMove.BUCK,StagMove.BOUND)) {
            var hunt=StagMove.create();
            assert hunt.cast(antlers,10,.4f);
            assert hunt.advance(24,1) && hunt.contact(0,a);
            assert !hunt.branch(hunt.frame(),24,variant);
            assert hunt.advance(29,1) && hunt.branch(hunt.frame(),29,variant);
            assert hunt.frame().start()==10 && hunt.frame().yaw()==.4f;
            assert !hunt.contact(0,a) && hunt.contact(1,a);
            assert hunt.advance(30,.5) && hunt.frame().move()==StagMove.EVOLVE;
            for (float t=0;t<=StagMove.DECIDE;t+=.25f) assert antlers.rack(t)==variant.rack(t);
        }
        var kick=StagMove.BUCK.cues(32).getFirst();
        assert StagMove.BUCK.connects(kick,32,0,-3,0,0) && !StagMove.BUCK.connects(kick,32,0,3,0,0);
        var firstPass=antlers.cues(14).getFirst();
        assert antlers.connects(firstPass,14,2,2,0,0) && !antlers.connects(firstPass,14,-2,2,0,0);
        var secondPass=StagMove.RETURN.cues(33).getFirst();
        assert StagMove.RETURN.connects(secondPass,33,-2,2,0,0) && !StagMove.RETURN.connects(secondPass,33,2,2,0,0);
        assert !StagMove.FORK.connects(roots.getFirst(),30,0,15,0,0);
        assert StagMove.FORK.connects(roots.getFirst(),43,0,15,0,0);
        assert !StagMove.FORK.connects(roots.getFirst(),43,0,2,0,0);
        assert !StagMove.BOUND.connects(StagMove.BOUND.cues(42).getFirst(),42,0,3,1,0);
        var golem = WardenMove.create();
        golem.advance(1,2.0/3);
        assert golem.frame().move()==WardenMove.UNSEAL;
        assert !golem.interrupt(golem.frame(),2,WardenMove.EXPOSED);
        assert !golem.contact(0,a);
        assert !golem.steer(golem.frame(),1);
        long firstBlast=1+ForgeSalvo.FIRST_BLAST;
        golem.advance(firstBlast-ForgeSalvo.FUSE,1.0/3);
        assert !golem.contact(0,a);
        golem.advance(firstBlast,1.0/3);
        assert golem.frame().move()==WardenMove.UNSEAL;
        assert golem.contact(0,a) && !golem.contact(0,a) && golem.contact(0,b);
        assert !golem.contact(1,a);
        golem.advance(firstBlast+ForgeSalvo.PERIOD,1.0/3);
        assert golem.contact(1,a);
        long third=1+WardenMove.UNSEAL.duration();
        golem.advance(third,1.0/3);
        assert golem.frame().move()==WardenMove.OVERDRIVE;
        for (var wave:WardenMove.OVERDRIVE.combo.beats()) {
            int id=wave.cue().pulse();
            golem.advance(third+wave.cue().impact(),.3);
            assert golem.contact(id,a) && !golem.contact(id,a);
            for (var site:ForgeSalvo.wave(id)) {
                assert ForgeSalvo.hits(id,site.x(),0,site.z());
                assert !ForgeSalvo.hits(id,site.x(),4,site.z());
            }
        }
        assert ForgeSalvo.hits(0,0,0,0) && !ForgeSalvo.hits(1,0,0,0);
        assert ForgeSalvo.height(ForgeSalvo.FLIGHT)==0 && ForgeSalvo.progress(ForgeSalvo.FLIGHT)==1;
        assert ForgeSalvo.progress(19)==1 && ForgeSalvo.height(24)>4 && ForgeSalvo.height(31)>1;
        for (int i=0;i<ForgeSalvo.wave(1).size();i++) {
            float previous=-10;
            for (float t=0;t<=ForgeSalvo.FLIGHT;t+=.125f) {
                float local=ForgeSalvo.flightTime(t,i);
                assert local>previous && local<=t;
                assert t==ForgeSalvo.FLIGHT || ForgeSalvo.height(local)>0;
                previous=local;
            }
            assert previous==ForgeSalvo.FLIGHT;
        }
        for (double distance:new double[]{0,3,12,35}) {
            for (float t=0;t<ForgeSalvo.FLIGHT;t+=.125f)
                assert Math.abs(ForgeSalvo.pitch(t,distance)-ForgeSalvo.pitch(t+.125f,distance))<.12;
            assert Math.abs(ForgeSalvo.pitch(ForgeSalvo.FLIGHT,distance)-Math.PI/2)<.0001;
        }
        assert ForgeSalvo.height(32.25f)<0 && ForgeSalvo.height(32.5f)<ForgeSalvo.height(33.5f);
        assert ForgeJoints.rebound(0)==0 && ForgeJoints.rebound(1.8f)==1 && ForgeJoints.rebound(7)==0;
        for (int height=8;height<=52;height++) {
            for (double roll=-Math.PI;roll<Math.PI;roll+=.07) {
                float y=(float)Math.cos(roll), z=(float)Math.sin(roll);
                float angle=ForgeJoints.bladeFloor(height,y,z);
                double clearance=height+54*Math.sin(angle)+((y>0 ? 4 : 7)*y-Math.abs(z))*Math.cos(angle);
                assert clearance>-.001 : "blade point crossed floor";
                for (int i=0;i<7;i++) {
                    double centre=i<4 ? 0 : (i-3)*(i-3)*.55;
                    double half=i<5 ? 4 : 4-(i-4)*1.2;
                    double edge=centre+(y>0 ? -half-1.65 : half+.3);
                    double bottom=height+(15+6*i)*Math.sin(angle)+(edge*y-1.65*Math.abs(z))*Math.cos(angle);
                    assert bottom>-.001 : "blade segment crossed floor";
                }
            }
        }
        for (float pitch=-.45f;pitch<=.46f;pitch+=.01f) {
            var ankle=ForgeJoints.roll(pitch);
            double pivot=pitch>0 ? 9.1 : -5.2;
            assert Math.abs(ankle.height()-4.1*Math.cos(pitch)-pivot*Math.sin(pitch))<.0001;
            assert Math.abs(ankle.forward()-4.1*Math.sin(pitch)+pivot*Math.cos(pitch)-pivot)<.0001;
        }
        for (var action:WardenMove.values()) {
            for (float t=0;t<action.duration();t+=.125f) {
                var l=ForgeJoints.step(action,t,3,-1);
                var r=ForgeJoints.step(action,t,3,1);
                assert l.lift()*r.lift()==0 : action;
            }
        }
        for (int side:new int[]{-1,1}) {
            for (int step=-12;step<=12;step++) {
                float yaw=step*.05f;
                var leg=ForgeJoints.solve(side,yaw,yaw*.18f,side*8,-24,side*4);
                double down=ForgeJoints.THIGH*Math.cos(leg.hip())+(ForgeJoints.SHIN+leg.extension())*Math.cos(leg.hip()+leg.knee());
                double fwd=-ForgeJoints.THIGH*Math.sin(leg.hip())-(ForgeJoints.SHIN+leg.extension())*Math.sin(leg.hip()+leg.knee());
                assert Math.abs(leg.x()+down*Math.sin(leg.spread())-side*8)<.001;
                assert Math.abs(leg.y()-down*Math.cos(leg.spread())+24)<.001;
                assert Math.abs(leg.z()+fwd-side*4)<.001;
                assert leg.knee()>.04 && leg.extension()>=0 && leg.extension()<=2.6;
            }
        }
        long resume=third+WardenMove.OVERDRIVE.duration();
        golem.advance(resume,.3);
        assert golem.cast(WardenMove.FLURRY,resume+1,0);
        var locked = golem.frame();
        assert golem.interrupt(locked,resume+14,WardenMove.EXPOSED);
        assert !golem.interrupt(locked,resume+15,WardenMove.EXPOSED);
        assert WardenMove.POSTURE.behind(0,-3,0) && !WardenMove.POSTURE.behind(0,3,0);
        assert WardenMove.POSTURE.parried(true,15,.9) && !WardenMove.POSTURE.parried(true,16,.9);
        assert !WardenMove.POSTURE.parried(true,10,-1);
        assert !WardenMove.LOW.combo.active(22).hits(22,0,6,.8,0);
        assert !WardenMove.ECLIPSE.combo.active(30).hits(30,0,3,0,0);
        assert WardenMove.ECLIPSE.combo.active(56).hits(56,0,3,0,0);
        assert WardenMove.release(5.75)==WardenMove.DELAY && WardenMove.release(6)==WardenMove.CHASE;
        assert WardenMove.QUICK.followUp(0,19,0,-3,0)==WardenMove.BACKDRAFT;
        assert WardenMove.QUICK.followUp(0,19,0,3,0)==WardenMove.IDLE;
        assert WardenMove.QUICK.offhandOpening(1,19,0,3,0);
        assert !WardenMove.QUICK.offhandOpening(0,19,0,3,0);
        assert WardenMove.QUICK.followUp(2,19,0,-3,0)==WardenMove.BACKDRAFT;
        assert WardenMove.QUICK.followUp(2,19,0,4,0)==WardenMove.IDLE;
        assert WardenMove.RUSH.offhandOpening(1,35,0,3,0);
        assert !WardenMove.RUSH.offhandOpening(2,36,0,3,0);
        assert WardenMove.FLASH.followUp(2,17,0,3,0)==WardenMove.IDLE;
        assert !WardenMove.VAULT.offhandOpening(0,38,0,2,0);
        assert WardenMove.VAULT.offhandOpening(1,38,0,2,0);
        assert !WardenMove.VAULT.offhandOpening(2,38,0,3,0);
        for (var thrust:new WardenMove[]{WardenMove.CROSS_THRUST,WardenMove.RUSH_THRUST}) {
            int tick=thrust.combo.beats().getLast().cue().impact()+5;
            assert thrust.offhandOpening(2,tick,-2,2,0);
            assert !thrust.offhandOpening(2,tick,2,2,0);
            assert thrust.offhandOpening(1,tick,-2,2,0);
            assert thrust.offhandOpening(2,tick+5,-2,2,0);
            assert !thrust.offhandOpening(2,tick+6,-2,2,0);
        }
        var flash=WardenMove.FLASH.combo.beats().getFirst();
        assert flash.kind()==WardenMove.Edge.GOLD && WardenMove.direction(flash.cue())<0;
        for (int t=0;t<WardenMove.FLASH.duration();t++) {
            assert WardenMove.FLASH.steer(t,.1f,-.9f)==.1f;
            for (int i=0;i<5;i++) {
                float size=WardenMove.shardSize(i,t,0);
                if (flash.cue().live(t)) assert size==1;
                if (t<=2 || t>=17) assert size==0;
                assert WardenMove.shardSize(i,t,4)==0;
            }
        }
        assert flash.cue().impact()==8;
        assert !WardenMove.FLASH.connects(flash,7,0,3,0,0);
        assert WardenMove.FLASH.connects(flash,8,-1,3,0,0);
        assert !WardenMove.FLASH.connects(flash,8,2,2,0,0);
        assert WardenMove.FLASH.connects(flash,9,2,2,0,0);
        assert !WardenMove.FLASH.connects(flash,9,0,-3,0,0);
        assert WardenMove.BACKDRAFT.combo.active(19).hits(19,0,-3,0,0);
        assert !WardenMove.BACKDRAFT.combo.active(19).hits(19,0,-3,.8,0);
        for (var opener:List.of(WardenMove.REACH,WardenMove.DELAY,WardenMove.CHASE)) {
            int at=opener.combo.beats().getFirst().cue().impact()+6;
            assert opener.followUp(0,at,-3,1,0)==WardenMove.IDLE;
            assert opener.followUp(1,at,-3,1,0)==WardenMove.PRESS;
            assert opener.followUp(2,at,-3,1,0)==WardenMove.REHEAT;
            assert opener.followUp(2,at,3,1,0)==WardenMove.IDLE;
            assert opener.followUp(2,at+1,-3,1,0)==WardenMove.IDLE;
            assert opener.followUp(2,at,1,3,(float)Math.PI/2)==WardenMove.REHEAT;
        }
        assert WardenMove.REHEAT.followUp(2,19,-3,1,0)==WardenMove.IDLE;
        assert WardenMove.REHEAT.combo.active(13).hits(13,-2,2,0,0);
        assert WardenMove.REHEAT.combo.active(38).hits(38,-2,2,0,0);
        assert !WardenMove.REHEAT.combo.active(38).hits(38,2,2,0,0);
        var read = new CombatRead();
        for (int t=0;t<5;t++) assert !read.observe(t,4,0,false,true).recovering();
        var brain=new ForgeTactics();
        var potion = read.observe(5,4,0,false,true);
        assert potion.recovering();
        assert brain.choose(1,3,4,WardenMove.QUICK,potion,true,true,90,1,20)==WardenMove.QUICK;
        assert brain.choose(1,3,8,WardenMove.QUICK,potion,true,true,90,1,20)==WardenMove.INTERCEPT;
        assert brain.choose(1,3,4,WardenMove.QUICK,potion,false,true,90,1,20)!=WardenMove.INTERCEPT;
        assert !read.observe(7,4,0,false,true).recovering();
        for(int t=8;t<28;t++) read.observe(t,4+.24*(t-8),0,false,false);
        var retreat=read.observe(28,8.8,0,false,false);
        assert retreat.withdrawing();
        var calm=new CombatRead.Habit(0,0,0,0);
        assert brain.choose(0,1,3,WardenMove.QUICK,calm,true,true,5,1,20)==WardenMove.SKIM;
        assert brain.choose(1,2,7,WardenMove.RUSH,calm,true,true,70,1,20)==WardenMove.VAULT;
        assert brain.choose(2,3,4,WardenMove.DRAW,calm,true,true,29,1,20)==WardenMove.TEMPER;
        assert brain.choose(2,2,11,WardenMove.CINDER,calm,true,true,70,1,20)==WardenMove.SPLIT;
        assert WardenMove.SKIM.finish(26,0,3,0,calm)==WardenMove.SKIM_RETURN;
        assert WardenMove.SKIM.finish(26,0,3,0,retreat)==WardenMove.SKIM;
        assert WardenMove.SKIM.finish(26,3,0,0,calm)==WardenMove.SKIM;
        var hop=WardenMove.create();
        assert hop.cast(WardenMove.SKIM,10,0) && hop.advance(36,1);
        assert hop.branch(hop.frame(),36,WardenMove.SKIM_RETURN);
        for (int t=0;t<=26;t++) {
            assert WardenMove.SKIM.sequence(t).equals(WardenMove.SKIM_RETURN.sequence(t));
            assert WardenMove.SKIM.advance(t,3)==WardenMove.SKIM_RETURN.advance(t,3);
        }
        var twin=WardenMove.SPLIT.combo.beats().getFirst();
        assert !WardenMove.SPLIT.connects(twin,29,0,12,0,0);
        assert WardenMove.SPLIT.connects(twin,29,WardenMove.splitOffset(12),12,0,0);
        assert WardenMove.SPLIT.connects(twin,29,-WardenMove.splitOffset(12),12,0,0);
        var flight=new ForgeSalvo.Guidance(0,false);
        assert flight.steer(0,10,2).yaw()==ForgeSalvo.TURN;
        assert flight.steer(0,0,-8).locked();
        assert flight.steer(0,0,3).steer(2,9,1).yaw()==0;
        assert flight.steer(ForgeSalvo.BURN,10,2).yaw()==0;
        assert WardenMove.CROSS.finish(17,0,3,0,calm)==WardenMove.CROSS_LOW;
        assert WardenMove.CROSS.finish(17,0,4.6,0,calm)==WardenMove.CROSS;
        assert WardenMove.CROSS.finish(17,0,4.6,0,retreat)==WardenMove.CROSS_THRUST;
        assert WardenMove.CROSS.finish(18,0,6,0,retreat)==WardenMove.CROSS;
        assert WardenMove.CROSS.finish(17,0,-3,0,calm)==WardenMove.CROSS;
        assert WardenMove.RUSH.finish(35,6,0,(float)Math.PI/2,calm)==WardenMove.RUSH_THRUST;
        assert WardenMove.RUSH.finish(35,6,0,0,retreat)==WardenMove.RUSH;
        assert !WardenMove.CROSS_LOW.combo.active(31).hits(31,0,3,.85,0);
        var point=WardenMove.CROSS_THRUST.combo.active(35);
        assert point.hits(35,0,5,0,0) && !point.hits(35,1.4,3,0,0);
        for (var result:List.of(WardenMove.CROSS_LOW,WardenMove.CROSS_THRUST,WardenMove.RUSH_THRUST)) {
            var opener=result.rushing() ? WardenMove.RUSH : WardenMove.CROSS;
            int decision=result.rushing() ? 35 : 17;
            for (float t=0;t<=decision;t+=.25f) {
                assert opener.sequence(t).equals(result.sequence(t));
                assert opener.advance(t,3)==result.advance(t,3) && opener.lateral(t)==result.lateral(t);
                assert opener.steer((int)t,.2f,1)==result.steer((int)t,.2f,1);
            }
            var duel=WardenMove.create();
            assert duel.cast(opener,200,.3f);
            var start=duel.frame();
            int pulse=result.rushing() ? 1 : 0;
            assert duel.advance(200+decision-2,1);
            assert duel.contact(pulse,a);
            assert !duel.branch(start,200+decision-2,result);
            assert !duel.branch(start,200+decision,result);
            assert duel.advance(200+decision,1);
            assert !duel.branch(start,200+decision,WardenMove.FLURRY);
            assert duel.branch(start,200+decision,result);
            assert duel.frame().yaw()==.3f && duel.frame().start()==200;
            assert !duel.contact(pulse,a) && duel.contact(pulse+1,a);
            assert !duel.branch(start,200+decision,opener);
            assert duel.advance(201+decision,1) && !duel.branch(duel.frame(),201+decision,opener);
        }
        assert brain.choose(1,3,8.8,WardenMove.QUICK,retreat,false,true,89,1,20)==WardenMove.RUSH;
        assert brain.choose(1,3,14,WardenMove.QUICK,retreat,false,true,89,1,20)==WardenMove.CINDER;
        for(int t=30;t<50;t++) read.observe(t,3,0,true,false);
        assert brain.choose(0,2,3,WardenMove.IDLE,read.observe(50,3,0,true,false),true,true,60,1,20)==WardenMove.GUARD;
        for(int t=60;t<80;t++) read.observe(t,3,.1*t,false,false);
        assert brain.choose(1,2,3,WardenMove.IDLE,read.observe(80,3,8,false,false),true,true,52,1,20)==WardenMove.LOW;
        var bolt=WardenMove.CINDER.combo.beats().getFirst();
        assert !WardenMove.CINDER.connects(bolt,18,0,12,0,0);
        assert WardenMove.CINDER.connects(bolt,25,0,12,0,0);
        assert !WardenMove.CINDER.connects(bolt,25,1,12,0,0);
        assert !WardenMove.CINDER.connects(bolt,28,0,12,0,0);
        assert WardenMove.DELAY.steer(9,3.13f,-3.13f)>3.13f;
        assert WardenMove.DELAY.steer(9,0,2)>0 && WardenMove.DELAY.steer(9,0,2)<.1f;
        assert WardenMove.GUARD.steer(12,0,2)==0;
        assert WardenMove.FLURRY.steer(44,0,2)==0;
        assert WardenMove.dash(3)==0 && WardenMove.dash(15)==1;
        assert WardenMove.STEP_LEFT.lateral(12)==-2 && WardenMove.STEP_RIGHT.lateral(12)==2;
        assert WardenMove.stepFoot(6,true)>WardenMove.stepFoot(6,false);
        assert WardenMove.RUSH.lateral(28)<-.7 && WardenMove.RUSH.lateral(52)>-.25;
        assert WardenMove.CHASE.advance(14,.32f)==.32f;
        assert WardenMove.FLURRY.sequence(67).torso() < -Math.PI;
        for (var combo:WardenMove.values()) {
            if (!combo.usesBlade()) continue;
            for (var beat:combo.combo.beats()) {
                float at=beat.cue().impact();
                var swing=combo.sequence(at);
                assert Math.abs(Math.IEEEremainder(swing.yaw()+Math.PI/2-beat.angle(),2*Math.PI))<.001;
                assert swing.weight()==1;
            }
            for(float t=0;t<combo.duration();t+=.125f) {
                var first=combo.sequence(t);
                var next=combo.sequence(t+.125f);
                assert Math.abs(Math.IEEEremainder(first.yaw()-next.yaw(),2*Math.PI))<.22 : combo+" at "+t;
            }
        }
        for (var move: WardenMove.values()) {
            for (var beat:move.combo.beats()) {
                var cue=beat.cue();
                for (int t=cue.impact()-7;t<cue.end();t++) assert move.steer(t,0,2)==0 : move;
                // Give the player a fixed origin to read before the hit, and
                // never carry the damage area sideways through an active pulse.
                for (int t=cue.impact()-3;t<cue.end();t++) {
                    assert move.lateral(t)==move.lateral(t-1) : move;
                    assert move.advance(t,4.7f)==move.advance(t-1,4.7f) : move;
                }
                assert move.combo.active(cue.impact())==beat;
                assert Float.isFinite(beat.swing(cue.impact(),10,4,9));
                assert move.combo.active(cue.end())!=beat;
                if (move.swings(beat)) {
                    float centre = WardenMove.bladeAngle(beat,cue.impact());
                    assert Math.abs(centre-beat.angle()) < .0001;
                    assert beat.hits(cue.impact(),Math.sin(centre)*3,Math.cos(centre)*3,0,0);
                    float travel = WardenMove.bladeAngle(beat,cue.impact()-1)-WardenMove.bladeAngle(beat,cue.impact()+1);
                    assert travel * WardenMove.direction(cue) > 0;
                    for (int i=-9;i<=9;i++) {
                        double bearing=centre+i*.1*((Pattern.Arc)cue.shape()).halfAngle();
                        double x=Math.sin(bearing)*4, z=Math.cos(bearing)*4;
                        boolean reached=false;
                        for (int tick=cue.impact();tick<cue.end();tick++) reached|=move.connects(beat,tick,x,z,0,0);
                        assert reached : move+" missed slice "+i;
                        if (i*WardenMove.direction(cue)<-5)
                            assert !move.connects(beat,cue.impact(),x,z,0,0) : move+" hit the far side early";
                    }
                }
            }
        }
        System.out.println("Forge golem: phase salvos, limited steering, split lanes, branching retreat, parry, dodge, pulse ordering");
        System.out.println("EngineProbe passed: two move sets, thresholds, restore, geometry, jump, pulse ownership, channel expiry, counters");
    }
}

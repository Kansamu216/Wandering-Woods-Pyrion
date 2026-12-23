package dev.kansamu.pyrion;

import dev.kansamu.boss.Combo;
import dev.kansamu.boss.CombatRead;
import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Encounter;
import dev.kansamu.boss.Guard;
import dev.kansamu.boss.Pattern;
import java.util.List;

import static dev.kansamu.pyrion.WardenMove.Edge.*;

public enum WardenMove implements Encounter.ChainedMove {
    IDLE(0), UNSEAL(ForgeSalvo.FIRST_BLAST+ForgeSalvo.PERIOD+15, volley(0), volley(1)),
    OVERDRIVE(ForgeSalvo.FIRST_BLAST+2*ForgeSalvo.PERIOD+15, volley(0), volley(1), volley(2)),
    EXPOSED(42), STEP_LEFT(12), STEP_RIGHT(12),
    QUICK(27, cut(0, GOLD, 0, 13, 0, 5.25, 1.32, 8)),
    // The other hand cuts in reverse, from the left edge of the arc.
    FLASH(24, cut(1, GOLD, 0, 8, -.15, 4.12, 1.26, 7)),
    DRAW(16),
    CHASE(35, line(0,0,15)),
    DELAY(45, cut(0, GOLD, 0, 25, 0, 5.6, 1.17, 13)),
    PRESS(32, cut(0, RED, 0, 13, -.83, 4.65, 1.12, 8)),
    REHEAT(61, cut(0, RED, 0, 13, -.83, 4.65, 1.12, 8),
            cut(1, RED, 19, 38, -.83, 5.65, 1.12, 12)),
    BACKDRAFT(43, cut(0, LOW_EDGE, 0, 19, Math.PI, 5.25, 1.52, 9)),
    SKIM(39, risingCut()),
    SKIM_RETURN(64, risingCut(), cut(1, RED, 27, 44, -.14, 5.15, 1.08, 12)),
    VAULT(55, cut(0, CRATER, 0, 30, 0, 3.75, Math.PI, 12)),
    TEMPER(92, risingCut(), cut(1, LOW_EDGE, 16, 29, -.21, 4.85, 1.59, 7),
            thrust(2, 33, 48), line(3, 53, 74)),
    CINDER(48, shot(18,12)),
    INTERCEPT(45, shot(14,10)),
    SPLIT(53, new Combo.Beat<>(BOLT, new Cue(0, 0, 22, 42, new Pattern.Strip(0,0,0,30,9), 13, 2.4), 0)),
    RUSH(80, rushOpener(), rushReturn(), cut(2, RED, 36, 58, 0, 5.65, 1.12, 13)),
    RUSH_THRUST(73, rushOpener(), rushReturn(), thrust(2, 36, 52)),
    GUARD(64, cut(0, RED, 0, 43, 0, 5.6, 1.73, 15)),
    CROSS(59, crossOpener(), cut(1, GOLD, 18, 41, -.55, 5.45, 1.65, 11)),
    CROSS_LOW(50, crossOpener(), cut(1, LOW_EDGE, 18, 31, -.12, 4.7, 1.72, 8)),
    CROSS_THRUST(56, crossOpener(), thrust(1, 18, 35)),
    LOW(63, cut(0, LOW_EDGE, 0, 22, 0, 5.25, Math.PI, 9), line(1, 27, 45)),
    REACH(43, line(0, 0, 23)),
    INFUSE(80, cut(0, SURGE, 0, 64, 0, 18, Math.PI, 19)),
    ECLIPSE(77, cut(0, OUTER, 0, 30, 0, 16, Math.PI, 14), cut(1, RED, 35, 56, 0, 4, Math.PI, 12)),
    FLURRY(88, cut(0, GOLD, 0, 12, .45, 5.25, 1.63, 8), cut(1, GOLD, 16, 28, -.65, 5.45, 1.8, 9),
            cut(2, RED, 32, 63, Math.PI, 5.6, 2.5, 14)),
    VALVE_BREAK(72);

    boolean exposed() { return this==EXPOSED || this==VALVE_BREAK; }

    float counterDamage(float amount) {
        return switch (this) {
            case VALVE_BREAK -> 2.75f * amount;
            case EXPOSED -> 2.25f * amount;
            default -> amount;
        };
    }

    // Paid once on entry, before armor and the next phase cap. Never multiplied by exposure.
    float ventDamage(float maximum) {
        return switch (this) {
            case VALVE_BREAK -> .22f * maximum;
            case EXPOSED -> .16f * maximum;
            default -> 0;
        };
    }

    float strikeDamage(Cue cue) {
        // Three closely spaced impacts should leave room to reach the final valve.
        if (this == OVERDRIVE) return cue.damage() * .85f;
        if (this == UNSEAL) return cue.damage() * 1.15f;
        if (this == INFUSE) return cue.damage();
        return Math.min(18, cue.damage() * 1.15f * 1.3f);
    }

    float ventPose(float age) {
        return exposed() ? Curve.hold(age,0,6,duration()-12,duration()) : 0;
    }

    public enum Edge { GOLD, RED, LOW_EDGE, LINE, SURGE, OUTER, BOLT, THRUST, CRATER, BARRAGE }
    boolean heavy(Cue cue) {
        return switch (this) {
            case DELAY, GUARD -> true;
            case CROSS, SKIM_RETURN, REHEAT -> cue.pulse() == 1;
            case RUSH, FLURRY -> cue.pulse() == 2;
            default -> false;
        };
    }

    float gather(Combo.Beat<Edge> beat, float age) {
        var cue = beat.cue();
        if (!heavy(cue)) return 0;
        return Curve.hold(age, cue.warning(), cue.impact()-10, cue.impact()-6, cue.impact());
    }

    boolean usesBlade() {
        if (this==FLASH || combo.beats().isEmpty()) return false;
        var first=combo.beats().getFirst();
        return first.kind()==LINE || swings(first);
    }
    boolean swings(Combo.Beat<Edge> beat) {
        return this != ECLIPSE && this != PRESS && this != REHEAT && this != BACKDRAFT
                && (beat.kind()==GOLD || beat.kind()==RED || beat.kind()==LOW_EDGE);
    }

    // The hand trails the hips, catches up at impact, then carries past the body.
    private static final Curve.Track CUT = new Curve.Track(-5,0, -2.5f,.074f, -1,.264f, 0,.5f, 1,.768f, 2,.917f, 4,1);
    private static final Curve.Track HEAVY = new Curve.Track(-7,0, -4,.036f, -2,.137f, -1,.28f, 0,.5f, 1,.74f, 2,.908f, 5,1);
    static float sweep(Cue cue, float time) {
        float rate=cue.shape() instanceof Pattern.Arc arc ? Math.min(1,2f/(float)arc.halfAngle()) : 1;
        if (cue==FLASH.combo.beats().getFirst().cue()) rate=1.56f;
        return (cue.damage()>=11 ? HEAVY : CUT).at((time-cue.impact())*rate);
    }

    static int direction(Cue cue) { return cue.pulse()%2==0 ? 1 : -1; }

    static float bladeAngle(Combo.Beat<Edge> beat, float time) {
        var arc = (Pattern.Arc)beat.cue().shape();
        return (float)(beat.angle()+direction(beat.cue())*arc.halfAngle()*(1-2*sweep(beat.cue(),time)));
    }
    static float dash(float age) { return Curve.ease(age,3,15); }

    // Only track the original opponent while gathering. A grounded lead foot
    // marks commitment. Rear attacks, guard breaks and area pulses never steer.
    float steer(int age, float facing, float target) {
        if (age<=0 || this==FLASH || transforming()) return facing;
        int remaining;
        int commit=7;
        if (this==VAULT) remaining=18-age;
        else if (this==DRAW) remaining=duration()-age+8;
        else {
            var beat=combo.active(age);
            if (beat==null || this==GUARD || this==LOW || this==BACKDRAFT || this==ECLIPSE
                    || this==INFUSE || this==PRESS || this==REHEAT || (this==FLURRY && beat.cue().pulse()==2)) return facing;
            remaining=beat.cue().impact()-age;
            if (beat.kind()==LINE || beat.kind()==THRUST) commit=9;
        }
        if (remaining<=commit) return facing;
        float rate = this==DRAW ? .061f : .092f;
        float limit = rate*Curve.ease(remaining,commit,commit+4);
        float error=(float)Math.IEEEremainder(target-facing,2*Math.PI);
        return facing+Math.clamp(error,-limit,limit);
    }

    int sidestep() {
        return this==STEP_LEFT ? -1 : this==STEP_RIGHT ? 1 : 0;
    }

    boolean rushing() { return this==RUSH || this==RUSH_THRUST; }
    int ignition() {
        return switch (this) {
            case RUSH, RUSH_THRUST, CHASE -> 2;
            case VAULT -> 10;
            case SKIM_RETURN -> 27;
            default -> -1;
        };
    }
    float boost(float age) {
        return switch (this) {
            case RUSH, RUSH_THRUST -> Curve.hold(age,1,5,9,15);
            case CHASE -> .78f*Curve.hold(age,1,4,7,11);
            case VAULT -> Curve.hold(age,9,13,16,22);
            case SKIM_RETURN -> .63f*Curve.hold(age,26,30,33,39);
            default -> 0;
        };
    }
    boolean handShot() { return this==CINDER || this==INTERCEPT || this==SPLIT; }
    boolean transforming() { return this==UNSEAL || this==OVERDRIVE; }
    boolean rising() { return this==SKIM || this==SKIM_RETURN || this==TEMPER; }
    boolean disengages() { return this==SKIM || this==SKIM_RETURN; }
    boolean slam(Combo.Beat<Edge> beat) {
        return beat.kind()==LINE || beat.kind()==CRATER || this==PRESS || this==REHEAT || this==ECLIPSE && beat.kind()==RED;
    }

    // Decide once, before the next wind-up. Roll through the flank to get
    // clear of both replies, or sidestep the committed pursuit.
    boolean deciding(int age) {
        if (this==SKIM) return age==26;
        return (this==CROSS || this==RUSH) && age==combo.beats().getLast().cue().warning()-1;
    }

    WardenMove finish(int age, double dx, double dz, float facing, CombatRead.Habit habit) {
        if (!deciding(age)) return this;
        double angle = Math.abs(Math.IEEEremainder(Math.atan2(dx,dz)-facing,2*Math.PI));
        double distance = Math.hypot(dx,dz);
        if (this==SKIM) {
            return angle<.81 && distance<=4.55 && !habit.withdrawing() ? SKIM_RETURN : SKIM;
        }
        if (angle < .65 && distance <= 7.4 && (distance > 5.4 || distance >= 4.15 && habit.withdrawing())) {
            return this==CROSS ? CROSS_THRUST : RUSH_THRUST;
        }
        if (this==CROSS && angle<1.36 && (distance<=3.3 || distance<=4.1 && (habit.circling() || habit.bracing()))) {
            return CROSS_LOW;
        }
        return this;
    }

    // Displacements are cumulative in the locked attack frame, in blocks. The
    // leading foot plants first, then the trailing foot catches up to the hips.
    static float stepFoot(float age, boolean leading) {
        return leading ? Curve.ease(age,1,7) : Curve.ease(age,5,11);
    }

    float lateral(float t) {
        if (sidestep()!=0) return sidestep()*(stepFoot(t,true)+stepFoot(t,false));
        return switch (this) {
            case RUSH, RUSH_THRUST -> -.73f*Curve.ease(t,23,28)+(this==RUSH ? .52f*Curve.ease(t,39,49) : 0);
            case CROSS -> .82f*Curve.ease(t,20,30);
            case CROSS_LOW -> -.59f*Curve.ease(t,20,26);
            case FLURRY -> -.68f*Curve.ease(t,16,23)+.95f*Curve.ease(t,34,50);
            case SKIM, SKIM_RETURN -> .86f*Curve.ease(t,16,26)
                    -(this==SKIM_RETURN ? .91f*Curve.ease(t,28,38) : 0);
            case TEMPER -> -1.09f*Curve.ease(t,17,25)+.82f*Curve.ease(t,34,43);
            default -> 0;
        };
    }

    private static final Curve.Track HOP = new Curve.Track(16,0, 18,.29f, 21,.49f, 24,.31f, 26,0);
    private static final Curve.Track LEAP = new Curve.Track(12,0, 15,1.1f, 19,1.84f, 22,1.94f, 25,1.38f, 28,0);
    float airborne(float t) {
        if (this==VAULT) return LEAP.at(t);
        return disengages() ? HOP.at(t) : 0;
    }

    float advance(float t, float stride) {
        float travel = switch (this) {
            case RUSH, RUSH_THRUST -> stride*dash(t);
            case QUICK, CROSS, CROSS_LOW, CROSS_THRUST -> Math.min(.78f,stride)*Curve.ease(t,1,8);
            case CHASE -> Math.min(3.25f,stride)*Curve.ease(t,3,11);
            case DELAY -> Math.min(1.82f,stride)*Curve.ease(t,14,21);
            case FLURRY -> Math.min(1.17f,stride)*Curve.ease(t,1,8);
            case SKIM, SKIM_RETURN -> Math.min(.43f,stride)*Curve.ease(t,1,8)-1.87f*Curve.ease(t,16,26)
                    +(this==SKIM_RETURN ? 1.66f*Curve.ease(t,29,39) : 0);
            case VAULT -> Math.min(6.3f,stride+1.35f)*Curve.ease(t,12,26);
            case TEMPER -> Math.min(.43f,stride)*Curve.ease(t,1,8)+1.67f*Curve.ease(t,34,43);
            default -> 0;
        };
        if (this==CROSS_THRUST || this==RUSH_THRUST) {
            float offset = t-combo.beats().getLast().cue().impact();
            travel += 2.18f*Curve.ease(offset,-12,-4);
        }
        return travel;
    }

    // The slow draw rises, gives slightly under the weight, then winds another
    // quarter turn. The plant is the last tell shared with the faster attacks.
    private static final Curve.Track DRAW_BACK = new Curve.Track(0,0, .33f,.67f, .60f,.55f, .86f,.96f, 1,1);
    private static final Curve.Track SNAP_BACK = new Curve.Track(0,0, .43f,.61f, .8f,.92f, 1,1);
    private static final Curve.Track SETTLE = new Curve.Track(0,1, .24f,.90f, .52f,.49f, .84f,.075f, 1,0);
    private static final Curve.Track CLEAVE = new Curve.Track(-7,0, -3,.045f, -1,.37f, 0,.9f, 1,1, 4,.95f, 11,.77f);
    private static final Curve.Track CARRY = new Curve.Track(2,0, 3.5f,.57f, 5,1, 8,.46f, 14,0);
    private static final Curve.Track TIP = new Curve.Track(0,0, 2,-.08f, 5,-.13f, 9,.12f, 14,.19f);
    private static final Curve.Track POINT = new Curve.Track(-10,0, -5,.13f, -3,.23f, 0,1, 3,.92f, 7,.41f, 14,0);

    static float wind(Cue cue,float t) {
        int span=cue.impact()-cue.warning();
        return (span>=18 ? DRAW_BACK : SNAP_BACK).at((t-cue.warning())/(span-3f));
    }

    // Seat the piston, hold for three ticks, then spend the last four on the downstroke.
    static float piston(Cue cue, float age) {
        return Curve.ease(age,cue.warning(),cue.impact()-7)
                * (1-Curve.ease(age,cue.impact()-4,cue.impact()));
    }

    // Each shard forms from the palm outwards and breaks away from the point
    // inwards. The entire edge is present for every live damage sample.
    static float shardSize(int shard, float age, float broken) {
        var cue=FLASH.combo.beats().getFirst().cue();
        float start=cue.impact()-6+shard*.57f;
        float split=cue.end()+(4-shard)*.45f;
        return Curve.ease(age,start,start+2.15f)*(1-Curve.ease(age,split,split+4))*(1-Curve.ease(broken,0,4));
    }

    record Swing(float yaw, float torso, float pitch, float weight) {
        Swing blend(Swing next, float f) {
            return new Swing(yaw+(next.yaw-yaw)*f,torso+(next.torso-torso)*f,pitch+(next.pitch-pitch)*f,weight);
        }
    }

    private Swing stroke(Combo.Beat<Edge> beat,float t,float weight) {
        var cue=beat.cue();
        float load=wind(cue,t);
        float offset=t-cue.impact();
        if (beat.kind()==THRUST) {
            float drive=POINT.at(offset);
            return new Swing(-(float)Math.PI/2+.39f*(1-drive),.54f*load-1.23f*POINT.at(offset+.8f),
                    .27f-.35f*drive+.13f*Curve.ease(offset,4,13),weight);
        }
        if (beat.kind()==LINE) {
            float down=CLEAVE.at(offset);
            float pivot=this==LOW ? (float)(-2*Math.PI) : 0;
            return new Swing(pivot-1.23f-.34f*load,pivot+.77f*load-.99f*CLEAVE.at(offset+1.6f),
                    .25f+1.14f*load-1.98f*down,weight);
        }
        float through=sweep(cue,t+.8f);
        float angularLead=sweep(cue,t+1.45f);
        float centre=(float)beat.angle();
        float width=(float)((Pattern.Arc)cue.shape()).halfAngle();
        int side=direction(cue);
        boolean heavy=cue.damage()>=11;
        boolean low=beat.kind()==LOW_EDGE;
        float carry=CARRY.at(offset)*(heavy ? .32f : .22f);
        float blade=bladeAngle(beat,t)-side*((1-load)*(heavy ? .94f : .51f)+carry);
        float torso=centre+side*(width*(.58f-1.21f*angularLead)-.58f*(1-load)-.62f*carry);
        float pitch=low ? -.11f-.22f*load : (heavy ? .28f+1.02f*load : .05f+.36f*load);
        pitch+=((low ? -.27f : -.43f)-pitch)*through;
        pitch+=TIP.at(offset)*(low ? .35f : 1);
        if (rising() && cue.pulse()==0) {
            pitch=-.44f*load+1.47f*sweep(cue,t-.18f)-.29f*Curve.ease(offset,3,11);
            torso=.89f*load-1.65f*angularLead;
        }
        if (this==LOW) torso=-.25f*load-(float)(2*Math.PI)*Curve.ease(offset,-7,7);
        if (this==FLURRY && cue.pulse()==2) {
            blade-= (float)(2*Math.PI);
            torso=-(float)Math.PI+width*(1-2*sweep(cue,t+.62f));
        }
        return new Swing(blade-(float)Math.PI/2,torso,pitch,weight);
    }

    // Mix the outgoing pose directly into the next draw. Returning to neutral
    // between cuts used to make a continuous combination look like resets.
    Swing sequence(float age) {
        var beats=combo.beats();
        int release=beats.getLast().cue().impact()+3;
        float weight=Curve.ease(age,0,7)*SETTLE.at((age-release)/(duration()-release-1f));
        if (disengages() && age<27) weight=Curve.ease(age,0,7)*(1-.36f*Curve.ease(age,16,26));
        else if (this==SKIM_RETURN && age<34) weight=.64f+.36f*Curve.ease(age,27,34);
        else if (this==SKIM && age>=27) weight=.64f*(1-Curve.ease(age,27,38));
        Swing pose=stroke(beats.getFirst(),age,weight);
        for (int i=1;i<beats.size();i++) {
            var beat=beats.get(i);
            var cue=beat.cue();
            if (age<cue.warning()) break;
            float blend=Curve.ease(age,cue.warning(),Math.min(cue.warning()+9,cue.impact()-3));
            pose=pose.blend(stroke(beat,age,weight),blend);
        }
        return pose;
    }
    static final Guard POSTURE = new Guard(5, 1.15, 15);
    static final Encounter.BreakRule<WardenMove> VENT = new Encounter.BreakRule<>(INFUSE, EXPOSED, 3, 9);
    static final int IGNITION = INFUSE.combo.beats().getFirst().cue().impact();
    // The first two blows loosen the casing. Only the rear seam releases pressure.
    static Encounter.Counter strikeVent(Encounter<WardenMove> fight, long tick, double dx, double dz) {
        var frame = fight.frame();
        if (tick-frame.start() >= IGNITION || fight.pressure() == VENT.focus()-1 && !POSTURE.behind(dx,dz,frame.yaw()))
            return Encounter.Counter.MISSED;
        return fight.counter(VENT,tick,1);
    }

    final Combo<Edge> combo;

    @SafeVarargs WardenMove(int duration, Combo.Beat<Edge>... beats) {
        combo = new Combo<>(duration, List.of(beats));
    }
    @Override public Combo<Edge> combo() { return combo; }
    static Encounter<WardenMove> create() {
        return new Encounter<>(IDLE, List.of(new Encounter.Threshold<>(2.0/3, UNSEAL), new Encounter.Threshold<>(1.0/3, OVERDRIVE)));
    }
    private static Combo.Beat<Edge> cut(int index, Edge type, int start, int hit, double angle, double radius, double width, float damage) {
        var area = new Pattern.Arc(type == OUTER ? 3.75 : 0, radius, width);
        var cue = new Cue(index, start, hit, hit + 3, area, damage, type == LOW_EDGE ? .72 : 3.4);
        return new Combo.Beat<>(type, cue, angle);
    }
    private static Combo.Beat<Edge> crossOpener() { return cut(0, GOLD, 0, 13, .25, 5.25, 1.55, 8); }
    private static Combo.Beat<Edge> risingCut() { return cut(0, GOLD, 0, 13, .12, 4.4, 1.13, 7); }
    private static Combo.Beat<Edge> volley(int index) {
        int impact=ForgeSalvo.FIRST_BLAST+ForgeSalvo.PERIOD*index;
        return new Combo.Beat<>(BARRAGE,new Cue(index,index==0 ? 2 : impact-16,impact,impact+1,new Pattern.Arc(0,42),13,2.6),0);
    }
    private static Combo.Beat<Edge> rushOpener() { return cut(0, GOLD, 0, 19, .24, 5.35, 1.42, 7); }
    private static Combo.Beat<Edge> rushReturn() { return cut(1, GOLD, 22, 32, -.21, 5.35, 1.52, 8); }
    private static Combo.Beat<Edge> thrust(int index, int start, int hit) {
        return new Combo.Beat<>(THRUST, new Cue(index,start,hit,hit+3,new Pattern.Strip(0,0,0,5.38,2.55),10,2.5),0);
    }
    private static Combo.Beat<Edge> line(int index, int start, int hit) {
        return new Combo.Beat<>(LINE, new Cue(index, start, hit, hit + 3, new Pattern.Strip(0,0,0,15,3.5),12,3.4),0);
    }
    private static Combo.Beat<Edge> shot(int impact, float damage) {
        return new Combo.Beat<>(BOLT,new Cue(0,0,impact,impact+20,new Pattern.Strip(0,0,0,30,1.65),damage,2.4),0);
    }

    static double boltFront(double flight) {
        return Math.min(30,1.5*(flight+1)+1.7*(1-Curve.ease((float)flight,0,4)));
    }

    static double splitOffset(double z) { return Math.clamp(.36+.21*(z-2.5), .36, 3.45); }

    boolean connects(Combo.Beat<Edge> beat,int age,double x,double z,double y,float aim) {
        if (!beat.hits(age,x,z,y,aim)) return false;
        if (swings(beat)) {
            var cue=beat.cue();
            // Sweep the interval between samples. On the first damage tick the
            // blade reaches centre. Its far edge is still safe until it passes.
            double start=age==cue.impact() ? 0 : sweep(cue,age-1);
            double end=age==cue.end()-1 ? 1 : sweep(cue,age);
            return beat.swept(x,z,aim,direction(cue),start,end);
        }
        if (beat.kind()!=BOLT) return true;
        double forward = x*Math.sin(aim)+z*Math.cos(aim);
        double front = boltFront(age-beat.cue().impact());
        double start = age==beat.cue().impact() ? 0 : boltFront(age-beat.cue().impact()-1)-.35;
        if (forward>front || forward<start) return false;
        double lateral=x*Math.cos(aim)-z*Math.sin(aim);
        return this!=SPLIT || Math.abs(Math.abs(lateral)-splitOffset(forward))<=.78;
    }
    // Recovery belongs to the player if they leave the off-hand sector. Extensions are terminal.
    boolean offhandOpening(int phase, int age, double dx, double dz, float facing) {
        if (phase==0 || combo.beats().isEmpty()) return false;
        int since=age-combo.beats().getLast().cue().impact();
        boolean window=switch (this) {
            case RUSH -> deciding(age);
            case QUICK -> since>=5 && since<=10;
            case VAULT -> since>=7 && since<=13 && Math.hypot(dx,dz)<=2.9;
            case CROSS -> age==16 || age==17 || since>=6 && since<=10;
            case CROSS_LOW, SKIM_RETURN -> since>=6 && since<=11;
            case CROSS_THRUST, RUSH_THRUST -> since>=5 && since<=10
                    && dx*Math.cos(facing)-dz*Math.sin(facing)<-.45;
            case DELAY, CHASE, REACH -> since>=4 && since<=8;
            case TEMPER, FLURRY -> since>=5 && since<=10;
            default -> false;
        };
        if (!window || Math.hypot(dx,dz)>3.85) return false;
        var blade=FLASH.combo.beats().getFirst();
        return blade.hits(blade.cue().impact(),dx,dz,0,facing);
    }

    WardenMove followUp(int phase, int age, double dx, double dz, float facing) {
        if (this==QUICK && age==19 && POSTURE.behind(dx,dz,facing)) return BACKDRAFT;
        if (this != DELAY && this != REACH && this != CHASE) return IDLE;
        if (age != combo.beats().getFirst().cue().impact()+6) return IDLE;
        if (phase == 0) return IDLE;
        var press = PRESS.combo.beats().getFirst();
        if (!press.hits(press.cue().impact(),dx,dz,0,facing)) return IDLE;
        return phase == 1 ? PRESS : REHEAT;
    }

    static WardenMove release(double distance) {
        return distance > 5.75 ? CHASE : DELAY;
    }

    static WardenMove melee(int phase, double distance, WardenMove previous, CombatRead.Habit habit, int roll) {
        if (distance<=4.65 && habit.bracing()) {
            if (phase==2 && previous!=REHEAT) return REHEAT;
            if (phase>0 && previous!=PRESS) return PRESS;
            if (previous!=GUARD) return GUARD;
        }
        if (habit.circling() && distance<=5.25 && previous!=LOW) return LOW;
        if (habit.withdrawing() && previous!=REACH) return REACH;
        if (distance<=3.85 && previous!=SKIM && (roll<21 || previous==GUARD && habit.bracing())) return SKIM;
        if (distance > 4.6) {
            if (phase > 0 && previous != ECLIPSE) return ECLIPSE;
            return previous == DRAW ? CROSS : DRAW;
        }
        if (phase>0 && previous!=TEMPER && roll>=21 && roll<(phase==1 ? 36 : 44)) return TEMPER;
        if (phase==2 && previous!=FLURRY && roll>=44 && roll<62) return FLURRY;
        if (phase==2 && previous!=QUICK && roll>=62 && roll<78) return QUICK;
        if (roll < 40 && previous != DRAW) return DRAW;
        if (roll < 63 && previous != QUICK) return QUICK;
        if (roll < 77 && previous != GUARD) return GUARD;
        return previous == CROSS ? LOW : CROSS;
    }
}

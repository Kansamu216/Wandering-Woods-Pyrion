package dev.kansamu.pyrion;

import dev.kansamu.boss.AttackWindow;
import dev.kansamu.boss.Combo;
import dev.kansamu.boss.CombatRead;
import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Encounter;
import dev.kansamu.boss.Pattern;
import java.util.List;

public enum StagMove implements Encounter.ChainedMove {
    IDLE(0,0), EVOLVE(0,54), SWEEP(14,32,antlers(0,0,14)), CHARGE(23,44), STAMP(19,41),
    HEAVY(32,57), FORK(30,61), TIDE(42,104), RENEW(0,100), STAGGER(0,55), ECHO(19,74),
    RETURN(14,51,antlers(0,0,14),antlers(1,20,33)),
    BUCK(14,52,antlers(0,0,14),new Combo.Beat<>(Strike.KICK,
            new Cue(1,20,32,35,new Pattern.Arc(0,3.65,.86),7,2.15),Math.PI)),
    BOUND(14,61,antlers(0,0,14),new Combo.Beat<>(Strike.LAND,
            new Cue(1,20,39,46,new Pattern.Arc(0,5.18),8,.64),0)),
    BLOOM(28,83), SOW(54,101);

    enum Strike { ANTLER, KICK, LAND }
    static final int REBOUND = 48;
    static final int RESET_HOOVES = 32;
    static final int DECIDE = 19;
    static final int FORK_TRAVEL = 14;
    public static final Encounter.BreakRule<StagMove> ROOT_BIND = new Encounter.BreakRule<>(RENEW, STAGGER, 3, 10);
    public static final List<Pattern.Strip> ROOTS = List.of(
            new Pattern.Strip(0,1,0,16,1.8), new Pattern.Strip(0,3,8,14,1.6),
            new Pattern.Strip(0,3,-8,14,1.6));

    static float renewFraction(int severed) { return .08f*Math.clamp(ROOT_BIND.focus()-severed,0,ROOT_BIND.focus()); }
    static final int SPROUT=18;
    static final double SEED_TOUCH=1.15, SEED_BLAST=2.55;
    static final List<Cue> SEEDS=List.of(seed(0,54),seed(1,67),seed(2,80));
    private static Cue seed(int index,int at) {
        return new Cue(index,SPROUT,at,at+4,new Pattern.Arc(0,SEED_BLAST),7,2.25);
    }
    static double seedX(int lane) { return (lane-1)*4.35; }
    static double seedZ(int lane) { return lane==1 ? 6.15 : 4.35; }
    static boolean ripe(int lane,double age,int mask) {
        return (mask & (1<<lane))==0 && SEEDS.get(lane).window().warningAt(age);
    }
    static boolean tread(int lane,double age,int mask,double x,double z,double height) {
        return ripe(lane,age,mask) && Math.abs(height)<1.35 &&
                Math.hypot(x-seedX(lane),z-seedZ(lane))<=SEED_TOUCH;
    }

    static final List<Cue> CANOPY=List.of(
            new Cue(0,0,28,32,new Pattern.Arc(0,4.8),7,2.75),
            new Cue(1,32,55,60,new Pattern.Arc(4.8,11.6),9,2.75));

    public final int impact;
    private final Combo<Strike> combo;
    @SafeVarargs StagMove(int impact, int duration, Combo.Beat<Strike>... beats) {
        this.impact = impact;
        combo = new Combo<>(duration,List.of(beats));
    }
    @Override public Combo<Strike> combo() { return combo; }
    private static Combo.Beat<Strike> antlers(int pulse, int start, int hit) {
        return new Combo.Beat<>(Strike.ANTLER,
                new Cue(pulse,start,hit,hit+4,new Pattern.Arc(0,4.6,1.26),pulse==0 ? 6 : 7,2.5),0);
    }
    public static Encounter<StagMove> create() {
        return new Encounter<>(IDLE, List.of(new Encounter.Threshold<>(.5, EVOLVE), new Encounter.Threshold<>(.3, RENEW)));
    }

    public static StagMove choose(boolean evolved, int step, double range) {
        if (!evolved && step%4==1 && range<=10) return BLOOM;
        if (evolved) {
            switch (step % 5) {
                case 0: return FORK;
                case 1: return SOW;
                case 2: return range<=11 ? TIDE : CHARGE;
                case 4: return range < 8 ? ECHO : FORK;
                default: break;
            }
        }
        if (range > 7) return CHARGE;
        if (range <= 4.6 && (evolved || step % 2 == 0)) return SWEEP;
        return step % 3 == 1 ? STAMP : HEAVY;
    }

    static StagMove select(boolean evolved, int step, double range, CombatRead.Habit habit, StagMove previous) {
        var next = choose(evolved,step,range);
        if (next==TIDE || next==ECHO || next==SOW || next==BLOOM) return next;
        if (range<=4.6 && previous!=SWEEP && habit.circling()) return SWEEP;
        if (range<=6 && previous!=HEAVY && habit.bracing()) return HEAVY;
        if (range>5 && previous!=CHARGE && habit.withdrawing()) return CHARGE;
        return next;
    }

    // Avoid repeating a whiff at the same distance. Preserve authored phase beats.
    static StagMove adjust(StagMove proposed, StagMove last, double range, CombatRead.Habit habit, int misses) {
        if (proposed!=SWEEP && proposed!=HEAVY && proposed!=CHARGE && proposed!=STAMP) return proposed;
        if (misses>0 && last==SWEEP && range<=4.5 && !habit.bracing()) return STAMP;
        if (misses>0 && last==CHARGE && range<=4.6) return SWEEP;
        if (last!=CHARGE && range>6.5 && habit.recovering()) return CHARGE;
        if (misses>0 && last==HEAVY && range<=4.6 && !habit.bracing()) return SWEEP;
        return proposed;
    }

    boolean antlerOpener() { return !combo.beats().isEmpty(); }
    int secondHit() { return combo.beats().get(1).cue().impact(); }
    StagMove finish(boolean evolved, int age, double dx, double dz, float facing, CombatRead.Habit habit) {
        if (this!=SWEEP || age!=DECIDE) return this;
        double distance = Math.hypot(dx,dz);
        double angle = Math.abs(Math.IEEEremainder(Math.atan2(dx,dz)-facing,2*Math.PI));
        if (distance<=3.65 && angle>Math.PI-.86) return BUCK;
        if (!evolved || angle>1.12) return SWEEP;
        if (angle<.64 && distance<=8.2 && (distance>4.6 || distance>=3.9 && habit.withdrawing())) return BOUND;
        return distance<=4.15 ? RETURN : SWEEP;
    }

    // Feet plant before the strike. The rear kick and the second antler pass
    // keep the original heading even if a different player becomes closer.
    float steer(int age, float facing, float target) {
        int remaining;
        if (this==BOUND && age>=20) remaining=28-age;
        else if (this==CHARGE || this==FORK || this==SWEEP) remaining=impact-8-age;
        else return facing;
        if (age<=0 || remaining<=0) return facing;
        float speed=.083f*Curve.ease(remaining,0,4);
        float delta=(float)Math.IEEEremainder(target-facing,2*Math.PI);
        return facing+Math.clamp(delta,-speed,speed);
    }

    private static final Curve.Track RUN = new Curve.Track(22,0, 25,1.47f, 30,7, 35,12.9f, 38,14.63f, 41,15);
    private static final Curve.Track LEAP = new Curve.Track(-12,0, -9,.45f, -4,2.44f, 0,3.65f, 3,3.92f);
    private static final Curve.Track AIR = new Curve.Track(-12,0, -10,.42f, -6,1, -3,.75f, 0,0);
    float travel(float age) {
        if (this==CHARGE) return RUN.at(age);
        return this==BOUND ? LEAP.at(age-secondHit()) : 0;
    }
    float airborne(float age) { return this==BOUND ? AIR.at(age-secondHit()) : 0; }

    // The head crosses centre at contact. Its tip eases back after overshooting.
    private static final Curve.Track SWING = new Curve.Track(-5,0, -2,.05f, -1,.19f, 0,.5f, 1,.81f, 2,.96f, 3,1);
    private static final Curve.Track CARRY = new Curve.Track(2,0, 4.6f,.17f, 9,0);
    float rack(float age) {
        if (!antlerOpener()) return 0;
        float offset=age-impact;
        float first=Curve.ease(age,0,10)*(1-2*SWING.at(offset)-CARRY.at(offset));
        if (this!=RETURN) return first*(1-Curve.ease(age,20,31));
        float back=age-secondHit();
        float reverse=2*SWING.at(back)-1+CARRY.at(back);
        float blend=Curve.ease(age,20,26);
        return (first+(reverse-first)*blend)*(1-Curve.ease(back,5,17));
    }

    static double tideRadius(double age) {
        return Math.max(3.5, 16 - Math.max(0,age-TIDE.impact)*.5);
    }

    static final int FLOWER_PATHS = 3;
    static final double PATH_HALF=1.55;
    static double pathAngle(int lane) {
        return .54 + lane * (2 * Math.PI / FLOWER_PATHS);
    }

    // Keep the opening a walkable width even at the end of the inward sweep.
    static boolean flowerGap(double right, double forward) {
        for (int lane = 0; lane < FLOWER_PATHS; lane++) {
            double angle = pathAngle(lane);
            double sin = Math.sin(angle), cos = Math.cos(angle);
            if (right * sin + forward * cos > 0 && Math.abs(right * cos - forward * sin) <= PATH_HALF) return true;
        }
        return false;
    }
    boolean stomp() { return this == STAMP || this == HEAVY || this == ECHO; }
    boolean heavy(int pulse) {
        return this == CHARGE || this == HEAVY || (this == ECHO || this == BUCK) && pulse == 1;
    }
    int hoofImpact(double age) { return this == ECHO && age >= RESET_HOOVES ? REBOUND : impact; }
    AttackWindow stompWindow(double age) {
        int hit=hoofImpact(age);
        return new AttackWindow(hit==impact ? 0 : RESET_HOOVES,hit,hit+13);
    }

    static Pattern.Arc waveArea(double elapsed, int span) {
        double radius=.68*Math.clamp(elapsed+1,1,span);
        return new Pattern.Arc(Math.max(0,radius-.94),radius+.42);
    }
    private static Cue wave(int pulse, int start, int hit, int span, float damage, double age) {
        var front=waveArea(age-hit,span);
        return new Cue(pulse,start,hit,hit+span,front,damage,.64);
    }

    public List<Cue> cues(double age) {
        return switch (this) {
            case IDLE, EVOLVE, RENEW, STAGGER -> List.of();
            case BLOOM -> CANOPY;
            case SOW -> SEEDS;
            case SWEEP, RETURN, BUCK, BOUND -> {
                var beat=combo.active(age);
                if (beat==null) yield List.of();
                var cue=beat.cue();
                yield List.of(beat.kind()==Strike.LAND ? wave(cue.pulse(),cue.warning(),cue.impact(),
                        cue.end()-cue.impact(),cue.damage(),age) : cue);
            }
            case CHARGE -> List.of(new Cue(0,0,impact,impact+15,new Pattern.Strip(0,-1.2,0,2.75,3.6),9,2.5));
            case STAMP, HEAVY, ECHO -> {
                var timing=stompWindow(age);
                int pulse=timing.impact()==impact ? 0 : 1;
                yield List.of(wave(pulse,timing.warning(),timing.impact(),timing.span(),heavy(pulse) ? 9 : 6,age));
            }
            case FORK -> ROOTS.stream().map(shape -> new Cue(0,0,impact,impact+FORK_TRAVEL+3,shape,8,2.7)).toList();
            case TIDE -> {
                double front = tideRadius(age);
                yield List.of(new Cue(0,0,impact,impact+26,new Pattern.Arc(front,front+1.35),10,2.6));
            }
        };
    }

    boolean connects(Cue cue, int age, double x, double z, double height, float facing) {
        double sin=Math.sin(facing), cos=Math.cos(facing);
        double right=x*cos-z*sin, forward=x*sin+z*cos;
        if (this==SOW) return cue.hits(age,right-seedX(cue.pulse()),forward-seedZ(cue.pulse()),height);
        if (this==BUCK && cue.pulse()==1) return cue.hits(age,-right,-forward,height);
        if (!cue.hits(age,right,forward,height)) return false;
        if (this==TIDE) return !flowerGap(right,forward);
        if (this==FORK) {
            var line=(Pattern.Strip)cue.shape();
            double dx=line.endX()-line.x(), dz=line.endZ()-line.z();
            double fraction=((right-line.x())*dx+(forward-line.z())*dz)/(dx*dx+dz*dz);
            double passed=age-impact-FORK_TRAVEL*fraction;
            return passed>=-1 && passed<3;
        }
        if (!antlerOpener()) return true;
        var beat=combo.beats().get(cue.pulse());
        if (beat.kind()!=Strike.ANTLER) return true;
        int offset=age-cue.impact();
        return beat.swept(x,z,facing,cue.pulse()==0 ? 1 : -1,offset==0 ? 0 : SWING.at(offset-1),SWING.at(offset));
    }
}

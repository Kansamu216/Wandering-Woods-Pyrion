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
            new Cue(1,20,32,35,new Pattern.Arc(0,3.65,.86),11.2f,2.15),Math.PI)),
    BOUND(14,61,antlers(0,0,14),new Combo.Beat<>(Strike.LAND,
            new Cue(1,20,39,46,new Pattern.Arc(0,5.18),12.8f,.64),0)),
    BLOOM(28,83), SOW(54,101), REND(19,84);

    enum Strike { ANTLER, KICK, LAND }
    static final int REBOUND = 48;
    static final int RESET_HOOVES = 32;
    static final int DECIDE = 19;
    static final int LAND_LOCK = 28;
    static final int FORK_TRAVEL = 14;
    public static final Encounter.BreakRule<StagMove> ROOT_BIND = new Encounter.BreakRule<>(RENEW, STAGGER, 1, 10);
    public static final List<Pattern.Strip> ROOTS = List.of(
            new Pattern.Strip(0,1,0,16,1.8), new Pattern.Strip(0,3,8,14,1.6),
            new Pattern.Strip(0,3,-8,14,1.6));

    static final double EVOLVE_AT = .60, RENEW_AT = .40;
    static final float RENEW_FRACTION = .24f, FRUIT_DAMAGE_FRACTION = .30f;
    // Telegraphed during the channel. Only an expired channel can arm the two impacts.
    static final int ROOT_WARNING=RENEW.duration()-32;
    static final Cue ROOT_SLAM=new Cue(0,0,REND.impact,REND.impact+4,new Pattern.Arc(0,6.25),15,2.75);
    static final AttackWindow ROOT_TELL=new AttackWindow(ROOT_WARNING,
            RENEW.duration()+ROOT_SLAM.impact(),RENEW.duration()+ROOT_SLAM.end());
    static final int ROOT_TRAVEL=20;
    float rootTime(float age) { return this==RENEW ? age : this==REND ? age+RENEW.duration() : -1; }
    static final int SPROUT=18;
    static final int SEED_RANGE=10;
    static final float SEED_TURN=.36f;
    static final double SEED_TOUCH=1.15, SEED_BLAST=2.55;
    // Keep pulse indices chronological. The familiar centre pod leads, then
    // either flank is still reachable on foot after committing to the centre.
    static final int CENTRE=0;
    static final List<Cue> SEEDS=List.of(seed(CENTRE,SOW.impact),seed(1,75),seed(2,88));
    private static Cue seed(int index,int at) {
        return new Cue(index,SPROUT,at,at+4,new Pattern.Arc(0,SEED_BLAST),11.2f,2.25);
    }
    static double seedX(int lane) { return lane==CENTRE ? 0 : lane==1 ? -4.35 : 4.35; }
    static double seedZ(int lane) { return lane==CENTRE ? 6.15 : 4.35; }
    boolean sows() { return this==BLOOM || this==SOW; }
    // The first flower opens beyond the inner strike. Missing it only leaves the
    // existing outer strike in play, never a second, overlapping seed blast.
    int seedDeadline(int lane) {
        if (this==BLOOM && lane==CENTRE) return CANOPY.getLast().impact();
        return this==SOW ? SEEDS.get(lane).impact() : 0;
    }

    int seedAt(double age,int mask,double x,double z,double height) {
        if (age<SPROUT || Math.abs(height)>=1.35) return -1;
        for (int lane=0;lane<SEEDS.size();lane++) {
            if (age<seedDeadline(lane) && (mask & (1<<lane))==0
                    && Math.hypot(x-seedX(lane),z-seedZ(lane))<=SEED_TOUCH) return lane;
        }
        return -1;
    }
    static boolean tread(int lane,double age,int mask,double x,double z,double height) {
        return SOW.seedAt(age,mask,x,z,height)==lane;
    }

    static final List<Cue> CANOPY=List.of(
            new Cue(0,0,28,32,new Pattern.Arc(0,4.8),11.2f,2.75),
            new Cue(1,32,55,60,new Pattern.Arc(4.8,11.6),14.4f,2.75));

    public final int impact;
    private final Combo<Strike> combo;
    @SafeVarargs StagMove(int impact, int duration, Combo.Beat<Strike>... beats) {
        this.impact = impact;
        combo = new Combo<>(duration,List.of(beats));
    }
    @Override public Combo<Strike> combo() { return combo; }
    private static Combo.Beat<Strike> antlers(int pulse, int start, int hit) {
        return new Combo.Beat<>(Strike.ANTLER,
                new Cue(pulse,start,hit,hit+4,new Pattern.Arc(0,4.6,1.26),pulse==0 ? 9.6f : 11.2f,2.5),0);
    }
    public static Encounter<StagMove> create() {
        return new Encounter<>(IDLE, List.of(new Encounter.Threshold<>(EVOLVE_AT, EVOLVE), new Encounter.Threshold<>(RENEW_AT, RENEW)));
    }

    public static StagMove choose(boolean evolved, int step, double range) {
        if (!evolved && step%3==1 && range<=SEED_RANGE) return BLOOM;
        if (evolved) {
            switch (step % 5) {
                case 0: return FORK;
                case 1: return range<=SEED_RANGE ? SOW : CHARGE;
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
        // A second close-range sweep or a distant root pattern would leave the same safe pocket.
        if (range<=4.6) {
            if (previous==BLOOM && !evolved) return STAMP;
            if (evolved && (step==0 || next==TIDE && previous==SOW)) return ECHO;
        }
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

    record Response(StagMove move, String strategy, float lead) {}

    // Only committed attacks spend the read. The rest between responses belongs to the stag,
    // while movement and melee evidence belong to one continuously visible opponent.
    static final class Pressure {
        private int target = -1, orbitTicks, plantedTicks, escapeTicks, escapeSide, quiet;
        private double orbitRate;
        private int wheelTicks;
        private long lastGuard, guardedHit, guardUntil;
        private long last, lastHit, pressUntil, flankUntil, escaped, cutoffUntil;
        private long ready = Long.MIN_VALUE;
        private boolean interveningCast = true;

        void forget() {
            target = -1;
            orbitTicks = plantedTicks = escapeTicks = escapeSide = quiet = 0;
            orbitRate = 0;
            wheelTicks = 0;
            lastGuard = guardedHit = guardUntil = Long.MIN_VALUE;
            lastHit = pressUntil = flankUntil = escaped = cutoffUntil = Long.MIN_VALUE;
        }

        void observe(int id, long tick, double range, CombatRead.Habit habit) {
            if (target == id && tick == last) return;
            if (target != id || tick != last + 1) {
                forget();
                target = id;
            }
            last = tick;
            // Count established blocks, including the slow sidestep while a shield is up.
            // Two guarded swings need two distinct periods of blocking, not one long hold.
            if (range <= 4.6 && habit.shieldTicks() >= 2 && tick - habit.shieldTicks() >= lastHit)
                lastGuard = tick;
            int turn = (int)Math.signum(habit.lateral());
            if (range >= 1 && range <= 4.6 && Math.abs(habit.lateral()) >= .025
                    && habit.orbit() * turn >= .08 && Math.abs(habit.retreat()) < .85) {
                wheelTicks = Integer.signum(wheelTicks) == turn ? wheelTicks + turn : turn;
            } else wheelTicks = 0;
            int side = Math.abs(habit.lateral()) >= .085 ? (int)Math.signum(habit.lateral()) : 0;
            boolean planted = range <= 4.6 && Math.abs(habit.lateral()) < .055
                    && Math.abs(habit.orbit()) < .24 && Math.abs(habit.retreat()) < .45;
            plantedTicks = planted ? Math.min(20, plantedTicks + 1) : 0;

            // Use tangential travel from the visible trail, independent of the stag's own movement.
            if (range >= 1 && range <= 7 && side != 0 && habit.orbit() * side > .16) {
                double rate = habit.lateral() / range;
                if (Integer.signum(orbitTicks) != side) {
                    orbitTicks = 0;
                    orbitRate = rate;
                }
                orbitTicks += side;
                orbitRate += (rate - orbitRate) * .2;
                if (range <= 4.6 && Math.abs(orbitTicks) >= 8) flankUntil = tick + 16;
            } else orbitTicks = 0;

            // Count starts, not frames. A continuous diagonal run is just one escape.
            if (side == 0 || habit.retreat() < .55 || range < 3 || range > 16) {
                if (++quiet >= 4) escapeTicks = 0;
                return;
            }
            quiet = 0;
            escapeTicks = Integer.signum(escapeTicks) == side ? escapeTicks + side : side;
            if (Math.abs(escapeTicks) == 4) {
                cutoffUntil = escapeSide == side && tick <= escaped + 100 ? tick + 36 : Long.MIN_VALUE;
                escapeSide = side;
                escaped = tick;
            }
        }

        void melee(int id, long tick) {
            if (id != target || tick < last || tick > last + 1 || tick == lastHit) return;
            if (lastGuard > lastHit && tick <= lastGuard + 12) {
                if (tick <= guardedHit + 40) guardUntil = tick + 28;
                guardedHit = tick;
            }
            if (tick <= lastHit + 40) pressUntil = tick + 24;
            lastHit = tick;
        }

        Response choose(int id, long tick, boolean evolved, double range, StagMove proposed, StagMove previous) {
            if (id != target || tick != last || !interveningCast || tick < ready) return null;
            if (proposed != SWEEP && proposed != STAMP && proposed != HEAVY
                    && proposed != CHARGE && proposed != FORK) return null;
            if (range <= 4.6 && previous != BOUND) {
                boolean guard = tick <= guardUntil;
                int circuit = Math.abs(wheelTicks);
                if (guard || circuit >= 42 || circuit >= 18 && tick <= pressUntil) {
                    float lead = Math.abs(orbitTicks) >= 8 ? (float)Math.clamp(orbitRate * 11, -.92, .92) : 0;
                    return new Response(BOUND, guard ? "stag-guard" : "stag-wheel", lead);
                }
            }
            // A long, one-sided circuit gets a lead fixed at cast time. A short sidestep
            // still gets the ordinary ground wave. Reversing direction clears the lead.
            if (Math.abs(orbitTicks) >= 22 && range <= 7) {
                StagMove intercept = range <= 4.6 ? SWEEP : evolved ? FORK : CHARGE;
                if (intercept != previous) {
                    float lead = (float)Math.clamp(orbitRate * (intercept == SWEEP ? 11 : 13), -.92, .92);
                    return new Response(intercept, "stag-orbit", lead);
                }
            }
            // Commit to both beats up front. The jump has its own gather and landing warning.
            if (plantedTicks >= 20 && tick <= pressUntil && range <= 4.6 && previous != BOUND)
                return new Response(BOUND, "stag-pin", 0);
            if (range <= 4.6 && tick <= flankUntil) {
                StagMove stomp = evolved ? ECHO : STAMP;
                if (stomp != proposed && stomp != previous) return new Response(stomp, "stag-flank", 0);
            }
            if (range <= 4.6 && tick <= pressUntil) {
                StagMove punish = proposed == SWEEP ? STAMP : SWEEP;
                if (punish != previous) return new Response(punish, "stag-press", 0);
            }
            if (range >= 5 && range <= 14 && tick <= cutoffUntil) {
                StagMove intercept = evolved ? FORK : CHARGE;
                if (previous != intercept) return new Response(intercept, "stag-cutoff",
                        (float)Math.atan2(escapeSide * 2.2, range));
            }
            return null;
        }

        void committed(long tick, Response response) {
            interveningCast = response == null;
            if (response != null) {
                ready = tick + 100;
                forget();
            }
        }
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
        if (this==BOUND && age>=20) remaining=LAND_LOCK-age;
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
    float landingOffset(float age) { return travel(secondHit()) - travel(age); }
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
    static final int TIDE_END=68;
    static final double TIDE_WIDTH=1.35;
    static final double PATH_HALF=1.55;
    static double pathAngle(int lane) {
        return .54 + lane * (2 * Math.PI / FLOWER_PATHS);
    }

    // Keep the opening a walkable width even at the end of the inward sweep.
    static boolean flowerGap(double right, double forward) {
        return flowerGap(right,forward,0);
    }
    static boolean flowerGap(double right, double forward,double clearance) {
        for (int lane = 0; lane < FLOWER_PATHS; lane++) {
            double angle = pathAngle(lane);
            double sin = Math.sin(angle), cos = Math.cos(angle);
            if (right * sin + forward * cos > 0 && Math.abs(right * cos - forward * sin) <= PATH_HALF+clearance) return true;
        }
        return false;
    }
    boolean doubleStomp() { return this==ECHO || this==REND; }
    boolean stomp() { return this == STAMP || this == HEAVY || doubleStomp(); }

    // The crown braces during the attack. Recoveries and positional counters remain full openings.
    boolean braced(double age) {
        int release = switch (this) {
            case IDLE, EVOLVE, RENEW, STAGGER -> 0;
            case RETURN, BUCK, BOUND -> secondHit();
            case ECHO -> REBOUND;
            case REND -> REBOUND + ROOT_TRAVEL;
            case BLOOM -> CANOPY.getLast().impact();
            case SOW -> SEEDS.getLast().impact();
            case TIDE -> TIDE_END;
            case FORK -> impact + FORK_TRAVEL;
            case CHARGE -> impact + 15;
            default -> impact;
        };
        return age<release;
    }
    boolean heavy(int pulse) {
        return this == CHARGE || this == HEAVY || (this == ECHO || this == BUCK) && pulse == 1;
    }
    int hoofImpact(double age) { return doubleStomp() && age >= RESET_HOOVES ? REBOUND : impact; }
    AttackWindow stompWindow(double age) {
        int hit=hoofImpact(age);
        if (this==REND) return hit==impact ? ROOT_SLAM.window()
                : new AttackWindow(RESET_HOOVES,hit,hit+ROOT_TRAVEL);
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
            case CHARGE -> List.of(new Cue(0,0,impact,impact+15,new Pattern.Strip(0,-1.2,0,2.75,3.6),14.4f,2.5));
            case REND -> age<RESET_HOOVES ? List.of(ROOT_SLAM)
                    : List.of(wave(1,RESET_HOOVES,REBOUND,ROOT_TRAVEL,12,age));
            case STAMP, HEAVY, ECHO -> {
                var timing=stompWindow(age);
                int pulse=timing.impact()==impact ? 0 : 1;
                yield List.of(wave(pulse,timing.warning(),timing.impact(),timing.span(),heavy(pulse) ? 14.4f : 9.6f,age));
            }
            case FORK -> ROOTS.stream().map(shape -> new Cue(0,0,impact,impact+FORK_TRAVEL+3,shape,12.8f,2.7)).toList();
            case TIDE -> {
                double front = tideRadius(age);
                yield List.of(new Cue(0,0,impact,TIDE_END,new Pattern.Arc(front,front+TIDE_WIDTH),16,2.6));
            }
        };
    }

    boolean connects(Cue cue, int age, double x, double z, double height, float facing) {
        double sin=Math.sin(facing), cos=Math.cos(facing);
        double right=x*cos-z*sin, forward=x*sin+z*cos;
        if (this==SOW) return cue.hits(age,right-seedX(cue.pulse()),forward-seedZ(cue.pulse()),height);
        if (this==BUCK && cue.pulse()==1) return cue.hits(age,-right,-forward,height);
        // The hooves slide a little after contact. Keep the wave at its announced center.
        if (this==BOUND && cue.pulse()==1) forward -= landingOffset(age);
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

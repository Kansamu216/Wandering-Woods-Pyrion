package dev.kansamu.pyrion;

import dev.kansamu.boss.CombatRead;
import dev.kansamu.boss.AttackMemory;
import java.util.HashMap;
import java.util.Map;

import static dev.kansamu.pyrion.WardenMove.*;

/** One decision per opening. Re-evaluate position while the opening lasts, never re-roll every tick. */
final class ForgeTactics {
    static final class Volley {
        private long expires;
        private int hits;

        boolean expired(long tick) {
            return tick>=expires;
        }

        float multiplier(long tick) {
            return expired(tick) ? .5f : (5-hits)*.1f;
        }

        void hit(long tick) {
            hits=expired(tick) ? 1 : Math.min(3,hits+1);
            expires=tick+80;
        }
    }

    private long flashReady, struckUntil, rangedUntil;
    private int striker=-1, shooter=-1, replyRoll;
    private WardenMove older=IDLE;
    private final Map<Integer,Volley> volleys=new HashMap<>();
    private final Map<Integer,AttackMemory<WardenMove>> results=new HashMap<>();
    private final Map<Integer,Long> pursuitUntil=new HashMap<>();

    enum Pressure {
        REAR("forge-rear",BACKDRAFT), FLANK("forge-flank",LOW),
        RHYTHM("forge-rhythm",QUICK), SWEEP("forge-sweep",LOW), LEAP("forge-leap",VAULT);

        final String strategy;
        final WardenMove move;

        Pressure(String strategy, WardenMove move) {
            this.strategy=strategy;
            this.move=move;
        }
    }

    // Only ordinary, uninterrupted openings teach the next response.
    private int watched=-1, side, missesInRow, rearHits;
    private long lastRear, lastCut;
    private int interval, cuts;
    private WardenMove missed=IDLE;

    void watch(int player) {
        side=0;
        if (watched==player) return;
        watched=player;
        missesInRow=rearHits=cuts=interval=0;
        missed=IDLE;
    }

    void retainTarget(int player) {
        if (watched!=player) watch(-1);
    }

    void rearHit(int player,long tick) {
        if (watched!=player || player<0 || rearHits>0 && tick==lastRear) return;
        rearHits=rearHits>0 && tick-lastRear<=32 ? 2 : 1;
        lastRear=tick;
    }

    // Three real, evenly spaced hits, never extrapolate clicks or a held button.
    void cut(int player,long tick) {
        if (watched!=player || player<0 || cuts>0 && tick==lastCut) return;
        long gap=tick-lastCut;
        if (cuts==0 || gap<7 || gap>24) cuts=1;
        else cuts=cuts>=2 && Math.abs(interval-gap)<=3 ? 3 : 2;
        interval=(int)gap;
        lastCut=tick;
    }

    // The second beat of LOW is a straight fissure. Aim it ahead of a persistent orbit
    // before the spin starts. The floor cue and both hits keep that same yaw.
    static float sweepLead(WardenMove move, double range, CombatRead.Habit habit) {
        if (move != LOW || range > 5.25 || !habit.circling()) return 0;
        return (float)Math.clamp(Math.atan2(habit.lateral() * 11, Math.max(2, range)), -.52, .52);
    }

    private static int drift(CombatRead.Habit habit) {
        if (Math.abs(habit.lateral())<=.13 || habit.orbit()*habit.lateral()<=0) return 0;
        return habit.lateral()>0 ? 1 : -1;
    }

    void impact(int player,CombatRead.Habit habit) {
        if (watched==player) side=drift(habit);
    }

    Pressure pressure(int player,long tick,int phase,double range,boolean behind,
                      CombatRead.Habit habit,WardenMove ordinary) {
        if (player<0 || watched!=player || habit.bracing() || habit.recovering()
                || ordinary==IDLE || ordinary==INFUSE || ordinary==GUARD || ordinary==INTERCEPT) return null;
        if (behind && range<=POSTURE.reach() && rearHits>=2 && tick-lastRear<=32) return Pressure.REAR;
        if (!behind && range<=4.8 && cuts==3 && tick-lastCut<=24 && ordinary!=QUICK) return Pressure.RHYTHM;
        if (missed==IDLE || misses(player,missed,tick)==0) return null;
        boolean repeated=side!=0 && side==drift(habit);
        if (range<=5.25 && ordinary!=LOW && missed!=LOW) {
            if (repeated) return Pressure.FLANK;
            if (missesInRow>=2) return Pressure.SWEEP;
        }
        if (phase>0 && range>5.4 && range<=10 && ordinary!=VAULT && missed!=VAULT
                && missesInRow>=2 && (repeated || habit.withdrawing())) return Pressure.LEAP;
        return null;
    }

    void missileHit(int player,long tick) {
        pursuitUntil.put(player,tick+60);
    }

    void finish(int player, WardenMove move, long tick, boolean landed) {
        if (player<0 || move.combo.beats().isEmpty() || move.transforming() || move==INFUSE) return;
        if (watched==player) {
            boolean recent=missed!=IDLE && misses(player,missed,tick)>0;
            missesInRow=landed ? 0 : recent ? 2 : 1;
            missed=landed ? IDLE : move;
        }
        results.computeIfAbsent(player,id -> new AttackMemory<>(240)).finish(move,tick,landed);
    }

    private int misses(int player, WardenMove move, long tick) {
        var memory=results.get(player);
        return memory==null ? 0 : memory.misses(move,tick);
    }

    Volley volley(int player) {
        return volleys.computeIfAbsent(player,id -> new Volley());
    }

    void forgetExpired(long tick) {
        volleys.values().removeIf(volley -> volley.expired(tick));
        pursuitUntil.values().removeIf(expiry -> tick>=expiry);
    }

    void struck(int player, long tick) {
        volleys.remove(player);
        pursuitUntil.remove(player);
        if (shooter==player) shooter=-1;
        striker=player;
        struckUntil=tick+23;
    }

    void ranged(int player, long tick) {
        shooter=player;
        rangedUntil=tick+90;
    }

    boolean pursuing(int player, long tick) {
        return shooter==player && tick<rangedUntil;
    }

    void opened(WardenMove previous, int roll) {
        older=previous;
        replyRoll=roll;
    }

    void flashed(int phase, long tick) {
        flashReady=tick+(phase==1 ? 99 : 72);
    }

    WardenMove choose(int phase, int cycle, double distance, WardenMove previous, CombatRead.Habit habit,
                      boolean intercept, boolean shoot, int roll, int player, long tick) {
        if (intercept && habit.recovering() && distance<=24 && distance>4) return INTERCEPT;
        if (phase>0 && cycle>=5 && distance<=10) return INFUSE;
        if (distance>7 || distance>5.4 && (phase>0 || pursuing(player,tick)))
            return pursuit(phase,distance,previous,habit,shoot,roll,player,tick);
        if (phase>0 && cycle<5 && previous!=IDLE && previous!=FLASH && tick>=flashReady
                && player==striker && tick<struckUntil && distance<=3.45 && !habit.bracing() && roll<24) {
            return FLASH;
        }
        if (intercept && habit.recovering() && distance<=4) return QUICK;
        var choice=melee(phase,distance,previous,habit,roll);
        if (distance<4.6 && !habit.bracing() && !habit.circling() && !habit.withdrawing()
                && (choice==older || misses(player,choice,tick)>0)) {
            return melee(phase,distance,previous,habit,(roll+47)%100);
        }
        return choice;
    }

    // Let the opponent's last successful dodge change the next approach.
    // A zero score means keep closing on foot while the launcher reloads.
    private WardenMove pursuit(int phase,double range,WardenMove previous,CombatRead.Habit habit,
                              boolean shoot,int roll,int player,long tick) {
        boolean closing=range<=10 && phase>0;
        boolean sideways=habit.circling() || Math.abs(habit.lateral())>.13;
        boolean ranged=pursuing(player,tick);
        boolean press=tick<pursuitUntil.getOrDefault(player,0L);
        int rush=closing ? 78+(habit.withdrawing() ? 27 : 0)+(ranged ? 15 : 0) : 0;
        int vault=closing ? 61+(sideways || habit.bracing() || previous==RUSH ? 39 : 0) : 0;
        int reach=range<=14 ? 47+(ranged ? 22 : 0)-(sideways ? 26 : 0) : 0;
        int single=shoot ? 55+(range>14 ? 33 : 0)+(habit.withdrawing() ? 9 : 0) : 0;
        int split=shoot && phase==2 && range>=8 ? 46+(sideways ? 56 : 0)+(previous==CINDER ? 22 : 0) : 0;
        var best=IDLE;
        int high=0;
        for (var action:PURSUIT) {
            int score=switch (action) {
                case RUSH -> rush;
                case VAULT -> vault;
                case REACH -> reach;
                case CINDER -> single;
                case SPLIT -> split;
                default -> 0;
            };
            if (score<=0) continue;
            if (press && !action.handShot()) score+=39;
            score-=misses(player,action,tick)*24;
            if (action==previous) score-=36;
            if (action==older) score-=9;
            score+=(roll+action.ordinal()*7)%11;
            if (score>high) {
                best=action;
                high=score;
            }
        }
        return best;
    }

    private static final WardenMove[] PURSUIT={RUSH,VAULT,REACH,CINDER,SPLIT};

    WardenMove reply(WardenMove move, int phase, int age, double x, double z, float yaw,
                     CombatRead.Habit habit, int player, long tick) {
        if (tick>=flashReady && move.offhandOpening(phase,age,x,z,yaw)) {
            boolean pressing=player==striker && tick<struckUntil || habit.retreat()<-.65;
            boolean flank=x*Math.cos(yaw)-z*Math.sin(yaw)<-.65;
            int chance=habit.bracing() ? 8 : pressing ? 83 : flank ? 68 : 34;
            if (replyRoll<chance) return FLASH;
        }
        return move.followUp(phase,age,x,z,yaw);
    }

    // Project only observed lateral motion. The normal wind-up still locks before launch.
    static float aimShot(WardenMove move, double x, double z, CombatRead.Habit habit) {
        double range=Math.hypot(x,z);
        if (range<5) return (float)Math.atan2(x,z);
        double offset=habit.lateral()*(7+range/1.5);
        if (move==SPLIT && Math.abs(offset)>.7) {
            // Put one lane on the projected path instead of aiming the gap at the player.
            offset-=Math.copySign(splitOffset(range),offset);
        }
        return (float)(Math.atan2(x,z)+Math.clamp(Math.atan2(offset,range),-.32,.32));
    }
}

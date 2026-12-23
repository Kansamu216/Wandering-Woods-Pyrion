package dev.kansamu.pyrion;

import dev.kansamu.boss.AttackExchange;
import dev.kansamu.boss.AttackExchange.Result;
import dev.kansamu.boss.CombatDirector.Intent;
import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Pattern;
import dev.kansamu.pyrion.LossaGuardian.Move;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/** A single clock drives both lanes, the casting gestures and the release cues. */
final class LossaDuet {
    static final int COUNT = 3;
    static final int OPEN = Move.PAS.ticks, TURN = Move.SPIRAL.ticks;
    static final int SOLO = OPEN + TURN, GATHER = SOLO + 2 * Move.WATER_BLADES.ticks;
    static final int PERIOD = GATHER + TURN;
    static final int WIND = 39, SWING = 56, END = 66;
    static final float ARC = 1.27f;
    static final double SWEEP_COS = .917;
    static final double REACH = 4.9;
    static final double SPACE = 3.65;
    static final double SPEED = 1.65;
    static final Cue TAIL = new Cue(0, WIND, SWING, END, new Pattern.Arc(0, REACH), 20, 1.5);
    private final LossaGuardian boss;
    final MinecraftCombat combat = new MinecraftCombat();
    final AttackExchange<Move> exchange = new AttackExchange<>();
    private boolean extraJets, bracket;
    private final LossaFootwork diver = new LossaFootwork();
    private boolean aimedJets;
    private final WakeRead wake = new WakeRead();
    private boolean ledBlade;
    private LossaDuetReflow reflow;
    private final Map<UUID,Integer> bladeContacts = new HashMap<>();
    private int contactOrder;
    private long last = Long.MIN_VALUE;
    private long start;
    private double depth = -5.5;
    private Vec3 velocity = Vec3.ZERO;
    private Vec3 bearing = new Vec3(0, 0, 1);

    LossaDuet(LossaGuardian boss) { this.boss = boss; }

    static Move part(int slot, long tick) {
        long phase = tick % PERIOD;
        if (phase < OPEN) return Move.PAS;
        if (phase >= GATHER) return Move.REPRISE;
        if ((tick / PERIOD & 1) == slot) return Move.WATER_BLADES;
        return phase < SOLO ? Move.SPIRAL : Move.TAIL_SWEEP;
    }

    // The opening jet and paired phrases are fixed. A later sweep may turn into
    // a second, aimed jet phrase once per separation, leaving at least one sweep.
    static Move branch(Move base, Intent intent, boolean used) {
        if (base!=Move.TAIL_SWEEP || used) return base;
        return intent==Intent.FLUSH || intent==Intent.PURSUE ? Move.SPIRAL : base;
    }

    static Move respond(Move base, Move previous, Intent intent, Result result, boolean used) {
        if (base==Move.WATER_BLADES && previous.blades()>0 && result==Result.PARRIED)
            return Move.SHORT_VOLLEY;
        if (base==Move.TAIL_SWEEP && previous==Move.TAIL_SWEEP) {
            if (result==Result.PARRIED) return Move.TAIL_SWEEP;
            if (!used && result==Result.MISSED) return Move.SPIRAL;
        }
        return branch(base,intent,used);
    }

    // Measure motion around the arena, not the caster. The outside dancer changes banks
    // during a volley, but an uninterrupted orbit still has the same angular sign.
    static final class WakeRead {
        private int swimmer, turns, climbs, shelf;
        private long last;
        private Vec3 previous;
        private double spin, rise;

        void reset() {
            previous = null;
            turns = climbs = shelf = 0;
            spin = rise = 0;
        }

        void observe(long tick, int id, Vec3 offset) {
            if (previous != null && (swimmer != id || tick != last + 1 || previous.distanceToSqr(offset) > 9)) reset();
            if (previous != null) {
                double r = offset.horizontalDistance();
                double before = previous.horizontalDistance();
                double angle = Math.atan2(offset.x * previous.z - offset.z * previous.x,
                        offset.x * previous.x + offset.z * previous.z);
                double dy = offset.y - previous.y;
                boolean circling = Math.min(r, before) >= 2 && Math.abs(angle) * r >= .065
                        && Math.abs(r - before) < .12 && Math.abs(angle) < .2;
                turns = !circling ? 0 : spin * angle > 0 ? Math.min(24, turns + 1) : 1;
                spin = turns > 1 ? spin * .75 + angle * .25 : angle;
                climbs = Math.abs(dy) < .06 ? 0 : rise * dy > 0 ? Math.min(24, climbs + 1) : 1;
                rise = climbs > 1 ? rise * .75 + dy * .25 : dy;
                shelf = Math.abs(offset.y) >= 6 && Math.abs(dy) < .06 ? Math.min(24, shelf + 1) : 0;
            }
            swimmer = id;
            previous = offset;
            last = tick;
        }

        boolean orbit() { return turns >= 12; }
        boolean changingDepth() { return climbs >= 9; }
        boolean holdingDepth() { return shelf >= 24; }

        boolean interceptBlade(Move move, int index, boolean used, double rangeSquared) {
            return !used && move == Move.WATER_BLADES && index < 2 && rangeSquared >= 16
                    && (orbit() || changingDepth());
        }

        boolean redirect(Cue cue) {
            return (cue == LossaDance.CUT || cue == LossaDance.RETURN)
                    && (orbit() || changingDepth() || cue == LossaDance.RETURN && holdingDepth());
        }

        Vec3 lead(Vec3 offset, double ticks) {
            double turn = orbit() ? Mth.clamp(spin * ticks, -.92, .92) : 0;
            double lift = changingDepth() ? Mth.clamp(rise * ticks, -2.8, 2.8) : 0;
            return limit(offset.yRot((float)turn).subtract(offset).add(0, lift, 0), 3.8);
        }
    }

    private Move choose(int slot,long tick,long now,Player target,boolean visible) {
        var base=part(slot,tick);
        var previous=boss.move();
        var id=target.getUUID();
        var result=exchange.finish(id,previous,now);
        bracket = aimedJets = false;
        if (!boss.sharedLife() || LossaDance.paired(base)) return base;
        boolean opening=tick%PERIOD==OPEN;
        if (opening) extraJets=false;
        int span=opening ? TURN : Move.WATER_BLADES.ticks;
        var intent=combat.commit(now,span);
        var next=respond(base,previous,intent,result,extraJets);
        var offset = target.position().subtract(boss.center.getCenter());
        boolean cutOff = wake.orbit() || wake.changingDepth() || wake.holdingDepth();
        if (visible && interceptJets(base, extraJets, result, diver, offset.horizontalDistance(), cutOff)) {
            aimedJets = true;
            next = Move.SPIRAL;
            BossPressure.note(boss, target.getId(), "duet-channel", next);
        }
        if (next==Move.SPIRAL && !opening) extraJets=true;
        if (visible) {
            bracket=previous==Move.WATER_BLADES && next==Move.WATER_BLADES && result==Result.MISSED;
            exchange.begin(id,next,now+span);
        }
        return next;
    }

    // Leave a sweep in every separation. A close diver at the pivot would be safe from all three jets.
    static boolean interceptJets(Move base, boolean used, Result result, LossaFootwork read, double radius) {
        return interceptJets(base, used, result, read, radius, false);
    }

    private static boolean interceptJets(Move base, boolean used, Result result, LossaFootwork read,
                                         double radius, boolean cutOff) {
        return !used && (base == Move.SPIRAL || base == Move.TAIL_SWEEP && result != Result.PARRIED)
                && radius >= 2.75 && radius <= 10.5 && (cutOff || read.depth() != 0 || read.strafe() != 0 || read.hovering());
    }

    // Integral of smoothstep. Accelerate into the paired turn and ease out along its tangent.
    private static double ramp(double t) {
        if (t <= 0) return 0;
        if (t >= 15) return t - 7.5;
        double x = t / 15;
        return 15 * x * x * x * (1 - x * .5);
    }

    // Keep the two bodies on opposite sides of one moving pivot. The lead dancer
    // takes a shorter step while the follower travels the longer arc.
    static Vec3 path(int slot, double tick) {
        double phase = (tick % PERIOD + PERIOD) % PERIOD;
        boolean outer = ((long)(tick / PERIOD) & 1) == slot;
        float t = (float)phase;
        double beat = tick * Math.PI * 8 / PERIOD;
        // Save the fast revolution for the two live sweeps. Leave the clasp and return readable.
        double spin = (ramp(phase - 30) - ramp(phase - 78)) * Math.TAU / 48;
        double angle = beat + spin + (slot == 0 ? -.5 : .5) * Math.PI;
        double side = slot == 0 ? 1 : -1;
        double u = Mth.clamp(Math.min((phase - OPEN) / TURN, (GATHER + 44 - phase) / 44), 0, 1);
        double spread = u * u * u * (10 + u * (-15 + u * 6));
        double open = 1 - Curve.ease(t, 23, 46);
        double catchUp = Curve.hold(t, 66, 88, 95, 114);
        double reunion = Curve.ease(t, GATHER, GATHER + 41);
        double together = open + catchUp + reunion;
        double rest = 1 - Curve.ease(t, 0, 10) + Curve.ease(t, PERIOD - 10, PERIOD);
        double lead = (open - catchUp + reunion) * side;
        double r = Mth.lerp(spread, Mth.lerp(together, 2.48, .515 + rest * .89), outer ? 13.2 : 2.25);
        r -= .064 * lead;
        double lift = Mth.lerp(spread, .24 * Math.sin(angle + .8) * (1 - together),
                outer ? 2.25 + 1.52 * Math.cos(angle) : .62 * Math.sin(angle * 2));
        lift += .052 * lead + together * .13 * Math.sin(beat * 2);
        return new Vec3(Math.sin(angle)*r, lift, Math.cos(angle)*r);
    }

    // Face the partner while circling. The outside dancer casts into the arena.
    static Vec3 look(int slot, double tick) {
        var v = path(slot, tick);
        return new Vec3(-v.x, -.4 * v.y, -v.z);
    }

    static float facing(Vec3 v) { return (float)(-Math.atan2(v.x, v.z) * Mth.RAD_TO_DEG); }

    static Vec3 limit(Vec3 v, double max) {
        return v.lengthSqr() > max * max ? v.normalize().scale(max) : v;
    }

    private static LossaDuet of(LossaGuardian dancer) { return ((LossaMarlin)dancer.behavior).duet; }

    void reset() {
        reflow = null;
        last = Long.MIN_VALUE;
        velocity = Vec3.ZERO;
        depth = -5.5;
        combat.reset();
        diver.reset();
        wake.reset();
        exchange.cancel();
        bladeContacts.clear();
    }

    static void breakWard(LossaGuardian struck, LossaGuardian partner, Player breaker) {
        var dance = of(struck);
        int lead = (int)((struck.level().getGameTime() - dance.start) / PERIOD & 1);
        var plan = LossaDuetReflow.at(struck,breaker,1-lead);
        dance.enter(plan,true);
        of(partner).enter(plan,true);
    }

    private void enter(LossaDuetReflow plan, boolean carry) {
        reflow = plan;
        diver.reset();
        wake.reset();
        exchange.cancel();
        bracket = extraJets = false;
        velocity = carry ? boss.getDeltaMovement() : Vec3.ZERO;
        boss.reflow(plan.start(),carry);
    }

    void save(CompoundTag tag) {
        if (reflow != null) reflow.save(tag);
    }

    void load(CompoundTag tag) {
        var plan = LossaDuetReflow.load(boss,tag);
        // Never resurrect a projectile from a chunk snapshot.
        if (plan != null) enter(plan,false);
    }

    // If one chunk predates the break, restore the same absolute deadline.
    static void reconcile(LossaGuardian first, LossaGuardian second) {
        var a = of(first);
        var b = of(second);
        if (a.reflow == b.reflow) return;
        var plan = a.reflow == null ? b.reflow : b.reflow == null ? a.reflow
                : a.reflow.start() <= b.reflow.start() ? a.reflow : b.reflow;
        if (first.level().getGameTime() - plan.start() >= Move.REFLOW.ticks) return;
        if (!plan.equals(a.reflow)) a.enter(plan,false);
        if (!plan.equals(b.reflow)) b.enter(plan,false);
    }

    private void returnFlow(ServerLevel world, int age) {
        int slot = boss.duoSlot();
        if (boss.move()!=Move.REFLOW) boss.reflow(reflow.start(),false);
        var center = boss.center.getCenter();
        depth = Mth.clamp(reflow.focus().y,boss.bottom()+7.8,boss.top()-5.5)-center.y;
        var home = center.add(path(slot,0)).add(0,depth,0);
        var here = boss.getBoundingBox().getCenter();
        velocity = reflow.step(slot,age,here,velocity,home);
        boss.setDeltaMovement(velocity);
        var face = age < LossaDuetReflow.RELEASE ? reflow.focus().subtract(here) : look(slot,0);
        boss.heading = Vec3.directionFromRotation(Mth.approachDegrees(boss.getXRot(),0,4),
                Mth.approachDegrees(boss.getYRot(),facing(face),10));
        if (slot == 0) {
            if (age == 10) boss.audio.at(reflow.focus(), AudioBank.get("boss.duet.approach"), .78f, 1.15f);
            if (age == LossaDuetReflow.OPEN) boss.playSound(AudioBank.get("boss.duet.open"), 1.35f, 1);
            if (age == LossaDuetReflow.RELEASE) boss.playSound(AudioBank.get("boss.duet.close"), 1.1f, 1);
        }
        if (age < bladeCue(0).window().span()) {
            for (int i=0;i<boss.outgoing().blades();i++)
                fly(world,i,boss.cutAge()+age-fire(i));
        }
    }

    void engage(ServerLevel world, Player player) {
        long now = world.getGameTime();
        if (reflow != null) {
            long age = now - reflow.start();
            if (age >= 0 && age < Move.REFLOW.ticks) {
                last = now;
                returnFlow(world,(int)age);
                return;
            }
            // Begin a complete opening on this tick, even after a gap in simulation.
            start = now - (long)reflow.nextLead()*PERIOD;
            reflow = null;
            last = now - 1;
        }
        if (last != now - 1) {
            combat.reset();
            exchange.cancel();
            start = now;
            velocity = Vec3.ZERO;
            var other = LossaTrials.companion(world, boss);
            if (other != null) ((LossaMarlin)other.behavior).duet.start = now;
        }
        last = now;
        long tick = now - start;
        int slot = boss.duoSlot();
        long phase = tick % PERIOD;
        boolean visible = !boss.sharedLife() || combat.observe(boss,player,now);
        if (visible && boss.sharedLife()) diver.observe(now, player.getId(), player.position(), player.getY() - boss.getY());
        else diver.reset();
        if (visible && boss.sharedLife() && boss.ward() <= 0)
            wake.observe(now, player.getId(), player.getBoundingBox().getCenter().subtract(boss.center.getCenter()));
        else wake.reset();
        if (exchange.target()!=null && (!visible || !exchange.target().equals(player.getUUID()))) {
            exchange.cancel();
            bracket=false;
        }
        if (phase == 0 || phase == OPEN || phase == SOLO || phase == SOLO + Move.WATER_BLADES.ticks || phase == GATHER) {
            boss.begin(choose(slot,tick,now,player,visible));
            if (boss.move().blades()>0) {
                bladeContacts.clear();
                contactOrder = 0;
                ledBlade = false;
                for (int i = 0; i < COUNT; i++) boss.bladePoint(i * 2 + 1, Vec3.ZERO);
            }
        }
        var here = boss.getBoundingBox().getCenter();
        var center = boss.center.getCenter();
        var target = visible ? player.getBoundingBox().getCenter() : center.add(0,depth,0);
        double level = Mth.clamp(target.y, boss.bottom() + 7.8, boss.top() - 5.5) - center.y;
        depth += Mth.clamp((level - depth) * .043, -.14, .14);
        var point = center.add(path(slot, tick)).add(0, depth, 0);
        var tangent = path(slot, tick + 1).subtract(path(slot, tick));
        int age = (int)boss.elapsed(0);
        double pair = boss.sharedLife() ? LossaStroke.gather(boss.move(), age) : 0;
        var cruise = tangent.add(limit(point.subtract(here).scale(.18 + .24 * pair), .46));
        // Bend the arc around a diver before entering the camera. Keep the
        // tangential component so a player crossing a lane cannot stop the dance.
        var eye = player.getEyePosition();
        var forward = cruise.normalize();
        var gap = eye.subtract(here);
        var miss = forward.scale(Mth.clamp(gap.dot(forward), 0, 4)).subtract(gap);
        double weight = Mth.clamp((2.85 - miss.length()) / 1.6, 0, 1);
        if (weight > 0 && gap.dot(forward) > -.4) {
            var evade = miss.add(0, (slot == 0 ? .62 : -.62) * weight, 0).normalize();
            cruise = cruise.add(evade.scale(weight * .43 * (1 - pair)));
        }
        velocity = limit(velocity.add(limit(cruise.subtract(velocity), .11)), .94);
        var towards = gap.normalize();
        double closing = velocity.dot(towards);
        double clearance = Math.max(-.27, (gap.length() - 2.55) * .53);
        if (closing > clearance) velocity = velocity.subtract(towards.scale(closing - clearance));
        boss.setDeltaMovement(velocity);
        var direction = boss.sharedLife() ? look(slot, tick) : velocity.add(tangent.scale(.55));
        if (direction.horizontalDistanceSqr() > .001) {
            float yaw = facing(direction);
            float pitch = (float)(-Math.atan2(direction.y, direction.horizontalDistance()) * Mth.RAD_TO_DEG);
            boss.heading = Vec3.directionFromRotation(
                    Mth.approachDegrees(boss.getXRot(), Mth.clamp(pitch, -32, 32), 4),
                    Mth.approachDegrees(boss.getYRot(), yaw, boss.sharedLife() ? 18 : 9));
        }
        if (boss.sharedLife() && LossaDance.paired(boss.move())) {
            boolean bank = false;
            var beat = LossaDance.beat(boss.move(), age);
            if (beat != null && beat != LossaDance.TURN_AGAIN && age == beat.warning()) {
                // Both partners observe the same escapes. Only the lead publishes the paired wave.
                diver.warning(target.subtract(center), Math.min(14, beat.impact() - age - 1));
                if (slot == 0 && wake.redirect(beat)) {
                    var shift = wake.lead(target.subtract(center), beat.impact() - age + 5);
                    if (beat == LossaDance.CUT && !wake.changingDepth()) shift = shift.add(0, diver.depth() * 1.45, 0);
                    target = projected(target, shift);
                    bank = beat == LossaDance.RETURN;
                    BossPressure.note(boss, player.getId(), bank ? "duet-undertow" : "duet-arc",
                            bank ? LossaDance.Step.RETURN : LossaDance.Step.CUT);
                } else if (slot == 0 && beat == LossaDance.CUT && diver.depth() != 0) {
                    target = target.add(0, diver.depth() * 1.45, 0);
                    BossPressure.note(boss, player.getId(), "duet-depth", LossaDance.Step.CUT);
                }
            }
            if (slot == 0) LossaDance.perform(boss, world, target, age, bank);
        }
        if (boss.move() == Move.SPIRAL && boss.sharedLife()) {
            if (age == 0 && aimedJets) {
                var offset = target.subtract(center);
                var shift = wake.orbit() || wake.changingDepth() ? wake.lead(offset, LossaJets.RISE + 5)
                        : diver.lead(offset, 1.6);
                target = projected(target, shift);
            }
            LossaJets.perform(boss, world, target, age, extraJets || aimedJets);
        }
        if (boss.move().blades()>0) volley(world, target, age, player.getId());
        if (boss.move() == Move.TAIL_SWEEP) {
            if (age == WIND) {
                double impact = tick + (SWING + END) * .5 - WIND;
                // Aim the wake at the diver's current lane. No retargeting during the windup.
                var future = center.add(path(slot, impact));
                bearing = flat(combat.predict(target,now,5,1.1).subtract(future));
                boss.bladePoint(0, bearing);
                boss.playSound(AudioBank.get("boss.duet.aim"), .8f, .86f);
            }
            if (age == SWING) boss.playSound(AudioBank.get("boss.duet.sweep"), 1.25f, 1);
            if (TAIL.live(age)) boss.strike(world, TAIL, BossBalance.Hit.HEAVY, d -> tailHits(age, bearing, d));
        }
    }

    private Vec3 flat(Vec3 delta) {
        if (delta.horizontalDistanceSqr() < .001) return new Vec3(boss.duoSlot() == 0 ? -1 : 1, 0, 0);
        return new Vec3(delta.x, 0, delta.z).normalize();
    }

    void broadside(Vec3 offset) {
        var side = flat(offset).yRot(boss.duoSlot() == 0 ? Mth.HALF_PI : -Mth.HALF_PI);
        float yaw = (float)(-Math.atan2(side.x, side.z) * Mth.RAD_TO_DEG);
        boss.heading = Vec3.directionFromRotation(Mth.approachDegrees(boss.getXRot(), 0, 14),
                Mth.approachDegrees(boss.getYRot(), yaw, 14));
    }

    static float swing(float age) {
        return Mth.lerp(Curve.ease(age, SWING, END), -ARC, ARC);
    }

    static boolean tailHits(int age, Vec3 axis, Vec3 delta) {
        if (!TAIL.hits(age, delta.x, delta.z, delta.y)) return false;
        var ray = axis.yRot(swing(age + .5f));
        return ray.dot(delta) >= delta.horizontalDistance() * SWEEP_COS;
    }

    // Slide away from an approaching swimmer without turning the bill towards their camera.
    void space(Vec3 offset, Vec3 step) {
        double distance = offset.length();
        var axis = distance < .01 ? flat(Vec3.ZERO) : offset.scale(1 / distance);
        double closing = step.dot(axis);
        double limit = Math.max(-.38, distance - SPACE);
        boss.setDeltaMovement(closing > limit ? step.subtract(axis.scale(closing - limit)) : step);
    }

    static final int WARNING = 10;
    private static final Cue[] BLADES=new Cue[COUNT];
    static {
        for (int i=0;i<COUNT;i++) {
            int release=LossaDuetClip.bladeRelease(i);
            BLADES[i]=new Cue(i,release-WARNING,release,release+(int)Math.ceil(43/SPEED),new Pattern.Arc(0,43),19,.86);
        }
    }
    static Cue bladeCue(int i) { return BLADES[i]; }
    static int fire(int i) { return bladeCue(i).impact(); }

    static Vec3 across(Vec3 axis) {
        return axis.horizontalDistanceSqr() < .001 ? new Vec3(1, 0, 0) : new Vec3(axis.z, 0, -axis.x).normalize();
    }

    static boolean bladeHits(Vec3 path, int flight, Vec3 point) {
        return LossaBlade.hits(path, flight, point);
    }

    // Blocks, shield direction and visuals all use the point of release, even after the fish has turned.
    static final class BladeDamage extends DamageSource {
        BladeDamage(LossaGuardian owner, Vec3 point) {
            super(owner.damageSources().mobAttack(owner).typeHolder(), null, owner, point);
        }
    }

    // Alternate the two edges of the swim lane. Both points freeze before release.
    static Vec3 flank(Vec3 target, Vec3 origin, int index) {
        return target.add(across(target.subtract(origin)).scale(index==1 ? 1.42 : -1.42));
    }

    private Vec3 projected(Vec3 target, Vec3 shift) {
        double y = Mth.clamp(target.y + shift.y, boss.bottom() + .5, boss.top() + .5);
        return new Vec3(target.x + shift.x, y, target.z + shift.z);
    }

    private void volley(ServerLevel world, Vec3 target, int age, int playerId) {
        for (int i = 0; i < boss.move().blades(); i++) {
            var cue=bladeCue(i);
            if (!cue.visible(age)) continue;
            int flight=age-cue.impact();
            if (age==cue.warning()) {
                // While winding up, store the point to dodge. The muzzle is still moving.
                // One interception per full volley. Leave parry-shortened volleys and the final blade alone.
                var point = i==0 ? target : combat.predict(target,world.getGameTime(),i==1 ? 7 : 4,1.35);
                var origin = boss.getBoundingBox().getCenter();
                var axis = target.subtract(origin);
                if (wake.interceptBlade(boss.move(), i, ledBlade, axis.lengthSqr())) {
                    double delay = WARNING + Math.min(10, axis.length() / SPEED);
                    point = projected(target, wake.lead(target.subtract(boss.center.getCenter()), delay));
                    ledBlade = true;
                    BossPressure.note(boss, playerId, wake.orbit() ? "duet-orbit" : "duet-dive", boss.move());
                } else if (!ledBlade && i == 1 && (diver.depth() != 0 || diver.strafe() != 0)) {
                    point = target.add(diver.lead(axis, Math.min(2.15, axis.length() * .24)));
                    BossPressure.note(boss, playerId, "duet-crossfire", boss.move());
                } else if (bracket && i>0) point=flank(target,origin,i);
                diver.warning(axis, WARNING - 1);
                boss.bladePoint(i * 2, point);
                if (i == 0) boss.playSound(AudioBank.get("boss.duet.aim"), .92f, 1);
            }
            if (flight < 0) continue;
            if (flight == 0) {
                var palm = boss.sharedLife() ? boss.position().add(LossaStroke.release(boss)) : boss.getBoundingBox().getCenter();
                var aim = boss.bladePoint(i * 2).subtract(palm).normalize();
                var clip = world.clip(new ClipContext(palm, palm.add(aim.scale(43)), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, boss));
                boss.bladePoint(i * 2, palm);
                boss.bladePoint(i * 2 + 1, clip.getLocation().subtract(palm));
            }
            fly(world,i,flight);
        }
    }

    private void fly(ServerLevel world, int i, int flight) {
        var ray = LossaBlade.ray(boss.bladePoint(i*2+1));
        if (!ray.flying(flight)) return;
        var origin = boss.bladePoint(i*2);
        if (flight == 0) boss.audio.burst(origin, boss.duoSlot() == 0
                ? AudioBank.get("boss.duet.surge") : AudioBank.get("boss.duet.depth"), i == 0 ? 1.05f : .82f, 1);
        for (var player : world.players()) {
            if (!boss.isAlive()) return;
            if (boss.participant(player) && boss.canAttack(player)) contactBlade(player,i,flight,origin,ray);
        }
    }

    // A far swimmer can meet blade one after a nearer player has already met blade two.
    // Keep ownership by projectile through the cast change. Feed the encounter in contact order.
    boolean contactBlade(Player player, int i, int flight, Vec3 origin, LossaBlade.Ray ray) {
        var id = player.getUUID();
        int mask = bladeContacts.getOrDefault(id,0);
        if ((mask & (1<<i)) != 0 || !LossaBlade.hits(ray,flight,player.getBoundingBox().getCenter().subtract(origin)))
            return false;
        bladeContacts.put(id,mask | (1<<i));
        var cue = bladeCue(i);
        var contact = new Cue(contactOrder++,cue.warning(),cue.impact(),cue.end(),cue.shape(),cue.damage(),cue.clearance());
        boss.resolveContact(player,new BladeDamage(boss,origin),contact,BossBalance.Hit.NORMAL);
        return true;
    }
}

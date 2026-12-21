package dev.kansamu.pyrion;

import dev.kansamu.boss.AttackExchange;
import dev.kansamu.boss.AttackExchange.Result;
import dev.kansamu.boss.CombatDirector.Intent;
import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Pattern;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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
    static final Cue TAIL = new Cue(0, WIND, SWING, END, new Pattern.Arc(0, REACH), 12, 1.5);
    private final LossaGuardian boss;
    final MinecraftCombat combat = new MinecraftCombat();
    final AttackExchange<Move> exchange = new AttackExchange<>();
    private boolean extraJets, bracket;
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

    private Move choose(int slot,long tick,long now,Player target,boolean visible) {
        var base=part(slot,tick);
        var previous=boss.move();
        var id=target.getUUID();
        var result=exchange.finish(id,previous,now);
        bracket=false;
        if (!boss.sharedLife() || LossaDance.paired(base)) return base;
        boolean opening=tick%PERIOD==OPEN;
        if (opening) extraJets=false;
        int span=opening ? TURN : Move.WATER_BLADES.ticks;
        var intent=combat.commit(now,span);
        var next=respond(base,previous,intent,result,extraJets);
        if (next==Move.SPIRAL && !opening) extraJets=true;
        if (visible) {
            bracket=previous==Move.WATER_BLADES && next==Move.WATER_BLADES && result==Result.MISSED;
            exchange.begin(id,next,now+span);
        }
        return next;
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

    private static Vec3 limit(Vec3 v, double max) {
        return v.lengthSqr() > max * max ? v.normalize().scale(max) : v;
    }

    void engage(ServerLevel world, Player player) {
        long now = world.getGameTime();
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
        if (exchange.target()!=null && (!visible || !exchange.target().equals(player.getUUID()))) {
            exchange.cancel();
            bracket=false;
        }
        if (phase == 0 || phase == OPEN || phase == SOLO || phase == SOLO + Move.WATER_BLADES.ticks || phase == GATHER) {
            boss.begin(choose(slot,tick,now,player,visible));
            if (boss.move().blades()>0) {
                for (int i = 0; i < COUNT; i++) boss.bladePoint(i * 2 + 1, Vec3.ZERO);
            }
            if (phase == OPEN) boss.playSound(SoundEvents.DOLPHIN_SWIM, .85f, slot == 0 ? 1.28f : .86f);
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
        if (slot == 0 && boss.sharedLife() && LossaDance.paired(boss.move()))
            LossaDance.perform(boss, world, target, age);
        if (boss.move() == Move.SPIRAL && boss.sharedLife()) LossaJets.perform(boss, world, target, age, extraJets);
        if (boss.move().blades()>0) volley(world, target, age);
        if (boss.move() == Move.TAIL_SWEEP) {
            if (age == WIND) {
                double impact = tick + (SWING + END) * .5 - WIND;
                // Aim the wake at the diver's current lane. No retargeting during the windup.
                var future = center.add(path(slot, impact));
                bearing = flat(combat.predict(target,now,5,1.1).subtract(future));
                boss.bladePoint(0, bearing);
                boss.playSound(SoundEvents.DOLPHIN_ATTACK, 1, .65f);
            }
            if (age == SWING) boss.playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 1.25f, .96f);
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
            BLADES[i]=new Cue(i,release-WARNING,release,release+(int)Math.ceil(43/SPEED),new Pattern.Arc(0,43),8,.86);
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

    private void volley(ServerLevel world, Vec3 target, int age) {
        for (int i = 0; i < boss.move().blades(); i++) {
            var cue=bladeCue(i);
            if (!cue.visible(age)) continue;
            int flight=age-cue.impact();
            if (age==cue.warning()) {
                // While winding up, store the point to dodge. The muzzle is still moving.
                // First blade tests the current lane. Only subsequent warnings lead the swimmer.
                var point = i==0 ? target : combat.predict(target,world.getGameTime(),i==1 ? 7 : 4,1.35);
                if (bracket && i>0) point=flank(target,boss.getBoundingBox().getCenter(),i);
                boss.bladePoint(i * 2, point);
                boss.playSound(SoundEvents.TRIDENT_RETURN, 1.15f, 1.2f + i * .18f);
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
            Vec3 path = boss.bladePoint(i * 2 + 1);
            var ray=LossaBlade.ray(path);
            if (!ray.flying(flight)) continue;
            Vec3 origin = boss.bladePoint(i * 2);
            if (flight == 0) world.playSound(null, origin.x, origin.y, origin.z, SoundEvents.TRIDENT_THROW.value(),
                    boss.getSoundSource(), 1.35f, 1.1f + i * .15f);
            boss.strike(world, cue, BossBalance.Hit.NORMAL, origin, new BladeDamage(boss, origin),
                    delta -> LossaBlade.hits(ray,flight,delta));
        }
    }
}

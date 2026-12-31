package dev.kansamu.pyrion;

import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Pattern;
import dev.kansamu.boss.Space3;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

final class LossaEel extends LossaBehavior {
    static final int LINKS = 20;
    static final double PITCH = 1.68;
    static final int CURL_TICKS = 23, LOCK = 17;
    static final int FORK_WARNING = 26;
    static final double HEAD_RADIUS = 4.75, NODE_RADIUS = 3.25;
    static final Cue DISCHARGE = new Cue(0, 0, 0, 7, new Pattern.Arc(0, HEAD_RADIUS), 20, HEAD_RADIUS);
    static final Cue REBOUND = new Cue(0, 0, 20, 26, new Pattern.Arc(0, 7), 17, 7);
    static final Cue RUSH = new Cue(0, 0, 0, Move.DASH.ticks, new Pattern.Arc(0, 1.55), 20, 1.55);
    private static final Cue FANGS = new Cue(0, 0, 7, 11, new Pattern.Arc(0, 3.9, 1.03), LossaGuardian.Kind.EEL.attack, 3.9);
    static final double FAN_REACH = 9;
    static final float HALF_ARC = 1.32f;
    static final Cue FAN = new Cue(0, 0, 21, 31, new Pattern.Arc(0, FAN_REACH, HALF_ARC), 21, 2.2);
    final Segment[] links = new Segment[LINKS];
    private final LossaGuardian boss;
    private final LossaEelWake wake = new LossaEelWake();
    private final Vec3[] axes = new Vec3[LINKS], inertia = new Vec3[LINKS];
    private final Vec3[] previousSpeed = new Vec3[LINKS];
    private float bank, oldBank;
    private Vec3 pivot = Vec3.ZERO, from = Vec3.ZERO, tangentIn = Vec3.ZERO;
    private double angle;
    private boolean ready;
    private Move previousMove;
    private boolean interrupted;
    boolean grounded, carapaceBroken;
    private int lastSpike = -1;
    private static final int RETRY_TICKS = 12;
    static final int MAX_EXTENSION = 2 * RETRY_TICKS;
    private int retryTarget = -1, extension;
    private final LossaFootwork diver = new LossaFootwork();
    private final DashExit dashExit = new DashExit();
    private long nextFollow;
    private int closeTicks;

    // Stretch only the build-up. The initial lock, final warning sounds and escape
    // countdown stay on real ticks, including on a client joining mid-cast.
    static float chargeAge(float age, int extra) {
        int start = 10, end = Move.CHARGE.ticks - 28;
        if (age <= start) return age;
        if (age >= end + extra) return age - extra;
        return start + (age - start) * (end - start) / (end + extra - start);
    }

    void resetRetries() {
        extension = 0;
        retryTarget = -1;
    }

    void ground() {
        clearFork();
        resetRetries();
        boolean second = grounded && !carapaceBroken && boss.getHealth() <= boss.getMaxHealth() * .55f;
        if (second || !grounded) {
            float floor = second ? 1 : .22f * boss.getMaxHealth();
            float cost = boss.getMaxHealth() * (second ? .18f : .22f);
            boss.setHealth(Math.min(boss.getHealth(), Math.max(floor, boss.getHealth() - cost)));
        }
        if (second) carapaceBroken = true;
        grounded = true;
    }

    float damageLimit() {
        float floor = !grounded ? .55f : carapaceBroken ? 0 : .22f;
        return floor == 0 ? Float.MAX_VALUE : Math.max(0, boss.getHealth() - boss.getMaxHealth() * floor);
    }

    LossaEel(LossaGuardian boss) {
        this.boss = boss;
        for (int i = 0; i < LINKS; i++) links[i] = new Segment(boss, i);
    }

    static boolean node(int i) {
        return i == 2 || i == 6 || i == 10 || i == 14;
    }

    boolean activeNode(int i) {
        return node(i) && (boss.move() != Move.CHARGE || (boss.electrodes() & (1 << i)) != 0);
    }

    // Reserve one socket for the swimmer and one for the rod. Sample once,
    // before the tell, using distance to the pickable box rather than the centre.
    int approachNode(Player target) {
        var eye = target.getEyePosition();
        int best = -1;
        double score = Double.POSITIVE_INFINITY;
        for (int i = 0; i < LINKS; i++) {
            if (!node(i)) continue;
            var box = links[i].getBoundingBox();
            double distance = Math.sqrt(box.distanceToSqr(eye));
            if (!box.contains(eye)) {
                if (!target.hasLineOfSight(links[i])) distance += 12;
                // A coiled section in front of the plate can take the swing.
                // Prefer a clear approach if it costs only a short sidestep.
                var edge = box.clip(eye, box.getCenter()).orElse(box.getCenter());
                if (boss.getBoundingBox().clip(eye, edge).isPresent()) distance += 2;
                for (var part : links) {
                    if (part != links[i] && part.getBoundingBox().clip(eye, edge).isPresent()) {
                        distance += 2;
                        break;
                    }
                }
            }
            if (distance < score) {
                best = i;
                score = distance;
            }
        }
        return best;
    }

    int circuit(Vec3 spike) {
        return circuit(spike, -1);
    }

    int circuit(Vec3 spike, int near) {
        if (spike.lengthSqr() <= 1 || boss.getHealth() > boss.getMaxHealth() * .55f) return -1;
        int mask = node(near) ? 1 << near : 0;
        while (Integer.bitCount(mask) < 2) {
            double best = Double.POSITIVE_INFINITY;
            int pick = -1;
            for (int i = 0; i < LINKS; i++) {
                if (!node(i) || (mask & (1 << i)) != 0) continue;
                double distance = links[i].getBoundingBox().getCenter().distanceToSqr(spike);
                if (distance < best) {
                    best = distance;
                    pick = i;
                }
            }
            mask |= 1 << pick;
        }
        return mask;
    }

    private void startCharge(ServerLevel world, Player target) {
        clearFork();
        retryTarget = target.getId();
        boss.chargeExtension(extension);
        var spike = Vec3.ZERO;
        if (LossaTrials.EEL.center.equals(boss.center)) {
            var rod = LossaRift.nearest(target.position(), lastSpike);
            if (world.getBlockState(BlockPos.containing(rod)).is(net.minecraft.world.level.block.Blocks.LIGHTNING_ROD))
                spike = rod;
            for (int i = 0; i < 3; i++) if (rod.equals(LossaRift.anchor(i).getCenter())) lastSpike = i;
        }
        int near = approachNode(target);
        boss.bladePoint(3, spike);
        boss.electrodes(circuit(spike, near));
        // The opening chime comes from an actual live socket, even without a rod.
        var at = links[near].getBoundingBox().getCenter();
        boss.audio.at(at, AudioBank.get("boss.eel.light"), 1.25f, 1);
    }

    static float thickness(int i) {
        return 2.45f - .044f * i - .138f * Math.max(0, i - 13) + (node(i) ? .33f : 0);
    }

    @Override Move nextMove(Player target) {
        long now = boss.level().getGameTime();
        // A reef can stop the head well short of its marked endpoint. A nearby
        // swimmer still gets the full fan tell. Cover and a clean exit stay safe.
        if (boss.move() == Move.DASH && boss.reach() == 0 && now >= nextFollow
                && target.getBoundingBox().getCenter().distanceToSqr(boss.getBoundingBox().getCenter()) <= FAN_REACH * FAN_REACH
                && boss.hasLineOfSight(target)) {
            nextFollow = now + 480;
            BossPressure.note(boss, target.getId(), "eel-bank", Move.FAN);
            return Move.FAN;
        }
        if (boss.move() == Move.HUNT && boss.cycle > 0 && closeTicks >= 12 && now >= nextFollow
                && diver.watching(target.getId()) && boss.hasLineOfSight(target)) {
            nextFollow = now + 480;
            BossPressure.note(boss, target.getId(), "eel-landing", Move.FAN);
            return Move.FAN;
        }
        return nextMove();
    }

    @Override Move nextMove() {
        return switch (boss.move()) {
            case SWIM -> boss.enraged() || boss.cycle % 2 == 0 ? Move.ABYSS : Move.COIL;
            case ABYSS -> Move.AIM;
            case AIM -> Move.DASH;
            case DASH -> boss.enraged() && boss.cycle % 2 == 1 ? Move.COIL : Move.HUNT;
            case COIL -> Move.FAN;
            case HUNT, FAN -> Move.CHARGE;
            case CHARGE -> Move.SHOCK;
            case SHOCK -> boss.bladePoint(3).lengthSqr() > 1 ? Move.REBOUND : Move.RECOVER;
            case RECOVER, REBOUND -> boss.cycle % 2 == 0 ? Move.COIL : Move.ABYSS;
            default -> Move.RECOVER;
        };
    }

    // Cover during the dive clears live tracking, but cannot undo a dodge
    // already seen in full. Keep only its signed distance relative to the lane.
    static final class DashExit {
        private int swimmer = -1;
        private long sampleAt = -1, expires;
        private double side;

        void lock(long now, int id, LossaFootwork read, Vec3 lane) {
            side = 0;
            swimmer = id;
            sampleAt = read.watching(id) ? now + Move.AIM.ticks - 1 - LOCK : -1;
            read.warnDash(lane);
        }

        void observe(Move move, long now, int id, LossaFootwork read, Vec3 axis) {
            if (move == Move.SWIM || id != swimmer || now >= expires) side = 0;
            if (move != Move.AIM || !read.watching(swimmer)) sampleAt = -1;
            if (sampleAt < 0 || now != sampleAt) return;
            expires = now + 540;
            double shift = read.intercept(axis, 2.25).dot(LossaDuet.across(axis));
            // A small lateral component of current swim velocity is not an exit.
            side = Math.abs(shift) >= .75 ? shift : 0;
        }

        Vec3 lead(Vec3 offset, int id, LossaFootwork read) {
            double limit = Math.min(2.65, offset.length() * .22);
            if (side != 0 && swimmer == id && read.watching(id))
                return LossaDuet.across(offset).scale(Math.clamp(side, -limit, limit));
            return read.intercept(offset, limit);
        }
    }

    @Override void engage(ServerLevel world, Player target, int age, Vec3 offset) {
        var move = boss.move();
        var now = world.getGameTime();
        if (retryTarget != -1 && retryTarget != target.getId()) resetRetries();
        if (move == Move.SWIM && age == 0) diver.reset();
        if (boss.hasLineOfSight(target)) diver.observe(now, target.getId(), target.position(), offset.y);
        else diver.reset();
        dashExit.observe(move, now, target.getId(), diver, boss.heading);
        if (move == Move.HUNT) {
            // A diver camping the return landing gets one fully telegraphed sweep.
            // Never branch out of the electrode tell or the punish window.
            if (age == 0 || !diver.watching(target.getId())) closeTicks = 0;
            closeTicks = offset.horizontalDistanceSqr() <= 49 && Math.abs(offset.y) <= 5 ? closeTicks + 1 : 0;
        }
        if ((move == Move.HUNT || move == Move.COIL) && age == move.ticks - CURL_TICKS) {
            boss.playSound(AudioBank.get("boss.eel.coil"), 1.22f, 1);
        }
        switch (move) {
            case SWIM -> {
                var flank = new Vec3(-offset.z, 0, offset.x).normalize().scale(5);
                double stroke = Math.TAU * age / Move.SWIM.ticks;
                swim(offset.scale(.6).add(flank.scale(1 + .32 * Math.sin(stroke)))
                        .add(0, 1.45 + 1.3 * Math.sin(stroke + .45), 0),
                        (.335 - .085 * Math.cos(stroke)) * Curve.ease(age + 1, 0, 7));
            }
            case HUNT -> vault(age, offset);
            case COIL -> encircle(target, age);
            case FAN -> sweep(world, target, age, offset);
            case CHARGE -> {
                boss.setDeltaMovement(Vec3.ZERO);
                if (age == 0) startCharge(world, target);
                int left = Move.CHARGE.ticks - age;
                if (left == FORK_WARNING && boss.bladePoint(3).lengthSqr() > 1) {
                    if (boss.hasLineOfSight(target)) lockFork(Vec3.ZERO, offset, 14);
                    // The rod still conducts even when cover prevents the extra fork.
                    boss.audio.at(boss.bladePoint(3), AudioBank.get("boss.eel.conduct"), 1.65f, 1);
                }
                if (left == 12) boss.playSound(AudioBank.get("boss.eel.light"), 1.2f, 1.36f);
            }
            case ABYSS -> dive(age, offset);
            case AIM -> {
                if (age > LOCK) break;
                var lead = dashExit.lead(offset, target.getId(), diver);
                var lane = offset.add(lead);
                if (lane.lengthSqr() > .01) boss.heading = lane.normalize();
                if (age == LOCK) {
                    if (lead.lengthSqr() > .01) BossPressure.note(boss, target.getId(), "eel-intercept", Move.AIM);
                    dashExit.lock(now, target.getId(), diver, lane);
                    boss.bladePoint(0, boss.heading);
                    boss.bladePoint(1, boss.getBoundingBox().getCenter().add(lane));
                    boss.reach((float) Math.clamp(lane.length() + 3.6, 0, 36));
                    boss.playSound(AudioBank.get("boss.eel.lock"), 1.55f, 1);
                }
            }
            case DASH -> {
                // Integral of the velocity envelope, so the last sample lands exactly at the end of the tell.
                double step = thrust(age + 1) - thrust(age);
                boss.setDeltaMovement(boss.heading.scale(step * boss.reach()));
            }
            case BITE -> {
                var axis = new Space3(boss.heading.x, boss.heading.y, boss.heading.z);
                if (age == FANGS.impact()) boss.playSound(AudioBank.get("boss.eel.bite"), 1.25f, 1);
                if (boss.heading.lengthSqr() > .01) {
                    boss.strike(world, FANGS, BossBalance.Hit.HEAVY, d -> axis.cone(d.x, d.y, d.z, FANGS.clearance(), 1.03));
                }
            }
            case RECOVER -> {
                // A broken circuit loses buoyancy. Leave the body close enough for a follow-up.
                if (age == 0 && previousMove == Move.SHOCK) boss.playSound(AudioBank.get("boss.eel.fade"), .8f, 1);
                double drop = interrupted() && age < 15 ? -.18 * Math.sin(Math.PI * age / 15) : 0;
                boss.setDeltaMovement(0, drop, 0);
            }
            case SHOCK -> {
                if (age == 0 && retryTarget == target.getId()) extension = Math.min(MAX_EXTENSION, extension + RETRY_TICKS);
                boss.strike(world, DISCHARGE, BossBalance.Hit.UNBLOCKABLE, this::inDischarge);
            }
            case REBOUND -> {
                boss.setDeltaMovement(Vec3.ZERO);
                if (age == 0) {
                    clearFork();
                    var rod = boss.bladePoint(3);
                    if (rod.lengthSqr() > 1 && boss.hasLineOfSight(target)) {
                        var start = rod.subtract(boss.getBoundingBox().getCenter());
                        lockFork(start, offset, Math.min(30, start.distanceTo(offset) + 5));
                    }
                    boss.audio.at(rod, AudioBank.get("boss.eel.rebound_warn"), 1.65f, 1);
                }
                if (age == REBOUND.impact()) boss.playSound(AudioBank.get("boss.eel.rebound"), 1.45f, 1);
                boss.strike(world, REBOUND, BossBalance.Hit.UNBLOCKABLE, this::inReturnField);
            }
            default -> boss.setDeltaMovement(Vec3.ZERO);
        }
    }

    // Turn the velocity with the snout. In a tight reversal the eel banks first,
    // instead of translating sideways while the head catches up.
    private void swim(Vec3 delta, double speed) {
        double length = delta.length();
        if (length < .012 || speed <= 0) {
            boss.setDeltaMovement(Vec3.ZERO);
            return;
        }
        float yaw = Mth.approachDegrees(boss.getYRot(),
                (float)(-Math.atan2(delta.x, delta.z) * Mth.RAD_TO_DEG), 10);
        float pitch = Mth.approachDegrees(boss.getXRot(),
                (float)(-Math.atan2(delta.y, delta.horizontalDistance()) * Mth.RAD_TO_DEG), 8);
        var facing = Vec3.directionFromRotation(pitch, yaw);
        double drive = Mth.clamp(facing.dot(delta) / length, 0, 1);
        boss.heading = facing;
        boss.setDeltaMovement(facing.scale(Math.min(length, speed) * (.13 + .87 * drive)));
    }

    private void dive(int age, Vec3 offset) {
        var head = boss.getBoundingBox().getCenter();
        if (age == 0) {
            from = head;
            int side = boss.cycle / 2 % 2;
            pivot = LossaRift.mouth(side).offset(boss.center.subtract(LossaTrials.EEL.center)).getCenter();
            boss.bladePoint(2, pivot);
            tangentIn = new Vec3(side == 0 ? 1 : -1, 0, 0);
        }
        // Enter the side channel low, bank round its lip and come back up
        // through the aperture. The exit already points across the arena.
        double t = Curve.ease(age + 1, 0, Move.ABYSS.ticks - 5);
        double approach = Curve.ease((float)t, 0, .78f);
        double exit = Curve.ease((float)t, .76f, 1);
        var goal = from.lerp(pivot, approach)
                .add(0, -4.8 * Math.sin(Math.PI * approach) + 1.7 * exit, -8 * Math.sin(Math.PI * approach))
                .add(tangentIn.scale(3.8 * exit));
        swim(goal.subtract(head), 1.18 * (1 - Curve.ease(age, Move.ABYSS.ticks - 10, Move.ABYSS.ticks - 5)));
        if (age == Move.ABYSS.ticks - 10) boss.audio.at(pivot, AudioBank.get("boss.eel.rush"), 1.15f, .84f);
    }

    static double thrust(double age) {
        double t = Math.clamp(age / Move.DASH.ticks, 0, 1);
        return t * t * (3 - 2 * t);
    }

    // Crest over the locked lane then bank back into melee range. There is no contact damage on the return.
    private void vault(int age, Vec3 offset) {
        var head = boss.getBoundingBox().getCenter();
        if (age == 0) {
            from = head;
            pivot = head.add(offset);
            var axis = new Vec3(boss.heading.x, 0, boss.heading.z).normalize();
            tangentIn = axis.lengthSqr() < .1 ? Vec3.directionFromRotation(0, boss.getYRot()) : axis;
        }
        // Continue along the breach tangent, roll across the crest, then descend
        // beside the locked lane. Only the first 12 ticks can move the landing.
        if (age < 12) pivot = pivot.lerp(head.add(offset), .075);
        double t = Curve.ease(age + 1, 0, Move.HUNT.ticks);
        var side = tangentIn.yRot(boss.cycle % 4 == 0 ? Mth.HALF_PI : -Mth.HALF_PI);
        var finish = pivot.add(side.scale(3.1)).add(0, .5, 0);
        double arch = Math.sin(Math.PI * t);
        var goal = from.lerp(finish, t)
                .add(tangentIn.scale(4.4 * arch * (1.24 - t)))
                .add(side.scale(3.6 * arch * t))
                .add(0, 6.1 * arch * (1.25 - .55 * t), 0);
        swim(goal.subtract(head), .84 * (1 - Curve.ease(age + 1, Move.HUNT.ticks - 6, Move.HUNT.ticks)));
    }

    static float swing(float age) {
        return HALF_ARC * (2 * Curve.ease(age, FAN.impact(), FAN.end()) - 1);
    }

    static boolean swept(Vec3 delta, Vec3 axis, int age) {
        if (!FAN.live(age) || Math.abs(delta.y - axis.y * delta.horizontalDistance()) > FAN.clearance()
                || delta.horizontalDistanceSqr() > FAN_REACH * FAN_REACH) return false;
        float mid = (swing(age) + swing(age + 1)) * .5f;
        double aperture = (swing(age + 1) - swing(age)) * .5 + .065;
        var ray = axis.yRot(mid);
        return delta.x * ray.x + delta.z * ray.z >= delta.horizontalDistance() * Math.cos(aperture);
    }

    // XZ stays unit length. Y is rise per horizontal block, shared by the head, electric arc and hit test.
    static Vec3 fanAxis(Vec3 offset, Vec3 fallback, LossaFootwork diver) {
        var lane = offset.add(diver.lead(offset, 1.85));
        var flat = new Vec3(lane.x, 0, lane.z).normalize();
        double slope = diver.aboveOrBelow() || diver.depth() != 0
                ? Math.clamp(lane.y / Math.max(4, lane.horizontalDistance()), -.55, .55) : 0;
        return (flat.lengthSqr() < .1 ? fallback : flat).add(0, slope, 0);
    }

    private void sweep(ServerLevel world, Player target, int age, Vec3 offset) {
        if (age == 0) {
            var lane = fanAxis(offset, Vec3.directionFromRotation(0, boss.getYRot()), diver);
            boss.bladePoint(0, lane);
            diver.warning(lane, 18);
            if (Math.abs(lane.y) > .01) BossPressure.note(boss, target.getId(), "eel-pitch", Move.FAN);
            tangentIn = Vec3.directionFromRotation(0, boss.getYRot());
            boss.playSound(AudioBank.get("boss.eel.lock"), 1.25f, .86f);
        }
        var axis = boss.bladePoint(0);
        float yaw = swing(age + 1) - .42f * Curve.ease(age, FAN.end(), Move.FAN.ticks);
        var wind = axis.yRot(yaw);
        float start = (float)Math.atan2(tangentIn.x, tangentIn.z);
        float turn = Mth.wrapDegrees(((float)Math.atan2(wind.x, wind.z) - start) * Mth.RAD_TO_DEG);
        float angle = start + turn * Mth.DEG_TO_RAD * Curve.ease(age, 0, 15);
        boss.heading = new Vec3(Mth.sin(angle), axis.y * Curve.ease(age, 0, 14)
                + .24 * Math.sin(Math.PI * Math.min(age, FAN.impact()) / FAN.impact()), Mth.cos(angle)).normalize();
        boss.setDeltaMovement(Vec3.ZERO);
        if (age == FAN.impact()) boss.playSound(AudioBank.get("boss.eel.fan"), 1.4f, 1);
        boss.strike(world, FAN, BossBalance.Hit.HEAVY, d -> swept(d, axis, age));
    }

    private void encircle(Player target, int age) {
        var head = boss.getBoundingBox().getCenter();
        if (age == 0) {
            pivot = LossaTrials.EEL.center.equals(boss.center)
                    ? LossaRift.nearest(target.position(), lastSpike).add(0, 4.6, 0)
                    : target.getBoundingBox().getCenter();
            var displacement = head.subtract(pivot);
            angle = Math.atan2(displacement.z, displacement.x);
        }
        // The pillar stays at the centre. The swimmer can cut across the loop.
        double t = (double)age / Move.COIL.ticks;
        double phase = t * Math.TAU;
        double turn = angle + phase * .96 - .22 * Math.sin(phase);
        double radius = 8.4 - t * 3.2 + .74 * Math.sin(phase * 2);
        double depth = 4.6 * (1 - t) - 1 + 1.72 * Math.sin(phase * 1.55) * Math.sin(Math.PI * t);
        var goal = pivot.add(Math.cos(turn) * radius, depth, Math.sin(turn) * radius);
        swim(goal.subtract(head), (.64 - .12 * Math.cos(phase)) * (1 - Curve.ease(age + 1, Move.COIL.ticks - 12, Move.COIL.ticks))
                * Curve.ease(age + 1, 0, 7));
    }

    static float curl(Move move, float age) {
        return switch (move) {
            case HUNT, COIL -> Curve.ease(age, move.ticks - CURL_TICKS, move.ticks);
            case FAN -> 1 - .32f * Curve.hold(age, 12, 21, 28, Move.FAN.ticks);
            case CHARGE, SHOCK -> 1;
            default -> 0;
        };
    }

    boolean interrupted() { return interrupted && boss.move() == Move.RECOVER; }

    // A finite cylinder in head-local coordinates. The eel is stationary during
    // both tells. Use the same float-synced endpoints for hits and pixel rails.
    record Fork(Vec3 start, Vec3 end, double radius) {
        double gap(Vec3 point) {
            var axis = end.subtract(start);
            double length = axis.length();
            var unit = axis.scale(1 / length);
            var relative = point.subtract(start);
            double along = relative.dot(unit);
            double side = relative.subtract(unit.scale(along)).length() - radius;
            return Math.max(side, Math.max(-along, along - length));
        }
    }

    private void clearFork() {
        boss.bladePoint(4, Vec3.ZERO);
        boss.bladePoint(5, Vec3.ZERO);
    }

    private void lockFork(Vec3 start, Vec3 aim, double length) {
        var direction = aim.subtract(start);
        if (direction.lengthSqr() < .01) return;
        boss.bladePoint(4, start);
        boss.bladePoint(5, start.add(direction.normalize().scale(length)));
    }

    Fork fork() {
        var move = boss.move();
        if (move != Move.CHARGE && move != Move.SHOCK && move != Move.REBOUND) return null;
        if ((move == Move.SHOCK && boss.elapsed(0) >= DISCHARGE.end())
                || (move == Move.REBOUND && boss.elapsed(0) >= REBOUND.end())) return null;
        var start = boss.bladePoint(4);
        var end = boss.bladePoint(5);
        return start.distanceToSqr(end) < .01 ? null : new Fork(start, end, move == Move.REBOUND ? 1.7 : 1.85);
    }

    boolean inReturnField(Vec3 delta) {
        var branch = fork();
        return inRebound(delta) || branch != null && branch.gap(delta) <= 0;
    }

    static boolean inRebound(Vec3 delta) {
        return delta.lengthSqr() <= REBOUND.clearance() * REBOUND.clearance();
    }

    boolean inDischarge(Vec3 delta) {
        return inDischarge(delta, fork());
    }

    boolean inDischarge(Vec3 delta, Fork branch) {
        if (branch != null && branch.gap(delta) <= 0) return true;
        if (delta.lengthSqr() <= DISCHARGE.clearance() * DISCHARGE.clearance()) return true;
        var head = boss.getBoundingBox().getCenter();
        var player = head.add(delta);
        var spike = boss.bladePoint(3);
        if (spike.lengthSqr() > 1 && LossaRift.conducts(head, spike, player)) return true;
        for (int i = 0; ready && i < LINKS; i++) {
            if (node(i) && player.distanceToSqr(links[i].getBoundingBox().getCenter()) <= NODE_RADIUS * NODE_RADIUS) return true;
        }
        return false;
    }

    @Override void afterMove(ServerLevel world, Vec3 previousCenter, boolean blocked) {
        if (boss.move() != Move.DASH || boss.reach() <= 0) return;
        var back = previousCenter.subtract(boss.getBoundingBox().getCenter());
        if (LossaTrials.EEL.center.equals(boss.center)) {
            for (int i = 0; i < 3; i++) {
                var spike = LossaRift.anchor(i);
                if (world.getBlockState(spike).is(net.minecraft.world.level.block.Blocks.LIGHTNING_ROD)
                        && LossaRift.crossed(previousCenter, boss.getBoundingBox().getCenter(), spike.getCenter())) {
                    ground();
                    boss.bladePoint(3, spike.getCenter());
                    boss.setDeltaMovement(Vec3.ZERO);
                    boss.begin(Move.RECOVER);
                    boss.audio.at(spike.getCenter(), AudioBank.get("boss.eel.crash"), 1.5f, 1);
                    return;
                }
            }
        }
        boss.strike(world, RUSH, BossBalance.Hit.NORMAL, d ->
                Space3.swept(d.x, d.y, d.z, back.x, back.y, back.z, RUSH.clearance()));
        if (blocked && boss.move() == Move.DASH) boss.reach(0);
    }

    AABB bounds() {
        var box = boss.getBoundingBox();
        if (ready) for (var part : links) box = box.minmax(part.getBoundingBox());
        if (boss.move() == Move.AIM && boss.elapsed(0) >= LOCK) {
            box = box.expandTowards(Vec3.directionFromRotation(boss.getXRot(), boss.getYRot()).scale(boss.reach()));
        }
        if ((boss.move() == Move.CHARGE || boss.move() == Move.SHOCK || boss.move() == Move.REBOUND) && boss.bladePoint(3).lengthSqr() > 1)
            box = box.minmax(AABB.ofSize(boss.bladePoint(3), 11, 11, 11));
        var branch = fork();
        if (branch != null) box = box.minmax(AABB.ofSize(boss.getBoundingBox().getCenter().add(branch.end()), 4, 4, 4));
        return box.inflate(boss.move() == Move.FAN ? FAN_REACH : boss.move() == Move.REBOUND ? REBOUND.clearance() : HEAD_RADIUS);
    }

    private static Vec3 bend(Vec3 parent, Vec3 wanted) {
        double dot = parent.dot(wanted);
        if (dot >= .79) return wanted;
        Vec3 normal = wanted.subtract(parent.scale(dot)).normalize();
        return parent.add(normal.scale(.77)).normalize();
    }

    // C1 interpolation of the actual multipart positions. Both the skin and the
    // electricity sample this curve, with exact collision centres on every tick.
    Vec3 sample(int i, float partial) {
        var part = links[i];
        var point = part.getPosition(partial).add(0, part.getBbHeight() * .5, 0);
        if (previousSpeed[i] == null) return point;
        var velocity = part.position().subtract(part.getPosition(0));
        var delta = previousSpeed[i].subtract(velocity);
        return point.add(delta.scale(partial * (1 - partial) * (1 - partial)));
    }

    float bank(float partial) {
        return Mth.lerp(partial, oldBank, bank);
    }

    // Solve against the wake in world space. During a turn the tail is still in
    // the water the head crossed several seconds ago. No rotating parent frame.
    private void swimSpine(Vec3 head, boolean reset, Move move, float age) {
        var back = Vec3.directionFromRotation(boss.getXRot(), boss.getYRot()).reverse();
        wake.advance(head, back, reset);
        var previous = head;
        var history = head;
        var lastGoal = head;
        var parent = back;
        double phase = boss.tickCount * .215;
        double swim = switch (move) {
            case HUNT, FAN -> 1 - Curve.ease(age + 1, move.ticks - 10, move.ticks);
            case CHARGE, SHOCK -> 0;
            case RECOVER, REBOUND -> Curve.ease(age, 0, 13);
            default -> 1;
        };
        for (int i = 0; i < LINKS; i++) {
            var at = wake.behind(i);
            var tangent = at.subtract(history).normalize();
            history = at;
            double wave = phase - i * .67;
            double free = i > 14 ? Math.max(swim, (i - 14) / 5.) : swim;
            double strength = (.12 + .48 * Math.pow((i + 1.) / LINKS, 1.8)) * free;
            var side = new Vec3(-tangent.z, 0, tangent.x);
            var goal = at.add(side.scale(strength * Math.sin(wave)))
                    .add(0, strength * .48 * Math.cos(wave * .81), 0);
            // Local anticipation and follow-through of the neck. The tail never
            // pivots about the head as the mouth sweeps through the live cone.
            if (move == Move.FAN && i < 5) {
                float t = age - i * 1.35f;
                double lean = Curve.hold(t, 0, 14, 20, 27) - Curve.hold(t, 20, 27, 28, 35);
                goal = goal.add(side.scale(lean * (1 - i / 5.) * .75)).add(0, .23 * lean, 0);
            }
            var direction = goal.subtract(lastGoal).normalize();
            lastGoal = goal;
            if (i == 0 && (move == Move.ABYSS || move == Move.HUNT || move == Move.COIL || move == Move.SWIM))
                direction = direction.lerp(back, .56).normalize();
            if (direction.lengthSqr() < .5) direction = parent;
            if (!reset) {
                var old = axes[i];
                double freedom = i <= 14 ? swim : 1;
                var relative = direction.subtract(old);
                var impulse = relative.scale(i < 3 ? .31 : .20);
                double limit = i < 3 ? .115 : .075;
                if (impulse.lengthSqr() > limit * limit) impulse = impulse.normalize().scale(limit);
                var step = inertia[i].scale(.53).add(impulse).scale(freedom);
                direction = old.add(step).normalize();
            }
            if (i > 0) direction = bend(parent, direction);
            inertia[i] = reset ? Vec3.ZERO : direction.subtract(axes[i]);
            var point = previous.add(direction.scale(PITCH));
            if (reset && !boss.level().isWaterAt(BlockPos.containing(point))) {
                direction = bend(parent, boss.center.getCenter().subtract(point).normalize());
                point = previous.add(direction.scale(PITCH));
            }
            parent = axes[i] = direction;
            boss.linkOffset(i, point.subtract(head));
            place(links[i], point, reset);
            previous = point;
        }
    }

    private static void place(Segment part, Vec3 point, boolean reset) {
        part.setOldPosAndRot();
        part.setPos(point.x, point.y - part.getBbHeight() * .5, point.z);
        if (reset) part.setOldPosAndRot();
    }

    void updateSpine() {
        var move = boss.move();
        if (move != previousMove) {
            interrupted = (previousMove == Move.CHARGE || previousMove == Move.DASH) && move == Move.RECOVER;
            previousMove = move;
        }
        var head = boss.getBoundingBox().getCenter();
        boolean reset = !ready || head.distanceToSqr(links[0].getBoundingBox().getCenter()) > 64;
        if (boss.level().isClientSide) {
            oldBank = bank;
            bank += .26f * (Mth.clamp(Mth.wrapDegrees(boss.getYRot() - boss.yRotO) * 2, -14, 14) - bank);
            for (int i = 0; i < LINKS; i++) {
                var part = links[i];
                var offset = boss.linkOffset(i);
                if (offset.lengthSqr() == 0 && !ready) return;
                previousSpeed[i] = reset ? Vec3.ZERO : part.position().subtract(part.getPosition(0));
                place(part, head.add(offset), reset);
            }
        } else swimSpine(head, reset, move, boss.elapsed(0));
        ready = true;
    }

    private boolean chargingSound;

    @Override void effects(int age) {
        // Client tick only. Start once after the socket chime, even on a stretched retry.
        boolean charging = boss.move() == Move.CHARGE && age >= 8;
        if (charging && !chargingSound && age < 16 && !boss.isSilent()) LossaChargeSound.start(boss);
        chargingSound = charging;
    }

    static final class Segment extends PartEntity<LossaGuardian> {
        private final int index;
        private final EntityDimensions size;

        Segment(LossaGuardian parent, int index) {
            super(parent);
            this.index = index;
            float width = Math.max(1.36f, thickness(index));
            size = EntityDimensions.scalable(width, thickness(index));
            refreshDimensions();
        }

        @Override public EntityDimensions getDimensions(Pose pose) { return size; }
        @Override public boolean isPickable() { return getParent().isAlive(); }
        @Override public boolean is(Entity other) { return other == this || other == getParent(); }
        @Override public boolean hurt(DamageSource source, float amount) {
            return !isInvulnerableTo(source) && getParent().hurtLink(source, amount, index);
        }
        @Override public boolean shouldBeSaved() { return false; }
        @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    }
}

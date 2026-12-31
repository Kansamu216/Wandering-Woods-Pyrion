package dev.kansamu.pyrion;

import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Pattern;
import dev.kansamu.boss.Space3;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import static dev.kansamu.pyrion.LossaGuardian.RING_TICKS;

@EventBusSubscriber(modid = Pyrion.ID)
public final class LossaGuardCombat extends LossaBehavior {
    // Apply after difficulty and armour. Keep the ordinary shield, armour and enchantment paths.
    @SubscribeEvent
    public static void limitImpact(LivingDamageEvent.Pre event) {
        if (event.getNewDamage() > 19 && event.getEntity() instanceof Player
                && event.getSource().getEntity() instanceof LossaGuardian guard
                && guard.kind() == LossaGuardian.Kind.GUARD) event.setNewDamage(19);
    }

    static final int LOCK = 14, RELEASE = 26, LAND = 40, CHASE = 4, CATCH = 18;
    static final float HELD_TIP = 3;
    static final float CUT_REACH = 4;
    static final int CUT_START = 11, CUT_END = 20;
    private static final Cue SWEEP = new Cue(0, 0, CUT_START, CUT_END + 1, new Pattern.Strip(0, 0, 0, CUT_REACH, 2), LossaGuardian.Kind.GUARD.attack + 1, 1);
    private static final Cue CLEAVE = new Cue(0, 0, CUT_START, CUT_END + 1, new Pattern.Strip(0, 0, 0, CUT_REACH, 2), 21, 1.2);
    private static final Cue THRUST = new Cue(0, 0, 4, 11, new Pattern.Strip(0, .85, 0, HELD_TIP, 1.3), 19, .8);
    private static final Cue BLADE = new Cue(0, LOCK, RELEASE, LAND + 1, new Pattern.Strip(0, -1.4, 0, .2, 1.3), 15, .75);
    private static final Cue BASH = new Cue(0, 0, CHASE, CATCH, new Pattern.Strip(0, -.25, 0, 1.65, 2.15), 15, 1.05);
    private static final Cue RIPOSTE = new Cue(0, 0, 11, 17, new Pattern.Strip(0, -.3, 0, 3, 1.5), 18, 1.2);
    private final LossaGuardian boss;
    final LossaTide tide;
    private Vec3 lastOffset = Vec3.ZERO;
    private int flankTicks, highTicks, lowTicks, closeTicks, stillTicks, kiteTicks, vertical;
    private Vec3 previous, station;
    private int orbit, braced, blockHistory;
    private boolean pressureShell;
    static final int TIDE_LOCK = 25;
    private static final int WAVE_WARNING = Move.SHELL.ticks - TIDE_LOCK;
    static final int SECOND_LOCK = RING_TICKS - WAVE_WARNING;
    static final double TIDE_BAND = .95;
    private int lastCounter = -2;
    private int watchedDiver = -1;
    private int waveDiver = -1;

    LossaGuardCombat(LossaGuardian boss) {
        this.boss = boss;
        tide = new LossaTide(boss);
    }

    @Override Move nextMove() {
        return nextMove(null);
    }

    @Override Move nextMove(Player target) {
        // The live target is available before casting. A switch on this tick cancels the read.
        if (target != null && target.getId() != watchedDiver) {
            watchedDiver = target.getId();
            clearRead();
            lastOffset = target.getBoundingBox().getCenter().subtract(boss.getBoundingBox().getCenter());
        }
        return switch (boss.move()) {
            case SWIM, PRESS -> {
                if (boss.cycle == 0) yield Move.SHELL;
                if (tide.due()) yield Move.TIDECALL;
                if (lastOffset.lengthSqr() > 49 || Math.abs(lastOffset.y) > 4) yield Move.THROW;
                // A sustained close approach can earn the full shield tell between tides.
                // Do not spend the counter until the guard actually commits to a depth.
                if (boss.move() == Move.PRESS && boss.cycle - lastCounter > 1 && inWaveRange(lastOffset)
                        && (bracing() || Math.abs(orbit) >= 8 || closeTicks >= 10 || stillTicks >= 12)) {
                    if (target != null) pressureShell = true;
                    yield Move.SHELL;
                }
                if (boss.cycle % 4 == 0) yield Move.SHELL;
                yield respond(target, lastOffset.lengthSqr() <= 25 && Math.abs(lastOffset.y) < 1.7 ? Move.SWEEP : Move.AIM);
            }
            case TIDECALL -> Move.FLOOD;
            case RUPTURE -> Move.TIDECALL;
            case FLOOD -> Move.RESET;
            case CLEAVE, UPPERCUT, RIPOSTE -> boss.cycle == 0 && lastCounter == 0 ? Move.RECOVER : Move.RESET;
            case SWEEP -> boss.enraged() ? Move.CLEAVE : Move.RESET;
            case SHELL -> levelWave() ? Move.WAVE : respond(target, Move.WAVE);
            case WAVE -> {
                if (boss.cycle > 0 && levelWave()) yield Move.RESET;
                if ((boss.cycle & 1) != 0) yield Move.THROW;
                yield boss.doubleWave() ? Move.AIM : Move.RECOVER;
            }
            case AIM -> Move.DASH;
            case THROW -> Move.PURSUIT;
            case DASH, PURSUIT -> boss.cycle > 0 && lastCounter != boss.cycle && lastOffset.lengthSqr() <= 25
                    ? Move.SWEEP : Move.RECOVER;
            case RECOVER, BROKEN, RESET -> Move.PRESS;
            default -> Move.RECOVER;
        };
    }

    @Override void engage(ServerLevel world, Player target, int age, Vec3 offset) {
        lastOffset = offset;
        if (boss.move() == Move.SWIM && age == 0) clearRead();
        if (age == 0 && (boss.move() == Move.SHELL || boss.move() == Move.SWIM || boss.move() == Move.PRESS))
            boss.bladePoint(3, Vec3.ZERO);
        observe(target, offset);
        switch (boss.move()) {
            case SWIM -> guardPosition(offset, .4);
            case PRESS -> guardPosition(offset, boss.enraged() ? .56 : .46);
            case SWEEP, CLEAVE, UPPERCUT -> cut(world, age, offset);
            case RIPOSTE -> riposte(world, age, offset);
            case RUPTURE -> {
                tide.faceGate(age, true);
                if (age == LossaTide.FRACTURE) boss.playSound(AudioBank.get("boss.guard.fracture"), 1.7f, 1);
            }
            case TIDECALL -> tide.channel(world, age);
            case BROKEN -> {
                int t = age - LossaTide.BREAK_PAUSE;
                double recoil = Curve.ease(t + 1, 0, 10) - Curve.ease(t, 0, 10);
                boss.setDeltaMovement(tide.flow().scale(.75 * recoil));
                if (age == Move.BROKEN.ticks - 12) boss.playSound(PyrionSounds.MATERIAL_BRONZE_HIT.get(), 1, .84f);
            }
            case SHELL -> {
                if (age == TIDE_LOCK) lockWave(target, offset);
                if (age < 20) guardPosition(offset, .29);
                else boss.setDeltaMovement(Vec3.ZERO);
                if (age >= 12 && age < TIDE_LOCK && age % 4 == 0) pullDivers(world);
            }
            case WAVE -> {
                // The outgoing ring keeps its own plane while the return tell contracts.
                if (age == SECOND_LOCK && boss.doubleWave() && levelWave()
                        && target.getId() == waveDiver && offset.lengthSqr() <= 36) {
                    var lock = boss.bladePoint(3);
                    boss.bladePoint(3, new Vec3(2, lock.y, offset.y));
                    boss.playSound(PyrionSounds.MATERIAL_BRONZE_HIT.get(), .85f, 1.22f);
                }
                wave(world, age);
            }
            case AIM -> aim(age, offset, 16);
            case DASH -> {
                double step = Curve.ease(age + 1, 3, 11) - Curve.ease(age, 3, 11);
                boss.setDeltaMovement(boss.heading.scale(step * boss.reach()));
            }
            case THROW -> {
                aim(age, offset, LOCK);
                if (age == LOCK - 1) {
                    float reach = throwDistance(world, offset.length());
                    if (reach < HELD_TIP + 1) {
                        boss.begin(Move.AIM);
                        return;
                    }
                    boss.reach(reach);
                }
                if (age == RELEASE) boss.playSound(AudioBank.get("boss.guard.throw"), 1.3f, 1);
                if (age == LAND) boss.audio.at(boss.getBoundingBox().getCenter().add(boss.heading.scale(boss.reach())),
                        AudioBank.get("boss.guard.land"), 1.12f, 1);
                if (BLADE.live(age)) boss.strike(world, BLADE, BossBalance.Hit.NORMAL, this::halberdHits);
            }
            case PURSUIT -> {
                float step = pursuit(age + 1, boss.reach()) - pursuit(age, boss.reach());
                boss.setDeltaMovement(boss.heading.scale(step));
                if (boss.breached() && age >= CHASE && age < CATCH && age % 3 == 1) pullWake(world);
            }
            default -> {}
        }
    }

    float defense(DamageSource source, Player attacker) {
        Move move = boss.move();
        // Core contacts have already been resolved before body damage reaches this point.
        if (tide.sealed()) return 0;
        if (move == Move.BROKEN) return tide.opening(source, attacker);
        var offset = attacker.getBoundingBox().getCenter().subtract(boss.getBoundingBox().getCenter());
        var incoming = offset.normalize();
        var direct = source.getDirectEntity();
        if (direct != null && direct != attacker && direct.getDeltaMovement().lengthSqr() > .001) {
            incoming = direct.getDeltaMovement().normalize().reverse();
        }
        if (move == Move.TIDECALL) {
            if (boss.elapsed(0) < LossaTide.BRACE) return 1;
            return incoming.dot(tide.flow()) < -.45 ? .08f : .4f;
        }
        double facing = incoming.dot(Vec3.directionFromRotation(0, boss.getYRot()));
        if (move == Move.SHELL && boss.elapsed(0) >= 10 && facing > .48) return boss.breached() ? .32f : .16f;
        if (move == Move.SWEEP || move == Move.CLEAVE || move == Move.UPPERCUT) {
            // The guard holds the polearm to its right. The extended arm is exposed until it retracts.
            double weaponSide = incoming.dot(Vec3.directionFromRotation(0, boss.getYRot() + 90));
            if (weaponSide > .45 && boss.elapsed(0) >= 7 && boss.elapsed(0) < 24) return 1.3f;
        }
        return 1;
    }

    private Move respond(Player target, Move fallback) {
        if (tide.due() || boss.cycle - lastCounter <= 1 || watchedDiver < 0) return fallback;
        double distance = lastOffset.lengthSqr();
        if (distance <= 30) {
            if (flankTicks >= 8) return select(target, "guard-flank", Move.RIPOSTE, fallback);
            if (highTicks >= 8 && lastOffset.y > .7 || vertical >= 5)
                return select(target, "guard-rise", Move.UPPERCUT, fallback);
            if (vertical <= -5 || lowTicks >= 8 && lastOffset.y < -.7)
                return select(target, "guard-dive", Move.CLEAVE, fallback);
            if (closeTicks >= 10) return select(target, "guard-close", Move.RIPOSTE, fallback);
            if (stillTicks >= 12)
                return select(target, "guard-hold", distance <= 18 ? Move.CLEAVE : Move.AIM, fallback);
        }
        if (kiteTicks >= 8 && distance > 30) return select(target, "guard-kite", Move.THROW, fallback);
        return fallback;
    }

    private Move select(Player target, String strategy, Move move, Move fallback) {
        if (target != null && move != fallback) {
            lastCounter = boss.cycle;
            BossPressure.note(boss, target.getId(), strategy, move);
        }
        return move;
    }

    private void clearRead() {
        pressureShell = false;
        flankTicks = highTicks = lowTicks = closeTicks = stillTicks = kiteTicks = vertical = 0;
        orbit = braced = blockHistory = 0;
        previous = station = null;
    }

    private void observe(Player target, Vec3 offset) {
        if (target.getId() != watchedDiver) {
            watchedDiver = target.getId();
            clearRead();
        }
        // Only sample approach and shield poses. Recovery, tides and forced displacement give no credit.
        var move = boss.move();
        if (move != Move.SWIM && move != Move.SHELL && move != Move.PRESS) {
            clearRead();
            return;
        }
        var at = boss.getBoundingBox().getCenter().add(offset);
        if (previous != null && at.distanceToSqr(previous) > 4) clearRead();
        if (station == null || at.distanceToSqr(station) > .45 * .45) {
            station = at;
            stillTicks = 0;
        }
        stillTicks++;
        double dy = previous == null ? 0 : at.y - previous.y;
        vertical = dy > .065 ? Math.max(0, vertical) + 1 : dy < -.065 ? Math.min(0, vertical) - 1 : 0;
        // Tangential world travel excludes the guard's pursuit and radial shell current.
        double radius = offset.horizontalDistance();
        double side = previous == null || radius < .6 ? 0 :
                ((at.x - previous.x) * offset.z - (at.z - previous.z) * offset.x) / radius;
        if (radius > 5) orbit = 0;
        else if (side > .018) orbit = Math.min(20, Math.max(0, orbit) + 1);
        else if (side < -.018) orbit = Math.max(-20, Math.min(0, orbit) - 1);
        else orbit -= Integer.signum(orbit);
        braced = target.isBlocking() && radius <= 5 ? braced + 1 : 0;
        // Two sustained guard periods separated by a swing are still a predictable defence.
        blockHistory = ((blockHistory << 1) | (braced > 0 ? 1 : 0)) & 0xffffff;
        previous = at;
        double distance = offset.lengthSqr();
        boolean close = distance <= 30;
        boolean behind = offset.dot(Vec3.directionFromRotation(0, boss.getYRot())) < -.9;
        flankTicks = Math.clamp(flankTicks + (close && behind ? 2 : -1), 0, 34);
        highTicks = Math.clamp(highTicks + (close && offset.y > 1.35 ? 2 : -1), 0, 34);
        lowTicks = Math.clamp(lowTicks + (close && offset.y < -1.55 ? 2 : -1), 0, 34);
        closeTicks = distance <= 2.7 * 2.7 ? closeTicks + 1 : 0;
        kiteTicks = distance > 30 && offset.horizontalDistanceSqr() > 25 ? kiteTicks + 1 : 0;
    }

    private boolean bracing() {
        return braced >= 9 || Integer.bitCount(blockHistory) >= 12;
    }

    private static boolean inWaveRange(Vec3 offset) {
        return Math.abs(offset.y) <= 2 && offset.horizontalDistanceSqr() <= 25;
    }

    // Commit while the shell is stationary. The first pulse stays at the advertised
    // depth even when the swimmer dives, turns back or another player takes aggro.
    private void lockWave(Player target, Vec3 offset) {
        boolean shield = bracing();
        if (tide.due() || boss.cycle - lastCounter <= 1 || !inWaveRange(offset)
                || !pressureShell && !shield && Math.abs(orbit) < 8) return;
        // Synced pulse count in X. Y and Z hold independent depths relative to the shield.
        boss.bladePoint(3, new Vec3(1, offset.y, 0));
        waveDiver = target.getId();
        lastCounter = boss.cycle;
        BossPressure.note(boss, target.getId(), shield ? "guard-brace" :
                Math.abs(orbit) >= 8 ? "guard-orbit" : "guard-close", Move.WAVE);
        boss.playSound(PyrionSounds.MATERIAL_BRONZE_HIT.get(), .85f, 1.22f);
    }

    boolean levelWave() {
        return boss.bladePoint(3).x > .5;
    }

    boolean levelHits(Cue ring, int age, Vec3 delta) {
        var lock = boss.bladePoint(3);
        return Math.abs(delta.y - (age < RING_TICKS ? lock.y : lock.z)) <= TIDE_BAND
                && ring.hits(age, delta.x, delta.z, 0);
    }

    private void riposte(ServerLevel world, int age, Vec3 offset) {
        // Allow eight 24-degree turn steps before contact, then commit to that line.
        if (age == 3) boss.heading = new Vec3(offset.x, 0, offset.z).normalize();
        float step = Curve.ease(age + 1, 9, 16) - Curve.ease(age, 9, 16);
        boss.setDeltaMovement(boss.heading.scale(step * 1.45));
        if (age == RIPOSTE.impact()) boss.playSound(AudioBank.get("boss.guard.riposte"), 1.28f, 1);
        var axis = Space3.forward(boss.getYRot(), 0);
        boss.strike(world, RIPOSTE, BossBalance.Hit.HEAVY, delta -> axis.hits(RIPOSTE, age, delta.x, delta.y, delta.z));
    }

    private void pullWake(ServerLevel world) {
        var origin = boss.getBoundingBox().getCenter();
        for (var diver : world.players()) {
            if (!boss.participant(diver) || !boss.canAttack(diver)) continue;
            var offset = diver.getBoundingBox().getCenter().subtract(origin);
            double along = offset.dot(boss.heading);
            if (along < -3 || along > 3.5 || !boss.hasLineOfSight(diver)) continue;
            var inward = boss.heading.scale(along).subtract(offset);
            if (inward.lengthSqr() < .16 || inward.lengthSqr() > 16) continue;
            var motion = diver.getKnownMovement();
            var impulse = inward.normalize().scale(.095).add(boss.heading.scale(.07));
            diver.setDeltaMovement(motion.add(impulse));
            diver.hurtMarked = true;
        }
    }

    // Close to polearm range while matching the swimmer's depth.
    private void guardPosition(Vec3 offset, double speed) {
        double height = Mth.clamp(offset.y, boss.bottom() - boss.getY(), boss.top() + 1 - boss.getY() - boss.getBbHeight());
        var forward = new Vec3(offset.x, 0, offset.z).normalize();
        // Make room to see the shield rise before committing. Never retreat during the strike or core.
        double gap = offset.horizontalDistance() - 3.4;
        if (boss.move() != Move.SHELL) gap = Math.max(0, gap);
        else if (forward.lengthSqr() == 0) forward = Vec3.directionFromRotation(0, boss.getYRot());
        var delta = forward.scale(gap).add(0, height, 0);
        var drift = delta.scale(Math.min(.2, speed / Math.max(.01, delta.length())));
        boss.setDeltaMovement(boss.getDeltaMovement().lerp(drift, .4));
        boss.heading = forward;
    }

    static float cutAngle(Move move, float age) {
        float swing = Curve.ease(age, CUT_START, CUT_END);
        if (move == Move.UPPERCUT) return Mth.lerp(swing, 48f, -102f);
        return move == Move.SWEEP ? Mth.lerp(swing, 100f, -96f) : Mth.lerp(swing, -84f, 66f);
    }

    static Vec3 cutTip(Move move, float yaw, float age) {
        float angle = cutAngle(move, age);
        var axis = move == Move.SWEEP ? Space3.forward(yaw + angle, 0) : Space3.forward(yaw, angle);
        return new Vec3(axis.x(), axis.y(), axis.z()).scale(CUT_REACH);
    }

    static boolean cutHits(Move move, float yaw, int age, Vec3 delta) {
        // Subsample the blade between ticks so a fast swing cannot skip a swimmer.
        for (int sample = 0; sample <= 2; sample++) {
            var tip = cutTip(move, yaw, age - sample * .5f);
            if (Space3.swept(delta.x, delta.y, delta.z, tip.x, tip.y, tip.z, 1)) return true;
        }
        return false;
    }

    private void cut(ServerLevel world, int age, Vec3 offset) {
        var move = boss.move();
        if (age < 7) {
            guardPosition(offset, .18);
            return;
        }
        if (age == 7) boss.heading = Vec3.directionFromRotation(0, boss.getYRot());
        float step = Curve.ease(age + 1, 8, 16) - Curve.ease(age, 8, 16);
        boss.setDeltaMovement(boss.heading.scale(step * .9));
        if (age == CUT_START) {
            var sound = move == Move.SWEEP ? AudioBank.get("boss.guard.sweep")
                    : move == Move.UPPERCUT ? AudioBank.get("boss.guard.uppercut") : AudioBank.get("boss.guard.cleave");
            boss.playSound(sound, 1.3f, 1);
        }
        var cue = move == Move.SWEEP ? SWEEP : CLEAVE;
        if (cue.live(age)) boss.strike(world, cue, move == Move.SWEEP ? BossBalance.Hit.NORMAL : BossBalance.Hit.HEAVY,
                delta -> cutHits(move, boss.getYRot(), age, delta));
    }

    private void pullDivers(ServerLevel world) {
        var center = boss.getBoundingBox().getCenter();
        for (var diver : world.players()) {
            if (!boss.participant(diver) || !boss.canAttack(diver)) continue;
            var motion = diver.getKnownMovement();
            var pull = undertow(center.subtract(diver.getBoundingBox().getCenter()), motion);
            if (pull.lengthSqr() == 0 || !boss.hasLineOfSight(diver)) continue;
            diver.setDeltaMovement(motion.add(pull));
            diver.hurtMarked = true;
        }
    }

    static Vec3 undertow(Vec3 towardGuard, Vec3 motion) {
        // Do not drag a swimmer into the raised shield or undo a depth change after lock.
        if (towardGuard.lengthSqr() < 3.4 * 3.4 || towardGuard.lengthSqr() > 36) return Vec3.ZERO;
        var inward = towardGuard.normalize();
        double speed = motion.dot(inward);
        if (speed < -.025 || speed >= .11) return Vec3.ZERO;
        return inward.scale(Math.min(.065, .11 - speed));
    }

    private void aim(int age, Vec3 offset, int lock) {
        if (age < lock) {
            boss.heading = offset.lengthSqr() > .01 ? offset.normalize() : Vec3.directionFromRotation(0, boss.getYRot());
            float pitch = (float)(-Math.atan2(boss.heading.y, boss.heading.horizontalDistance()) * Mth.RAD_TO_DEG);
            boss.guardPitch(age == lock - 1 ? pitch : Mth.approachDegrees(boss.guardPitch(), pitch, 12));
            if (age == lock - 1 && boss.move() == Move.AIM) boss.reach((float)Math.clamp(offset.length() - 2.1, 0, 4));
        }
        if (age == lock) boss.playSound(PyrionSounds.MATERIAL_BRONZE_HIT.get(), .78f, 1.28f);
    }

    private float throwDistance(ServerLevel world, double distance) {
        var from = boss.getBoundingBox().getCenter();
        double reach = Math.max(6, distance + 1.5);
        // Intersect the throw ray with the arena wall, including throws back across the altar.
        var origin = from.subtract(boss.center.getCenter());
        double a = boss.heading.horizontalDistanceSqr();
        if (a > 1e-6) {
            double b = origin.x * boss.heading.x + origin.z * boss.heading.z;
            double c = origin.horizontalDistanceSqr() - boss.radius() * boss.radius();
            reach = Math.min(reach, (Math.sqrt(Math.max(0, b * b - a * c)) - b) / a);
        }
        if (boss.heading.y > 0) reach = Math.min(reach, (boss.top() + 1 - from.y) / boss.heading.y);
        if (boss.heading.y < 0) reach = Math.min(reach, (boss.bottom() - from.y) / boss.heading.y);
        if (reach < HELD_TIP + 1) return 0;
        var end = from.add(boss.heading.scale(reach));
        var hit = world.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss));
        return (float)from.distanceTo(hit.getLocation());
    }

    // The point stops in the water. The guard closes the gap until the haft is in reach again.
    static float pursuit(float age, float reach) {
        return (reach - HELD_TIP) * Curve.ease(age, CHASE, CATCH);
    }

    static float tip(Move move, float age, float reach) {
        if (move == Move.PURSUIT) return reach - pursuit(age, reach);
        return Mth.lerp(Mth.clamp((age - RELEASE) / (LAND - RELEASE), 0, 1), HELD_TIP, reach);
    }

    @Override void afterMove(ServerLevel world, Vec3 previousCenter, boolean blocked) {
        if (boss.move() != Move.DASH && boss.move() != Move.PURSUIT) return;
        if (blocked) {
            boss.begin(Move.RECOVER);
            return;
        }
        if (boss.move() == Move.DASH) {
            if (boss.elapsed(0) == THRUST.impact()) boss.playSound(AudioBank.get("boss.guard.throw"), 1.18f, .88f);
            boss.strike(world, THRUST, BossBalance.Hit.HEAVY, this::halberdHits);
        } else {
            if (boss.elapsed(0) == BASH.impact()) boss.playSound(AudioBank.get("boss.guard.bash"), 1.3f, 1);
            var back = previousCenter.subtract(boss.getBoundingBox().getCenter());
            boss.strike(world, BASH, BossBalance.Hit.HEAVY, delta -> halberdHits(delta)
                    || Space3.swept(delta.x, delta.y, delta.z, back.x, back.y, back.z, 1));
        }
    }

    boolean halberdHits(Vec3 delta) {
        float age = boss.elapsed(0);
        var direction = boss.heading;
        var axis = new Space3(direction.x, direction.y, direction.z);
        return switch (boss.move()) {
            case DASH -> axis.hits(THRUST, age, delta.x, delta.y, delta.z);
            case THROW -> {
                var atBlade = delta.subtract(direction.scale(tip(Move.THROW, age, boss.reach())));
                yield axis.hits(BLADE, age, atBlade.x, atBlade.y, atBlade.z);
            }
            case PURSUIT -> axis.hits(BASH, age, delta.x, delta.y, delta.z);
            default -> false;
        };
    }

    static float wavePitch(int age) {
        return age < RING_TICKS ? -11 : 20;
    }

    private static double waveRadius(int age) {
        // Keep the inner dodge timing, then cover the outer water without gaps between samples.
        int step = 1 + age % RING_TICKS;
        return .82 * step + Math.max(0, step - 10);
    }

    static Cue waveAt(int age, boolean second) {
        if (age < 0 || age >= Move.WAVE.ticks || age >= RING_TICKS && !second) return null;
        double radius = waveRadius(age);
        int pulse = age / RING_TICKS;
        return new Cue(pulse, 0, pulse * RING_TICKS, (pulse + 1) * RING_TICKS,
                new Pattern.Arc(Math.max(0, radius - .96), radius + .96), 14, 1.15);
    }

    private void wave(ServerLevel world, int age) {
        var ring = waveAt(age, boss.doubleWave());
        if (ring == null) return;
        if (age == RING_TICKS) boss.playSound(AudioBank.get("boss.guard.low_wave"), 1.4f, 1);
        if (levelWave() && (age < RING_TICKS || boss.bladePoint(3).x > 1.5)) {
            boss.strike(world, ring, BossBalance.Hit.UNBLOCKABLE, delta -> levelHits(ring, age, delta));
            return;
        }
        var plane = Space3.forward(boss.getYRot(), wavePitch(age));
        boss.strike(world, ring, BossBalance.Hit.UNBLOCKABLE, delta -> plane.hits(ring, age, delta.x, delta.y, delta.z));
    }

    @Override void effects(int age) {
        var origin = boss.getBoundingBox().getCenter();
        var lock = boss.bladePoint(3);
        if (boss.move() == Move.SHELL && age >= TIDE_LOCK && levelWave()) {
            levelRing(origin.add(0, lock.y, 0), age - Move.SHELL.ticks);
        } else if (boss.move() == Move.WAVE && levelWave() && (age < RING_TICKS || lock.x > 1.5)) {
            if (age < RING_TICKS) levelRing(origin.add(0, lock.y, 0), age);
            if (lock.x > 1.5 && age >= SECOND_LOCK) levelRing(origin.add(0, lock.z, 0), age - RING_TICKS);
        } else if (boss.move() == Move.WAVE && age % 2 == 0 && waveAt(age, boss.doubleWave()) != null) {
            var plane = Space3.forward(boss.getYRot(), wavePitch(age));
            double radius = waveRadius(age);
            int count = 10 + (int)(radius * 2);
            for (int i = 0; i < count; i++) {
                double angle = 2 * Math.PI * i / count;
                var p = plane.local(radius * Math.cos(angle), radius * Math.sin(angle), 0);
                boss.level().addParticle(ParticleTypes.BUBBLE, origin.x + p.x(), origin.y + p.y(), origin.z + p.z(), 0, .01, 0);
            }
        } else if (boss.move() == Move.SHELL && age >= 8 && age < 30) {
            var plane = Space3.forward(boss.getYRot(), wavePitch(0));
            var p = plane.local(3.6 * Math.cos(age * 2.4), 3.6 * Math.sin(age * 2.4), 0);
            boss.level().addParticle(ParticleTypes.BUBBLE, origin.x + p.x(), origin.y + p.y(), origin.z + p.z(),
                    -p.x() * .15, -p.y() * .15, -p.z() * .15);
        } else if ((boss.move() == Move.AIM && age >= 16) || (boss.move() == Move.THROW && age >= LOCK)) {
            var axis = Space3.forward(boss.getYRot(), boss.guardPitch());
            double distance = boss.move() == Move.THROW && age >= RELEASE ? tip(Move.THROW, age, boss.reach()) : 1.4;
            var p = axis.local(0, distance, 0);
            boss.level().addParticle(ParticleTypes.BUBBLE_COLUMN_UP, origin.x + p.x(), origin.y + p.y(), origin.z + p.z(), 0, .03, 0);
        }
    }

    private void levelRing(Vec3 center, int age) {
        boolean warning = age < 0;
        double radius = warning ? .8 - 4.2 * age / WAVE_WARNING : waveRadius(age);
        int count = warning ? 16 : 10 + (int) radius;
        for (int i = 0; i < count; i++) {
            double angle = 2 * Math.PI * (i + age * .35) / count;
            double x = Math.cos(angle), z = Math.sin(angle);
            double speed = warning ? -.14 : .1;
            boss.level().addParticle(ParticleTypes.BUBBLE_COLUMN_UP, center.x + radius * x, center.y,
                    center.z + radius * z, x * speed, 0, z * speed);
        }
    }
}

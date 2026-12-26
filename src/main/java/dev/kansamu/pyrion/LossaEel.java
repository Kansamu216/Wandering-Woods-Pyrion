package dev.kansamu.pyrion;

import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Pattern;
import dev.kansamu.boss.Space3;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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
    static final int LINKS = 14;
    static final double PITCH = 1.52;
    private static final Cue DISCHARGE = new Cue(0, 0, 0, 7, new Pattern.Arc(0, 4.75), 24, 4.75);
    private static final Cue RUSH = new Cue(0, 0, 0, 14, new Pattern.Arc(0, 1.55), 14, 1.55);
    private static final Cue FANGS = new Cue(0, 0, 7, 11, new Pattern.Arc(0, 3.9, 1.03), LossaGuardian.Kind.EEL.attack, 3.9);
    final Segment[] links = new Segment[LINKS];
    private final LossaGuardian boss;
    // Track only the path of the spine. Feeding the previous lateral stroke back into the
    // constraint solver would amplify it at each joint until a resting tail folded over itself.
    private final Vec3[] path = new Vec3[LINKS];
    private Vec3 pivot = Vec3.ZERO;
    private double angle;
    private boolean ready;

    LossaEel(LossaGuardian boss) {
        this.boss = boss;
        for (int i = 0; i < LINKS; i++) links[i] = new Segment(boss, i);
    }

    static boolean node(int i) {
        return i == 2 || i == 6 || i == 10;
    }

    static float thickness(int i) {
        return 1.76f - .045f * i - .13f * Math.max(0, i - 9) + (node(i) ? .28f : 0);
    }

    @Override Move nextMove() {
        return switch (boss.move()) {
            case SWIM -> {
                if (boss.enraged() && boss.cycle % 2 == 1) yield Move.ABYSS;
                yield boss.cycle % 3 == 0 ? Move.HUNT : Move.COIL;
            }
            case HUNT, COIL -> Move.CHARGE;
            case CHARGE -> Move.SHOCK;
            case ABYSS -> Move.AIM;
            case AIM -> Move.DASH;
            case DASH -> Move.BITE;
            case RECOVER -> Move.SWIM;
            default -> Move.RECOVER;
        };
    }

    @Override void engage(ServerLevel world, Player target, int age, Vec3 offset) {
        switch (boss.move()) {
            case SWIM -> {
                var flank = new Vec3(-offset.z, 0, offset.x).normalize().scale(5);
                boss.steer(offset.scale(.6).add(flank).add(0, 2, 0), .29);
            }
            case HUNT -> {
                if (offset.length() > 2.7) boss.steer(offset, .49);
                else boss.setDeltaMovement(Vec3.ZERO);
            }
            case COIL -> encircle(target, age);
            case ABYSS -> {
                if (age == 0) {
                    var deep = boss.center.getCenter().lerp(target.position(), .42);
                    pivot = new Vec3(deep.x, boss.bottom() + 5, deep.z);
                    angle = Math.atan2(-offset.z, -offset.x);
                }
                double turn = angle + age * .055;
                var point = pivot.add(6 * Math.cos(turn), 0, 6 * Math.sin(turn));
                boss.steer(point.subtract(boss.position()), .82);
            }
            case AIM -> {
                if (age <= 17 && offset.lengthSqr() > .01) boss.heading = offset.normalize();
                if (age == 17) {
                    boss.reach((float) Math.clamp(offset.length() - 2.2, 0, 33));
                    boss.playSound(SoundEvents.TRIDENT_RETURN, 1.35f, .55f);
                }
            }
            case DASH -> {
                double speed = (.5 - .5 * Math.cos((age + .5) * Math.PI / Move.DASH.ticks));
                boss.setDeltaMovement(boss.heading.scale(speed * 2 * boss.reach() / Move.DASH.ticks));
            }
            case BITE -> {
                var axis = new Space3(boss.heading.x, boss.heading.y, boss.heading.z);
                if (age == 7) boss.playSound(SoundEvents.PHANTOM_BITE, 1.2f, .65f);
                if (boss.heading.lengthSqr() > .01) {
                    boss.strike(world, FANGS, BossBalance.Hit.HEAVY, d -> axis.cone(d.x, d.y, d.z, FANGS.clearance(), 1.03));
                }
            }
            case SHOCK -> boss.strike(world, DISCHARGE, BossBalance.Hit.UNBLOCKABLE, this::inDischarge);
            default -> boss.setDeltaMovement(Vec3.ZERO);
        }
    }

    private void encircle(Player target, int age) {
        var head = boss.getBoundingBox().getCenter();
        if (age == 0) {
            pivot = target.getBoundingBox().getCenter();
            var displacement = head.subtract(pivot);
            angle = Math.atan2(displacement.z, displacement.x);
        }
        // Only follow the swimmer during the opening arc. The closing loop has a fixed depth.
        if (age < 40) pivot = pivot.lerp(target.getBoundingBox().getCenter(), .08);
        double t = (double)age / Move.COIL.ticks;
        double turn = angle + t * Math.PI * 1.92;
        double radius = 7.2 - t * 4.1;
        var goal = pivot.add(Math.cos(turn) * radius, 4.6 * (1 - t) - 1, Math.sin(turn) * radius);
        boss.steer(goal.subtract(head), .61);
    }

    boolean inDischarge(Vec3 delta) {
        if (delta.lengthSqr() <= DISCHARGE.clearance() * DISCHARGE.clearance()) return true;
        var player = boss.getBoundingBox().getCenter().add(delta);
        for (int i = 0; ready && i < LINKS; i++) {
            if (node(i) && player.distanceToSqr(links[i].getBoundingBox().getCenter()) <= 3.25 * 3.25) return true;
        }
        return false;
    }

    @Override void afterMove(ServerLevel world, Vec3 previousCenter, boolean blocked) {
        if (boss.move() != Move.DASH) return;
        var back = previousCenter.subtract(boss.getBoundingBox().getCenter());
        boss.strike(world, RUSH, BossBalance.Hit.NORMAL, d ->
                Space3.swept(d.x, d.y, d.z, back.x, back.y, back.z, RUSH.clearance()));
        if (blocked && boss.move() == Move.DASH) boss.begin(Move.RECOVER);
    }

    AABB bounds() {
        var box = boss.getBoundingBox();
        if (ready) for (var part : links) box = box.minmax(part.getBoundingBox());
        return box.inflate(3);
    }

    void updateSpine() {
        boolean client = boss.level().isClientSide;
        var head = boss.getBoundingBox().getCenter();
        var previous = head;
        var pathStart = head;
        var tangent = Vec3.directionFromRotation(boss.getXRot(), boss.getYRot()).reverse();
        boolean reset = !ready || head.distanceToSqr(links[0].getBoundingBox().getCenter()) > 64;
        for (int i = 0; i < LINKS; i++) {
            var part = links[i];
            var old = part.getBoundingBox().getCenter();
            Vec3 point;
            if (client) {
                var offset = boss.linkOffset(i);
                if (offset.lengthSqr() == 0 && !ready) return;
                point = head.add(offset);
                if (!reset) point = old.lerp(point, .7);
            } else {
                if (!reset) {
                    var trail = path[i].subtract(pathStart).normalize();
                    tangent = trail.lerp(tangent, .34).normalize();
                }
                double wave = Math.sin(boss.tickCount * .16 - i * .72);
                double sway = boss.move() == Move.CHARGE ? .095 : .36;
                var side = new Vec3(-tangent.z, 0, tangent.x);
                var direction = tangent.add(side.scale(wave * sway)).add(0, .095 * wave, 0).normalize();
                point = previous.add(direction.scale(PITCH));
                var toCenter = boss.center.getCenter().subtract(point);
                if (toCenter.horizontalDistance() > boss.radius() - 1 || point.y < boss.bottom() + 1
                        || point.y > boss.top() || !boss.level().isWaterAt(BlockPos.containing(point))) {
                    tangent = toCenter.normalize().add(side.scale(.65)).normalize();
                    point = previous.add(tangent.scale(PITCH));
                    pathStart = point;
                } else {
                    pathStart = pathStart.add(tangent.scale(PITCH));
                }
                path[i] = pathStart;
                if (reset || boss.tickCount % 2 == 0) boss.linkOffset(i, point.subtract(head));
            }
            part.setOldPosAndRot();
            part.setPos(point.x, point.y - part.getBbHeight() * .5, point.z);
            if (reset) part.setOldPosAndRot();
            previous = point;
        }
        ready = true;
    }

    @Override void effects(int age) {
        if (!ready) return;
        boolean flash = boss.move() == Move.SHOCK && age <= 3;
        boolean charging = boss.move() == Move.CHARGE;
        if (!flash && !charging && boss.move() != Move.AIM) return;
        var random = boss.getRandom();
        for (int i = -1; i < LINKS; i++) {
            if (i >= 0 && !node(i)) continue;
            if (!flash && (age + i) % 3 != 0) continue;
            var center = (i < 0 ? boss : links[i]).getBoundingBox().getCenter();
            for (int n = 0; n < (flash ? 5 : 1); n++) {
                var ray = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
                var at = center.add(ray.scale(flash ? (age + 1) * (i < 0 ? 1.1 : .79) : 1.1));
                double speed = flash ? .24 : -.065;
                boss.level().addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z,
                        ray.x * speed, ray.y * speed, ray.z * speed);
            }
        }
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

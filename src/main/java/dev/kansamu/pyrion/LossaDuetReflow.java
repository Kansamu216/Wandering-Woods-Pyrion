package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Both partners keep the same fixed meeting point even if the breaker swims away. */
record LossaDuetReflow(long start, Vec3 focus, Vec3 forward, int nextLead) {
    static final int OPEN = 46, RELEASE = 88;

    static boolean open(float age) { return age >= OPEN && age < RELEASE; }

    static LossaDuetReflow at(LossaGuardian struck, Player player, int nextLead) {
        var eye = player.getEyePosition();
        var center = struck.center.getCenter();
        var direction = struck.position().subtract(eye);
        if (eye.subtract(center).horizontalDistance() > struck.radius() - 3.5)
            direction = center.subtract(eye);
        var forward = direction.horizontalDistanceSqr() < .01 ? new Vec3(0,0,1)
                : new Vec3(direction.x,0,direction.z).normalize();
        var focus = new Vec3(eye.x, Mth.clamp(eye.y - .42, struck.bottom()+1.1, struck.top()-.1), eye.z);
        return new LossaDuetReflow(struck.level().getGameTime(), focus, forward, nextLead);
    }

    Vec3 mark(int slot) {
        return focus.add(forward.scale(2.05)).add(LossaDuet.across(forward).scale(slot == 0 ? -1.12 : 1.12));
    }

    // Carry the old tangent into the pull. Curve around the diver's face, then brake
    // on two distinct marks. During the release the marks travel back to PAS frame zero.
    Vec3 step(int slot, int age, Vec3 here, Vec3 velocity, Vec3 home) {
        double side = slot == 0 ? -1 : 1;
        double pull = Curve.hold(age,0,12,18,OPEN);
        double leave = Curve.ease(age,RELEASE,Move.REFLOW.ticks);
        Vec3 point = mark(slot).lerp(home,leave)
                .add(LossaDuet.across(forward).scale(side * pull * 1.25))
                .add(0, -.72*pull + .08*Math.sin(age*.17)*(1-leave), 0);
        var delta = point.subtract(here);
        var desired = LossaDuet.limit(delta.scale(.32), Math.min(1.12, Math.sqrt(.28*delta.length())));
        var offset = here.subtract(focus);
        double distance = offset.length();
        var radial = distance < .001 ? forward : offset.scale(1/distance);
        if (distance < 6 && offset.dot(forward) < 1 && age < OPEN) {
            // Steer along the tangent towards our own wrist mark before braking.
            var flank = LossaDuet.across(forward).scale(side);
            var tangent = flank.subtract(radial.scale(radial.dot(flank)));
            double bend = 1-Curve.ease((float)distance,2.4f,6);
            desired = desired.add(tangent.scale(.8*bend));
        }
        var step = LossaDuet.limit(velocity.add(LossaDuet.limit(desired.subtract(velocity),.16)),1.12);
        double clearance = 1.78*(1-Curve.ease(age,RELEASE,Move.REFLOW.ticks));
        double inward = -radial.dot(step);
        double limit = Math.max(-.12,(distance-clearance)*.45);
        return inward > limit ? step.add(radial.scale(inward-limit)) : step;
    }

    void save(CompoundTag tag) {
        var data = new CompoundTag();
        data.putLong("Start", start);
        data.putDouble("X",focus.x);
        data.putDouble("Y",focus.y);
        data.putDouble("Z",focus.z);
        data.putDouble("FX",forward.x);
        data.putDouble("FZ",forward.z);
        data.putInt("Lead",nextLead);
        tag.put("DuetReflow",data);
    }

    static LossaDuetReflow load(LossaGuardian boss, CompoundTag tag) {
        var data = tag.getCompound("DuetReflow");
        long start = data.getLong("Start");
        long now = boss.level().getGameTime();
        if (!data.contains("Start") || start > now || start <= now - Move.REFLOW.ticks) return null;
        var focus = new Vec3(data.getDouble("X"),data.getDouble("Y"),data.getDouble("Z"));
        var forward = new Vec3(data.getDouble("FX"),0,data.getDouble("FZ"));
        if (!boss.inside(focus) || !(Math.abs(forward.lengthSqr()-1)<.001)) return null;
        return new LossaDuetReflow(start,focus,forward,data.getInt("Lead") & 1);
    }
}

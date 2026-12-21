package dev.kansamu.pyrion;

import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Pattern;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** The inner partner draws three eddies out of the last cut. All three share a contact. */
final class LossaJets {
    static final int COUNT = 3, RISE = 18, BURST = 32, END = 48;
    static final double CORE = 1.12, LIP = .52;
    private static final Cue WASH = new Cue(0, 0, RISE, END + 8, new Pattern.Arc(0, 3.8), 8, 1.05);

    private LossaJets() {}

    static float time(float age, int i) { return age - 4 * i; }

    static Vec3 offset(Vec3 bearing, int i, float time) {
        double push = Curve.ease(time, RISE, BURST);
        double radius = 3.5 + (4.4 + i * .95) * push;
        return bearing.yRot((float)(i * 2 * Math.PI / COUNT + .35 * push)).scale(radius);
    }

    static double height(float time) { return 3.85 * Curve.hold(time, RISE, RISE + 5, BURST, BURST + 6); }
    static double radius(float time) { return .62 + 2.55 * Curve.ease(time, BURST, END); }

    // The collapsing column and the expanding ring can both be live for six ticks.
    record Section(double height, Pattern.Arc ring) {
        boolean core() { return height>0; }
        boolean contains(Vec3 delta) {
            double y=Math.abs(delta.y);
            return y<height && delta.horizontalDistanceSqr()<=CORE*CORE ||
                    ring!=null && y<WASH.clearance() && ring.contains(delta.x,delta.z);
        }
    }

    static Section section(float time) {
        if (time<RISE || time>=END) return new Section(0,null);
        double r=radius(time);
        return new Section(height(time),time<BURST ? null : new Pattern.Arc(r-LIP,r+LIP));
    }

    static boolean touches(float time, Vec3 delta) {
        return section(time).contains(delta);
    }

    static void perform(LossaGuardian inner, ServerLevel world, Vec3 target, int age, boolean aimed) {
        if (age == 0) {
            var home = inner.center.getCenter();
            var axis = (aimed ? target : inner.position()).subtract(home);
            inner.bladePoint(0, new Vec3(home.x, target.y, home.z));
            inner.bladePoint(1, axis.horizontalDistanceSqr() > .01
                    ? new Vec3(axis.x, 0, axis.z).normalize() : new Vec3(1, 0, 0));
            inner.playSound(SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.35f, .8f);
        }
        if (!WASH.live(age)) return;
        for (int i = 0; i < COUNT; i++) {
            float t = time(age, i);
            if (t < RISE || t >= END) continue;
            var point = inner.bladePoint(0).add(offset(inner.bladePoint(1), i, t));
            if (t == RISE) world.playSound(null, point.x, point.y, point.z, SoundEvents.DOLPHIN_SPLASH,
                    inner.getSoundSource(), 1.1f, .75f + i * .2f);
            var section=section(t);
            inner.strike(world, WASH, BossBalance.Hit.UNBLOCKABLE, point,
                    new LossaDuet.BladeDamage(inner, point), section::contains);
        }
    }
}

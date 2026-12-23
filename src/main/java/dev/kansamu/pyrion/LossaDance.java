package dev.kansamu.pyrion;

import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Combo;
import java.util.List;
import dev.kansamu.boss.Pattern;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** One conductor and one contact ledger for both edges of a paired attack. */
final class LossaDance {
    static final double INNER = .75, OUTER = 4.35, WIDTH = .95;
    static final Cue SWELL = new Cue(0, 4, 25, 37, new Pattern.Arc(0, 9), 20, 1.42);
    static final Cue TURN = new Cue(1, 37, 47, 63, new Pattern.Arc(INNER, OUTER), 19, 1.15);
    static final Cue TURN_AGAIN = new Cue(2, 63, 63, 79, TURN.shape(), TURN.damage(), TURN.clearance());
    static final Cue CUT = new Cue(3, 79, 96, 109, new Pattern.Arc(0, 10), 21, 1.13);
    static final Cue RETURN = new Cue(0, 11, 33, 50, new Pattern.Arc(0, 10), 20, 1.42);
    enum Step { SWELL, TURN, CUT, RETURN }
    static final Combo<Step> OPENING = new Combo<>(Move.PAS.ticks, List.of(
            new Combo.Beat<>(Step.SWELL, SWELL, 0), new Combo.Beat<>(Step.TURN, TURN, 0),
            new Combo.Beat<>(Step.TURN, TURN_AGAIN, Math.PI), new Combo.Beat<>(Step.CUT, CUT, 0)));
    static final Combo<Step> REUNION = new Combo<>(Move.REPRISE.ticks,
            List.of(new Combo.Beat<>(Step.RETURN, RETURN, 0)));
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private LossaDance() {}

    static boolean paired(Move move) { return move == Move.PAS || move == Move.REPRISE; }

    static Cue beat(Move move, double age) {
        if (!paired(move)) return null;
        var active = (move == Move.PAS ? OPENING : REUNION).active(age);
        return active == null ? null : active.cue();
    }

    static boolean orbit(Cue cue) { return cue == TURN || cue == TURN_AGAIN; }
    static double reach(Cue cue) { return ((Pattern.Arc)cue.shape()).outer(); }

    static double radius(Cue cue, double age) {
        double t = Mth.clamp((age - cue.impact()) / (cue.end() - cue.impact() - 1), 0, 1);
        return reach(cue) * (cue == RETURN ? 1 - t : t);
    }

    static Pattern.Arc front(Cue cue,double age) {
        double r=radius(cue,age);
        return new Pattern.Arc(Math.max(0,r-WIDTH),Math.min(reach(cue),r+WIDTH));
    }

    static double angle(double age) {
        var swimmer = LossaDuet.path(0, age);
        return Math.atan2(swimmer.x, swimmer.z) - .22;
    }

    // The tilt is frozen when the two hands rise. A lateral swim clears the diagonal cut.
    static Vec3 normal(Cue cue, Vec3 offset) {
        return cue == CUT ? LossaDuet.across(offset).scale(.84).add(0, .54, 0).normalize() : UP;
    }

    static double halfSweep(double radius) { return .85 + .16 * radius; }

    static boolean touches(Cue cue, int age, Vec3 normal, Vec3 point) {
        double height = point.dot(normal);
        var flat = point.subtract(normal.scale(height));
        double r = flat.length();
        if (!cue.hits(age, r, 0, height)) return false;
        if (orbit(cue)) {
            double a = angle(age + .5);
            return Math.abs(flat.x * Math.cos(a) - flat.z * Math.sin(a)) < halfSweep(r);
        }
        return front(cue,age).contains(r,0);
    }

    record Plane(Vec3 origin, Vec3 normal) {}

    static Plane lock(Cue cue, Vec3 center, Vec3 target, boolean bank) {
        var origin = new Vec3(center.x, target.y, center.z);
        var lane = target.subtract(origin);
        if (bank && cue == RETURN) {
            // Bring the inward rim over the outside lane without moving either dancer.
            // The radial line remains in the plane. The normal gives a clear sideways exit.
            double shift = Mth.clamp(lane.length() - 7.5, 0, 4);
            var axis = LossaDuet.across(lane).scale(.76).add(0, .65, 0).normalize();
            return new Plane(origin.add(lane.normalize().scale(shift)), axis);
        }
        return new Plane(origin, normal(cue, lane));
    }

    static void perform(LossaGuardian lead, ServerLevel world, Vec3 target, int age, boolean bank) {
        var cue = beat(lead.move(), age);
        if (cue == null) return;
        if (age == cue.warning() && cue != TURN_AGAIN) {
            var plane = lock(cue, lead.center.getCenter(), target, bank);
            lead.bladePoint(0, plane.origin());
            lead.bladePoint(1, plane.normal());
            var other = LossaTrials.companion(world, lead);
            if (other != null) {
                other.bladePoint(0, lead.bladePoint(0));
                other.bladePoint(1, lead.bladePoint(1));
            }
            if (cue == SWELL) lead.playSound(AudioBank.get("boss.duet.swell"), 1.2f, 1);
            if (cue == CUT) lead.playSound(AudioBank.get("boss.duet.clasp"), 1.05f, 1.1f);
            if (cue == RETURN) lead.playSound(AudioBank.get("boss.duet.return"), 1.2f, 1);
        }
        if (age == cue.impact()) {
            var sound = cue == TURN ? AudioBank.get("boss.duet.first")
                    : cue == TURN_AGAIN ? AudioBank.get("boss.duet.second")
                    : cue == CUT ? AudioBank.get("boss.duet.cut") : AudioBank.get("boss.duet.crest");
            lead.audio.at(lead.bladePoint(0), sound, 1.35f, cue == RETURN ? .91f : 1);
        }
        if (!cue.live(age)) return;
        var origin = lead.bladePoint(0);
        var axis = lead.bladePoint(1);
        lead.strike(world, cue, BossBalance.Hit.UNBLOCKABLE, origin, new LossaDuet.BladeDamage(lead, origin),
                delta -> touches(cue, age, axis, delta));
    }
}

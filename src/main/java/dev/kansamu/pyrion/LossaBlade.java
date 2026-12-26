package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import net.minecraft.world.phys.Vec3;

/** Coordinates in the release frame. Both the crest mesh and the swept test use this section. */
record LossaBlade(double spread) {
    static final double HALF_WIDTH = .58;

    static LossaBlade at(double flight) {
        return new LossaBlade(.08 + .92 * Curve.ease((float)flight, -3, 1.3f));
    }

    double width() { return HALF_WIDTH * spread; }
    double bow(double s) { return .52 * s * s * spread; }
    double depth(double s) { return .34 * (1 - s * s) * spread; }
    double height(double s) { return .18 * (1 - s * s) * spread; }
    double lift(double s) { return .6 * s * height(s); }

    private static double back(double time, double lateral) {
        var blade = at(time);
        double s = lateral / blade.width();
        return time * LossaDuet.SPEED - blade.bow(s) - blade.depth(s);
    }

    record Ray(double length,Vec3 axis,Vec3 side,Vec3 up) {
        boolean flying(double age) { return age>=0 && age*LossaDuet.SPEED<length; }
        double distance(double age) { return Math.clamp(age*LossaDuet.SPEED,0,length); }
        Vec3 lip(Vec3 front,LossaBlade blade,double u) {
            return front.add(side.scale(u*blade.width())).subtract(axis.scale(blade.bow(u)))
                    .add(up.scale(blade.lift(u)));
        }
    }

    static Ray ray(Vec3 path) {
        double length = path.length();
        var axis=length>0 ? path.scale(1/length) : Vec3.ZERO;
        var side=LossaDuet.across(axis);
        return new Ray(length,axis,side,axis.cross(side));
    }

    static boolean hits(Vec3 path,int flight,Vec3 point) { return hits(ray(path),flight,point); }

    static boolean hits(Ray ray,int flight,Vec3 point) {
        if (!ray.flying(flight)) return false;
        double length=ray.length;
        double x=point.dot(ray.side),y=point.dot(ray.up),z=point.dot(ray.axis);
        if (z < 0 || z > length || Math.abs(x) > HALF_WIDTH) return false;

        double end = ray.distance(flight+1.)/LossaDuet.SPEED;
        if (Math.abs(x) > at(end).width()) return false;
        // At a fixed lateral offset the crest and its trailing edge advance monotonically.
        // Only the opening frames change shape. Find the last cross-section still over z.
        var blade = at(end);
        if (at(flight).spread != blade.spread && back(end, x) > z) {
            double lo = flight, hi = end;
            for (int i = 0; i < 16; i++) {
                double mid = (lo + hi) * .5;
                if (back(mid, x) <= z) lo = mid;
                else hi = mid;
            }
            blade = at(lo);
        }
        double s = x / blade.width();
        return Math.abs(s) <= 1 && Math.abs(y - blade.lift(s)) <= blade.height(s)
                && z >= back(flight, x) && z <= end * LossaDuet.SPEED - at(end).bow(x / at(end).width());
    }
}

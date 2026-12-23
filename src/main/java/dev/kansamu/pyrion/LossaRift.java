package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Shared landmarks of the rift, in the same coordinates as the terrain pass. */
final class LossaRift {
    static final double BEAM = 1.6, FIELD = 5.5;

    static BlockPos anchor(int index) {
        return switch (index) {
            case 0 -> LossaTrials.EEL.center.offset(-12, -9, 3);
            case 1 -> LossaTrials.EEL.center.offset(12, -9, 3);
            case 2 -> LossaTrials.EEL.center.offset(0, -9, 14);
            default -> throw new IllegalArgumentException("Unknown rift conductor");
        };
    }

    static BlockPos mouth(int index) {
        return LossaTrials.EEL.center.offset(index == 0 ? -21 : 21, -13, -4);
    }

    static Vec3 nearest(Vec3 head, int previous) {
        Vec3 best = null;
        for (int i = 0; i < 3; i++) {
            if (i == previous) continue;
            Vec3 at = anchor(i).getCenter();
            if (best == null || head.distanceToSqr(at) < head.distanceToSqr(best)) best = at;
        }
        return best;
    }

    static boolean crossed(Vec3 before, Vec3 after, Vec3 spike) {
        var direction = after.subtract(before);
        double t = Math.clamp(spike.subtract(before).dot(direction) / Math.max(.001, direction.lengthSqr()), 0, 1);
        return before.add(direction.scale(t)).distanceToSqr(spike) <= 2.65 * 2.65;
    }

    static boolean conducts(Vec3 head, Vec3 spike, Vec3 point) {
        if (point.distanceToSqr(spike) <= FIELD * FIELD) return true;
        var ray = spike.subtract(head);
        if (ray.lengthSqr() < .01) return false;
        double t = point.subtract(head).dot(ray) / ray.lengthSqr();
        return t >= 0 && t <= 1 && point.distanceToSqr(head.add(ray.scale(t))) <= BEAM * BEAM;
    }
}

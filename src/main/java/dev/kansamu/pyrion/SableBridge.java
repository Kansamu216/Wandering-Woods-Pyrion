package dev.kansamu.pyrion;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** A ship's storage plot stays fixed, even as its world-space position changes. */
final class SableBridge {
    private record Projection(Object helper, Method project) {}
    private static volatile Projection sable = resolve();
    private static volatile Method airVelocity = resolveAirVelocity();

    private static Projection resolve() {
        if (!ModList.get().isLoaded("sable")) return null;
        try {
            // Resolve the optional Sable 2 API once. Standalone installations have no Sable classes.
            var helper = Class.forName("dev.ryanhcode.sable.Sable").getField("HELPER").get(null);
            return new Projection(helper, helper.getClass().getMethod("projectOutOfSubLevel", Level.class, Vec3.class));
        } catch (ReflectiveOperationException | LinkageError error) {
            LogUtils.getLogger().warn("Could not resolve Sable air sampling, using block coordinates", error);
            return null;
        }
    }

    private static Method resolveAirVelocity() {
        if (sable == null || !ModList.get().isLoaded("aeronautics")) return null;
        try {
            return sable.helper.getClass().getMethod("getVelocityRelativeToAir", Level.class, Vec3.class);
        } catch (ReflectiveOperationException | LinkageError error) {
            LogUtils.getLogger().warn("Sable air velocity unavailable, disabling sail wind bonuses", error);
            return null;
        }
    }

    static BlockPos worldPosition(Level level, BlockPos pos) {
        if (sable == null) return pos;
        return BlockPos.containing(worldPoint(level, pos.getCenter()));
    }

    static Vec3 worldPoint(Level level, Vec3 point) {
        var projection = sable;
        if (projection == null) return point;
        try {
            return (Vec3) projection.project.invoke(projection.helper, level, point);
        } catch (ReflectiveOperationException | LinkageError error) {
            sable = null;
            LogUtils.getLogger().warn("Sable projection failed, reverting to block coordinates", error);
            return point;
        }
    }

    // -1 means a ground installation. A ship facing away from the wind should still report 0%.
    static int windBonus(Level level, BlockPos pos, Direction front) {
        var projection = sable;
        var velocity = airVelocity;
        if (projection == null || velocity == null) return -1;
        var center = pos.getCenter();
        var projected = worldPoint(level, center);
        if (projected.equals(center)) return -1;
        try {
            var air = (Vec3) velocity.invoke(projection.helper, level, center);
            // Keep both samples inside the bearing block, even on the last cell of a ship plot.
            var face = worldPoint(level, center.relative(front, .25));
            if (sable == null) return -1;
            return intakeBonus(air, face.subtract(projected).normalize(), front.getAxis().isVertical());
        } catch (ReflectiveOperationException | LinkageError error) {
            airVelocity = null;
            LogUtils.getLogger().warn("Could not read Sable air velocity, disabling sail wind bonuses", error);
            return -1;
        }
    }

    static int intakeBonus(Vec3 velocity, Vec3 axis, boolean tower) {
        // Ignore vertical motion and low-speed drift. Towers take crosswind from either side.
        var horizontal = new Vec3(velocity.x, 0, velocity.z);
        double speed = tower ? horizontal.cross(axis).length() : horizontal.dot(axis);
        if (!Double.isFinite(speed) || speed <= 2) return 0;
        double fraction = Math.min(1, (speed - 2) / 10);
        return (int) Math.round(fraction * (tower ? 20 : 25));
    }
}

package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kansamu.fx.minecraft.FxCanvas;
import java.util.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Positions are relative to the bearing center. Only the intake and ribs rotate. */
final class SailFlow {
    private static final int PERIOD = 52;
    private static final int INTAKE = 12;
    private static final int EDGE = 7;
    private final SailAssembly assembly;
    private final List<BlockPos> duct;
    private final Direction axis;
    private record Branch(List<Vec3> points, Vec3 intakeSide) {}
    private final List<Branch> branches = new ArrayList<>(4);
    private final List<Vec3> pipe = new ArrayList<>();
    private final Vec3 axle;
    private final List<Vec3> sides = new ArrayList<>();

    boolean matches(SailRotor unit, Direction front) {
        return unit.assembly == assembly && unit.mistPath == duct && front == axis;
    }

    SailFlow(SailRotor unit, Direction front) {
        assembly = unit.assembly;
        duct = unit.mistPath;
        axis = front;
        axle = Vec3.atLowerCornerOf(axis.getNormal());
        var first = BlockPos.ZERO.relative(axis);
        var parent = new LinkedHashMap<BlockPos, BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        parent.put(first, BlockPos.ZERO);
        queue.add(first);
        // Traverse wood first so adjoining sails cannot short-cut a longer wooden rib.
        while (!queue.isEmpty()) {
            var current = queue.remove();
            for (var side : Direction.values()) {
                var next = current.relative(side);
                var state = assembly.parts().get(next);
                if (state == null || parent.containsKey(next)) continue;
                parent.put(next, current);
                if (state.is(Pyrion.SPAR.get())) queue.addFirst(next);
                else queue.addLast(next);
            }
        }
        // Gather on one outer panel per arm, even on a densely covered rotor.
        var tips = new EnumMap<Direction, BlockPos>(Direction.class);
        BlockPos axialPanel = null;
        for (var leaf : parent.keySet()) {
            var state = assembly.parts().get(leaf);
            if (state == null || !state.is(Pyrion.CANVAS.get())) continue;
            int depth = leaf.get(axis.getAxis()) * axis.getAxisDirection().getStep();
            var radial = leaf.relative(axis, -depth);
            if (radial.equals(BlockPos.ZERO)) {
                axialPanel = leaf;
                continue;
            }
            var arm = Direction.getNearest(radial.getX(), radial.getY(), radial.getZ());
            var previous = tips.get(arm);
            if (previous == null || Math.abs(leaf.get(arm.getAxis())) > Math.abs(previous.get(arm.getAxis()))) {
                tips.put(arm, leaf);
            }
        }
        if (tips.isEmpty() && axialPanel != null) tips.put(axis, axialPanel);
        for (var leaf : tips.values()) {
            var tip = Vec3.atLowerCornerOf(leaf);
            var tangent = axle.cross(tip).normalize();
            var points = new ArrayList<Vec3>();
            for (var pos = leaf; !pos.equals(BlockPos.ZERO); pos = parent.get(pos)) {
                var part = assembly.parts().get(pos);
                if (part == null) break;
                Vec3 offset;
                if (part.is(Pyrion.CANVAS.get())) {
                    var face = Direction.fromAxisAndDirection(part.getValue(SailCloth.AXIS), Direction.AxisDirection.POSITIVE);
                    var outward = Vec3.atLowerCornerOf(face.getNormal());
                    offset = outward.scale(outward.dot(tip) < 0 ? -.055 : .055);
                } else if (axis.getAxis().isVertical()) {
                    offset = tangent.scale(.20).add(axle.scale(.10));
                } else {
                    offset = axle.scale(.21);
                }
                points.add(Vec3.atLowerCornerOf(pos).add(offset));
            }
            points.add(axle.scale(.55));
            // The path starts on the fabric surface, slightly offset from the cell center.
            branches.add(new Branch(points, axle.cross(points.getFirst()).normalize()));
        }
        pipe.add(Vec3.ZERO);
        for (var pos : duct) pipe.add(Vec3.atLowerCornerOf(pos));
        var end = unit.getBlockPos().offset(duct.getLast());
        var state = unit.getLevel().getBlockState(end);
        var chamber = pipe.getLast();
        if (state.is(Pyrion.STILL.get()) && state.getValue(CondenserBlock.CELL) > 0) {
            var root = CondenserBlock.root(end, state);
            var opposite = CondenserBlock.location(root, state.getValue(SailHub.FRONT), 4);
            var center = Vec3.atLowerCornerOf(root).lerp(Vec3.atLowerCornerOf(opposite), .5)
                    .subtract(Vec3.atLowerCornerOf(unit.getBlockPos()));
            pipe.add(chamber.add(0, center.y + 1.88 - chamber.y, 0));
            pipe.add(center.add(0, 1.88, 0));
        } else {
            pipe.add(chamber.add(0,.16,0));
            pipe.add(chamber.add(0,-.12,0));
        }
        for (int i = 0; i <= duct.size(); i++) sides.add(pipeSide(i));
    }

    static float visibility(double distanceSquared) {
        return (float) Math.clamp((36 * 36 - distanceSquared) / (36 * 36 - 20 * 20), 0, 1);
    }

    void render(SailRotor unit, float partial, PoseStack pose, MultiBufferSource buffers, Vec3 camera, long time) {
        double distanceSq = camera.lengthSqr();
        var painter = new Mist(pose, buffers, 0, distanceSq);
        float clock = time % PERIOD + partial;
        float strength = visibility(distanceSq);
        if (strength > 0) {
            var rotation = new Quaternionf().rotationAxis((float)Math.toRadians(unit.angle + partial * unit.step),
                    axis.getStepX(), axis.getStepY(), axis.getStepZ());
            for (var branch : branches) {
                int duration = INTAKE + (branch.points().size() - 1) * EDGE;
                // Condense on the moving fabric, then follow the rib. All arms reach the axle together.
                for (float age = (clock + duration) % PERIOD; age < duration; age += PERIOD) {
                    Vec3 point = sample(branch, age, rotation);
                    float fade = Math.min(1, age / INTAKE) * Math.min(1, (duration - age) / EDGE);
                    if (painter.canvas.stride() == 1) {
                        painter.canvas.ribbon(PyrionEffects.INK, t -> sample(branch, t, rotation),
                                Math.max(0, age - 5.5), age, .054f, 0xffbc72, .66f * strength * fade);
                    }
                    painter.spark(point.x, point.y, point.z, .067f, .83f * strength * fade);
                }
            }
            float arrival = WorkshopGlow.decay(clock, 8);
            if (arrival > 0) painter.spark(axle.x * .55, axle.y * .55, axle.z * .55, .08f, .65f * arrival * strength);
        }
        // A single pulse per arrival follows the actual outlet, including elbows.
        for (float age = clock; age < (pipe.size() - 1) * EDGE; age += PERIOD) {
            float progress = age / EDGE;
            int index = (int) progress;
            var from = pipe.get(index);
            var to = pipe.get(index + 1);
            float t = progress - index;
            double x = from.x + (to.x - from.x) * t;
            double y = from.y + (to.y - from.y) * t;
            double z = from.z + (to.z - from.z) * t;
            float opacity = .85f * visibility(camera.distanceToSqr(x, y, z));
            if (opacity <= 0) continue;
            if (index >= duct.size()) {
                painter.spark(x, y, z, .075f, opacity * Math.min(1, pipe.size() - 1 - progress));
            } else {
                var side = sides.get(index);
                var next = sides.get(index + 1);
                double dx = side.x + (next.x - side.x) * t;
                double dz = side.z + (next.z - side.z) * t;
                painter.spark(x + dx, y, z + dz, .068f, opacity);
                painter.spark(x - dx, y, z - dz, .068f, opacity);
            }
        }
    }

    private Vec3 sample(Branch path, double age, Quaternionf rotation) {
        var branch = path.points();
        Vec3 point;
        if (age < INTAKE) {
            double remaining = 1 - age / INTAKE;
            var tip = branch.getFirst();
            var side = path.intakeSide();
            double depth = .75 * remaining * remaining;
            double drift = .32 * Math.sin(Math.PI * remaining);
            point = new Vec3(tip.x + axle.x * depth + side.x * drift,
                    tip.y + axle.y * depth + side.y * drift,
                    tip.z + axle.z * depth + side.z * drift);
        } else {
            double progress = (age - INTAKE) / EDGE;
            int index = Math.min(branch.size() - 2, (int) progress);
            point = branch.get(index).lerp(branch.get(index + 1), progress - index);
        }
        return new Vec3(point.toVector3f().rotate(rotation));
    }

    private Vec3 pipeSide(int index) {
        var prev = pipe.get(Math.max(0,index-1));
        var next = pipe.get(index+1);
        boolean alongZ = prev.z != next.z;
        boolean bend = alongZ && (prev.x != next.x || prev.y != next.y);
        return new Vec3(alongZ ? .18 : 0, 0, !alongZ || bend ? .18 : 0);
    }

    static final class Mist {
        private final FxCanvas canvas;

        Mist(PoseStack pose, MultiBufferSource buffers, float yaw, double distanceSq) {
            canvas = new FxCanvas(pose, buffers, PyrionEffects.WORKSHOP, yaw, distanceSq);
        }

        void spark(double x, double y, double z, float size, float opacity) {
            if (opacity < .01f) return;
            canvas.light(PyrionEffects.STAR, x, y, z, size * 2.1f, 0xffefbe, opacity);
            if (canvas.stride() < 4) {
                canvas.light(PyrionEffects.GLOW, x, y, z, size * 5.8f, 0xff853b, opacity * .72f);
            }
        }
    }
}

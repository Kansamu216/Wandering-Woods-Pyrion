package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.LivingEntity;

/** A full revolution of an axis-aligned box sweeps an annular cylinder. */
final class SailSweep {
    private record Band(double low, double high, double inner, double outer) {
        boolean overlaps(Band b) {
            return low < b.high && high > b.low && inner < b.outer && outer > b.inner;
        }
    }
    private record Cell(BlockPos pos, List<Band> bands) {}
    private final List<Cell> cells = new ArrayList<>();
    private final List<AABB> pieces = new ArrayList<>();
    private final AABB bounds;
    private final Direction.Axis axis;
    private final BlockPos hub;

    private static double nearest(double low, double high) {
        return Math.max(0, Math.max(low, -high));
    }

    private Band band(AABB bounds) {
        var u = axis == Direction.Axis.X ? Direction.Axis.Y : Direction.Axis.X;
        var v = axis == Direction.Axis.Z ? Direction.Axis.Y : Direction.Axis.Z;
        double x = nearest(bounds.min(u), bounds.max(u));
        double y = nearest(bounds.min(v), bounds.max(v));
        double farX = Math.max(-bounds.min(u), bounds.max(u));
        double farY = Math.max(-bounds.min(v), bounds.max(v));
        return new Band(bounds.min(axis), bounds.max(axis), x*x + y*y, farX*farX + farY*farY);
    }

    private BlockPos offset(int depth, int u, int v) {
        return switch (axis) {
            case X -> new BlockPos(depth, u, v);
            case Y -> new BlockPos(u, depth, v);
            case Z -> new BlockPos(u, v, depth);
        };
    }

    SailSweep(BlockPos hub, Direction.Axis axis, SailAssembly assembly) {
        this.axis = axis;
        this.hub = hub;
        var layers = new LinkedHashMap<Integer, List<Band>>();
        assembly.parts().forEach((pos, state) -> {
            var bands = layers.computeIfAbsent(pos.get(axis), key -> new ArrayList<>());
            var shape = state.is(Pyrion.CANVAS.get()) ? SailCloth.shape(state) : SailLink.shape(state);
            for (var part : shape.toAabbs()) {
                addPiece(bands, part.move(pos).move(-.5, -.5, -.5));
            }
        });
        layers.forEach((depth,bands) -> {
            var rings = bands.stream().distinct().toList();
            int radius = (int)Math.ceil(Math.sqrt(rings.stream().mapToDouble(Band::outer).max().orElseThrow()) + .5);
            for (int u = -radius; u <= radius; u++) {
                for (int v = -radius; v <= radius; v++) {
                    var pos = offset(depth,u,v);
                    var cube = band(new AABB(pos).move(-.5,-.5,-.5));
                    var hits = rings.stream().filter(cube::overlaps).toList();
                    if (!hits.isEmpty()) cells.add(new Cell(hub.offset(pos), hits));
                }
            }
        });
        AABB region = new AABB(hub);
        for (var cell : cells) region = region.minmax(new AABB(cell.pos()));
        bounds = region;
    }

    private void addPiece(List<Band> bands, AABB piece) {
        pieces.add(piece);
        bands.add(band(piece));
    }

    // Rotate the frame in the two coordinates perpendicular to its axle. Test both
    // world axes and both rotated axes so empty corners never push an entity.
    boolean touches(AABB local, double radians) {
        var u = axis == Direction.Axis.X ? Direction.Axis.Y : Direction.Axis.X;
        var v = axis == Direction.Axis.Z ? Direction.Axis.Y : Direction.Axis.Z;
        double c = Math.cos(radians), s = Math.sin(radians);
        double ac = Math.abs(c), as = Math.abs(s);
        double x = (local.min(u) + local.max(u)) * .5;
        double y = (local.min(v) + local.max(v)) * .5;
        double w = local.max(u) - x, h = local.max(v) - y;
        for (var piece : pieces) {
            if (piece.max(axis) <= local.min(axis) || piece.min(axis) >= local.max(axis)) continue;
            double a = (piece.min(u) + piece.max(u)) * .5;
            double b = (piece.min(v) + piece.max(v)) * .5;
            double r = piece.max(u) - a, t = piece.max(v) - b;
            if (Math.abs(x - a*c + b*s) < w + r*ac + t*as
                    && Math.abs(y - a*s - b*c) < h + r*as + t*ac
                    && Math.abs(x*c + y*s - a) < r + w*ac + h*as
                    && Math.abs(y*c - x*s - b) < t + w*as + h*ac) return true;
        }
        return false;
    }

    void push(Level level, Direction front, float angle, float step) {
        var center = Vec3.atCenterOf(hub);
        var normal = Vec3.atLowerCornerOf(front.getNormal());
        int sign = front.getAxisDirection().getStep() * (axis == Direction.Axis.Y ? -1 : 1);
        for (var entity : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (!entity.isAlive() || entity.isSpectator() || entity.noPhysics || entity.isPassenger()
                    || !entity.isPushable()) continue;
            var box = entity.getBoundingBox().move(-center.x, -center.y, -center.z);
            // Sample the arc in substeps smaller than the fabric thickness at the tip.
            int samples = Math.max(1, (int)Math.ceil(Math.abs(step) * 1.5));
            for (int i = 0; i <= samples; i++) {
                if (!touches(box, Math.toRadians(sign * (angle + step * i / samples)))) continue;
                var tangent = normal.cross(box.getCenter()).scale(Math.toRadians(step));
                double speed = Math.min(.16, tangent.length());
                var direction = tangent.normalize();
                double impulse = Math.min(speed, speed - entity.getDeltaMovement().dot(direction));
                if (impulse > .001) {
                    entity.push(direction.x * impulse, direction.y * impulse, direction.z * impulse);
                    entity.hurtMarked = true;
                }
                break;
            }
        }
    }

    BlockPos obstruction(Level level) {
        for (var cell : cells) {
            var pos = cell.pos();
            if (!level.isLoaded(pos)) return pos;
            var state = level.getBlockState(pos);
            if (state.isAir()) continue;
            var shape = state.getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            if (shape == net.minecraft.world.phys.shapes.Shapes.block()) return pos;
            for (var box : shape.toAabbs()) {
                var obstacle = band(box.move(pos.subtract(hub)).move(-.5,-.5,-.5));
                for (var ring : cell.bands()) if (ring.overlaps(obstacle)) return pos;
            }
        }
        return null;
    }
}

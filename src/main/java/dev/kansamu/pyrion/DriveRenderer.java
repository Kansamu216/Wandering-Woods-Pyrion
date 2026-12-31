package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/** Local X follows the axle. Eight bound timber spokes carry paired clay scoops. */
final class DriveRenderer<T extends BlockEntity & DriveRotor> implements BlockEntityRenderer<T> {
    private static final Direction.Axis[] SPINDLES = Direction.Axis.values();
    private static final org.joml.Quaternionf VERTICAL = Axis.ZP.rotationDegrees(90);
    private static final org.joml.Quaternionf NORTH_SOUTH = Axis.YN.rotationDegrees(90);
    private static final org.joml.Quaternionf REVERSE = Axis.YP.rotationDegrees(180);
    private static final ResourceLocation KEY = Pyrion.id("block/forge/ivory_slip");
    private static final ResourceLocation OAK = Pyrion.id("block/forge/wood");
    private static final ResourceLocation DARK = Pyrion.id("block/forge/bark");
    private static final ResourceLocation COPPER = Pyrion.id("block/forge/copper");
    private static final ResourceLocation GLAZE = Pyrion.id("block/forge/river");
    private static final ResourceLocation INDIGO = Pyrion.id("block/forge/indigo");
    private static final ResourceLocation REED = Pyrion.id("block/forge/reed");
    private static final ResourceLocation STEEL = Pyrion.id("block/forge/steel_edge");
    private static final ResourceLocation WAVE_BAND = Pyrion.id("block/forge/wave_band");
    private static final MachineAnimation.Part CAGE = model(RiverParts.CAGE);
    private static final MachineAnimation.Part SPINDLE = model(RiverParts.SPINDLE);
    private static final MachineAnimation.Part CRANK = model(RiverParts.CRANK);
    private static final MachineAnimation.Part GRIP = model(RiverParts.GRIP);
    private static final MachineAnimation.Part SHAFT = model(RiverParts.SHAFT);
    private static final MachineAnimation.Part HUB = model(RiverParts.HUB);
    private static final MachineAnimation.Part BUCKET = MachineAnimation.Part.boxes(parts -> {
        // Keep the generated scoop's face masks, replacing only its inlays and lip.
        for (var p : RiverParts.BUCKET) {
            var material = p.material();
            if (material.equals(WAVE_BAND)) continue;
            if (material.equals(KEY)) material = p.y() > 20 ? REED : COPPER;
            parts.box(material, p.x(), p.y(), p.z(), p.X(), p.Y(), p.Z(), p.faces());
        }
        for (int side = -1; side <= 1; side += 2) {
            float left = side < 0 ? -6.24f : 5.96f;
            float right = side < 0 ? -5.96f : 6.24f;
            parts.box(INDIGO, left, 16, -4.92f, right, 17.2f, 4.94f);
            parts.box(GLAZE, left, 19.95f, -4.92f, right, 21.06f, 4.94f);
            parts.box(COPPER, left, 17.2f, -4.95f, right, 19.95f, -3.64f);
            parts.box(STEEL, left, 18.95f, -3.64f, right, 19.95f, -1.45f);
        }
    });
    // Hub and buckets form a single rigid mesh in the Flywheel cache.
    private static final MachineAnimation.Part WHEEL = wheel(HUB, BUCKET);
    // Keep eight separate scoops and the original rim diameter at all distances.
    private static final MachineAnimation.Part RIM = wheel(HUB, MachineAnimation.Part.boxes(parts -> {
        parts.box(OAK, -1.5f, 3.8f, -1.4f, 1.5f, 15, 1.4f);
        parts.box(GLAZE, -4, 15, -5, 4, 17, 5);
        parts.box(OAK, -4, 17, -5, 4, 22, -3.5f);
        parts.box(OAK, -4, 22, -5, 4, 23, -3.5f);
        for (int side : new int[]{-6, 4}) {
            parts.box(DARK, side, 14, -5.79f, side + 2, 16, 5.79f);
            parts.box(GLAZE, side, 16, -5, side + 2, 22, 5);
        }
    }));
    private static final MachineAnimation.Part DISTANT = wheel(
            MachineAnimation.Part.boxes(parts -> parts.box(DARK, -5, -4, -4, 5, 4, 4)),
            MachineAnimation.Part.boxes(parts -> {
                parts.box(OAK, -1.5f, 4, -1.4f, 1.5f, 15, 1.4f);
                parts.box(GLAZE, -6, 15, -5, 6, 22, 5);
                parts.box(OAK, -4, 22, -5, 4, 23, -3.5f);
            }));

    private static MachineAnimation.Part wheel(MachineAnimation.Part hub, MachineAnimation.Part bucket) {
        return (pose, vertices, light, overlay) -> {
            hub.draw(pose, vertices, light, overlay);
            for (int i = 0; i < 8; i++) {
                pose.pushPose();
                pose.mulPose(Axis.XP.rotationDegrees(i * 45));
                bucket.draw(pose, vertices, light, overlay);
                pose.popPose();
            }
        };
    }
    private static final MachineAnimation.Part BEARING = MachineAnimation.Part.boxes(parts -> {
        parts.box(DARK, -3.2f, -3.4f, 2.6f, 3.2f, 3.4f, 5);
        parts.box(COPPER, -2.5f, -2.5f, 5, 2.5f, 2.5f, 6);
    });
    private static final MachineAnimation.Part STUB = MachineAnimation.Part.boxes(parts -> {
        parts.box(OAK, -1.7f, -1.7f, 6, 1.7f, 1.7f, 8);
        parts.box(KEY, -.55f, 1.7f, 6.08f, .55f, 1.96f, 7.1f);
    });

    private static MachineAnimation.Part model(RiverParts.Piece[] pieces) {
        return MachineAnimation.Part.boxes(parts -> {
            for (var p : pieces) parts.box(p.material(), p.x(), p.y(), p.z(), p.X(), p.Y(), p.Z(), p.faces());
        });
    }

    // Keep the moving silhouette visible beyond the default four-chunk cutoff.
    @Override public int getViewDistance() { return 128; }

    @Override public AABB getRenderBoundingBox(T unit) {
        return new AABB(unit.getBlockPos()).inflate(1);
    }

    private static boolean attached(BlockEntity unit, Direction side) {
        var level = unit.getLevel();
        var pos = unit.getBlockPos().relative(side);
        if (!level.isLoaded(pos)) return false;
        return MechanicalDrive.aligned(level, pos, side.getAxis())
                || MechanicalDrive.owner(level, pos, side) != null;
    }

    @Override public void render(T unit, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        animate(unit, partial, pose, new NativeDrive(buffers, light, overlay));
    }

    static <T extends BlockEntity & DriveRotor> void animate(T unit, float partial, PoseStack pose, MachineAnimation.Output output) {
        var state = unit.getBlockState();
        var kind = ((DriveBlock) state.getBlock()).kind;
        Direction facing = state.getValue(DriveBlock.FACING);
        pose.pushPose();
        pose.translate(.5, .5, .5);
        var axis = DriveBlock.axis(state);
        float angle = unit.angle(partial);
        if (kind == DriveBlock.Kind.GEARBOX) {
            // The cage is symmetric. Rotate each spindle in its own positive world axis.
            // Rotating the whole rig first would reverse the X spindle on a Z-facing box.
            pose.scale(1f / 16, 1f / 16, 1f / 16);
            output.part(CAGE, pose);
            var spin = Axis.XP.rotationDegrees(angle);
            for (var spindle : SPINDLES) {
                pose.pushPose();
                if (spindle == Direction.Axis.Y) pose.mulPose(VERTICAL);
                if (spindle == Direction.Axis.Z) pose.mulPose(NORTH_SOUTH);
                pose.mulPose(spin);
                output.part(SPINDLE, pose);
                pose.popPose();
            }
            pose.popPose();
            return;
        }
        if (axis == Direction.Axis.Y) pose.mulPose(VERTICAL);
        if (axis == Direction.Axis.Z) pose.mulPose(NORTH_SOUTH);
        if (kind == DriveBlock.Kind.SHAFT && axis.isHorizontal()) {
            // A transverse machine socket uses a fixed bearing around the rotating shaft.
            var across = facing.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.WEST;
            var level = unit.getLevel();
            for (int side = -1; side <= 1; side += 2) {
                Direction toMachine = side == 1 ? across : across.getOpposite();
                var target = unit.getBlockPos().relative(toMachine);
                if (MechanicalDrive.owner(level, target, toMachine) == null) continue;
                pose.pushPose();
                pose.scale(1f/16, 1f/16, 1f/16);
                if (side < 0) pose.mulPose(REVERSE);
                output.part(BEARING, pose);
                // Local Z now points into the machine. Use the same signed angle as its input wheel.
                float takeoff = WorkshopMotion.localInputAngle(toMachine.getOpposite(), angle);
                pose.mulPose(Axis.ZP.rotationDegrees(takeoff));
                output.part(STUB, pose);
                pose.popPose();
            }
        }
        pose.mulPose(Axis.XP.rotationDegrees(angle));
        pose.scale(1f/16, 1f/16, 1f/16);
        switch (kind) {
            case CRANK -> {
                Direction handle = WorkshopMotion.handleDirection(facing, attached(unit, facing), attached(unit, facing.getOpposite()));
                int sign = handle.getAxisDirection().getStep();
                if (sign < 0) pose.mulPose(REVERSE);
                output.part(CRANK, pose);
                // A loose sleeve stays level in the operator's hand as its pin orbits the axle.
                pose.translate(0, 5, 0);
                pose.mulPose(Axis.XP.rotationDegrees(-sign * angle));
                pose.translate(0, -5, 0);
                output.part(GRIP, pose);
            }
            case SHAFT -> output.part(SHAFT, pose);
            case WHEEL -> {
                int detail = output.detail(unit);
                output.part(detail == 2 ? DISTANT : detail == 1 ? RIM : WHEEL, pose);
            }
        }
        pose.popPose();
    }
}

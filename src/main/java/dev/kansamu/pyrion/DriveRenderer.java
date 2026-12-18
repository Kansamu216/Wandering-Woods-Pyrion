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
    private static final ResourceLocation KEY = Pyrion.id("block/forge/ivory_slip");
    private static final ResourceLocation OAK = Pyrion.id("block/forge/wood");
    private static final ResourceLocation DARK = Pyrion.id("block/forge/bark");
    private static final ResourceLocation COPPER = Pyrion.id("block/forge/copper");
    private static final MachineAnimation.Part CAGE = model(RiverParts.CAGE);
    private static final MachineAnimation.Part SPINDLE = model(RiverParts.SPINDLE);
    private static final MachineAnimation.Part CRANK = model(RiverParts.CRANK);
    private static final MachineAnimation.Part GRIP = model(RiverParts.GRIP);
    private static final MachineAnimation.Part SHAFT = model(RiverParts.SHAFT);
    private static final MachineAnimation.Part HUB = model(RiverParts.HUB);
    private static final MachineAnimation.Part BUCKET = model(RiverParts.BUCKET);
    // Hub and buckets form a single rigid mesh in the Flywheel cache.
    private static final MachineAnimation.Part WHEEL = (pose, vertices, light, overlay) -> {
        HUB.draw(pose, vertices, light, overlay);
        for (int i = 0; i < 8; i++) {
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(i * 45));
            BUCKET.draw(pose, vertices, light, overlay);
            pose.popPose();
        }
    };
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
        animate(unit, partial, pose, new MachineAnimation.Direct(buffers, light, overlay));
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
            for (var spindle : Direction.Axis.values()) {
                pose.pushPose();
                if (spindle == Direction.Axis.Y) pose.mulPose(Axis.ZP.rotationDegrees(90));
                if (spindle == Direction.Axis.Z) pose.mulPose(Axis.YN.rotationDegrees(90));
                pose.mulPose(Axis.XP.rotationDegrees(angle));
                output.part(SPINDLE, pose);
                pose.popPose();
            }
            pose.popPose();
            return;
        }
        if (axis == Direction.Axis.Y) pose.mulPose(Axis.ZP.rotationDegrees(90));
        if (axis == Direction.Axis.Z) pose.mulPose(Axis.YN.rotationDegrees(90));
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
                if (side < 0) pose.mulPose(Axis.YP.rotationDegrees(180));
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
                if (sign < 0) pose.mulPose(Axis.YP.rotationDegrees(180));
                output.part(CRANK, pose);
                // A loose sleeve stays level in the operator's hand as its pin orbits the axle.
                pose.translate(0, 5, 0);
                pose.mulPose(Axis.XP.rotationDegrees(-sign * angle));
                pose.translate(0, -5, 0);
                output.part(GRIP, pose);
            }
            case SHAFT -> output.part(SHAFT, pose);
            case WHEEL -> output.part(WHEEL, pose);
        }
        pose.popPose();
    }
}

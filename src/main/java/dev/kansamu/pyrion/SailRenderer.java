package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;

final class SailRenderer implements BlockEntityRenderer<SailRotor> {
    private final java.util.Map<SailRotor, SailFlow> flows = new java.util.WeakHashMap<>();

    @Override public AABB getRenderBoundingBox(SailRotor unit) {
        var pos = unit.getBlockPos();
        if (unit.assembly == null) return new AABB(pos).inflate(1, 0, 1).expandTowards(0, 2, 0);
        int minX = -14, minY = -14, minZ = -14;
        int maxX = 14, maxY = 14, maxZ = 14;
        for (var offset : unit.mistPath) {
            minX = Math.min(minX, offset.getX());
            minY = Math.min(minY, offset.getY());
            minZ = Math.min(minZ, offset.getZ());
            maxX = Math.max(maxX, offset.getX());
            maxY = Math.max(maxY, offset.getY());
            maxZ = Math.max(maxZ, offset.getZ());
        }
        return new AABB(pos.getX() + minX, pos.getY() + minY, pos.getZ() + minZ,
                pos.getX() + maxX + 1, pos.getY() + maxY + 1, pos.getZ() + maxZ + 1);
    }

    @Override public void render(SailRotor unit, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (unit.getBlockState().is(Pyrion.STILL.get())) {
            CondenserRenderer.render(unit, partial, pose, buffers, light, overlay);
            return;
        }
        if (unit.assembly == null) return;
        if (!RenderBackend.active(unit.getLevel())) {
            animate(unit, partial, pose, new MachineAnimation.Direct(buffers, light, overlay));
        }
        if (!RenderPolicy.skipDecorativePass() && unit.collecting && !unit.mistPath.isEmpty() && unit.getLevel() != null) {
            int preview = WorkshopRenderer.previewTime(unit);
            var camera = preview >= 0 ? net.minecraft.world.phys.Vec3.ZERO : Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                    .subtract(SableBridge.worldPoint(unit.getLevel(), unit.getBlockPos().getCenter()));
            // A long duct can pass close to the camera even when its hub is distant.
            double distance = camera.lengthSqr();
            for (var offset : unit.mistPath) {
                if (SailFlow.visibility(distance) > 0) break;
                distance = camera.distanceToSqr(offset.getX(), offset.getY(), offset.getZ());
            }
            if (SailFlow.visibility(distance) == 0) return;
            var axis = unit.getBlockState().getValue(SailHub.FRONT);
            var flow = flows.get(unit);
            if (flow == null || !flow.matches(unit, axis)) {
                flow = new SailFlow(unit, axis);
                flows.put(unit, flow);
            }
            pose.pushPose();
            pose.translate(.5, .5, .5);
            long time = preview >= 0 ? preview : unit.getLevel().getGameTime();
            flow.render(unit, partial, pose, buffers, camera, time);
            pose.popPose();
        }
    }

    static void animate(SailRotor unit, float partial, PoseStack pose, MachineAnimation.Output output) {
        if (unit.getBlockState().is(Pyrion.STILL.get())) {
            CondenserRenderer.animate(unit, partial, pose, output);
            return;
        }
        if (unit.assembly == null) return;
        var axis = unit.getBlockState().getValue(SailHub.FRONT);
        pose.pushPose();
        pose.translate(.5, .5, .5);
        pose.mulPose(new Quaternionf().rotationAxis((float)Math.toRadians(unit.angle + partial * unit.step),
                axis.getStepX(), axis.getStepY(), axis.getStepZ()));
        pose.translate(-.5, -.5, -.5);
        // One rigid rotor. Translation leaves the shared normal transform unchanged.
        // Always start from the parent, so traversal order cannot accumulate rounding error.
        var rotor = pose.last().pose();
        pose.pushPose();
        var part = pose.last().pose();
        unit.assembly.parts().forEach((offset, state) -> {
            rotor.translate(offset.getX(), offset.getY(), offset.getZ(), part);
            output.block(state, pose);
        });
        pose.popPose();
        pose.popPose();
    }
}

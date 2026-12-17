package dev.kansamu.pyrion;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/** Client only. The adjacent Create shaft owns the render clock and position offset. */
final class CreateCoupling {
    private CreateCoupling() {}

    static void registerVisual() {
        MachineVisual.registerType(CreateWheel.type.get(), DriveRenderer::animate, true);
    }

    static void registerRenderer(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CreateWheel.type.get(), context -> new DriveRenderer<>());
    }

    static float degrees(Level level, BlockPos shaft, Direction outward) {
        var port = shaft.relative(outward.getOpposite());
        if (CreateDrive.read(level, port, outward, 4) == null
                || !(level.getBlockEntity(shaft) instanceof KineticBlockEntity kinetic)) return Float.NaN;
        float radians = KineticBlockEntityRenderer.getAngleForBe(kinetic, shaft, outward.getAxis());
        return (float) Math.toDegrees(radians);
    }
}

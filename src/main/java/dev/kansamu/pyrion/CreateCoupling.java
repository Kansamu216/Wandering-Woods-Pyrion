package dev.kansamu.pyrion;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Client only. Use the actual source shaft for direction and the initial crank position. */
final class CreateCoupling {
    private CreateCoupling() {}

    static void registerVisual() {
        MachineVisual.registerType(CreateWheel.type.get(), DriveRenderer::animate, true);
    }

    static void registerRenderer(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CreateWheel.type.get(), context -> new DriveRenderer<>());
    }

    static float input(WorkshopMachine machine, BlockPos shaft, Direction outward, float partial) {
        var level = machine.getLevel();
        var port = shaft.relative(outward.getOpposite());
        var line = CreateDrive.read(level, port, outward, 4);
        if (line == null || !line.running()
                || !(level.getBlockEntity(shaft) instanceof KineticBlockEntity kinetic)) return machine.holdInput();
        float radians = KineticBlockEntityRenderer.getAngleForBe(kinetic, shaft, outward.getAxis());
        float seed = WorkshopMotion.localInputAngle(outward, (float) Math.toDegrees(radians));
        float rpm = WorkshopMotion.localInputAngle(outward, kinetic.getSpeed());
        return machine.trackExternal(RotorClock.time(level, partial), seed, rpm);
    }
}

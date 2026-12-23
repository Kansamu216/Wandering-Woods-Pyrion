package dev.kansamu.pyrion;

import java.util.function.Predicate;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** No Flywheel types in this class or in the native renderers. */
final class RenderBackend {
    // RenderLab can compare the legacy renderer and the instanced workpiece in one session.
    static volatile boolean instanceBillets=true;
    private static Predicate<Level> accelerated = level -> false;

    static void register() {
        if (Boolean.getBoolean("pyrion.disableVisuals")) return;
        if (ModList.get().isLoaded("flywheel")) accelerated = FlywheelBinding.install();
    }

    static boolean active(Level level) {
        return level != null && accelerated.test(level);
    }

    static boolean golemActive(Level level) {
        return RenderPolicy.current().instanceGolem() && active(level);
    }

    // Isolate linkage. Ask per level because the backend may change on a shader reload.
    private static final class FlywheelBinding {
        static Predicate<Level> install() {
            MachineVisual.register();
            BossVisual.register(WoodlandFauna.STAG.get(), StagEffects::emitRoots);
            BossVisual.register(WoodlandFauna.GOLEM.get(), (mob, partial, pose, out) -> {
                if (RenderPolicy.current().instanceGolem()) ForgeRig.pose(mob, partial, pose, out);
            });
            return dev.engine_room.flywheel.api.visualization.VisualizationManager::supportsVisualization;
        }
    }
}

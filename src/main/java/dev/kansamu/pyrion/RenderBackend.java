/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  dev.engine_room.flywheel.api.visualization.VisualizationManager
 *  net.minecraft.world.level.Level
 *  net.neoforged.fml.ModList
 */
package dev.kansamu.pyrion;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.kansamu.pyrion.BossVisual;
import dev.kansamu.pyrion.ForgeRig;
import dev.kansamu.pyrion.MachineVisual;
import dev.kansamu.pyrion.StagEffects;
import dev.kansamu.pyrion.WoodlandFauna;
import java.util.function.Predicate;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

final class RenderBackend {
    private static Predicate<Level> accelerated = level -> false;

    RenderBackend() {
    }

    static void register() {
        if (ModList.get().isLoaded("flywheel")) {
            accelerated = FlywheelBinding.install();
        }
    }

    static boolean active(Level level) {
        return level != null && accelerated.test(level);
    }

    private static final class FlywheelBinding {
        private FlywheelBinding() {
        }

        static Predicate<Level> install() {
            MachineVisual.register();
            BossVisual.register(WoodlandFauna.STAG.get(), StagEffects::emitRoots);
            BossVisual.register(WoodlandFauna.GOLEM.get(), ForgeRig::pose);
            return VisualizationManager::supportsVisualization;
        }
    }
}


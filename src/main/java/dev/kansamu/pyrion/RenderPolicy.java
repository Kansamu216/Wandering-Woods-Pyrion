package dev.kansamu.pyrion;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import dev.kansamu.fx.Quality;

/** Only the render thread probes GL/Iris. Flywheel workers read an immutable snapshot. */
record RenderPolicy(Quality quality, Vec3 eye, long millis, boolean shaderPack, boolean instanceGolem) {
    private static volatile RenderPolicy frame = new RenderPolicy(Quality.ULTRA, Vec3.ZERO, 0, false, true);
    private static final Iris IRIS = Iris.find();
    private static Boolean limited;

    static RenderPolicy current() { return frame; }

    static void beginFrame() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !RenderConfig.SPEC.isLoaded()) return;
        if (limited == null) {
            String gpu = String.valueOf(GL11.glGetString(GL11.GL_RENDERER)).toLowerCase(Locale.ROOT);
            limited = !GL.getCapabilities().OpenGL43 || gpu.contains("llvmpipe") || gpu.contains("swiftshader")
                    || gpu.contains("intel") && !gpu.contains("arc")
                    || gpu.contains("radeon graphics") || gpu.contains("vega 8");
        }
        Quality selected = RenderConfig.QUALITY.get();
        boolean pack = IRIS.query(IRIS.active);
        if (selected == Quality.AUTO) {
            selected = limited ? Quality.LOW : pack ? Quality.BALANCED : Quality.HIGH;
        }
        if (selected != frame.quality) LogUtils.getLogger().info("Pyrion render quality {}", selected);
        // A lone golem has many unique meshes. One atlas batch was faster under Iris in RenderLab.
        boolean instanceGolem = switch (RenderConfig.GOLEM.get()) {
            case AUTO -> !pack;
            case INSTANCED -> true;
            case BATCHED -> false;
        };
        frame = new RenderPolicy(selected, mc.gameRenderer.getMainCamera().getPosition(),
                System.nanoTime() / 1_000_000, pack, instanceGolem);
    }

    static boolean useFieldShader() {
        return frame.quality != Quality.LOW && !frame.shaderPack && !IRIS.query(IRIS.shadow);
    }

    static boolean skipDecorativePass() {
        return frame.quality != Quality.ULTRA && shadowPass();
    }

    static boolean shadowPass() { return IRIS.query(IRIS.shadow); }

    double distanceSq(BlockEntity unit) {
        var pos = unit.getBlockPos();
        return eye.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
    }

    int directDetail(BlockEntity unit) {
        if (quality == Quality.ULTRA || unit.getLevel() != Minecraft.getInstance().level || unit.getLevel() == null) return 0;
        var center = SableBridge.worldPoint(unit.getLevel(), unit.getBlockPos().getCenter());
        return Math.max(skipDecorativePass() ? 1 : 0, quality.detail(eye.distanceToSqr(center), 0));
    }

    // Optional public API only. Missing Iris must never disable normal rendering.
    private record Iris(Object api, Method active, Method shadow) {
        private static boolean failed;

        static Iris find() {
            try {
                var type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                return new Iris(type.getMethod("getInstance").invoke(null),
                        type.getMethod("isShaderPackInUse"), type.getMethod("isRenderingShadowPass"));
            } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
                return new Iris(null, null, null);
            }
        }

        boolean query(Method method) {
            if (method == null || failed) return false;
            try {
                return Boolean.TRUE.equals(method.invoke(api));
            } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
                failed = true;
                LogUtils.getLogger().warn("Iris query unavailable, retaining normal passes", error);
                return false;
            }
        }
    }
}

/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.logging.LogUtils
 *  net.minecraft.client.Minecraft
 *  net.minecraft.core.BlockPos
 *  net.minecraft.world.level.block.entity.BlockEntity
 *  net.minecraft.world.phys.Vec3
 *  org.lwjgl.opengl.GL
 *  org.lwjgl.opengl.GL11
 */
package dev.kansamu.pyrion;

import com.mojang.logging.LogUtils;
import dev.kansamu.pyrion.RenderConfig;
import dev.kansamu.pyrion.SableBridge;
import java.lang.reflect.Method;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;

record RenderPolicy(RenderConfig.Quality quality, Vec3 eye, long millis) {
    private static volatile RenderPolicy frame = new RenderPolicy(RenderConfig.Quality.ULTRA, Vec3.ZERO, 0L);
    private static final Iris IRIS = Iris.find();
    private static Boolean limited;

    static RenderPolicy current() {
        return frame;
    }

    static void beginFrame() {
        RenderConfig.Quality selected;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !RenderConfig.SPEC.isLoaded()) {
            return;
        }
        if (limited == null) {
            String gpu = String.valueOf(GL11.glGetString((int)7937)).toLowerCase(Locale.ROOT);
            limited = !GL.getCapabilities().OpenGL43 || gpu.contains("llvmpipe") || gpu.contains("swiftshader") || gpu.contains("intel") && !gpu.contains("arc") || gpu.contains("radeon graphics") || gpu.contains("vega 8");
        }
        if ((selected = (RenderConfig.Quality)((Object)RenderConfig.QUALITY.get())) == RenderConfig.Quality.AUTO) {
            RenderConfig.Quality quality = limited != false ? RenderConfig.Quality.LOW : (selected = IRIS.query(RenderPolicy.IRIS.active) ? RenderConfig.Quality.BALANCED : RenderConfig.Quality.HIGH);
        }
        if (selected != RenderPolicy.frame.quality) {
            LogUtils.getLogger().info("Pyrion render quality {}", (Object)selected);
        }
        frame = new RenderPolicy(selected, mc.gameRenderer.getMainCamera().getPosition(), System.nanoTime() / 1000000L);
    }

    static boolean skipDecorativePass() {
        return RenderPolicy.frame.quality != RenderConfig.Quality.ULTRA && IRIS.query(RenderPolicy.IRIS.shadow);
    }

    double distanceSq(BlockEntity unit) {
        BlockPos pos = unit.getBlockPos();
        return this.eye.distanceToSqr((double)pos.getX() + 0.5, (double)pos.getY() + 0.5, (double)pos.getZ() + 0.5);
    }

    int directDetail(BlockEntity unit) {
        if (this.quality == RenderConfig.Quality.ULTRA || unit.getLevel() != Minecraft.getInstance().level || unit.getLevel() == null) {
            return 0;
        }
        Vec3 center = SableBridge.worldPoint(unit.getLevel(), unit.getBlockPos().getCenter());
        return Math.max(RenderPolicy.skipDecorativePass() ? 1 : 0, this.quality.detail(this.eye.distanceToSqr(center), 0));
    }

    private record Iris(Object api, Method active, Method shadow) {
        private static boolean failed;

        static Iris find() {
            try {
                Class<?> type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                return new Iris(type.getMethod("getInstance", new Class[0]).invoke(null, new Object[0]), type.getMethod("isShaderPackInUse", new Class[0]), type.getMethod("isRenderingShadowPass", new Class[0]));
            }
            catch (LinkageError | ReflectiveOperationException | RuntimeException ignored) {
                return new Iris(null, null, null);
            }
        }

        boolean query(Method method) {
            if (method == null || failed) {
                return false;
            }
            try {
                return Boolean.TRUE.equals(method.invoke(this.api, new Object[0]));
            }
            catch (LinkageError | ReflectiveOperationException | RuntimeException error) {
                failed = true;
                LogUtils.getLogger().warn("Iris query unavailable, retaining normal passes", error);
                return false;
            }
        }
    }
}


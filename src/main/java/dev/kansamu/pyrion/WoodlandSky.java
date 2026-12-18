package dev.kansamu.pyrion;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Fade through the entrance shafts. Past the canopy the clear colour is the cave horizon. */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class WoodlandSky extends DimensionSpecialEffects.OverworldEffects {
    @Override
    public void adjustLightmapColors(ClientLevel level, float partialTick, float skyDarken, float flicker,
                                     float skyLight, int block, int sky, Vector3f colors) {
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        if (block >= 12 || sky >= 9 || !camera.isInitialized()) return;
        float shade = depth(camera) * (1 - block / 12f) * (1 - sky / 9f);
        if (camera.getFluidInCamera() == FogType.WATER && camera.getEntity() instanceof LivingEntity living
                && !living.hasEffect(MobEffects.BLINDNESS) && !living.hasEffect(MobEffects.DARKNESS)) {
            var pos = camera.getPosition();
            if (RegionMap.at(pos.x, pos.z) == RegionMap.Region.LOSSA) {
                float shelf = (float) WoodlandAtlas.fade(pos.y, -25, 38);
                float reflected = (1 - block / 12f) * (1 - sky / 9f) * (.35F + .65F * shelf);
                colors.add(.105f * reflected, .14f * reflected, .16f * reflected);
            }
        }
        colors.add(.096f * shade, .137f * shade, .15f * shade);
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f view, Camera camera,
                             Matrix4f projection, boolean foggy, Runnable setupFog) {
        return camera.getPosition().y < 44;
    }

    @Override
    public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack pose,
                                double x, double y, double z, Matrix4f view, Matrix4f projection) {
        return y < 44;
    }

    private static float depth(Camera camera) {
        var entity = camera.getEntity();
        if (entity == null || entity.level().dimension() != GroveTravel.WOODS
                || camera.getFluidInCamera() != FogType.NONE) return 0;
        if (entity instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS)
                || living.hasEffect(MobEffects.DARKNESS))) return 0;
        return 1 - (float) WoodlandAtlas.fade(camera.getPosition().y, 26, 54);
    }

    @SubscribeEvent
    public static void horizon(ViewportEvent.ComputeFogColor event) {
        Camera camera = event.getCamera();
        if (camera.getFluidInCamera() == FogType.WATER && camera.getEntity() instanceof LivingEntity living
                && living.level().dimension() == GroveTravel.WOODS && !living.hasEffect(MobEffects.BLINDNESS)
                && !living.hasEffect(MobEffects.DARKNESS) && !living.hasEffect(MobEffects.NIGHT_VISION)) {
            var pos = camera.getPosition();
            if (RegionMap.at(pos.x, pos.z) == RegionMap.Region.LOSSA) {
                float abyss = 1 - (float) WoodlandAtlas.fade(pos.y, -22, 26);
                event.setRed(event.getRed() * (1 - .48f * abyss));
                event.setGreen(event.getGreen() * (1 - .56f * abyss));
                event.setBlue(event.getBlue() * (1 - .33f * abyss));
            }
        }
        float weight = depth(camera);
        if (weight == 0) return;
        float river = 1 - (float) WoodlandAtlas.fade(camera.getPosition().y, -75, -38);
        float light = camera.getEntity() instanceof LivingEntity living && living.hasEffect(MobEffects.NIGHT_VISION)
                ? 1.65F : 1.34F;
        event.setRed(Mth.lerp(weight, event.getRed(), .052F * light));
        event.setGreen(Mth.lerp(weight, event.getGreen(), (.105F + .038F * river) * light));
        event.setBlue(Mth.lerp(weight, event.getBlue(), (.117F + .048F * river) * light));
    }

    @SubscribeEvent
    public static void mist(ViewportEvent.RenderFog event) {
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN) return;
        float weight = depth(event.getCamera());
        if (weight == 0) return;
        float far = Math.min(104, event.getFarPlaneDistance() * .88F);
        float near = Math.min(event.getNearPlaneDistance(), .26F * far);
        event.setNearPlaneDistance(Mth.lerp(weight, event.getNearPlaneDistance(), near));
        event.setFarPlaneDistance(Mth.lerp(weight, event.getFarPlaneDistance(), far));
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true);
    }
}

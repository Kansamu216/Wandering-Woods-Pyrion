package dev.kansamu.pyrion.forge.client;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/** Loader-local particle registry matching the active particle JSON assets. */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PyrionForgeParticleRegistries {
    public static SimpleParticleType CONDENSATE;
    public static SimpleParticleType PIPE_GLINT;
    public static SimpleParticleType FORGE_SPARK;
    public static SimpleParticleType BLADE_WAVE;
    public static SimpleParticleType VEIL_MOTH;
    public static SimpleParticleType FRUIT_ASCENT;
    public static SimpleParticleType RISING_FRUIT;
    public static SimpleParticleType DRIFT_SEED;
    public static SimpleParticleType GROVE_FIREFLY;
    public static SimpleParticleType CAP_SPORE;

    private PyrionForgeParticleRegistries() {
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        if (!event.getRegistryKey().equals(Registries.PARTICLE_TYPE)) {
            return;
        }
        CONDENSATE = new SimpleParticleType(false);
        PIPE_GLINT = new SimpleParticleType(false);
        FORGE_SPARK = new SimpleParticleType(false);
        BLADE_WAVE = new SimpleParticleType(false);
        VEIL_MOTH = new SimpleParticleType(false);
        FRUIT_ASCENT = new SimpleParticleType(false);
        RISING_FRUIT = new SimpleParticleType(false);
        DRIFT_SEED = new SimpleParticleType(false);
        GROVE_FIREFLY = new SimpleParticleType(false);
        CAP_SPORE = new SimpleParticleType(false);
        event.register(Registries.PARTICLE_TYPE, helper -> {
            helper.register(id("condensate"), CONDENSATE);
            helper.register(id("pipe_glint"), PIPE_GLINT);
            helper.register(id("forge_spark"), FORGE_SPARK);
            helper.register(id("blade_wave"), BLADE_WAVE);
            helper.register(id("veil_moth"), VEIL_MOTH);
            helper.register(id("fruit_ascent"), FRUIT_ASCENT);
            helper.register(id("rising_fruit"), RISING_FRUIT);
            helper.register(id("drift_seed"), DRIFT_SEED);
            helper.register(id("grove_firefly"), GROVE_FIREFLY);
            helper.register(id("cap_spore"), CAP_SPORE);
        });
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(PyrionIds.MOD_ID, path);
    }
}

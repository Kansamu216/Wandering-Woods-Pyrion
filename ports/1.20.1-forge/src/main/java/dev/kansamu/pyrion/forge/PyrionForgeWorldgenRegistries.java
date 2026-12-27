package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.worldgen.ForgeWoodlandBiomeSource;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import com.mojang.serialization.Codec;

/** Forge 1.20.1 worldgen codec registrations. */
public final class PyrionForgeWorldgenRegistries {
    public static final DeferredRegister<Codec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, PyrionIds.MOD_ID);

    public static final RegistryObject<Codec<ForgeWoodlandBiomeSource>> WOODLAND =
            BIOME_SOURCES.register("woodland", () -> ForgeWoodlandBiomeSource.CODEC);

    private PyrionForgeWorldgenRegistries() {
    }
}

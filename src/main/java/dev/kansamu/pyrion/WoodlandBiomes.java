package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The first watershed runs across the southern approaches to the Highwood. */
final class WoodlandBiomes extends BiomeSource {
    private static final MapCodec<WoodlandBiomes> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Biome.CODEC.fieldOf("forest").forGetter(source -> source.forest),
            Biome.CODEC.fieldOf("bank").forGetter(source -> source.bank),
            Biome.CODEC.fieldOf("valley").forGetter(source -> source.valley)
    ).apply(instance, WoodlandBiomes::new));

    private final Holder<Biome> forest;
    private final Holder<Biome> bank;
    private final Holder<Biome> valley;

    private WoodlandBiomes(Holder<Biome> forest, Holder<Biome> bank, Holder<Biome> valley) {
        this.forest = forest;
        this.bank = bank;
        this.valley = valley;
    }

    static void register(IEventBus bus) {
        DeferredRegister<MapCodec<? extends BiomeSource>> types = DeferredRegister.create(Registries.BIOME_SOURCE, Pyrion.ID);
        types.register("woodland", () -> CODEC);
        types.register(bus);
        ForestRelief.register(bus);
    }

    @Override protected MapCodec<? extends BiomeSource> codec() { return CODEC; }

    @Override protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.of(forest, bank, valley);
    }

    @Override public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        int x = QuartPos.toBlock(quartX);
        int z = QuartPos.toBlock(quartZ);
        double rain = Climate.unquantizeCoord(sampler.sample(quartX, 0, quartZ).humidity());
        return switch (WoodlandAtlas.sample(x, z, rain).habitat()) {
            case HIGHWOOD -> forest;
            case BANK -> bank;
            case VALLEY -> valley;
        };
    }
}

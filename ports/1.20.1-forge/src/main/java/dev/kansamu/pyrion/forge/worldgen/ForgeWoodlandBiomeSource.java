package dev.kansamu.pyrion.forge.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.stream.Stream;

/**
 * Forge 1.20.1 fallback for the mainline woodland biome source.
 *
 * The source keeps the dimension data-driven and provides broad region changes
 * while the mainline custom climate and density codecs are being ported.
 */
public final class ForgeWoodlandBiomeSource extends BiomeSource {
    public static final Codec<ForgeWoodlandBiomeSource> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Biome.CODEC.fieldOf("forest").forGetter(source -> source.forest),
            Biome.CODEC.fieldOf("bank").forGetter(source -> source.bank),
            Biome.CODEC.fieldOf("valley").forGetter(source -> source.valley),
            Biome.CODEC.fieldOf("ridge").forGetter(source -> source.ridge),
            Biome.CODEC.fieldOf("outer").forGetter(source -> source.outer)
    ).apply(instance, ForgeWoodlandBiomeSource::new));

    private final Holder<Biome> forest;
    private final Holder<Biome> bank;
    private final Holder<Biome> valley;
    private final Holder<Biome> ridge;
    private final Holder<Biome> outer;

    private ForgeWoodlandBiomeSource(Holder<Biome> forest, Holder<Biome> bank,
                                     Holder<Biome> valley, Holder<Biome> ridge,
                                     Holder<Biome> outer) {
        this.forest = forest;
        this.bank = bank;
        this.valley = valley;
        this.ridge = ridge;
        this.outer = outer;
    }

    @Override
    protected Codec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.of(forest, bank, valley, ridge, outer);
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        int x = QuartPos.toBlock(quartX);
        int y = QuartPos.toBlock(quartY);
        int z = QuartPos.toBlock(quartZ);

        if (y < 32 && Math.floorMod(x + z, 5) == 0) {
            return valley;
        }
        if (Math.floorMod(x / 512 + z / 512, 7) == 3) {
            return bank;
        }
        if (Math.floorMod(x / 768 - z / 768, 9) == 4) {
            return ridge;
        }
        if (Math.abs(x) > 2200 || Math.abs(z) > 2200) {
            return outer;
        }
        return forest;
    }
}

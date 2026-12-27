package dev.kansamu.pyrion.forge.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.stream.Stream;

/**
 * A deterministic, low-cost regional biome source for the Forge 1.20.1 slice.
 *
 * The large-scale signal creates broad woodland, ridge and valley regions while
 * the narrow edge band gives the player a readable transition before entering a
 * new region. A diagonal lowland channel provides repeatable river-bank zones.
 */
public final class ForgeWoodlandBiomeSource extends BiomeSource {
    public static final Codec<ForgeWoodlandBiomeSource> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Biome.CODEC.fieldOf("forest").forGetter(source -> source.forest),
            Biome.CODEC.fieldOf("edge").forGetter(source -> source.edge),
            Biome.CODEC.fieldOf("bank").forGetter(source -> source.bank),
            Biome.CODEC.fieldOf("valley").forGetter(source -> source.valley),
            Biome.CODEC.fieldOf("ridge").forGetter(source -> source.ridge),
            Biome.CODEC.fieldOf("outer").forGetter(source -> source.outer)
    ).apply(instance, ForgeWoodlandBiomeSource::new));

    private static final int ORIGIN_RADIUS = 128;
    private static final int OUTER_RADIUS = 3_200;
    private static final int SURFACE_MIN_Y = 48;
    private static final int SURFACE_MAX_Y = 192;

    private final Holder<Biome> forest;
    private final Holder<Biome> edge;
    private final Holder<Biome> bank;
    private final Holder<Biome> valley;
    private final Holder<Biome> ridge;
    private final Holder<Biome> outer;

    private ForgeWoodlandBiomeSource(Holder<Biome> forest, Holder<Biome> edge,
                                     Holder<Biome> bank, Holder<Biome> valley,
                                     Holder<Biome> ridge, Holder<Biome> outer) {
        this.forest = forest;
        this.edge = edge;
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
        return Stream.of(forest, edge, bank, valley, ridge, outer);
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        int x = QuartPos.toBlock(quartX);
        int y = QuartPos.toBlock(quartY);
        int z = QuartPos.toBlock(quartZ);

        long distanceSquared = (long) x * x + (long) z * z;
        if (distanceSquared >= (long) OUTER_RADIUS * OUTER_RADIUS) {
            return outer;
        }
        if (distanceSquared <= (long) ORIGIN_RADIUS * ORIGIN_RADIUS) {
            return forest;
        }
        if (y < SURFACE_MIN_Y || y > SURFACE_MAX_Y) {
            return forest;
        }

        double regional = regionalSignal(x, z);
        double channel = Math.abs(Math.sin((x + z) / 460.0
                + Math.sin((x - z) / 900.0) * 0.75));
        if (channel < 0.105) {
            return bank;
        }
        if (regional < -0.36) {
            return valley;
        }
        if (regional > 0.36) {
            return ridge;
        }
        if (Math.abs(regional) > 0.18) {
            return edge;
        }
        return forest;
    }

    private static double regionalSignal(int x, int z) {
        double broad = valueNoise(x / 768.0, z / 768.0);
        double local = valueNoise(x / 288.0 + 17.0, z / 288.0 - 31.0);
        return broad * 0.72 + local * 0.28;
    }

    private static double valueNoise(double x, double z) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double tx = smooth(x - x0);
        double tz = smooth(z - z0);
        double a = lattice(x0, z0);
        double b = lattice(x0 + 1, z0);
        double c = lattice(x0, z0 + 1);
        double d = lattice(x0 + 1, z0 + 1);
        double ab = lerp(a, b, tx);
        double cd = lerp(c, d, tx);
        return lerp(ab, cd, tz);
    }

    private static double lattice(int x, int z) {
        long value = x * 341873128712L + z * 132897987541L + 0x9E3779B97F4A7C15L;
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        value ^= value >>> 31;
        return ((value & Long.MAX_VALUE) / (double) Long.MAX_VALUE) * 2.0 - 1.0;
    }

    private static double smooth(double value) {
        return value * value * (3.0 - 2.0 * value);
    }

    private static double lerp(double a, double b, double amount) {
        return a + (b - a) * amount;
    }
}

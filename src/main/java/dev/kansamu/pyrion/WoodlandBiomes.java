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

/** Wet margins follow the river, while woodland and cavern habitats can overlap in X/Z. */
final class WoodlandBiomes extends BiomeSource {
    private static final MapCodec<WoodlandBiomes> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Biome.CODEC.fieldOf("forest").forGetter(source -> source.forest),
            Biome.CODEC.fieldOf("bank").forGetter(source -> source.bank),
            Biome.CODEC.fieldOf("valley").forGetter(source -> source.valley),
            Biome.CODEC.fieldOf("banyan_grove").forGetter(source -> source.banyan),
            Biome.CODEC.fieldOf("plum_glade").forGetter(source -> source.glade),
            Biome.CODEC.fieldOf("firefly_wood").forGetter(source -> source.firefly),
            Biome.CODEC.fieldOf("glowroot_grotto").forGetter(source -> source.grotto),
            Biome.CODEC.fieldOf("hanging_forest").forGetter(source -> source.hanging),
            Biome.CODEC.fieldOf("underriver").forGetter(source -> source.river),
            HorizonsBiomes.CODEC.forGetter(source -> source.regions)
    ).apply(instance, WoodlandBiomes::new));

    // A second group keeps the dimension's flat keys while allowing more than 16 biomes.
    private record HorizonsBiomes(Holder<Biome> elan, Holder<Biome> sova, Holder<Biome> lossa,
                                  Holder<Biome> outer, Holder<Biome> heights, Holder<Biome> glacier,
                                  Holder<Biome> rift, Holder<Biome> canyon, Holder<Biome> springs) {
        static final MapCodec<HorizonsBiomes> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Biome.CODEC.fieldOf("elan").forGetter(HorizonsBiomes::elan),
                Biome.CODEC.fieldOf("sova").forGetter(HorizonsBiomes::sova),
                Biome.CODEC.fieldOf("lossa").forGetter(HorizonsBiomes::lossa),
                Biome.CODEC.fieldOf("outer").forGetter(HorizonsBiomes::outer),
                Biome.CODEC.fieldOf("elan_heights").forGetter(HorizonsBiomes::heights),
                Biome.CODEC.fieldOf("sova_glacier").forGetter(HorizonsBiomes::glacier),
                Biome.CODEC.fieldOf("lossa_rift").forGetter(HorizonsBiomes::rift),
                Biome.CODEC.fieldOf("geothermal_canyon").forGetter(HorizonsBiomes::canyon),
                Biome.CODEC.fieldOf("sinter_springs").forGetter(HorizonsBiomes::springs)
        ).apply(instance, HorizonsBiomes::new));
    }

    private final Holder<Biome> forest;
    private final Holder<Biome> bank;
    private final Holder<Biome> valley;
    private final Holder<Biome> banyan, glade, firefly, grotto, hanging, river;
    private final HorizonsBiomes regions;

    private WoodlandBiomes(Holder<Biome> forest, Holder<Biome> bank, Holder<Biome> valley,
                           Holder<Biome> banyan, Holder<Biome> glade, Holder<Biome> firefly,
                           Holder<Biome> grotto, Holder<Biome> hanging, Holder<Biome> river,
                           HorizonsBiomes regions) {
        this.forest = forest;
        this.bank = bank;
        this.valley = valley;
        this.banyan = banyan;
        this.glade = glade;
        this.firefly = firefly;
        this.grotto = grotto;
        this.hanging = hanging;
        this.river = river;
        this.regions = regions;
    }

    static void register(IEventBus bus) {
        DeferredRegister<MapCodec<? extends BiomeSource>> types = DeferredRegister.create(Registries.BIOME_SOURCE, Pyrion.ID);
        types.register("woodland", () -> CODEC);
        types.register(bus);
        ForestRelief.register(bus);
    }

    @Override protected MapCodec<? extends BiomeSource> codec() { return CODEC; }

    @Override protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.of(forest, bank, valley, banyan, glade, firefly, grotto, hanging, river,
                regions.elan, regions.sova, regions.lossa, regions.outer, regions.heights,
                regions.glacier, regions.rift, regions.canyon, regions.springs);
    }

    @Override public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        int x = QuartPos.toBlock(quartX);
        int y = QuartPos.toBlock(quartY);
        int z = QuartPos.toBlock(quartZ);
        switch (RegionMap.at(x, z)) {
            case ELAN: return y >= 128 ? regions.heights : regions.elan;
            case SOVA: return Horizons.iceDistance(x, z) < 39 ? regions.glacier : regions.sova;
            case LOSSA: return y < 32 && Horizons.deepChannel(x, z) ? regions.rift : regions.lossa;
            case CANYON: return ThermalCanyon.springs(x, z) ? regions.springs : regions.canyon;
            case OUTER: return regions.outer;
        }
        double rain = Climate.unquantizeCoord(sampler.sample(quartX, 0, quartZ).humidity());
        if (y < 44 && y >= -104 && Underwood.contains(x, z)) {
            var cave = Underwood.column(x, z, rain);
            if (cave.open() && y <= cave.roof() + 5 && y >= cave.floor() - 8) {
                if (Underwood.wetWall(x, z, rain)) return grotto;
                if (cave.shore() && y < -44) return river;
                return hanging;
            }
        }
        return switch (WoodlandAtlas.sample(x, z, rain).habitat()) {
            case HIGHWOOD -> {
                if (WoodlandAtlas.banyans(x, z, rain)) yield banyan;
                if (WoodlandAtlas.plums(x, z, rain)) yield glade;
                if (WoodlandAtlas.fireflies(x, z, rain)) yield firefly;
                yield forest;
            }
            case BANK -> bank;
            case VALLEY -> valley;
        };
    }
}

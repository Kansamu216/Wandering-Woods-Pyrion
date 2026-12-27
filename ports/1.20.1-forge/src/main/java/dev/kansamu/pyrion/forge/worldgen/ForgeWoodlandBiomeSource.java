package dev.kansamu.pyrion.forge.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.MapCodec;
import dev.kansamu.pyrion.common.world.RegionMap;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

import java.util.Optional;
import java.util.stream.Stream;

import static dev.kansamu.pyrion.common.math.MathSupport.fade;

/** Mainline block-space atlas with flat codec keys for both woodland palettes. */
public final class ForgeWoodlandBiomeSource extends BiomeSource {
    private record Habitats(
            Optional<Holder<Biome>> edge,
            Optional<Holder<Biome>> figBank,
            Optional<Holder<Biome>> ridge,
            Optional<Holder<Biome>> banyan,
            Optional<Holder<Biome>> firefly,
            Optional<Holder<Biome>> grotto,
            Optional<Holder<Biome>> hanging,
            Optional<Holder<Biome>> river,
            Optional<Holder<Biome>> springs) {
        static final MapCodec<Habitats> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Biome.CODEC.optionalFieldOf("edge").forGetter(Habitats::edge),
                Biome.CODEC.optionalFieldOf("fig_bank").forGetter(Habitats::figBank),
                Biome.CODEC.optionalFieldOf("ridge").forGetter(Habitats::ridge),
                Biome.CODEC.optionalFieldOf("banyan_grove").forGetter(Habitats::banyan),
                Biome.CODEC.optionalFieldOf("firefly_wood").forGetter(Habitats::firefly),
                Biome.CODEC.optionalFieldOf("glowroot_grotto").forGetter(Habitats::grotto),
                Biome.CODEC.optionalFieldOf("hanging_forest").forGetter(Habitats::hanging),
                Biome.CODEC.optionalFieldOf("underriver").forGetter(Habitats::river),
                Biome.CODEC.optionalFieldOf("sinter_springs").forGetter(Habitats::springs)
        ).apply(instance, Habitats::new));

        Stream<Holder<Biome>> stream() {
            return Stream.of(edge, figBank, ridge, banyan, firefly, grotto, hanging, river, springs)
                    .flatMap(Optional::stream);
        }
    }

    public static final Codec<ForgeWoodlandBiomeSource> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Biome.CODEC.fieldOf("forest").forGetter(source -> source.forest),
            Biome.CODEC.fieldOf("bank").forGetter(source -> source.bank),
            Biome.CODEC.fieldOf("plum_glade").forGetter(source -> source.plumGlade),
            Biome.CODEC.fieldOf("valley").forGetter(source -> source.valley),
            Biome.CODEC.fieldOf("elan").forGetter(source -> source.elan),
            Biome.CODEC.fieldOf("sova").forGetter(source -> source.sova),
            Biome.CODEC.fieldOf("lossa").forGetter(source -> source.lossa),
            Biome.CODEC.fieldOf("outer").forGetter(source -> source.outer),
            Biome.CODEC.fieldOf("elan_heights").forGetter(source -> source.elanHeights),
            Biome.CODEC.fieldOf("sova_glacier").forGetter(source -> source.sovaGlacier),
            Biome.CODEC.fieldOf("lossa_rift").forGetter(source -> source.lossaRift),
            Biome.CODEC.fieldOf("geothermal_canyon").forGetter(source -> source.geothermalCanyon),
            Habitats.CODEC.forGetter(source -> source.habitats)
    ).apply(instance, ForgeWoodlandBiomeSource::new));

    private final Holder<Biome> forest;
    private final Holder<Biome> bank;
    private final Holder<Biome> plumGlade;
    private final Holder<Biome> valley;
    private final Holder<Biome> elan;
    private final Holder<Biome> sova;
    private final Holder<Biome> lossa;
    private final Holder<Biome> outer;
    private final Holder<Biome> elanHeights;
    private final Holder<Biome> sovaGlacier;
    private final Holder<Biome> lossaRift;
    private final Holder<Biome> geothermalCanyon;
    private final Habitats habitats;

    private ForgeWoodlandBiomeSource(Holder<Biome> forest, Holder<Biome> bank,
                                     Holder<Biome> plumGlade, Holder<Biome> valley,
                                     Holder<Biome> elan, Holder<Biome> sova, Holder<Biome> lossa,
                                     Holder<Biome> outer, Holder<Biome> elanHeights,
                                     Holder<Biome> sovaGlacier, Holder<Biome> lossaRift,
                                     Holder<Biome> geothermalCanyon, Habitats habitats) {
        this.habitats = habitats;
        this.forest = forest;
        this.bank = bank;
        this.plumGlade = plumGlade;
        this.valley = valley;
        this.elan = elan;
        this.sova = sova;
        this.lossa = lossa;
        this.outer = outer;
        this.elanHeights = elanHeights;
        this.sovaGlacier = sovaGlacier;
        this.lossaRift = lossaRift;
        this.geothermalCanyon = geothermalCanyon;
    }

    @Override
    protected Codec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(Stream.of(forest, bank, plumGlade, valley, elan, sova, lossa,
                outer, elanHeights, sovaGlacier, lossaRift, geothermalCanyon), habitats.stream());
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        int x = QuartPos.toBlock(quartX);
        int y = QuartPos.toBlock(quartY);
        int z = QuartPos.toBlock(quartZ);
        return switch (RegionMap.at(x, z)) {
            case OUTER -> outer;
            case ELAN -> y >= 128 || legacySurfaceVariant(x, y, z) ? elanHeights : elan;
            case SOVA -> iceDistance(x, z) < 39 ? sovaGlacier : sova;
            case LOSSA -> (y < 32 || legacySurfaceVariant(x, y, z)) && deepChannel(x, z) ? lossaRift : lossa;
            case CANYON -> habitats.springs.isPresent() && springs(x, z)
                    ? habitats.springs.get() : geothermalCanyon;
            case VEYRA -> woodland(x, y, z, Climate.unquantizeCoord(sampler.sample(quartX, 0, quartZ).humidity()));
        };
    }

    // The 15-biome Forge palette exposes both vertical variants at sea level too.
    // Retain its distant patches only inside their parent regions, away from the city.
    private boolean legacySurfaceVariant(int x, int y, int z) {
        return habitats.ridge.isPresent() && y >= 48 && y <= 64
                && (long) x * x + (long) z * z >= 1_600L * 1_600
                && valueNoise(x / 512.0 + 101.0, z / 512.0 - 203.0) > 0.22;
    }

    private Holder<Biome> woodland(int x, int y, int z, double rain) {
        if (y < 44 && y >= -104 && Underwood.contains(x, z)
                && (habitats.grotto.isPresent() || habitats.river.isPresent() || habitats.hanging.isPresent())) {
            var cave = Underwood.column(x, z, rain);
            if (cave.open() && y <= cave.roof() + 5 && y >= cave.floor() - 8) {
                if (Underwood.wetWall(x, z, rain)) return habitats.grotto.orElse(forest);
                if (cave.shore() && y < -44) return habitats.river.orElse(forest);
                return habitats.hanging.orElse(forest);
            }
        }
        double edge = valleyDistance(x, z, rain);
        if (edge <= 0) return valley;
        if (edge <= 68) return bank;
        if (banyans(x, z, rain)) return habitats.banyan.orElse(habitats.figBank.orElse(forest));
        if (plums(x, z, rain)) return plumGlade;
        if (fireflies(x, z, rain)) return habitats.firefly.orElse(habitats.ridge.orElse(forest));
        if (habitats.edge.isPresent() && RegionMap.interior(x, z) < 40) return habitats.edge.get();
        return forest;
    }

    private static double iceDistance(double x, double z) {
        // The glacier bends towards the coast, where it meets a narrower tributary.
        double river = x + 690 + .46 * (z - 440) + 93 * Math.sin(z / 166) + 31 * Math.sin(z / 61);
        double arm = z - 1360 + .49 * (x + 1050) + 73 * Math.sin(x / 108);
        return Math.min(Math.abs(river), Math.abs(arm) + Math.max(0, x + 1030));
    }

    private static double trenchX(double z) {
        double offshore = -115 + .20 * (z - 860) + 98 * Math.sin(z / 194) + 32 * Math.cos(z / 73);
        return Mth.lerp(fade(z, 986, 1290), (-32) + 4 * Math.sin((z - 898) / 23), offshore);
    }

    private static boolean deepChannel(int x, int z) {
        return Math.abs(x - trenchX(z)) < Mth.lerp(fade(z, 965, 1170), 34, 75)
                && RegionMap.shore(x,z) > 80;
    }

    private static final int ARCH_X = -800, ARCH_Z = 2250;

    private static double creek(int z) {
        double t = z - ARCH_Z;
        return ARCH_X + 49 * Math.sin(t / 68) - 19 * Math.sin(t / 27)
                + 5 * Math.sin(t / 12) + 33 * Math.sin(t / 183);
    }

    private static boolean springs(int x, int z) {
        return Math.abs(x - creek(z)) < 51 + 8 * Math.sin(z / 31.0) + 6 * Math.cos(z / 19.0);
    }

    private static double lakeEdge(int x, int z, double rain) {
        if (x < -220) {
            double dx = x + 395 + 10 * Math.sin(z / 25.0);
            double dz = z - 304 + 9 * Math.sin(x / 35.0);
            double rim = Math.hypot(dx, dz * .85) - 53 - 7 * rain;
            return Math.max(rim, 15 - 1.35 * Math.hypot(dx + 18, .71 * dz));
        }
        if (x > 215) {
            double dx = x - 387 + 22 * Math.sin((z - 146) / 39.0) - 7 * rain;
            return Math.hypot(dx, (z - 146) * .37) - 28 - 4 * rain;
        }
        return 200;
    }

    // HighwoodPlan.CREEK is chunk (2, 21). QuarryTrail.PIT is chunk (6, 12).
    private static final int CREEK_X = 40, INLET_Z = 344, FIRST_BEND = 389;

    private static boolean banyans(int x, int z, double rain) {
        return Math.hypot(x + 212 + 18 * Math.sin(z / 39.0), .89 * (z - 34)) < 134 + 25 * rain
                || Math.hypot(x + 384 + 21 * Math.sin(z / 56.0), .70 * (z + 85)) < 105 + 24 * rain;
    }

    private static boolean plums(int x, int z, double rain) {
        return Math.hypot((x - 229) * .78, z + 41 + 12 * Math.sin(x / 27.0)) < 95 + 23 * rain
                || Math.hypot((x - 343) * .76, z + 132 + 18 * Math.sin(x / 51.0)) < 90 + 23 * rain;
    }

    private static boolean fireflies(int x, int z, double rain) {
        return Math.hypot(x + 221 + 21 * Math.cos(z / 44.0), (z - 354) * .83) < 125 + 28 * rain
                || Math.hypot(x + 389 + 18 * Math.cos(z / 66.0), (z - 452) * .69) < 94 + 24 * rain
                || Math.hypot(x - 398, z - 297 - 14 * Math.sin(x / 32.0)) < 87 + 19 * rain;
    }

    // Fold the east arm around the limestone spires, keeping both banks inside the forest.
    private static double channel(int x) {
        double bend = 37 * Math.sin(x / 64.0) - 15 * Math.sin(x / 35.0);
        return 640 + bend + 107 * Math.tanh(x / 223.0) - 104 * fade(-x, 256, 390)
                - 163 * fade(x, 73, 317) - 92 * fade(x, 363, 492);
    }

    private static double riverEdge(int x, int z, double offset, double rain) {
        // The narrow bends run almost north/south. Give their oblique cuts a little more width.
        double bend = 1 - fade(Math.abs(x + 329), 12, 54) * fade(Math.abs(x - 214), 18, 73);
        double width = 22 + 6 * Math.cos(x / 44.0) + 5 * rain + 10 * bend;
        double reach = Math.hypot(offset - 9 * rain, Math.max(0, -394 - x)) - width;
        if (x < -196) {
            // A sinuous outlet cuts through the high southern rim of the western lake.
            double outlet = x + 388 - 11 * Math.sin((z - 350) / 19.0) - 6 * rain;
            double end = Math.max(0, Math.max(326 - z, z - 418));
            reach = Math.min(reach, Math.hypot(outlet, end) - 12 - 3 * rain);
        }
        return reach;
    }

    private static double inletX(int z) {
        if (z < INLET_Z) {
            double west = -39 + 7 * Math.sin((z - 88) / 22.0) - 4 * Math.cos(z / 13.0);
            return Mth.lerp(fade(z, 240, INLET_Z), west, CREEK_X);
        }
        if (z < FIRST_BEND) {
            double turn = Math.PI * fade(z, INLET_Z, FIRST_BEND);
            return CREEK_X - 9 * Math.sin(turn);
        }
        double t = z - FIRST_BEND;
        return CREEK_X + 37 * Math.sin(t / 49) - 18 * Math.sin(t / 26);
    }

    // The upper tributary cuts down into the highwood, then opens into the main floodplain.
    private static double gorgeWeight(int x, int z) {
        if (z < INLET_Z) {
            return headwater(x, z, 18, 42);
        }
        double along = fade(z, FIRST_BEND + 16, FIRST_BEND + 58)
                * (1 - fade(z, 572, 619));
        if (along == 0) return 0;
        return along * (1 - fade(Math.abs(x - inletX(z)), 63, 104));
    }

    private static double headwater(int x, int z, double core, double rim) {
        if (z <= 65 || z >= INLET_Z || x < -120 || x > 120) return 0;
        double along = fade(z, 65, 91) * (1 - fade(z, 305, INLET_Z));
        return along * (1 - fade(Math.abs(x - inletX(z)), core, rim));
    }

    private static double creekWidth(int z, double rain) {
        // Leave room for the four-block noise cell to interpolate across a diagonal bend.
        double width = 4.8 + 1.1 * Math.sin(z / 12.0) + 0.7 * Math.sin(z / 5.5) + 1.3 * rain;
        return Math.max(4.6, width);
    }

    private static double valleyDistance(int x, int z, double humidity) {
        double rain = Mth.clamp(humidity, -1, 1);
        double offset = z - channel(x);
        double river = riverEdge(x, z, offset, rain);
        double valley = river - 32 - 8 * Math.sin(x / 120.0) - 6 * rain;
        // Taper stream influence beyond its confluence so both banks vary continuously.
        double tributary = Math.hypot(x - inletX(z), Math.max(0, 92 - z))
                + Math.max(0, offset);
        double gorge = gorgeWeight(x, z);
        double halfWidth = Mth.lerp(gorge, 14, creekWidth(z, rain));
        if (z < FIRST_BEND) {
            double mouth = fade(z, INLET_Z, FIRST_BEND);
            halfWidth = Mth.lerp(mouth, 9 + 2 * rain, halfWidth);
            double expansion = fade(z, 246, INLET_Z);
            halfWidth = Mth.lerp(expansion, creekWidth(z, rain), halfWidth);
        }
        double valleyWidth = Mth.lerp(gorge, 24 + 7 * rain, halfWidth + 3);
        if (z < 92) valleyWidth *= fade(z, 0, 92);
        double edge = Math.min(valley, tributary - valleyWidth);
        double lake = lakeEdge(x, z, rain);
        edge = Math.min(edge, lake - 4);
        if (z > 460) {
            // A backwater, then two branches cut through the floodplain to the sea.
            double pool = Math.hypot((x - 13) * .7, z - 557) - 40 - 5 * rain;
            double delta = fade(z, 624, 775);
            double axis = x - 33 - 48 * Math.sin(z / 77.0) - 12 * rain;
            double fork = Math.abs(Math.abs(axis) - 78 * delta) - 9 - 21 * delta;
            fork += Math.max(0, 652 - z);
            edge = Math.min(edge, Math.min(pool, fork - 28));
        }
        if (x > 174 && z >= 332 && z <= 484) {
            double pond = Math.hypot((x - 248) * .82, z - 408);
            edge = Math.min(edge, 10 + 58 * fade(pond, 22, 52) + fade(pond, 52, 57));
        }
        return edge;
    }

    private static final class Underwood {
        static final int WATER = -80;
        static final int MAX_ROOF = 43;
        static final int TREE_X = -184, TREE_Z = 72;
        // East bank, upstream of the first possible creek crossing.
        static final int SINK_X = 66, SINK_Z = 428;
        // Shared relief is sampled both by the biome source and by the chunk feature.
        private static final SimplexNoise RELIEF = new SimplexNoise(RandomSource.create(0x5645595241L));
        private static final Column ROCK = new Column(0, 0, false, 0);
        record Column(int floor, int roof, boolean shore, double wall) {
            boolean open() { return roof - floor >= 5; }
        }

        private Underwood() {}

        static boolean contains(int x, int z) {
            return x >= -334 && x <= 282 && z >= -60 && z <= 520;
        }

        static boolean wetWall(int x, int z, double rain) {
            return x < -128 + 19 * Math.sin(z * .033) + 22 * rain;
        }

        static boolean pit(int x, int z) {
            return Math.abs(x - 104) <= 23 && Math.abs(z - 200) <= 23;
        }

        private static double oval(double x, double z, double width, double depth) {
            return 1 - x*x / (width*width) - z*z / (depth*depth);
        }

        static Column column(int x, int z, double rain) {
            if (!contains(x, z) || pit(x, z)) return ROCK;
            double fold = Math.sin(z * .069 + x * .033) + .6 * Math.cos(x * .103 - z * .051);
            double crag = RELIEF.getValue(x * .037, z * .037);
            double chip = RELIEF.getValue(z * .132, x * .132);
            double u = x + 12 * rain + 7 * fold + 9 * crag;
            double v = z + 12 * Math.cos(x * .047) + 9 * rain + 10 * RELIEF.getValue(x * .028, z * .031 + 72);
            double hall = Math.max(oval(u + 49, v - 174, 160, 123), oval(u + 181, v - 187, 94, 188));
            hall = Math.max(hall, oval(x - 74, z - 205, 42, 37));
            hall = Math.max(hall, oval(u + 87, v - 321, 194, 76));
            hall = Math.max(hall, oval(u - 109, v - 293, 108, 103));
            hall = Math.max(hall, oval(u - 65, v - 395, 65, 73));
            hall = Math.max(hall, oval(x - SINK_X, z - SINK_Z, 31, 42));
            // A continuous swath around the branch crossing keeps its middle clear on wet seeds.
            if (x >= -169 && x < 81) {
                hall = Math.max(hall, 1 - Math.abs(z - bridgeZ(x)) / 24.0);
            }
            double shelf = Math.hypot(x + 104, z - 232);
            hall = Math.max(hall, 1 - shelf / 95);
            hall += .055 * crag + .025 * chip;
            if (hall <= 0) return ROCK;

            // Broken slopes and fans of talus below each of the three entrances.
            double rubble = 6 * crag + 1.9 * chip;
            double bed = -71 + 5 * fold + 8 * rain + rubble;
            double trunk = Math.hypot(x - TREE_X, z - TREE_Z);
            double gallery = 28 - .61 * trunk + rubble * fade(trunk, 9, 24);
            double landing = 14 - .72 * Math.hypot(x - 80, z - 205) + rubble;
            double bank = -20 - .88 * Math.hypot(x - SINK_X, z - SINK_Z) + rubble;
            double floor = Math.max(bed, Math.max(bank, Math.max(gallery, landing)));
            double channel = 334 + 21 * Math.sin((x + 3) * .024) + 8 * Math.sin(x * .058) + 5 * rain;
            double tributary = 25 + 26 * Math.sin((z - 152) / 37.0) + 8 * rain;
            double ribbon = Math.min(Math.hypot(z - channel, Math.max(0, Math.abs(x + 16) - 134)),
                    Math.hypot(x - tributary, Math.max(0, 164 - z) + Math.max(0, z - 341)));
            double beach = ribbon + (4.7 * crag + 1.8 * chip) * fade(ribbon, 3, 11);
            double shore = fade(beach, 8, 32);
            floor = Mth.lerp(shore, WATER - 5 + .43 * beach + fold, floor);
            double sandbar = Math.hypot(x - 30, z - 360);
            floor = Mth.lerp(fade(sandbar, 3, 9), WATER, floor);
            double outflow = Math.hypot(x - SINK_X, z - SINK_Z);
            floor = Mth.lerp(fade(outflow, 6, 18), -21, floor);
            // Protect the existing shaft and give the east portal a level sill.
            if (x <= 80 && x >= 70 && Math.abs(z - 205) <= 4) floor = 14 - (80 - x) / 2;
            double rim = shelf + 6 * crag + chip;
            double hollow = -39 + fade(shelf, 8, 36) * (rubble + 2 * fold);
            floor = Mth.lerp(fade(rim, 32, 65), hollow, floor);
            double cliff = x - 160 - 13 * Math.sin((z - 300) / 16.0);
            double outcrop = -49 + Mth.clamp((cliff + 3 * crag) * 2.7, -32, 39) + 3 * fold + rubble;
            double outcropWeight = 1 - fade(Math.hypot(cliff, (z - 300) * .55), 14, 35);
            floor = Mth.lerp(outcropWeight, floor, Math.max(floor, outcrop));
            if (x >= -163 && x < 80 && Math.abs(z - bridgeZ(x)) < 12) {
                double edge = fade(Math.abs(z - bridgeZ(x)), 3, 12);
                floor = Mth.lerp(edge, Math.min(floor, bridgeY(x) - 4), floor);
            }
            double vault = 21 + 5 * fold + 8 * rain + 11 * RELIEF.getValue(z * .022, -x * .022) - rubble;
            double roof = Math.min(MAX_ROOF, Math.max(floor + 12, vault));
            if (outflow < 18) roof = Mth.lerp(fade(outflow, 7, 18), 30, roof);
            // Steep scarps alternate with shallower collapses. The toe and cap recede independently.
            double toe = 1 - fade(hall, 0, .19 + .10 * crag);
            double cap = 1 - fade(hall, 0, .23 - .11 * crag);
            double span = roof - floor;
            return new Column(Mth.floor(floor + .48 * span * toe), Mth.floor(roof - .52 * span * cap),
                    ribbon <= 44, 1 - fade(hall, .06, .32));
        }

        static int bridgeZ(int x) {
            double t = (x + 40) / 120.0;
            return 136 + (int)Math.round((t > 0 ? 69 : 49) * t + 6 * Math.sin(t * Math.PI * 2));
        }

        static int bridgeY(int x) {
            double t = (x + 40) / 120.0;
            return -32 + (int)Math.round((t > 0 ? 46 : -43) * t - 4 * Math.sin(t * Math.PI * 3));
        }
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

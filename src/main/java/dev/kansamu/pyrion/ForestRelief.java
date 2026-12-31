package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Seeded height adapter for the dimension noise router. */
record ForestRelief(DensityFunction.NoiseHolder relief) implements DensityFunction.SimpleFunction {
    private static final MapCodec<ForestRelief> CODEC = NoiseHolder.CODEC.fieldOf("noise")
            .xmap(ForestRelief::new, ForestRelief::relief);
    private static final KeyDispatchDataCodec<ForestRelief> KEY = KeyDispatchDataCodec.of(CODEC);

    static void register(IEventBus bus) {
        DeferredRegister<MapCodec<? extends DensityFunction>> types = DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, Pyrion.ID);
        types.register("forest_relief", () -> CODEC);
        types.register(bus);
    }

    @Override public KeyDispatchDataCodec<ForestRelief> codec() { return KEY; }
    @Override public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new ForestRelief(visitor.visitNoise(relief)));
    }
    @Override public double minValue() { return -88; }
    @Override public double maxValue() { return 210; }

    @Override public double compute(FunctionContext p) {
        int x = p.blockX(), z = p.blockZ();
        if (RegionMap.outer(x, z) <= -40) return 28;
        // Match the climate sampler's fixed-point precision at biome sample coordinates.
        double rain = (int) ((float) relief.getValue(x, 0, z) * 10000.0F) / 10000.0F;
        double detail = relief.getValue(x * 3.5, 180, z * 3.5);
        double interior = RegionMap.interior(x, z);
        if (interior <= -80) {
            return Mth.clamp(Horizons.relief(x,z,72,rain,detail), minValue(), maxValue());
        }
        var column = WoodlandAtlas.sample(x, z, rain);
        double upland = 83 + 17 * rain + 5 * detail + 6 * Math.sin(x / 103.0 + z / 76.0);
        double bank = Mth.lerp(WoodlandAtlas.fade(column.toValley(), 0, 104), 65 + 2 * detail, Math.max(68, upland));
        double natural = Mth.lerp(WoodlandAtlas.fade(column.toWater(), -7, 13), 56 + 2 * detail, bank);
        double foothills = WoodlandAtlas.uplandWeight(x, z);
        if (foothills > 0) {
            double fold = Math.sin(x * .064 + z * .032 + 2 * rain) + .65 * Math.cos(z * .088 - x * .021);
            double ridge = WoodlandAtlas.fade(fold + .7 * detail, -.55, 1.55);
            double slope = 74 + 19 * ridge + 10 * rain + 6 * detail;
            natural = Mth.lerp(foothills, natural, Math.max(67, slope));
        }
        double west = WoodlandAtlas.fade(-x, 48, 156) * WoodlandAtlas.fade(column.toValley(), 30, 100);
        if (west > 0) {
            double crag = ForestFloor.noise(0x7b71L, x + 28 * rain, z + 11 * detail, 57);
            // The old fig shelf slopes down towards the root entrance. Break up the outer hills only.
            double shelf = Math.hypot(x + 212, z - 34);
            double inner = 1 - Math.abs(Math.sin(x * .04 + z * .023 + .8 * rain));
            double ridge = Mth.lerp(WoodlandAtlas.fade(shelf, 106, 172), inner,
                    Math.max(0, 1 - Math.abs(1.45 * crag + .61 * rain)));
            natural += west * (24 * ridge * ridge + 6 * detail - 5);
        }
        double trunk = Math.hypot(x - Underwood.TREE_X, z - Underwood.TREE_Z);
        if (trunk < 27) {
            double rootSkirt = WoodlandAtlas.fade(trunk, 10, 18) * (1 - WoodlandAtlas.fade(trunk, 18, 27));
            natural = Mth.lerp(WoodlandAtlas.fade(trunk, 10, 27), 82.5, natural)
                    + rootSkirt * (.5 + 1.6 * ForestFloor.noise(0x48adL, x, z, 6));
        }
        double cove = Math.hypot((x - 248) * .82, z - 408);
        natural = Mth.lerp(WoodlandAtlas.fade(cove + 3 * detail, 11, 36), 59 + detail, natural);
        double ridge = Math.hypot((x + 296) * .52, z - 160);
        natural = Mth.lerp(WoodlandAtlas.fade(ridge, 17, 37), 79 + 5 * detail, natural);
        natural = VeyraRelief.height(x, z, natural, rain, detail);
        natural = VeyraRelief.valley(x, z, natural, column, rain, detail);
        double spring = Math.hypot(x - Underwood.SINK_X, z - Underwood.SINK_Z);
        natural = Mth.lerp(WoodlandAtlas.fade(spring, 7, 13), 66.5, natural);
        natural = ForestSanctuary.grade(x,z,natural);
        double fork = Math.hypot(x - FigSite.ARCH.getX(), z - FigSite.ARCH.getZ());
        if (fork < 39) {
            // Hold the root tunnel and its sightline steady. Let the verge roll up into the woods.
            int dx = x - FigSite.ARCH.getX(), dz = z - FigSite.ARCH.getZ();
            double flank = WoodlandAtlas.fade(Math.hypot(dx, Math.max(0, Math.abs(dz) - 10)), 4, 16);
            double swell = ForestFloor.noise(0x68b1L, x, z, 8.5);
            double figBank = flank * (1.28 + 1.22 * swell + .42 * ForestFloor.noise(917L, x, z, 4));
            natural = Mth.lerp(WoodlandAtlas.fade(fork, 18, 39), FigSite.ARCH.getY() - .5 + figBank, natural);
        }
        double glade = Math.hypot(x - CrownStone.SITE.getX(), z - CrownStone.SITE.getZ());
        if (glade < 48) {
            // Preserve the arena and the crown roots. Vary only the apron outside the combat floor.
            double fringe = WoodlandAtlas.fade(glade, 27, 35) * (1 - WoodlandAtlas.fade(glade, 35, 48));
            double hummock = ForestFloor.noise(0x78bdL, x, z, 7);
            natural = Mth.lerp(WoodlandAtlas.fade(glade, 26, 48), CrownStone.SITE.getY() - .5, natural)
                    + fringe * (.55 + 1.35 * hummock);
        }
        natural = HighwoodPlan.grade(x, z, natural);
        natural = WoodlandBrook.relief(x, z, natural);
        // Carve the stream through the old trail's broad, flattened shoulder.
        // Keep the path dry where it descends to the water.
        if (z > 65 && z < HighwoodPlan.INLET_Z) {
            double across = Math.abs(x - WoodlandAtlas.inletX(z));
            double shore = column.toWater();
            double blend = WoodlandAtlas.fade(z, 65, 92) * (1 - WoodlandAtlas.fade(across, 17, 39));
            double road = Math.hypot(x - HighwoodPlan.roadX(z), Math.max(0, z - HighwoodPlan.TRAIL_END));
            blend *= WoodlandAtlas.fade(road, 5, 11) * (1 - WoodlandAtlas.fade(z, 334, HighwoodPlan.INLET_Z));
            double terrace = 63.9 + .8 * detail + .55 * Math.sin(x * .39 + z * .25);
            double pool = Mth.lerp(WoodlandAtlas.fade(shore, -4, 2), 58.7 + .6 * detail, terrace);
            double wall = WoodlandAtlas.fade(shore + detail * 2, 8, 23 + 4 * Math.sin(z * .09));
            double bluff = x < WoodlandAtlas.inletX(z) ? 23 + 9 * rain : 9 + 4 * detail;
            // The inlet is the last height pass. Its cut previously erased the bank relief
            // wherever it crossed the road shoulder, leaving straight runs of single steps.
            double fold = 0;
            if (blend > 0 && shore > 3 && road > 6) {
                double toe = WoodlandAtlas.fade(shore, 3, 10) * WoodlandAtlas.fade(road, 6, 13);
                fold = toe * (1.65 * ForestFloor.noise(0xc132L, x, z, 5.2)
                        + .63 * ForestFloor.noise(0xbb17L, x, z, 2.8));
            }
            natural = Mth.lerp(blend, natural, pool + bluff * wall + fold);
        }
        // Break up the tall outer slopes beyond the graded road, including the far bank
        // where the river mask has faded away. Leave paths, crossings and low water alone.
        if (z > 85 && z < 270 && natural > 71) {
            double away = Math.abs(x - HighwoodPlan.roadX(z));
            if (away > 10 && away < 52) {
                double apron = WoodlandAtlas.fade(away, 10, 18) * (1 - WoodlandAtlas.fade(away, 38, 52))
                        * WoodlandAtlas.fade(z, 85, 110) * (1 - WoodlandAtlas.fade(z, 230, 270))
                        * WoodlandAtlas.fade(natural, 71, 79);
                int branchZ = Math.clamp(z, QuarryTrail.FORK, QuarryTrail.MOUTH);
                apron *= WoodlandAtlas.fade(Math.hypot(x - QuarryTrail.x(branchZ), z - branchZ), 9, 18);
                apron *= WoodlandAtlas.fade(Math.hypot(x - QuarryTrail.X, z - QuarryTrail.Z), 25, 38);
                natural += apron * (1.75 * ForestFloor.noise(0x5daeL, x, z, 5.4)
                        + .78 * ForestFloor.noise(0x77eeL, x, z, 3.6));
            }
        }
        natural += eastSpur(x, z, natural);
        if (interior < 40) natural = Horizons.relief(x,z,natural,rain,detail);
        return Mth.clamp(natural, minValue(), maxValue());
    }

    static double eastSpur(int x, int z, double height) {
        if (x <= 12 || x >= 84 || z <= 84 || z >= 196 || height <= 72) return 0;
        double bank = WoodlandAtlas.fade(x - HighwoodPlan.roadX(z), 15, 22)
                * WoodlandAtlas.fade(height, 72, 77);
        if (bank == 0) return 0;
        double rise = innerSpur(x, z) + outerFolds(x, z);
        // Limit the combined change where four-block density cells meet an older chunk.
        int edge = Math.min(Math.min(x & 15, 16 - (x & 15)), Math.min(z & 15, 16 - (z & 15)));
        double limit = Math.min(1.95, .55 + .33 * edge);
        return Mth.clamp(bank * rise, -limit, limit);
    }

    // Ease the upper shoulder and lift the toe on separate axes to avoid long parallel flanks.
    private static double innerSpur(int x, int z) {
        if (x >= 50 || z <= 150 || z >= 180) return 0;
        double toe = Math.hypot(.85 * (x - 32), z - 169 + .2 * (x - 32));
        double hollow = Math.hypot(x - 40 + .28 * (z - 160), .86 * (z - 160));
        return .65 * (1 - WoodlandAtlas.fade(toe, 0, 7))
                - .72 * (1 - WoodlandAtlas.fade(hollow, 0, 7));
    }

    // The fork climbs east; beyond the bend the fall line turns south. Warp the ribs across each slope.
    private static double outerFolds(int x, int z) {
        boolean fork = z < 140;
        double along = fork ? x - 42 : z - 168;
        double across = fork ? z - 102 : x - 63;
        double weight = (1 - WoodlandAtlas.fade(Math.abs(along), 8, 22))
                * (1 - WoodlandAtlas.fade(Math.abs(across), 11, 24));
        if (weight == 0) return 0;
        // Reserve the nearest edge of the turning trail across a full interpolation cell.
        int row = Math.clamp(z + (fork ? 4 : -4), QuarryTrail.FORK, QuarryTrail.MOUTH);
        double clearance = fork ? x - QuarryTrail.x(row) : QuarryTrail.x(row) - x;
        weight *= WoodlandAtlas.fade(clearance, 13, 21) * WoodlandAtlas.fade(z, 84, 94);
        weight *= (1 - WoodlandAtlas.fade(x, 74, 84))
                * (1 - WoodlandAtlas.fade(z, 162, 172) * WoodlandAtlas.fade(x, 66, 76));
        double phase = .44 * along + 1.15 * Math.sin(.24 * across) + .11 * across;
        return weight * (1.43 * Math.sin(phase) + .48 * Math.cos(.26 * along - .32 * across));
    }
}

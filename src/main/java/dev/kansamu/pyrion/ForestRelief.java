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
        natural = Mth.lerp(WoodlandAtlas.fade(trunk, 10, 27), 82.5, natural);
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
        natural = Mth.lerp(WoodlandAtlas.fade(fork, 18, 39), FigSite.ARCH.getY() - .5, natural);
        double glade = Math.hypot(x - CrownStone.SITE.getX(), z - CrownStone.SITE.getZ());
        natural = Mth.lerp(WoodlandAtlas.fade(glade, 26, 48), CrownStone.SITE.getY() - .5, natural);
        natural = HighwoodPlan.grade(x, z, natural);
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
            natural = Mth.lerp(blend, natural, pool + bluff * wall);
        }
        if (interior < 40) natural = Horizons.relief(x,z,natural,rain,detail);
        return Mth.clamp(natural, minValue(), maxValue());
    }
}

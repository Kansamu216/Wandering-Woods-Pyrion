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
    @Override public double minValue() { return 38; }
    @Override public double maxValue() { return 136; }

    @Override public double compute(FunctionContext p) {
        int x = p.blockX(), z = p.blockZ();
        // Match the climate sampler's fixed-point precision at biome sample coordinates.
        double rain = (int) ((float) relief.getValue(x, 0, z) * 10000.0F) / 10000.0F;
        double detail = relief.getValue(x * 3.5, 180, z * 3.5);
        var column = WoodlandAtlas.sample(x, z, rain);
        double upland = 83 + 17 * rain + 5 * detail + 6 * Math.sin(x / 103.0 + z / 76.0);
        double bank = Mth.lerp(WoodlandAtlas.fade(column.toValley(), 0, 104), 65 + 2 * detail, Math.max(68, upland));
        double natural = Mth.lerp(WoodlandAtlas.fade(column.toWater(), -7, 13), 56 + 2 * detail, bank);
        return Mth.clamp(HighwoodPlan.grade(x, z, natural), minValue(), maxValue());
    }
}

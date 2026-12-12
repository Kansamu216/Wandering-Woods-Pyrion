package dev.kansamu.pyrion;

import net.minecraft.util.Mth;

/** Shared climate-to-geography mapping. No world access, mutable caches, or chunk loads. */
final class WoodlandAtlas {
    enum Habitat { HIGHWOOD, BANK, VALLEY }

    record Column(double toValley, double toWater) {
        Habitat habitat() {
            if (toValley > 68) return Habitat.HIGHWOOD;
            return toValley > 0 ? Habitat.BANK : Habitat.VALLEY;
        }
    }

    private WoodlandAtlas() {}

    static double channel(int x) {
        return 746 + 135 * Math.sin(x / 307.0) - 62 * Math.cos(x / 135.0) + 28 * Math.sin(x / 55.0);
    }

    static double inletX(int z) {
        double t = Math.max(0, z - HighwoodPlan.INLET_Z);
        return HighwoodPlan.YARD_X + 37 * Math.sin(t / 49) - 18 * Math.sin(t / 26);
    }

    static Column sample(int x, int z, double humidity) {
        double rain = Mth.clamp(humidity, -1, 1);
        double offset = z - channel(x);
        double main = Math.abs(offset - 16 * rain);
        double valley = main - 95 - 25 * Math.sin(x / 120.0) - 22 * rain;
        double water = main - 30 - 9 * rain;
        // Taper stream influence beyond its confluence so both banks vary continuously.
        double tributary = Math.hypot(x - inletX(z), Math.max(0, HighwoodPlan.INLET_Z - z))
                + Math.max(0, offset);
        return new Column(Math.min(valley, tributary - 24 - 7 * rain), Math.min(water, tributary - 14));
    }

    static double fade(double value, double start, double end) {
        double t = Mth.clamp((value - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }
}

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

    static boolean banyans(int x, int z, double rain) {
        return Math.hypot(x + 212 + 18 * Math.sin(z / 39.0), .89 * (z - 34)) < 134 + 25 * rain
                || Math.hypot(x + 384 + 21 * Math.sin(z / 56.0), .70 * (z + 85)) < 105 + 24 * rain;
    }

    static boolean plums(int x, int z, double rain) {
        return Math.hypot((x - 229) * .78, z + 41 + 12 * Math.sin(x / 27.0)) < 95 + 23 * rain
                || Math.hypot((x - 343) * .76, z + 132 + 18 * Math.sin(x / 51.0)) < 90 + 23 * rain;
    }

    static boolean fireflies(int x, int z, double rain) {
        return Math.hypot(x + 221 + 21 * Math.cos(z / 44.0), (z - 354) * .83) < 125 + 28 * rain
                || Math.hypot(x + 389 + 18 * Math.cos(z / 66.0), (z - 452) * .69) < 94 + 24 * rain
                || Math.hypot(x - 398, z - 297 - 14 * Math.sin(x / 32.0)) < 87 + 19 * rain;
    }

    static double channel(int x) {
        return 746 + 135 * Math.sin(x / 307.0) - 62 * Math.cos(x / 135.0) + 28 * Math.sin(x / 55.0);
    }

    static double inletX(int z) {
        double t = Math.max(0, z - HighwoodPlan.INLET_Z);
        return HighwoodPlan.CREEK_X + 37 * Math.sin(t / 49) - 18 * Math.sin(t / 26);
    }

    // The upper tributary cuts down into the highwood, then opens into the main floodplain.
    static double gorgeWeight(int x, int z) {
        double along = fade(z, HighwoodPlan.INLET_Z + 16, HighwoodPlan.INLET_Z + 58)
                * (1 - fade(z, 592, 660));
        if (along == 0) return 0;
        return along * (1 - fade(Math.abs(x - inletX(z)), 63, 104));
    }

    // Two overlapping uplands. Their edges follow the hills rather than the trail centreline.
    static double uplandWeight(int x, int z) {
        // Keep the western fig shelf open for the old root walks and tapping ledges.
        if (z < -120 || z > 330 || x <= -48 || x > 260) return 0;
        double foothills = Math.hypot(x + 13 - 16 * Math.sin(z / 29.0), (z - 62) * .74);
        double quarry = Math.hypot(x - QuarryTrail.X + 14 * Math.sin(z / 37.0), z - QuarryTrail.Z + 11);
        return (1 - fade(Math.min(foothills, quarry), 66, 130)) * fade(x, -48, -12);
    }

    static double forestWeight(int x, int z) {
        return Math.max(gorgeWeight(x, z), uplandWeight(x, z));
    }

    static double creekWidth(int z, double rain) {
        // Leave room for the four-block noise cell to interpolate across a diagonal bend.
        double width = 4.8 + 1.1 * Math.sin(z / 12.0) + 0.7 * Math.sin(z / 5.5) + 1.3 * rain;
        return Math.max(4.6, width);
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
        double gorge = gorgeWeight(x, z);
        double halfWidth = Mth.lerp(gorge, 14, creekWidth(z, rain));
        double valleyWidth = Mth.lerp(gorge, 24 + 7 * rain, halfWidth + 3);
        double edge = Math.min(valley, tributary - valleyWidth);
        double lake = VeyraRelief.lakeEdge(x, z, rain);
        edge = Math.min(edge, lake - 4);
        water = Math.min(water, lake);
        if (z > 460) {
            // A backwater, then two branches cut through the floodplain to the sea.
            double pool = Math.hypot((x - 13) * .7, z - 557) - 40 - 5 * rain;
            double delta = fade(z, 624, 775);
            double axis = x - 33 - 48 * Math.sin(z / 77.0) - 12 * rain;
            double fork = Math.abs(Math.abs(axis) - 78 * delta) - 9 - 21 * delta;
            fork += Math.max(0, 652 - z);
            edge = Math.min(edge, Math.min(pool, fork - 28));
            water = Math.min(water, fork);
        }
        if (x > 174 && z >= 332 && z <= 484) {
            double pond = Math.hypot((x - 248) * .82, z - 408);
            edge = Math.min(edge, 10 + 58 * fade(pond, 22, 52) + fade(pond, 52, 57));
        }
        return new Column(edge, Math.min(water, tributary - halfWidth));
    }

    static double fade(double value, double start, double end) {
        double t = Mth.clamp((value - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }
}

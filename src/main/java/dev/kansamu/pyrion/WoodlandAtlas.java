package dev.kansamu.pyrion;

import net.minecraft.util.Mth;

/** Shared climate-to-geography mapping. No world access, mutable caches, or chunk loads. */
final class WoodlandAtlas {
    enum Habitat { HIGHWOOD, BANK, VALLEY }

    record Column(double toValley, double toWater, double toRiver, double gorge) {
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

    // Fold the east arm around the limestone spires, keeping both banks inside the forest.
    static double channel(int x) {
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

    static double inletX(int z) {
        if (z < HighwoodPlan.INLET_Z) {
            double west = -39 + 7 * Math.sin((z - 88) / 22.0) - 4 * Math.cos(z / 13.0);
            return Mth.lerp(fade(z, 240, HighwoodPlan.INLET_Z), west, HighwoodPlan.CREEK_X);
        }
        if (z < HighwoodPlan.FIRST_BEND) {
            double turn = Math.PI * fade(z, HighwoodPlan.INLET_Z, HighwoodPlan.FIRST_BEND);
            return HighwoodPlan.CREEK_X - 9 * Math.sin(turn);
        }
        double t = z - HighwoodPlan.FIRST_BEND;
        return HighwoodPlan.CREEK_X + 37 * Math.sin(t / 49) - 18 * Math.sin(t / 26);
    }

    // The upper tributary cuts down into the highwood, then opens into the main floodplain.
    static double gorgeWeight(int x, int z) {
        if (z < HighwoodPlan.INLET_Z) {
            return headwater(x, z, 18, 42);
        }
        double along = fade(z, HighwoodPlan.FIRST_BEND + 16, HighwoodPlan.FIRST_BEND + 58)
                * (1 - fade(z, 572, 619));
        if (along == 0) return 0;
        return along * (1 - fade(Math.abs(x - inletX(z)), 63, 104));
    }

    static double headwater(int x, int z, double core, double rim) {
        if (z <= 65 || z >= HighwoodPlan.INLET_Z || x < -120 || x > 120) return 0;
        double along = fade(z, 65, 91) * (1 - fade(z, 305, HighwoodPlan.INLET_Z));
        return along * (1 - fade(Math.abs(x - inletX(z)), core, rim));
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
        double weight = Math.max(gorgeWeight(x, z), uplandWeight(x, z));
        if (z < HighwoodPlan.INLET_Z || RegionMap.interior(x, z) < 0) return weight;
        double bank = Math.abs(z - channel(x));
        double grove = fade(bank, 12, 27) * (1 - fade(bank, 60, 94));
        double approach = fade(z, HighwoodPlan.INLET_Z, HighwoodPlan.INLET_Z + 19)
                * (1 - fade(Math.abs(x - inletX(z)), 34, 77));
        approach *= 1 - fade(z, HighwoodPlan.FIRST_BEND + 25, HighwoodPlan.FIRST_BEND + 68);
        return Math.max(weight, Math.max(.74 * grove, .86 * approach));
    }

    static double creekWidth(int z, double rain) {
        // Leave room for the four-block noise cell to interpolate across a diagonal bend.
        double width = 4.8 + 1.1 * Math.sin(z / 12.0) + 0.7 * Math.sin(z / 5.5) + 1.3 * rain;
        return Math.max(4.6, width);
    }

    static Column sample(int x, int z, double humidity) {
        double rain = Mth.clamp(humidity, -1, 1);
        double offset = z - channel(x);
        double river = riverEdge(x, z, offset, rain);
        double valley = river - 32 - 8 * Math.sin(x / 120.0) - 6 * rain;
        // Taper stream influence beyond its confluence so both banks vary continuously.
        double tributary = Math.hypot(x - inletX(z), Math.max(0, 92 - z))
                + Math.max(0, offset);
        double gorge = gorgeWeight(x, z);
        double halfWidth = Mth.lerp(gorge, 14, creekWidth(z, rain));
        if (z < HighwoodPlan.FIRST_BEND) {
            double mouth = fade(z, HighwoodPlan.INLET_Z, HighwoodPlan.FIRST_BEND);
            halfWidth = Mth.lerp(mouth, 9 + 2 * rain, halfWidth);
            double expansion = fade(z, 246, HighwoodPlan.INLET_Z);
            halfWidth = Mth.lerp(expansion, creekWidth(z, rain), halfWidth);
        }
        double valleyWidth = Mth.lerp(gorge, 24 + 7 * rain, halfWidth + 3);
        if (z < 92) valleyWidth *= fade(z, 0, 92);
        double edge = Math.min(valley, tributary - valleyWidth);
        double lake = VeyraRelief.lakeEdge(x, z, rain);
        edge = Math.min(edge, lake - 4);
        double water = Math.min(river, lake);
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
        return new Column(edge, Math.min(water, tributary - halfWidth), river, gorge);
    }

    static double fade(double value, double start, double end) {
        double t = Mth.clamp((value - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }
}

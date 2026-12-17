package dev.kansamu.pyrion;

import net.minecraft.util.Mth;
import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** Woodland landmarks participate in the same height queries as structure placement. */
final class VeyraRelief {
    private VeyraRelief() {}

    // A wooded islet breaks up the western lake. The eastern lake fills a narrow fault.
    static double lakeEdge(int x, int z, double rain) {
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

    static double height(int x, int z, double ground, double rain, double detail) {
        double lake = lakeEdge(x, z, rain);
        if (lake < 51) {
            double rock = x > 0 ? 31 : 13;
            double shore = 53 + 13 * fade(lake, -17, 6) + 2 * detail;
            double wall = rock * fade(lake, 5, 27) * (.86 + .45 * rain + .36 * detail);
            return Mth.lerp(fade(lake, 25, 51), shore + wall, ground);
        }
        if (z < -40) {
            double pass = Math.abs(x + 72 + 22 * Math.sin(z / 37.0) + 12 * rain);
            double crest = Math.abs(z + 151 + 19 * Math.sin(x / 88.0) + 12 * rain);
            double rise = (1 - fade(crest, 6, 75)) * (1 - fade(Math.abs(x + 65), 112, 247));
            ground += rise * fade(pass, 8, 62) * (52 + 19 * detail + 13 * rain);
            double orchard = Math.hypot((x - 339) * .75, z + 136 + 11 * rain);
            ground = Mth.lerp(fade(orchard, 25, 85), 71 + 3 * detail + orchard * .06, ground);
        }
        if (x > 240 && z > 370) {
            double d = Math.hypot((x - 378) * .79, z - 483);
            double flutes = Math.sin(.059 * x + rain) * Math.cos(.062 * z + detail);
            double pillars = fade(flutes + .21 * detail, .01, .72);
            return ground + (1 - fade(d, 48, 94)) * (5 + 53 * pillars);
        }
        return ground;
    }

    static double openness(int x, int z) {
        double meadow = Math.hypot((x - 339) * .75, z + 136);
        double lookout = Math.hypot(x + 451, z - 18);
        return fade(Math.min(meadow, lookout), 17, 62);
    }
}

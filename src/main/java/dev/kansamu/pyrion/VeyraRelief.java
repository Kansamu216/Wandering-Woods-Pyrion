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

    // Carve after the lake rims and limestone spires so neither can dam a channel.
    static double valley(int x, int z, double ground, WoodlandAtlas.Column column, double rain, double detail) {
        double edge = column.toWater();
        if (z <= 305 || edge >= 104) return ground;
        // The western arm of the main river cuts through the last canyon shoulder.
        double gorge = column.gorge() * fade(column.toRiver(), 2, 46);
        double valley = fade(z, 305, 352) * (1 - fade(edge, 42, 92));
        double fold = ForestFloor.noise(0x45d1L, x + rain * 22, z + detail * 15, 46);
        double spur = ForestFloor.noise(0x72afL, x + fold * 9, z + rain * 6, 17);
        double bluff = fade(fold + .52 * spur + .54 * rain, -.49, .47);
        double shoal = 64.1 + 1.6 * detail + 1.35 * spur;
        double bed = Mth.lerp(fade(edge, -14, 3), 53 + 2.8 * detail, shoal);
        // Offset the two lips independently. Side gullies cut into the slope, leaving
        // narrow benches for trees without pinching the river or raising the shoals.
        double seam = ForestFloor.noise(0x4d91L, x - 11 * spur, z + 8 * fold, 10);
        double gully = fade(spur - .46 * seam, .23, .85);
        double toe = Math.max(4, 11 + 6 * seam - 6 * bluff + 6 * gully);
        double rise = fade(edge, toe, toe + 19 - 12 * bluff);
        double shoulder = fade(edge + 8 * spur - 5 * seam, 25, 42 + 9 * fold);
        double outcrop = rise * (6 + 19 * bluff + 3 * seam) + shoulder * (8 + 6 * rain + 5 * spur);
        outcrop *= 1 - .55 * gully;
        // Let the estuary open into low, reed-covered islands below the last turn.
        double delta = fade(z, 608, 710) * (1 - fade(Math.abs(x - 36), 72, 173));
        double floodplain = bed + outcrop * (1 - .84 * delta);
        double rim = Math.max(floodplain, ground);
        double bankBlend = fade(edge, toe, toe + 26 - 9 * bluff);
        double river = Mth.lerp(valley, ground, Mth.lerp(bankBlend, floodplain, rim));
        if (gorge <= 0) return river;

        double signed = x - WoodlandAtlas.inletX(z);
        double bank = Math.abs(signed) - WoodlandAtlas.creekWidth(z, rain);
        double bend = Math.sin(z / 16.0 + 2 * rain) * Math.signum(signed);
        double shelf = 63.65 + .8 * detail + .35 * Math.sin(x * .52 + z * .31);
        double stream = Mth.lerp(fade(bank, -3.8, 2.5), 60.1 + .6 * detail, shelf);
        // Allow the bridge trunks to stand on a low terrace, then stack two offset rock faces.
        double terrace = Math.max(9, 12 + 4 * bend + 3 * detail + 2 * spur + 4 * seam);
        double ledge = fade(bank, terrace, terrace + 12 + 5 * bend);
        double scarp = fade(bank + 6 * spur - 5 * seam, 29, 43 + 5 * bend);
        double lower = ledge * (14 + 7 * detail - 4 * bend + 5 * spur) * (1 - .47 * gully);
        double upper = scarp * (10 + 21 * bluff + 7 * rain + 5 * seam);
        double canyon = stream + lower + upper + 6 * fade(bank, 29, 67);
        return Mth.lerp(gorge, river, canyon);
    }

    static double openness(int x, int z) {
        double meadow = Math.hypot((x - 339) * .75, z + 136);
        double lookout = Math.hypot(x + 451, z - 18);
        return fade(Math.min(meadow, lookout), 17, 62);
    }
}

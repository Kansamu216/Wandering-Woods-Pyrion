package dev.kansamu.pyrion;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/** Shared by the quart biome sampler and the block-resolution cave pass. Heights are solid blocks. */
final class Underwood {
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
        return Math.abs(x - QuarryTrail.X) <= 23 && Math.abs(z - QuarryTrail.Z) <= 23;
    }

    static boolean rockFace(int x, int z) {
        return Math.abs(x - 160 - 13 * Math.sin((z - 300) / 16.0)) < 16 && Math.abs(z - 300) < 48;
    }

    // Three narrow cuts follow the bends of the east fault. Reserve their lips before
    // growing buttresses so a flowering exposure survives even in a deeply folded wall.
    static int faultDistanceSq(int x, int z) {
        int bend = Math.clamp(Math.floorDiv(z - 286, 28), -1, 1);
        int dx = x - (160 + 13 * bend);
        int dz = z - (300 + 28 * bend);
        return 3 * dx * dx + dz * dz;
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
        double gallery = 28 - .61 * trunk + rubble * WoodlandAtlas.fade(trunk, 9, 24);
        double landing = 14 - .72 * Math.hypot(x - 80, z - 205) + rubble;
        double bank = -20 - .88 * Math.hypot(x - SINK_X, z - SINK_Z) + rubble;
        double floor = Math.max(bed, Math.max(bank, Math.max(gallery, landing)));
        double channel = 334 + 21 * Math.sin((x + 3) * .024) + 8 * Math.sin(x * .058) + 5 * rain;
        double tributary = 25 + 26 * Math.sin((z - 152) / 37.0) + 8 * rain;
        double ribbon = Math.min(Math.hypot(z - channel, Math.max(0, Math.abs(x + 16) - 134)),
                Math.hypot(x - tributary, Math.max(0, 164 - z) + Math.max(0, z - 341)));
        double beach = ribbon + (4.7 * crag + 1.8 * chip) * WoodlandAtlas.fade(ribbon, 3, 11);
        double shore = WoodlandAtlas.fade(beach, 8, 32);
        floor = Mth.lerp(shore, WATER - 5 + .43 * beach + fold, floor);
        double sandbar = Math.hypot(x - 30, z - 360);
        floor = Mth.lerp(WoodlandAtlas.fade(sandbar, 3, 9), WATER, floor);
        double outflow = Math.hypot(x - SINK_X, z - SINK_Z);
        floor = Mth.lerp(WoodlandAtlas.fade(outflow, 6, 18), -21, floor);
        // Protect the existing shaft and give the east portal a level sill.
        if (x <= 80 && x >= 70 && Math.abs(z - 205) <= 4) floor = 14 - (80 - x) / 2;
        double rim = shelf + 6 * crag + chip;
        double hollow = -39 + WoodlandAtlas.fade(shelf, 8, 36) * (rubble + 2 * fold);
        floor = Mth.lerp(WoodlandAtlas.fade(rim, 32, 65), hollow, floor);
        double cliff = x - 160 - 13 * Math.sin((z - 300) / 16.0);
        double outcrop = -49 + Mth.clamp((cliff + 3 * crag) * 2.7, -32, 39) + 3 * fold + rubble;
        double outcropWeight = 1 - WoodlandAtlas.fade(Math.hypot(cliff, (z - 300) * .55), 14, 35);
        floor = Mth.lerp(outcropWeight, floor, Math.max(floor, outcrop));
        if (x >= -163 && x < 80 && Math.abs(z - bridgeZ(x)) < 12) {
            double edge = WoodlandAtlas.fade(Math.abs(z - bridgeZ(x)), 3, 12);
            floor = Mth.lerp(edge, Math.min(floor, bridgeY(x) - 4), floor);
        }
        double vault = 21 + 5 * fold + 8 * rain + 11 * RELIEF.getValue(z * .022, -x * .022) - rubble;
        double roof = Math.min(MAX_ROOF, Math.max(floor + 12, vault));
        if (outflow < 18) roof = Mth.lerp(WoodlandAtlas.fade(outflow, 7, 18), 30, roof);
        // Steep scarps alternate with shallower collapses. The toe and cap recede independently.
        double toe = 1 - WoodlandAtlas.fade(hall, 0, .19 + .10 * crag);
        double cap = 1 - WoodlandAtlas.fade(hall, 0, .23 - .11 * crag);
        double span = roof - floor;
        return new Column(Mth.floor(floor + .48 * span * toe), Mth.floor(roof - .52 * span * cap),
                ribbon <= 44, 1 - WoodlandAtlas.fade(hall, .06, .32));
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

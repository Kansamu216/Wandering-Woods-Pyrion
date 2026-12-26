package dev.kansamu.pyrion.common.world;

import dev.kansamu.pyrion.common.math.MathSupport;

/** Block coordinates shared by terrain, biome selection and travel. East and south are exclusive. */
public final class RegionMap {
    public static final int SIDE = 3072;
    public static final int WEST = -2560;
    public static final int NORTH = -256;
    public static final int EAST = WEST + SIDE;
    public static final int SOUTH = NORTH + SIDE;

    public enum Region {
        VEYRA, ELAN, SOVA, LOSSA, CANYON, OUTER
    }

    private RegionMap() {
    }

    public static double outer(double x, double z) {
        return Math.min(Math.min(x - WEST, EAST - x), Math.min(z - NORTH, SOUTH - z));
    }

    public static double forestWest(double z) {
        return -517 + 32 * Math.sin(z / 109) + 17 * Math.cos(z / 49) + 8 * Math.sin(z / 23);
    }

    public static double forestSouth(double x) {
        return 752 + 43 * Math.cos((x - 45) / 115) - 23 * Math.cos(x / 56) + 10 * Math.sin(x / 31);
    }

    public static double interior(double x, double z) {
        double edge = outer(x, z);
        if (x >= -410 && z <= 630) {
            return Math.min(edge, 40);
        }
        return Math.min(edge, Math.min(x - forestWest(z), forestSouth(x) - z));
    }

    public static double snowline(double x) {
        return 308 + 1220 * MathSupport.fade(-x, 530, 1500)
                + 270 * MathSupport.fade(-x, 1300, 2340)
                + 86 * Math.sin(x / 166) + 31 * Math.cos(x / 61);
    }

    // Inland distance from the two ridges that shelter the springs. Lossa cuts off the eastern end.
    public static double thermal(double x, double z) {
        double west = -906 - .43 * (z - 1450) + 108 * Math.cos(z / 171) + 36 * Math.sin(z / 67);
        double north = 1335 - .39 * (x + 450) + 63 * Math.cos(x / 111) + 20 * Math.cos(x / 33);
        return Math.min(x - west, z - north);
    }

    // Positive inside Lossa. The beach continues from the ice shelf to the thermal estuary.
    public static double shore(double x, double z) {
        double iceShelf = -706 + .27 * (z - 776) + 83 * Math.sin((z - 900) / 186) + 36 * Math.sin(z / 78);
        return Math.min(z - forestSouth(x), x - iceShelf);
    }

    public static Region at(double x, double z) {
        if (x < WEST || x >= EAST || z < NORTH || z >= SOUTH) {
            return Region.OUTER;
        }
        if (x >= forestWest(z) && z < forestSouth(x)) {
            return Region.VEYRA;
        }
        if (shore(x, z) >= 0) {
            return Region.LOSSA;
        }
        if (thermal(x, z) >= 0) {
            return Region.CANYON;
        }
        return z < snowline(x) ? Region.ELAN : Region.SOVA;
    }
}

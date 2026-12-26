package dev.kansamu.pyrion;

import net.minecraft.util.Mth;

import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** The same cross section drives the density router, the sediment bands and the tree line. */
final class CanyonValleys {
    private CanyonValleys() {}

    enum Heat { SHADE, SPRING, FURNACE }

    // Heads of the tributaries. The sign of the bend also chooses the sheltered bank.
    private record Head(int x, int z, int bend, int radius, Heat heat) {}

    private static final Head[] HEADS = {
            new Head(-638, 1700, 14, 19, Heat.SPRING),
            new Head(-954, 1840, -16, 23, Heat.SHADE),
            new Head(-582, 1930, 10, 16, Heat.FURNACE),
            new Head(-458, 2068, -17, 26, Heat.SHADE),
            new Head(-980, 2176, 15, 17, Heat.FURNACE),
            new Head(-404, 2312, -13, 21, Heat.SPRING),
            new Head(-1152, 2432, -20, 26, Heat.SHADE),
            new Head(-352, 2450, 17, 18, Heat.FURNACE),
            new Head(-1104, 2592, 18, 23, Heat.SPRING),
            new Head(-432, 2652, -23, 25, Heat.SHADE),
            new Head(-1332, 2684, -14, 21, Heat.FURNACE)
    };

    record Section(Heat heat, int along, int side, double across, double edge, double radius) {
        int landmark() {
            return switch (heat) {
                case SHADE -> 19;
                case SPRING -> 16;
                case FURNACE -> 6;
            };
        }

        boolean lane() {
            return along < -12 && Math.abs(across) <= 4;
        }
    }

    // along increases away from the river. Widen the last bend into an asymmetric bowl.
    static Section section(int x, int z, double river) {
        int direction = x > river ? 1 : -1;
        for (Head head : HEADS) {
            if (Math.abs(z - head.z) > 82 || (head.x + 800) * direction <= 0) continue;
            int dx = x - head.x;
            int along = dx * direction;
            if (along > 80) continue;
            int side = (z - head.z) * Integer.signum(head.bend);
            double swing = head.bend * Math.sin(dx / 46.0) + 6 * Math.sin(dx / 17.0);
            double across = z - head.z - swing;
            double radius = Math.sqrt(.53 * dx * dx + Mth.square(z - head.z - .35 * swing));
            double throat = Math.abs(across) - 10 - 2.6 * Math.sin(dx / 22.0);
            double edge = Math.min(Math.max(throat, along), radius - head.radius);
            if (edge < 28) return new Section(head.heat, along, side, across, edge, radius);
        }
        return null;
    }

    // Hold the old arch, kiln, seam approach and mapped emberthorn stand out of the cuts.
    static double interior(int x, int z, double distance) {
        if (distance <= 11) return 0;
        double weight = fade(distance, 11, 21);
        if (Math.abs(x + 800) < 112) {
            weight *= fade(Math.max(Math.abs(x + 800) - 56, Math.abs(z - 2250)), 35, 55);
            weight *= fade(Math.max(Math.abs(x + 824), Math.abs(z - 1976)), 16, 28);
        }
        if (Math.abs(z - 2373) < 50) {
            weight *= fade(Math.max(Math.abs(x + 710) - 36, Math.abs(z - 2373)), 31, 48);
        }
        if (Math.abs(z - 2120) < 38) {
            weight *= fade(Math.max(Math.abs(x + 952), Math.abs(z - 2120)), 20, 36);
        }
        return weight * fade(RegionMap.thermal(x, z), 54, 88)
                * fade(-RegionMap.shore(x, z), 48, 85) * fade(RegionMap.outer(x, z), 44, 84);
    }

    static double relief(int x, int z, double river, double ground, double rib, double ledge, double detail) {
        double distance = Math.abs(x - river);
        double weight = interior(x, z, distance);
        if (weight == 0) return ground;

        // Erosion separates fins on the high shoulders. Keep broad saddles between groups.
        double flutes = ForestFloor.noise(0x731aL, x + 8 * ledge, z * 1.6 + 5 * rib, 21);
        double crown = fade(ledge + .48 * rib, -.26, .48) * fade(distance, 64, 122);
        double fins = fade(flutes, .16, .68) * (17 + 9 * rib) + 8 * fade(flutes, .56, .79);
        double plateau = ground + crown * fins;
        Section cut = section(x, z, river);
        if (cut == null) return Mth.lerp(weight, ground, plateau);

        double edge = cut.edge + 3 * rib;
        double wall = fade(edge, 0, 21 + 4 * ledge);
        double bench = 5 * fade(edge, -3, 6) + 7 * fade(edge, 10, 16);
        double floor = 65.1 + 1.3 * rib + .85 * detail;
        if (cut.heat == Heat.FURNACE) {
            floor += 15 * fade(distance, 24, 118) + 3 * fade(cut.along, -57, -12);
        } else {
            // Let the dimension fill the depression. No perched water or artificial retaining wall.
            double rim = cut.radius + 2.4 * rib + 1.1 * detail;
            double shore = cut.heat == Heat.SHADE ? 14 : 10;
            floor = Mth.lerp(fade(rim, shore - 6, shore + 5), 58.8 + rib, floor);
            // Anchor the mineral lip and fossil above water even between four-block density samples.
            double ledgeDistance = Math.max(Math.abs(cut.along), Math.abs(cut.side - cut.landmark()));
            floor = Mth.lerp(fade(ledgeDistance, 4, 10), 65.4 + .55 * rib, floor);
        }
        double slope = Mth.lerp(wall, floor + bench, plateau);
        return Mth.lerp(weight, ground, slope);
    }
}

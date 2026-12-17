package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import dev.kansamu.pyrion.RootPitLayout.Out;
import dev.kansamu.pyrion.RootPitLayout.Material;
import static dev.kansamu.pyrion.RootPitLayout.key3;
import static dev.kansamu.pyrion.RootPitLayout.key3Y;
import static dev.kansamu.pyrion.RootPitLayout.key3X;
import static dev.kansamu.pyrion.RootPitLayout.MIN_Y;
import static dev.kansamu.pyrion.RootPitLayout.Material.*;

/** A dry limestone fissure winding down from the east shore into a buried root chamber. */
final class RootHollow {
    record Step(int x, int y, int z) {}
    static final List<Step> PATH = descent();

    private RootHollow() {}

    private static List<Step> descent() {
        List<Step> path = new ArrayList<>();
        int x = 9, z = 5;
        path.add(new Step(x, -26, z));
        for (int[] bend : new int[][]{{10, -5}, {6, -12}, {-3, -13}, {-10, -9}, {-12, -2}, {-8, 4}, {-4, 5}}) {
            int startX = x, startZ = z;
            int length = Math.abs(bend[0] - x) + Math.abs(bend[1] - z);
            for (int i = 1; i <= length; i++) {
                int target = startX + (int)Math.round((bend[0] - startX) * i / (double)length);
                if (x != target) x = target;
                else z += Integer.signum(bend[1] - z);
                path.add(new Step(x, -26 - Math.min(38, (path.size() * 3 + 2) / 5), z));
            }
        }
        return List.copyOf(path);
    }

    static boolean mouth(int x, int z) {
        return x >= 8 && x <= 11 && z >= -4 && z <= 5;
    }

    static void carve(Out out) {
        for (int x = -19; x <= 19; x++) {
            for (int z = -19; z <= 19; z++) {
                double radius = Math.hypot(x - 1, (z - 2) * 1.14);
                double fold = Math.sin(x * .56 + z * .25) + .73 * Math.cos(z * .83 - x * .21);
                int floor = -65 + (int)Math.round(.55 * fold + Math.max(0, radius - 6) * .34);
                int roof = -45 - (int)Math.round(radius * radius * .061 + 1.4 * fold);
                if (radius < 17) {
                    for (int y = floor - 2; y <= roof + 2; y++) {
                        double layer = y + 2.3 * fold + x * .35;
                        Material stone = layer < -61 || layer > -55 && layer < -52 ? DUSK_SLATE : TUFF;
                        if (y == floor) stone = fold > -.35 ? MOSS : fold < -1.1 ? CREEKSTONE : DUSK_SLATE;
                        if (y > floor && y < roof) stone = AIR;
                        out.put(x, y, z, stone);
                    }
                    if (roof - floor > 5) decorate(out, x, z, floor, roof, fold);
                }
            }
        }
        for (int i = 0; i < PATH.size(); i++) {
            Step p = PATH.get(i);
            int head = 4 + (int)Math.round(1.3 * Math.sin(.44 * i));
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int x = p.x + dx, z = p.z + dz;
                    if (dx * dx + dz * dz > 5) continue;
                    for (int y = p.y - 2; y <= p.y + head + 1; y++) {
                        if (y >= -27 && !mouth(x, z)) continue;
                        boolean inside = dx * dx + dz * dz <= 2 && y >= p.y && y <= p.y + head;
                        if (inside) out.put(x, y, z, AIR);
                        else if (out.get(x, y, z) == null) {
                            double seam = y + 1.8 * Math.sin(.6 * x + .34 * z);
                            out.put(x, y, z, seam < -48 ? DUSK_SLATE : seam > -36 ? CREEKSTONE : TUFF);
                        }
                    }
                }
            }
        }
        // Open a continuous shore approach, including the low roots at the lip.
        for (int x = 7; x <= 9; x++) {
            for (int y = -25; y <= -23; y++) out.put(x, y, 5, AIR);
            if (x < 9) out.put(x, -26, 5, MOSS);
        }
        for (int i = 0; i < PATH.size(); i++) {
            Step p = PATH.get(i);
            for (int y = p.y; y <= p.y + 2; y++) out.put(p.x, y, p.z, AIR);
            double damp = Math.sin(p.x * .43 - p.z * .24) + .52 * Math.cos(p.y * .48);
            out.put(p.x, p.y - 1, p.z, damp > .31 ? MOSS : TUFF);
            if (i == 10 || i == 21 || i == 32 || i == 43 || i == 52) lightBend(out, p);
        }
    }

    // In the last bends the roof opens into the chamber. Hang only from an actual lintel.
    private static void lightBend(Out out, Step p) {
        int anchor = p.y + 4;
        while (anchor < p.y + 9 && anchor < -28 && out.get(p.x, anchor, p.z) == AIR) anchor++;
        Material support = out.get(p.x, anchor, p.z);
        if (support != CREEKSTONE && support != TUFF && support != DUSK_SLATE && support != ROOT_Y) return;
        for (int y = p.y + 4; y <= anchor; y++) out.put(p.x, y, p.z, ROOT_Y);
        out.put(p.x, p.y + 3, p.z, BLOOM);
    }

    private static void decorate(Out out, int x, int z, int floor, int roof, double fold) {
        int roll = Math.floorMod(x * 2377 + z * 1171 + x * z * 31, 101);
        double root = Math.min(Math.hypot(x - 7, z + 2), Math.hypot(x + 6, z - 7));
        double vein = Math.abs(x - 3.5 * Math.sin(z * .38));
        if (root < 2.1) {
            for (int y = floor + 1; y <= roof; y++) out.put(x, y, z, ROOT_Y);
            return;
        }
        boolean bark = root < 4.6;
        if (bark || vein < 2.2) {
            double depth = bark ? (4.6 - root) * 2.2 : (2.2 - vein) * 2.7;
            int length = Math.min(roof - floor - 4, 2 + (int)Math.max(0, depth + fold) + roll % 2);
            for (int h = 0; h < length; h++) {
                Material tip = h >= length - 2 ? DUSK_SLATE : CALCITE;
                out.put(x, roof - h, z, bark ? ROOT_Y : tip);
            }
            if (bark && fold > .22 && roll < 30) out.put(x, roof - length, z, roll < 6 ? ROOT_LAMP : BLOOM);
            else if (!bark && vein < .9 && roll < 24) out.put(x, roof - length, z, HANGING_RING_BLOOM);
        }
        if (root < 3.4 && fold > -.6) {
            out.put(x, floor + 1, z, ROOT_X);
            if (root < 2.8) out.put(x, floor + 2, z, ROOT_Y);
        } else if (root < 5.6 && fold > -.35) {
            out.put(x, floor, z, MOSS);
            if (roll < 46) out.put(x, floor + 1, z, fold > .67 ? ROOT_BLOOM : FROND);
        } else if (vein < 1.5) {
            out.put(x, floor, z, DUSK_SLATE);
            if (vein < .8 && fold > .12) {
                out.put(x, floor + 1, z, CALCITE);
                if (fold > .94) out.put(x, floor + 2, z, RING_BLOOM);
            }
        } else if (fold > .05 && roll < 35) {
            out.put(x, floor + 1, z, fold > .74 ? FROND : CARPET);
        }
    }

    static void verify(List<String> errors, Map<Long, Material> full) {
        Step last = PATH.getFirst();
        for (Step p : PATH) {
            Material floor = full.get(key3(p.x, p.y - 1, p.z));
            if (floor != MOSS && floor != TUFF || Math.abs(p.y - last.y) > 1)
                errors.add("broken hollow footing " + p);
            for (int h = 0; h < 3; h++) if (full.get(key3(p.x, p.y + h, p.z)) != AIR)
                errors.add("blocked hollow descent " + p);
            last = p;
        }
        if (key3Y(key3(-1, MIN_Y, 2)) != MIN_Y || key3X(key3(-1, MIN_Y, 2)) != -1)
            errors.add("local coordinate overflow below the shaft");
        if (last.y != -64) errors.add("hollow path misses cavern " + last);
    }
}

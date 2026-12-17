package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Deterministic local-coordinate layout of the highwood root pit.
 *
 * <p>This class owns the single copy of the A..H route, the return loop, the decks, the
 * ladder, the ores and the two west wall recesses (one sealed rain cache, one ripe resin
 * knot). Both the structure piece and the game test read it, so the result does not depend
 * on chunk order, world state or random seeds. Nothing here touches a level; the piece
 * turns {@link Material} into block states at placement time.</p>
 *
 * <p>Local space: origin is the pit centre at entrance foot level, +X east, +Z south.
 * Y is the player's feet, floors sit at Y-1. Every position is inside
 * [-22, 21] x [-70, 4] x [-22, 21].</p>
 */
final class RootPitLayout {
    enum Material {
        AIR, DEEPSLATE, COBBLE, TUFF, POLISHED_DIORITE, CALCITE, COARSE_DIRT,
        ANDESITE, STONE, MOSS, MOSSY_ROCK, ROOTED, LEAF, AZALEA, FERN, CARPET, WATER,
        ROOT_X, ROOT_Y, ROOT_Z, BLOOM, FROND, VINE, VINE_TIP, BERRIES, SHROOMLIGHT,
        CREEKSTONE, DUSK_SLATE, CHIME_STONE, ROOT_BLOOM, RING_BLOOM, HANGING_RING_BLOOM, ROOT_LAMP,
        PLANK, DARK_PLANK, DARK_LOG, FENCE, LANTERN, LADDER,
        LOG_Y, LOG_X, LOG_Z, RING_ORE, PYRION_ORE, RICH_ORE, IRON, COPPER, COAL, TRAIL, SPUR,
        /** Sealed rich {@code RainCache}, front to the east, i.e. to the west descent. */
        RAIN_CACHE_EAST, ROOT_CACHE_EAST,
        /** Ripe {@code SapKnot}, mounted on a bannerfig log and facing the west descent. */
        SAP_KNOT_EAST
    }

    interface Sink {
        void put(int x, int y, int z, Material material);
    }

    static final int MIN_X = -22, MAX_X = 21, MIN_Z = -22, MAX_Z = 21, MIN_Y = -70, MAX_Y = 4;

    private static final int BOTTOM = -27;
    private static final int LADDER_X = -3, LADDER_Z = -18;

    /** The first two blocks face the walk. The third is the start of the buried seam. */
    static final int[][] CLUSTERS = {
        {-16, -6, -8, -1, 0, 0},
        {-16, -9, 4, -1, 0, 0},
        {14, -16, 3, 1, 0, 0},
        {2, -22, -12, 0, 0, -1}
    };

    // The three other workings follow the south and east roots and the west bridge landing.
    private static final int[][] PYRION_FACES = {
        {4, -14, 15, 0, 0, 1},
        {15, -19, -6, 1, 0, 0},
        {-16, -11, 10, -1, 0, 0}
    };

    /**
     * Both west-wall fixtures live in the inner skin of the west wall (local x=-17), one course
     * inside the x=-18 outer shell. That outer shell is never hollowed, so the pit stays
     * watertight, and each niche is only one block deep.
     *
     * <p>The third route segment descends south along the west wall from z=-16 to z=12. Its
     * centre line is x=-14, its road is x=-15..-13, the balustrade is the x=-16 course and the
     * pale mineral face is x=-17. The niche is a single recess: pale calcite shelf at y=-2, the
     * cache or lamp at y=-1 and one clear cell at y=0, all closed by the wall's own lintel at
     * y=1. Every cell of it is written by this layout, so the recess is deterministic and does
     * not depend on what the terrain happens to leave above the shell. A player keeps the eye
     * at feet+1.62, so the whole front of the niche is clickable from all three road columns
     * at 2-4 blocks.</p>
     */
    static final int CACHE_X = -17, CACHE_Y = -1, CACHE_Z = -13;
    /** Clear cells carved above the cache: one, so the wall's own lintel closes the niche. */
    static final int CACHE_AIR = 1;
    /** The lamp stands on the same pale shelf, one cell south of the cache. */
    static final int CACHE_LAMP_Z = CACHE_Z + 1;
    /** Short pale calcite shelf under the niche, reading as the pale-rib cue. */
    static final int CACHE_SHELF_Z0 = CACHE_Z - 1, CACHE_SHELF_Z1 = CACHE_Z + 1;

    /**
     * The ripe resin knot, earlier on the same descent (z=-16 is the segment start), so it is
     * met before the cache. It is grown from a real bannerfig trunk written into the outer
     * shell behind it; {@code SapKnot.canSurvive} accepts exactly that block and nothing else.
     */
    static final int KNOT_X = -17, KNOT_Y = -1, KNOT_Z = -16;
    static final int KNOT_SUPPORT_X = KNOT_X - 1;

    static final List<int[]> ROUTE = new ArrayList<>();
    /** Exact walk cells (x,y,z), so a lower loop may run under an upper terrace. */
    private static final TreeSet<Long> WALK = new TreeSet<>();
    private static final TreeSet<Long> RAIL = new TreeSet<>();

    private record Segment(int x, int y, int z, int dx, int dz, int length, int[] drops) {}

    private static final Segment[] SEGMENTS = {
        new Segment(0, 0, -22, 0, 1, 6, new int[]{}),
        new Segment(0, 0, -16, -1, 0, 14, new int[]{3, 6, 9, 12}),
        new Segment(-14, -4, -16, 0, 1, 28, new int[]{4, 8, 12, 16, 20, 24}),
        new Segment(-14, -10, 12, 1, 0, 26, new int[]{4, 9, 14}),
        new Segment(12, -13, 12, 0, -1, 22, new int[]{3, 6, 9, 12, 15, 18, 20}),
        new Segment(12, -20, -10, -1, 0, 20, new int[]{4, 8, 12, 16}),
        new Segment(-8, -24, -10, 0, 1, 10, new int[]{3, 7})
    };

    static {
        for (Segment s : SEGMENTS) {
            for (int i = 0; i <= s.length; i++) {
                int y = s.y - dropsAt(s.drops, i);
                int x = s.x + s.dx * i;
                int z = s.z + s.dz * i;
                route(x, y, z);
                if (s.dx == 0) {
                    walk(x - 1, y, z);
                    walk(x, y, z);
                    walk(x + 1, y, z);
                } else {
                    walk(x, y, z - 1);
                    walk(x, y, z);
                    walk(x, y, z + 1);
                }
            }
        }
        for (int i = 1; i < SEGMENTS.length; i++) {
            Segment s = SEGMENTS[i];
            pad(s.x, s.y, s.z);
        }
        pad(-8, -26, 0);
        loop();
        landing();
        buildRails();
    }

    private RootPitLayout() {}

    // ---------------------------------------------------------------- route data

    private static int dropsAt(int[] drops, int step) {
        int n = 0;
        for (int drop : drops) if (drop <= step) n++;
        return n;
    }

    private static void route(int x, int y, int z) {
        if (!ROUTE.isEmpty()) {
            int[] last = ROUTE.get(ROUTE.size() - 1);
            if (last[0] == x && last[1] == y && last[2] == z) return;
        }
        ROUTE.add(new int[]{x, y, z});
    }

    private static void walk(int x, int y, int z) {
        WALK.add(key3(x, y, z));
    }

    private static void pad(int x, int y, int z) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) walk(x + dx, y, z + dz);
    }

    private static void loop() {
        walk(-9, -26, 0); route(-9, -26, 0);
        walk(-10, -26, 0); route(-10, -26, 0);
        walk(-11, -26, 0); route(-11, -26, 0);
        walk(-10, -26, -1);
        for (int z = -1; z >= -18; z--) {
            walk(-11, -26, z);
            route(-11, -26, z);
        }
        walk(-10, -26, -17);
        for (int x = -10; x <= -4; x++) {
            walk(x, -26, -18);
            route(x, -26, -18);
        }
        route(-3, -26, -18);
    }

    private static void landing() {
        walk(-2, 0, -18);
        walk(-2, 0, -19);
        walk(-1, 0, -19);
        walk(0, 0, -19);
    }

    private static void buildRails() {
        for (int i = 1; i < SEGMENTS.length; i++) {
            Segment s = SEGMENTS[i];
            for (int j = 0; j <= s.length; j++) {
                int y = s.y - dropsAt(s.drops, j);
                int x = s.x + s.dx * j;
                int z = s.z + s.dz * j;
                if (s.dx == 0) {
                    rail(x - 2, y, z);
                    rail(x + 2, y, z);
                } else {
                    rail(x, y, z - 2);
                    rail(x, y, z + 2);
                }
            }
        }
        // The broken entrance frame leaves the ladder landing clear.
        for (int z = -18; z <= -16; z++) {
            rail(-2, 0, z);
            rail(2, 0, z);
        }
        // Corner platforms: outside edges and the four diagonal cells.
        for (int i = 1; i < SEGMENTS.length; i++) {
            Segment s = SEGMENTS[i];
            for (int d = -1; d <= 1; d++) {
                rail(s.x + d, s.y, s.z - 2);
                rail(s.x + d, s.y, s.z + 2);
                rail(s.x - 2, s.y, s.z + d);
                rail(s.x + 2, s.y, s.z + d);
            }
            rail(s.x - 2, s.y, s.z - 2);
            rail(s.x - 2, s.y, s.z + 2);
            rail(s.x + 2, s.y, s.z - 2);
            rail(s.x + 2, s.y, s.z + 2);
        }
    }

    private static void rail(int x, int y, int z) {
        if (x * x + z * z < 17 * 17) RAIL.add(key3(x, y, z));
    }

    // The layout is fixed. Compile the complete cave once, before clipping it for each chunk.
    private static final int WIDTH = MAX_X - MIN_X + 1;
    private static final int DEPTH = MAX_Z - MIN_Z + 1;
    private static final int HEIGHT = MAX_Y - MIN_Y + 1;

    static final class Out {
        private final Material[] cells = new Material[WIDTH * HEIGHT * DEPTH];

        private static int index(int x, int y, int z) {
            return ((x - MIN_X) * DEPTH + z - MIN_Z) * HEIGHT + y - MIN_Y;
        }

        Material get(int x, int y, int z) {
            return cells[index(x, y, z)];
        }

        void put(int x, int y, int z, Material m) {
            if (x >= MIN_X && x <= MAX_X && y >= MIN_Y && y <= MAX_Y && z >= MIN_Z && z <= MAX_Z)
                cells[index(x, y, z)] = m;
        }
    }

    private static int variation(int x, int y, int z) {
        int n = x * 73856093 ^ z * 19349663 ^ y * 83492791;
        n = (n ^ (n >>> 16)) * 0x45d9f3b;
        return (n ^ (n >>> 16)) & 255;
    }

    private static Material rock(int x, int y, int z) {
        double band = y + 1.8 * Math.sin(x * .27 + z * .18) + Math.cos(z * .53) + variation(x, y, z) * .005;
        if (band > -24 && band < -20 || band > -12 && band < -10) return Material.DUSK_SLATE;
        if (band < -21) return variation(x, y, z) < 55 ? Material.COBBLE : Material.DEEPSLATE;
        if (band < -16 || band > -9 && band < -6) return Material.TUFF;
        return Math.sin(x * .49 + y * .84) + Math.cos(z * .71) > .45 ? Material.ANDESITE : Material.STONE;
    }

    private static void cavern(Out out) {
        for (int x = MIN_X; x <= MAX_X; x++) {
            for (int z = MIN_Z; z <= MAX_Z; z++) {
                double angle = Math.atan2(z, x);
                double r = Math.hypot(x, z);
                double throat = 11.8 + .9 * Math.sin(3 * angle) + .65 * Math.cos(5 * angle)
                        + .4 * Math.sin(9 * angle) + Math.max(0, -z - 6) * Math.exp(-x * x / 16.0) * .53;
                double rim = r - throat;
                int top = -1 + (int)Math.round(Math.sin(x * .48) + .7 * Math.cos(z * .69) + variation(x, 0, z) / 250.0);
                // Feather the irregular rim into the biome surface beyond the sinkhole.
                boolean lip = rim < 5 + Math.sin(angle * 6) && r < 19;
                for (int y = BOTTOM; y <= MAX_Y; y++) {
                    if (y > top && y > -2 && (lip || y >= 0)) {
                        if (lip || (z <= -17 && Math.abs(x) < 4)) out.put(x, y, z, Material.AIR);
                        continue;
                    }
                    double depth = Math.max(0, -y - 1);
                    double vault = Math.min(1, depth * depth / 95);
                    double radius = throat + (18.8 - throat) * vault
                            + .65 * Math.sin(angle * 5 + y * .23) + .45 * Math.cos(angle * 11 - y * .34)
                            + .38 * Math.sin(x + z * .65 + y * .82) - Math.max(0, depth - 21) * .54;
                    boolean open = y > BOTTOM && r < Math.min(20, radius);
                    if (open) out.put(x, y, z, Material.AIR);
                    else if (y <= -3 || lip || r < 16 || (x <= -12 && z <= -10 && y <= -2) || z <= -17 && Math.abs(x) < 4) {
                        Material type = rock(x, y, z);
                        if (y == top && lip) type = Material.MOSS;
                        else if (y >= -3) type = Material.ROOTED;
                        out.put(x, y, z, type);
                    }
                }
            }
        }
        // A shallow pool under the skylight, enclosed by stone even where the return path runs.
        for (int x = -8; x <= 11; x++) {
            for (int z = -8; z <= 11; z++) {
                double shore = Math.hypot((x - 1) * .85, z - 2) + .69 * Math.sin(x * .88) + .48 * Math.cos(z * 1.1);
                if (shore < 4.3) {
                    boolean light = x == -2 && z >= 2 && z <= 3 || x == 4 && z == 1;
                    out.put(x, BOTTOM, z, light ? Material.SHROOMLIGHT : Material.CREEKSTONE);
                    out.put(x, -26, z, Material.WATER);
                } else if (shore < 7.7) {
                    double mat = Math.sin(x * .6 - z * .33) + .55 * Math.cos(z * .8);
                    out.put(x, -26, z, shore < 5.6 ? Material.CREEKSTONE : mat > -.2 ? Material.MOSS : Material.MOSSY_ROCK);
                }
            }
        }
    }

    // Swept, tapering roots follow the overhang, then fork again across the old workings.
    private record Bend(int x, int y, int z, double radius) {}

    private static void grow(Out out, Bend... path) {
        for (int i = 1; i < path.length; i++) {
            Bend a = path[i - 1], b = path[i];
            int dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
            int length = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
            Material bark = length == Math.abs(dy) ? Material.ROOT_Y : length == Math.abs(dx) ? Material.ROOT_X : Material.ROOT_Z;
            for (int j = 0; j <= length * 3; j++) {
                double t = j / (length * 3.0);
                double cx = a.x + dx * t, cy = a.y + dy * t, cz = a.z + dz * t;
                double radius = a.radius + t * (b.radius - a.radius);
                for (int x = (int)Math.ceil(cx - radius); x <= cx + radius; x++)
                    for (int z = (int)Math.ceil(cz - radius); z <= cz + radius; z++)
                        for (int y = (int)Math.ceil(cy - radius); y <= cy + radius; y++) {
                            double d = sq(x - cx) + sq(y - cy) + sq(z - cz);
                            if (d <= sq(radius) && (d < .7 || d <= sq(radius - variation(x, y, z) * .00085)))
                                out.put(x, y, z, bark);
                        }
            }
        }
    }

    private static void roots(Out out) {
        grow(out, new Bend(18, 0, -9, 1.4), new Bend(13, 1, -5, 3.2), new Bend(10, -3, -3, 3.1),
                new Bend(11, -8, 1, 2.8), new Bend(15, -12, 4, 2.4), new Bend(16, -17, 1, 2.5),
                new Bend(13, -21, -4, 2.1), new Bend(12, -25, -5, 1.9), new Bend(6, -27, -2, .85));
        grow(out, new Bend(12, -3, -4, 2), new Bend(10, -8, -8, 1.7), new Bend(11, -13, -12, 1.4),
                new Bend(7, -19, -15, 1.1), new Bend(7, -25, -13, 1), new Bend(3, -27, -10, .8));
        grow(out, new Bend(11, -7, 1, 2.1), new Bend(8, -9, 2, 1.38), new Bend(5, -9, 1, 1.1));
        grow(out, new Bend(14, -21, -3, 1.6), new Bend(14, -24, 4, 1.3), new Bend(8, -26, 8, .9));
        grow(out, new Bend(-15, -1, 13, 1.7), new Bend(-10, 1, 11, 3.2), new Bend(-7, -3, 9, 3.3),
                new Bend(-5, -8, 12, 3), new Bend(-3, -11, 15, 2.7), new Bend(2, -16, 16, 2.5),
                new Bend(5, -21, 14, 2.3), new Bend(4, -25, 11, 1.9), new Bend(0, -27, 8, 1.15));
        grow(out, new Bend(-7, -5, 10, 2.2), new Bend(-11, -10, 9, 1.9), new Bend(-12, -15, 10, 1.9),
                new Bend(-9, -21, 12, 1.5), new Bend(-8, -25, 9, 1.4), new Bend(-4, -27, 6, 1.1));
        grow(out, new Bend(-10, 0, 11, 2.4), new Bend(-5, 1, 14, 1.6), new Bend(0, 0, 15, 1.2), new Bend(4, -2, 15, 1));
        grow(out, new Bend(-19, -1, -5, 1.3), new Bend(-13, 1, -3, 2.7), new Bend(-10, -4, -1, 2.5),
                new Bend(-11, -9, 4, 2), new Bend(-15, -14, 5, 2.2), new Bend(-16, -20, 1, 1.7),
                new Bend(-14, -24, -2, 1.6), new Bend(-12, -27, -7, 1));
        grow(out, new Bend(-12, -2, -2, 1.6), new Bend(-10, -5, -6, 1.4), new Bend(-12, -11, -9, 1.2),
                new Bend(-14, -18, -8, 1), new Bend(-15, -25, -5, .85));
    }

    // Exposed ends of the west seam. Keep the apron clear of the gate and ladder.
    private static void westOutcrop(Out out) {
        for (int x = -12; x <= -4; x++) {
            int z = x <= -9 ? -20 : -21;
            int height = switch (x) {
                case -11, -7 -> 2;
                case -9, -5 -> 0;
                default -> 1;
            };
            for (int y = -3; y < 0; y++) {
                out.put(x, y, z, y == -1 ? Material.CALCITE : Material.TUFF);
            }
            for (int y = 0; y < height; y++) {
                out.put(x, y, z, y == 0 && height == 2 ? Material.TUFF : Material.CALCITE);
            }
            if (height == 2) {
                out.put(x, -3, z - 1, Material.TUFF);
                out.put(x, -2, z - 1, Material.TUFF);
                out.put(x, -1, z - 1, Material.POLISHED_DIORITE);
                out.put(x, 0, z - 1, Material.CALCITE);
            }
        }
    }

    private static void entrance(Out out) {
        westOutcrop(out);
        for (int y = 0; y <= 2; y++)
            for (int x = -1; x <= 1; x++)
                for (int z = -22; z <= -19; z++) out.put(x, y, z, Material.AIR);
        for (int y = -2; y <= 3; y++) out.put(-2, y, -20, Material.DARK_LOG);
        for (int y = -2; y <= 1; y++) out.put(2, y, -20, Material.DARK_LOG);
        for (int x = -3; x <= 0; x++) out.put(x, 3, -20, Material.LOG_X);

        for (int x = -16; x <= -13; x++)
            for (int z = -17; z <= -12; z++)
                for (int y = -4; y <= 1; y++) out.put(x, y, z, Material.AIR);
        // A low, moss-covered lip shelters the two fixtures in the old west cut.
        for (int x = -19; x <= -12; x++) {
            for (int z = -18; z <= -10; z++) {
                double d = Math.hypot(x + 16, z + 14);
                if (d > 4 + Math.sin(x + z) || (x >= -16 && x <= -13 && z >= -17 && z <= -12)) continue;
                int n = variation(x, 21, z);
                int y = n < 70 && x < -16 ? 0 : -1;
                out.put(x, -1, z, Material.ROOTED);
                out.put(x, y, z, Material.MOSS);
                out.put(x, y + 1, z, n < 64 ? Material.AZALEA : Material.FERN);
            }
        }
        out.put(-17, -1, -14, Material.ROOTED);
        out.put(-18, -1, -13, Material.ROOTED);
    }

    private static void decks(Out out) {
        for (long cell : WALK) {
            int x = key3X(cell), y = key3Y(cell), z = key3Z(cell);
            for (int dy = 0; dy < 3; dy++) out.put(x, y + dy, z, Material.AIR);
            Material floor = out.get(x, y - 1, z);
            if (y == -26) floor = variation(x >> 1, y, z >> 1) < 96 ? Material.TUFF : Material.COBBLE;
            else if (z >= 11 && z <= 13) floor = x == 0 || x == -9 || x == 2 || x == 9
                    || Math.abs(x + 5) <= 1 ? Material.PLANK : Material.DARK_PLANK;
            else if (floor == Material.AIR || floor == null) floor = variation(x >> 1, y, z >> 1) < 196 ? Material.DARK_PLANK : Material.PLANK;
            else floor = y >= -3 ? Material.COARSE_DIRT : Material.TUFF;
            out.put(x, y - 1, z, floor);
        }
        for (long cell : RAIL) {
            if (WALK.contains(cell)) continue;
            int x = key3X(cell), y = key3Y(cell), z = key3Z(cell);
            if (y < -22 || out.get(x, y, z) != Material.AIR) continue;
            if (z == 14 && x == 4 || x == 14 && z == -6) continue;
            if (variation(x >> 1, 9, z >> 1) < 85 && !(z == 10 && Math.abs(x) < 3)) continue;
            out.put(x, y - 1, z, Material.DARK_PLANK);
            out.put(x, y, z, Material.FENCE);
        }
        for (int x : new int[]{-9, 2, 9}) {
            int h = x < 0 ? -13 : -15;
            for (int z = 10; z <= 14; z++) out.put(x, h, z, Material.LOG_Z);
            for (int z : new int[]{10, 14}) {
                for (int y = h - 1; y > BOTTOM; y--) {
                    if (out.get(x, y, z) != Material.AIR) break;
                    out.put(x, y, z, Material.DARK_LOG);
                }
            }
        }
        for (int y = BOTTOM + 1; y <= 0; y++) out.put(LADDER_X, y, LADDER_Z, Material.LADDER);
        for (int y = 1; y <= 3; y++) out.put(LADDER_X, y, LADDER_Z, Material.AIR);
        for (int y = BOTTOM; y <= 2; y++) out.put(LADDER_X, y, LADDER_Z - 1, Material.DARK_LOG);
    }

    private static void mineral(Out out, int[][] faces, Material host) {
        // Broken rock shelves connect each worked face to the vault.
        for (int[] c : faces) {
            for (int side = -3; side <= 3; side++) {
                for (int back = 1; back <= 8; back++) {
                    int x = c[0] + back * c[3] + side * c[5];
                    int z = c[2] + back * c[5] + side * c[3];
                    int height = c[1] + Math.min(4, back) - Math.abs(side) + variation(x, 2, z) % 2;
                    for (int y = BOTTOM + 1; y <= height; y++) {
                        if (x <= MIN_X || x >= MAX_X || z <= MIN_Z || z >= MAX_Z) continue;
                        if (out.get(x, y, z) == Material.AIR && y > c[1] - 3 - back)
                            out.put(x, y, z, side == 0 && back == 1 ? host : rock(x, y, z));
                    }
                }
            }
        }
    }

    private static void westNiche(Out out) {
        for (int z = CACHE_SHELF_Z0; z <= CACHE_SHELF_Z1; z++)
            out.put(CACHE_X, CACHE_Y - 1, z, Material.CALCITE);
        out.put(CACHE_X, CACHE_Y, CACHE_Z, Material.RAIN_CACHE_EAST);
        out.put(CACHE_X, CACHE_Y, CACHE_LAMP_Z, Material.LANTERN);
        for (int dy = 1; dy <= CACHE_AIR; dy++)
            for (int z = CACHE_SHELF_Z0; z <= CACHE_SHELF_Z1; z++)
                out.put(CACHE_X, CACHE_Y + dy, z, Material.AIR);
    }

    /**
     * A ripe resin knot in the same inner course, higher up the descent. The bannerfig trunk it
     * grows from is written into the outer shell behind it, so the shell stays a full solid
     * block and {@code SapKnot.canSurvive} is satisfied by a real bannerfig log. The cell in
     * front of the knot is the open air over the rail, left exactly as the road already is.
     */
    private static void westKnot(Out out) {
        out.put(KNOT_SUPPORT_X, KNOT_Y, KNOT_Z, Material.LOG_Y);
        out.put(KNOT_X, KNOT_Y, KNOT_Z, Material.SAP_KNOT_EAST);
    }

    /** The clear cells the cache niche hollows out of the inner west course. */
    static boolean nicheCell(int x, int y, int z) {
        return x == CACHE_X && z >= CACHE_SHELF_Z0 && z <= CACHE_SHELF_Z1
                && y > CACHE_Y && y <= CACHE_Y + CACHE_AIR;
    }

    private static void chimeRims(Out out) {
        for (int[] c : CLUSTERS) {
            // Follow each actual vein around the exposed edge of its ledge.
            for (int back = 0; back <= 1; back++) {
                for (int side = -2; side <= 2; side++) {
                    int x = c[0] + back * c[3] + side * c[5];
                    int z = c[2] + back * c[5] + side * c[3];
                    int y = c[1] + Math.floorDiv(side + 1 + back, 2);
                    var host = out.get(x, y, z);
                    if (host == Material.MOSS || host == Material.MOSSY_ROCK || host == Material.COBBLE
                            || host == Material.CALCITE || host == Material.TUFF || host == Material.STONE
                            || host == Material.ANDESITE || host == Material.DUSK_SLATE || host == Material.DEEPSLATE
                            || wood(host) && Math.abs(side) <= 1)
                        out.put(x, y, z, Material.CHIME_STONE);
                }
            }
        }
    }

    private record Knot(int x, int y, int z) {}

    // A diagonal must expose the next block when mined. Fill one face neighbour per step.
    private static void seam(Out out, Material ore, Knot start, Knot... bends) {
        int x = start.x, y = start.y, z = start.z;
        out.put(x, y, z, ore);
        for (Knot end : bends) {
            while (x != end.x || y != end.y || z != end.z) {
                if (x != end.x) {
                    x += Integer.signum(end.x - x);
                    out.put(x, y, z, ore);
                }
                if (y != end.y) {
                    y += Integer.signum(end.y - y);
                    out.put(x, y, z, ore);
                }
                if (z != end.z) {
                    z += Integer.signum(end.z - z);
                    out.put(x, y, z, ore);
                }
            }
        }
    }

    private static void seam(Out out, Material ore, int[] c, Knot... bends) {
        out.put(c[0], c[1], c[2], ore);
        out.put(c[0], c[1] + 1, c[2], ore);
        seam(out, ore, new Knot(c[0] + c[3], c[1] + c[4], c[2] + c[5]), bends);
    }

    private static void buriedSeams(Out out) {
        // Four worked white ribs. Their diverging fingers stop one course short of the shell.
        Material ring = Material.RING_ORE;
        seam(out, ring, CLUSTERS[0], new Knot(-20, -7, -6), new Knot(-21, -9, -5));
        seam(out, ring, new Knot(-18, -7, -8), new Knot(-20, -8, -11));
        seam(out, ring, CLUSTERS[1], new Knot(-20, -11, 2), new Knot(-20, -13, 1));
        seam(out, ring, new Knot(-18, -10, 4), new Knot(-21, -10, 6));
        seam(out, ring, CLUSTERS[2], new Knot(19, -17, 5), new Knot(20, -15, 6));
        seam(out, ring, new Knot(19, -17, 5), new Knot(19, -20, 2));
        seam(out, ring, CLUSTERS[3], new Knot(2, -22, -15), new Knot(0, -23, -19));
        seam(out, ring, new Knot(2, -22, -15), new Knot(5, -20, -18));

        Material pyrion = Material.PYRION_ORE;
        seam(out, pyrion, PYRION_FACES[0], new Knot(4, -14, 17), new Knot(1, -16, 20));
        seam(out, pyrion, new Knot(4, -14, 17), new Knot(6, -13, 19));
        seam(out, pyrion, PYRION_FACES[1], new Knot(18, -20, -8), new Knot(20, -22, -8));
        seam(out, pyrion, new Knot(18, -20, -7), new Knot(20, -18, -4));
        seam(out, pyrion, PYRION_FACES[2], new Knot(-19, -12, 11), new Knot(-21, -14, 13));
        seam(out, pyrion, new Knot(-18, -12, 11), new Knot(-18, -15, 8));

        // The rich pockets surface at the west root toe and beside the lower return path.
        Material rich = Material.RICH_ORE;
        for (int x = -15; x <= -14; x++) out.put(x, -26, 8, Material.DUSK_SLATE);
        seam(out, rich, new Knot(-14, -25, 8), new Knot(-17, -25, 8), new Knot(-17, -26, 9), new Knot(-20, -24, 11));
        seam(out, rich, new Knot(-16, -25, 8), new Knot(-16, -26, 7), new Knot(-19, -26, 5));
        seam(out, rich, new Knot(-8, -25, -19), new Knot(-8, -25, -20), new Knot(-8, -26, -20),
                new Knot(-9, -26, -20), new Knot(-13, -24, -21));
        seam(out, rich, new Knot(-8, -25, -19), new Knot(-8, -26, -19), new Knot(-5, -23, -20));

        // Workshop materials occur behind the visible seams, in the host rock only.
        pocket(out, Material.IRON, -19, -7, -7);
        pocket(out, Material.IRON, 19, -17, 4);
        pocket(out, Material.COPPER, -19, -12, 11);
        pocket(out, Material.COAL, 4, -14, 18);
        // The two deep faces repay a descent with the metals used by the workshop.
        pocket(out, Material.COPPER, -18, -25, 9);
        pocket(out, Material.IRON, -9, -25, -20);
        // A low bloom catches the west face from the pool. The north seam is already
        // lit from the ladder. Keep the return passage and both ores free.
        for (int x = -13; x <= -11; x++) {
            int z = x == -13 ? 7 : 8;
            if (WALK.contains(key3(x, -25, z)) || WALK.contains(key3(x, -26, z))
                    || out.get(x, -25, z) != Material.AIR || out.get(x, -26, z) != Material.AIR) continue;
            out.put(x, -26, z, Material.MOSS);
            out.put(x, -25, z, Material.ROOT_BLOOM);
            break;
        }
    }

    private static void pocket(Out out, Material ore, int cx, int cy, int cz) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int x = cx + dx, z = cz + dz;
                int radius = dx != 0 && dz != 0 ? 0 : 1;
                for (int y = cy - radius; y <= cy + radius; y++) {
                    if (WALK.contains(key3(x, y + 1, z))) continue;
                    var host = out.get(x, y, z);
                    if (host == Material.STONE || host == Material.ANDESITE || host == Material.TUFF
                            || host == Material.DEEPSLATE || host == Material.CALCITE || host == Material.DUSK_SLATE
                            || host == Material.COBBLE || host == Material.CREEKSTONE) out.put(x, y, z, ore);
                }
            }
        }
    }

    private static void posts(Out out) {
        post(out, -2, -22, 0, 1, Material.TRAIL);
        post(out, 2, -22, 0, 1, Material.TRAIL);
        post(out, 2, -16, 0, 1, Material.TRAIL);
        post(out, -15, 14, -10, -9, Material.TRAIL);
        post(out, 10, -12, -20, -19, Material.TRAIL);
        post(out, -10, 1, -26, -25, Material.TRAIL);
        post(out, -2, -19, -26, -25, Material.SPUR);
        out.put(2, 2, -16, Material.LANTERN);
        out.put(0, -12, 10, Material.LANTERN);
        out.put(6, -13, 14, Material.DARK_LOG);
        out.put(-4, -26, -19, Material.DARK_LOG);
        for (int[] lamp : new int[][]{{-9,-3,-14},{-12,-6,-7},{-12,-9,5},{-8,-11,10},
                {10,-15,6},{10,-18,-4},{5,-21,-8},{-6,-24,-8},{-12,-26,-10}}) {
            int x = lamp[0], y = lamp[1], z = lamp[2];
            out.put(x, y - 1, z, Material.DARK_PLANK);
            out.put(x, y, z, Material.DARK_LOG);
            out.put(x, y + 1, z, Material.LANTERN);
        }
        out.put(6, -12, 14, Material.LANTERN);
        out.put(-4, -25, -19, Material.LANTERN);
    }

    private static void post(Out out, int x, int z, int y0, int y1, Material m) {
        for (int y = y0; y <= y1; y++) out.put(x, y, z, m);
    }

    // A landing on the inward fork of the eastern root.
    private static void brokenLimb(Out out) {
        for (int x = 5; x <= 7; x++) {
            out.put(x, -8, 1, Material.LOG_X);
            if (x < 7) out.put(x, -8, 0, Material.LOG_X);
        }
        out.put(5, -8, 2, Material.LOG_X);
        out.put(5, -9, 1, Material.LOG_X);
        for (int x = 5; x <= 7; x++)
            for (int y = -7; y <= -5; y++) out.put(x, y, 1, Material.AIR);
        out.put(5, -7, 1, Material.ROOT_CACHE_EAST);
    }

    private static double sq(double v) {
        return v * v;
    }

    // ---------------------------------------------------------------- placement

    static void build(Sink sink) {
        build(sink, MIN_X, MIN_Y, MIN_Z, MAX_X, MAX_Y, MAX_Z);
    }

    /** Emit only cells inside the given local box, in the same order as the full pass. */
    static void build(Sink sink, int clipMinX, int clipMinY, int clipMinZ, int clipMaxX, int clipMaxY, int clipMaxZ) {
        for (int x = Math.max(MIN_X, clipMinX); x <= Math.min(MAX_X, clipMaxX); x++)
            for (int z = Math.max(MIN_Z, clipMinZ); z <= Math.min(MAX_Z, clipMaxZ); z++)
                for (int y = Math.max(MIN_Y, clipMinY); y <= Math.min(MAX_Y, clipMaxY); y++) {
                    Material m = PLAN.get(x, y, z);
                    if (m != null) sink.put(x, y, z, m);
                }
    }

    private static final Out PLAN = compile();

    private static Out compile() {
        Out out = new Out();
        cavern(out);
        roots(out);
        mineral(out, CLUSTERS, Material.CALCITE);
        mineral(out, PYRION_FACES, Material.DUSK_SLATE);
        overgrowth(out);
        entrance(out);
        decks(out);
        chimeRims(out);
        buriedSeams(out);
        posts(out);
        brokenLimb(out);
        westKnot(out);
        westNiche(out);
        finish(out);
        RootHollow.carve(out);
        return out;
    }

    private static boolean wood(Material m) {
        return m == Material.ROOT_Y || m == Material.ROOT_X || m == Material.ROOT_Z;
    }

    private static void overgrowth(Out out) {
        for (int x = MIN_X + 1; x < MAX_X; x++) {
            for (int z = MIN_Z + 1; z < MAX_Z; z++) {
                double damp = Math.sin(x * .43 + z * .15) + .57 * Math.cos(z * .55 - x * .18);
                for (int y = MAX_Y - 1; y > BOTTOM; y--) {
                    Material m = out.get(x, y, z);
                    if (m == null || m == Material.AIR || m == Material.WATER || vine(m)) continue;
                    int n = variation(x, y + 25, z);
                    if (out.get(x, y + 1, z) == Material.AIR) {
                        if (wood(m)) {
                            if (n < 72 + 62 * damp) out.put(x, y + 1, z, damp > .52 ? Material.LEAF : Material.CARPET);
                        } else if (n < 103 + 88 * damp) {
                            out.put(x, y, z, Material.MOSS);
                            if (n < 144) out.put(x, y + 1, z, damp > 1 && n < 45 ? Material.AZALEA
                                    : damp > .25 ? Material.FERN : Material.CARPET);
                        } else if (damp > -.45 && n < 190) out.put(x, y, z, Material.MOSSY_ROCK);
                    }
                    if (damp < -.13 || y < -22 || out.get(x, y - 1, z) != Material.AIR || n > (wood(m) ? 60 : 30)) continue;
                    int length = 1 + variation(x + 1, y, z) % 7;
                    int tip = y;
                    while (tip > y - length && tip > BOTTOM + 2 && out.get(x, tip - 1, z) == Material.AIR) tip--;
                    for (int v = y - 1; v >= tip; v--) {
                        out.put(x, v, z, v > tip ? Material.VINE : damp > .7 ? Material.BERRIES : Material.VINE_TIP);
                    }
                }
            }
        }
    }

    private static boolean vine(Material m) {
        return m == Material.VINE || m == Material.VINE_TIP || m == Material.BERRIES;
    }

    private static void finish(Out out) {
        for (int x = MIN_X; x <= MAX_X; x++) {
            for (int z = MIN_Z; z <= MAX_Z; z++) {
                for (int y = MAX_Y - 1; y > BOTTOM; y--) {
                    Material m = out.get(x, y, z);
                    if (vine(m)) {
                        Material anchor = out.get(x, y + 1, z);
                        if (anchor == Material.AIR || anchor == Material.FENCE || anchor == Material.LADDER)
                            out.put(x, y, z, Material.AIR);
                        else if (m == Material.VINE && !vine(out.get(x, y - 1, z))) out.put(x, y, z, Material.BERRIES);
                    } else if (m == Material.AZALEA || m == Material.FERN || m == Material.CARPET) {
                        Material support = out.get(x, y - 1, z);
                        if (support != Material.MOSS && !wood(support)) out.put(x, y, z, Material.AIR);
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- verification

    static Map<Long, Material> snapshot() {
        return record(RootPitLayout::build);
    }

    static Map<Long, Material> clip(Map<Long, Material> full, int x0, int y0, int z0, int x1, int y1, int z1) {
        Map<Long, Material> out = new HashMap<>();
        for (Map.Entry<Long, Material> e : full.entrySet()) {
            int x = key3X(e.getKey()), y = key3Y(e.getKey()), z = key3Z(e.getKey());
            if (x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1) out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    static Map<Long, Material> record(Consumer<Sink> action) {
        Map<Long, Material> map = new HashMap<>();
        action.accept((x, y, z, m) -> map.put(key3(x, y, z), m));
        return map;
    }

    /** Every invariant the first delivery must hold, checked against the same layout data. */
    static List<String> verify() {
        List<String> errors = new ArrayList<>();
        Map<Long, Material> full = snapshot();
        for (Long k : full.keySet()) {
            int x = key3X(k), y = key3Y(k), z = key3Z(k);
            if (x < MIN_X || x > MAX_X || y < MIN_Y || y > MAX_Y || z < MIN_Z || z > MAX_Z)
                errors.add("block outside the 44x44x75 box at " + x + "," + y + "," + z);
        }
        for (long cell : WALK) {
            int x = key3X(cell), y = key3Y(cell), z = key3Z(cell);
            Material floor = full.get(key3(x, y - 1, z));
            if (floor == null || floor == Material.AIR) errors.add("missing floor under " + x + "," + y + "," + z);
            if (floor == Material.RING_ORE || floor == Material.PYRION_ORE || floor == Material.RICH_ORE
                    || floor == Material.IRON || floor == Material.COPPER || floor == Material.COAL)
                errors.add("mining removes the road under " + x + "," + y + "," + z);
            for (int d = 0; d < 3; d++) {
                Material m = full.get(key3(x, y + d, z));
                if (m != Material.AIR) errors.add("headroom blocked above " + x + "," + y + "," + z + " at +" + d + ": " + m);
            }
        }
        RootHollow.verify(errors, full);
        verifyRoute(errors);
        verifyLadder(errors, full);
        verifyOres(errors, full);
        verifyShell(errors, full);
        verifyFeatures(errors, full);
        verifyWestTreasures(errors, full);
        errors.addAll(verifyPieces(full));
        return errors;
    }

    /**
     * The two deterministic west-wall treasures: exactly one sealed rich cache and one ripe
     * knot, both embedded in the wall, both facing east onto the descent, both reachable and
     * both clear of the road, its rails, the ladder and the ore.
     */
    private static void verifyWestTreasures(List<String> errors, Map<Long, Material> full) {
        expect(errors, full, "west rain cache", CACHE_X, CACHE_Y, CACHE_Z, Material.RAIN_CACHE_EAST);
        expect(errors, full, "west cache shelf", CACHE_X, CACHE_Y - 1, CACHE_Z, Material.CALCITE);
        expect(errors, full, "west cache lamp", CACHE_X, CACHE_Y, CACHE_LAMP_Z, Material.LANTERN);
        expect(errors, full, "west sap knot", KNOT_X, KNOT_Y, KNOT_Z, Material.SAP_KNOT_EAST);
        expect(errors, full, "west sap trunk", KNOT_SUPPORT_X, KNOT_Y, KNOT_Z, Material.LOG_Y);

        int caches = 0, knots = 0;
        for (Material m : full.values()) {
            if (m == Material.RAIN_CACHE_EAST) caches++;
            if (m == Material.SAP_KNOT_EAST) knots++;
        }
        if (caches != 1) errors.add("expected exactly one west rain cache, found " + caches);
        if (knots != 1) errors.add("expected exactly one west sap knot, found " + knots);
        if (CACHE_X == KNOT_X && CACHE_Y == KNOT_Y && CACHE_Z == KNOT_Z)
            errors.add("the west cache and knot share a cell");

        // Neck: the cache must be one step into the wall, so the block behind the cache is the
        // outer shell and the block in front of it is the open air the player clicks through.
        solidCell(errors, full, "behind the west cache", CACHE_X - 1, CACHE_Y, CACHE_Z);
        airCell(errors, full, "in front of the west cache", CACHE_X + 1, CACHE_Y, CACHE_Z);
        solidCell(errors, full, "beside the west cache", CACHE_X, CACHE_Y, CACHE_Z - 1);
        solidCell(errors, full, "beside the west cache", CACHE_X, CACHE_Y, CACHE_Z + 1);
        for (int dy = 1; dy <= CACHE_AIR; dy++)
            for (int z = CACHE_SHELF_Z0; z <= CACHE_SHELF_Z1; z++)
                airCell(errors, full, "above the west cache", CACHE_X, CACHE_Y + dy, z);
        // The knot must hang off a real bannerfig trunk in the same sealed shell, looking east.
        solidCell(errors, full, "behind the west sap knot", KNOT_SUPPORT_X, KNOT_Y, KNOT_Z);
        airCell(errors, full, "in front of the west sap knot", KNOT_X + 1, KNOT_Y, KNOT_Z);

        // Both fixtures must stay clear of the ladder shaft and of every ore cluster.
        for (int[] c : CLUSTERS) {
            for (int[] t : new int[][]{{CACHE_X, CACHE_Y, CACHE_Z}, {KNOT_X, KNOT_Y, KNOT_Z}}) {
                if (Math.abs(t[0] - c[0]) <= 1 && Math.abs(t[1] - c[1]) <= 2 && Math.abs(t[2] - c[2]) <= 1)
                    errors.add("a west fixture crowds the ore cluster at " + c[0] + "," + c[1] + "," + c[2]);
            }
        }
        if (Math.abs(CACHE_X - LADDER_X) <= 1 && LADDER_Z >= CACHE_SHELF_Z0 - 1 && LADDER_Z <= CACHE_SHELF_Z1 + 1)
            errors.add("the west cache crowds the ladder shaft");
        if (Math.abs(KNOT_X - LADDER_X) <= 1 && Math.abs(KNOT_Z - LADDER_Z) <= 1)
            errors.add("the west knot crowds the ladder shaft");
        // Reachability: at least one road cell with solid floor, three clear cells and a
        // straight line to the fixture's front. Fails closed if the road ever moves.
        if (!reachable(full, CACHE_X, CACHE_Y, CACHE_Z)) errors.add("the west rain cache is not reachable from the road");
        if (!reachable(full, KNOT_X, KNOT_Y, KNOT_Z)) errors.add("the west sap knot is not reachable from the road");
        if (stepsFrom(CACHE_X, CACHE_Y, CACHE_Z) <= stepsFrom(KNOT_X, KNOT_Y, KNOT_Z))
            errors.add("the west cache must come after the west knot on the descent");
    }

    /**
     * Walk steps from A to the nearest road cell in front of a fixture, or {@code -1} when the
     * fixture is not on the descent at all. The ROUTE is the exact walked line, so comparing
     * two of these answers is exactly "which one does the player meet first".
     */
    private static int stepsFrom(int x, int y, int z) {
        int best = -1;
        for (int i = 0; i < ROUTE.size(); i++) {
            int[] p = ROUTE.get(i);
            // The descent runs along Z on the centre line x=-14, so the step a wall fixture
            // answers to is the one whose column is level with it. X only has to be inside the
            // road, which is x=-15..-13.
            if (Math.abs(p[2] - z) > 1 || p[0] < -15 || p[0] > -13) continue;
            if (best < 0) best = i;
        }
        return best;
    }

    /** At least one road cell in front of a fixture has a floor, headroom and a clear line. */
    private static boolean reachable(Map<Long, Material> full, int x, int y, int z) {
        return !standCells(full, x, y, z).isEmpty();
    }

    /**
     * The road feet cells in front of a wall fixture that a player can actually stand on and
     * click from. Shared by {@link #verify()} and the game test so both read one definition.
     */
    static List<int[]> standCells(Map<Long, Material> full, int x, int y, int z) {
        List<int[]> out = new ArrayList<>(3);
        for (long cell : WALK) {
            int wx = key3X(cell), wy = key3Y(cell), wz = key3Z(cell);
            if (wz < z - 1 || wz > z + 1) continue;
            if (wx < x + 1 || wx > x + 3) continue;
            if (!clearColumn(full, wx, wy, wz)) continue;
            if (!line(full, wx, wy, wz, x, y, z)) continue;
            out.add(new int[]{wx, wy, wz});
        }
        return out;
    }

    private static boolean clearColumn(Map<Long, Material> full, int x, int feet, int z) {
        Material floor = full.get(key3(x, feet - 1, z));
        if (floor == null || floor == Material.AIR) return false;
        for (int dy = 0; dy < 3; dy++)
            if (full.get(key3(x, feet + dy, z)) != Material.AIR) return false;
        return true;
    }

    /** Straight eye-to-front line of sight, sampled the way a click ray is. */
    private static boolean line(Map<Long, Material> full, int wx, int fy, int z, int tx, int ty, int tz) {
        double x0 = wx + 0.5, y0 = fy + 1.62, z0 = z + 0.5;
        double x1 = tx + 0.5, y1 = ty + 0.5, z1 = tz + 0.5;
        for (int i = 1; i < 96; i++) {
            double t = i / 96.0;
            int bx = (int) Math.floor(x0 + (x1 - x0) * t);
            int by = (int) Math.floor(y0 + (y1 - y0) * t);
            int bz = (int) Math.floor(z0 + (z1 - z0) * t);
            if (bx == tx && by == ty && bz == tz) return true;
            Material m = full.get(key3(bx, by, bz));
            if (m != null && m != Material.AIR && m != Material.RAIN_CACHE_EAST && m != Material.SAP_KNOT_EAST) return false;
        }
        return true;
    }

    private static void solidCell(List<String> errors, Map<Long, Material> full, String what, int x, int y, int z) {
        Material m = full.get(key3(x, y, z));
        if (m == null || m == Material.AIR) errors.add(what + " is open at " + x + "," + y + "," + z);
    }

    private static void airCell(List<String> errors, Map<Long, Material> full, String what, int x, int y, int z) {
        if (full.get(key3(x, y, z)) != Material.AIR) errors.add(what + " is blocked at " + x + "," + y + "," + z);
    }

    private static void verifyShell(List<String> errors, Map<Long, Material> full) {
        int skylight = 0, chamber = 0;
        for (int x = MIN_X; x <= MAX_X; x++) {
            for (int z = MIN_Z; z <= MAX_Z; z++) {
                if (!RootHollow.mouth(x, z)) solidCell(errors, full, "cave floor", x, BOTTOM, z);
                if (full.get(key3(x, -1, z)) == Material.AIR) skylight++;
                if (full.get(key3(x, -15, z)) == Material.AIR) chamber++;
                if (x == MIN_X || x == MAX_X || z == MIN_Z || z == MAX_Z)
                    for (int y = BOTTOM + 1; y <= -3; y++) solidCell(errors, full, "outer rock", x, y, z);
            }
        }
        if (skylight < 240 || chamber < skylight * 1.6) errors.add("collapsed vault " + skylight + "/" + chamber);
        for (int y = BOTTOM + 2; y < 1; y++) airCell(errors, full, "shaft of daylight", 1, y, 2);
        for (int[] start : new int[][]{{13, 1, -5}, {-10, 1, 11}, {-13, 1, -3}}) {
            if (!reachesFloor(full, key3(start[0], start[1], start[2]))) errors.add("severed root at " + start[0]);
        }
    }

    private static final long[] NEIGHBOURS = {1, -1, 1L << 21, -(1L << 21), 1L << 42, -(1L << 42)};

    private static boolean reachesFloor(Map<Long, Material> full, long start) {
        var frontier = new java.util.ArrayDeque<Long>();
        var seen = new java.util.HashSet<Long>();
        frontier.add(start);
        while (!frontier.isEmpty()) {
            long cell = frontier.remove();
            if (!seen.add(cell) || !wood(full.get(cell))) continue;
            if (key3Y(cell) == BOTTOM) return true;
            for (long step : NEIGHBOURS) frontier.add(cell + step);
        }
        return false;
    }

    private static void verifyFeatures(List<String> errors, Map<Long, Material> full) {
        expect(errors, full, "bridge deck", 0, -14, 12, Material.PLANK);
        expect(errors, full, "bridge rail", 0, -13, 10, Material.FENCE);
        expect(errors, full, "bridge pier", 2, -16, 10, Material.DARK_LOG);
        expect(errors, full, "groundwater", 1, -26, 2, Material.WATER);
        expect(errors, full, "ladder foot pottery", -2, -26, -19, Material.SPUR);
        expect(errors, full, "lookout sign", 2, 1, -16, Material.TRAIL);
        expect(errors, full, "lookout light", 2, 2, -16, Material.LANTERN);
        expect(errors, full, "ladder light", -4, -25, -19, Material.LANTERN);
        if (full.get(key3(1, 1, 1)) != Material.AIR) errors.add("root cleft is blocked at eye level");
    }

    private static void expect(List<String> errors, Map<Long, Material> full, String what, int x, int y, int z, Material material) {
        if (full.get(key3(x, y, z)) != material) errors.add(what + " missing at " + x + "," + y + "," + z);
    }

    private static void verifyRoute(List<String> errors) {
        if (ROUTE.size() != 156) errors.add("route has " + ROUTE.size() + " points, expected 127 for A..H plus 29 for the loop");
        int[] first = ROUTE.get(0);
        if (first[0] != 0 || first[1] != 0 || first[2] != -22) errors.add("route does not start at A");
        int[] last = ROUTE.get(126);
        if (last[0] != -8 || last[1] != -26 || last[2] != 0) errors.add("route does not reach H after 126 steps");
        Set<Integer> documented = Set.of(9, 12, 15, 18, 24, 28, 32, 36, 40, 44, 52, 57, 62,
                77, 80, 83, 86, 89, 92, 94, 100, 104, 108, 112, 119, 123);
        int drops = 0;
        for (int i = 1; i < ROUTE.size(); i++) {
            int[] a = ROUTE.get(i - 1), b = ROUTE.get(i);
            int dy = b[1] - a[1];
            if (Math.abs(b[0] - a[0]) + Math.abs(b[2] - a[2]) != 1) errors.add("route gap at step " + i);
            if (dy < -1 || dy > 1) errors.add("step higher than one at step " + i + ": " + dy);
            if (dy < 0) {
                drops++;
                if (i > 126) errors.add("return loop must stay flat, step " + i + " drops");
                else if (!documented.contains(i)) errors.add("undocumented drop at step " + i);
            }
            if (i <= 126) {
                if (!WALK.contains(key3(b[0], b[1], b[2]))) errors.add("route step " + i + " is not a walk cell");
            } else if (b[1] != -26) {
                errors.add("loop step " + i + " is not at the bottom level");
            }
        }
        for (int step : documented)
            if (ROUTE.get(step)[1] >= ROUTE.get(step - 1)[1]) errors.add("documented drop missing at step " + step);
        if (drops != 26) errors.add("route descends " + drops + " times, expected 26");
    }

    private static void verifyLadder(List<String> errors, Map<Long, Material> full) {
        for (int y = -26; y <= 0; y++) {
            if (full.get(key3(LADDER_X, y, LADDER_Z)) != Material.LADDER)
                errors.add("ladder gap at y=" + y);
            Material back = full.get(key3(LADDER_X, y, LADDER_Z - 1));
            if (back == null || back == Material.AIR || back == Material.LADDER)
                errors.add("ladder has no back wall at y=" + y);
        }
        Material bottom = full.get(key3(LADDER_X, BOTTOM, LADDER_Z));
        if (bottom == null || bottom == Material.AIR) errors.add("ladder foot has no floor");
        for (int y = 1; y <= 2; y++)
            if (full.get(key3(LADDER_X, y, LADDER_Z)) != Material.AIR) errors.add("no room to step off the ladder at +" + y);
        for (int x = -2; x <= 0; x++) {
            if (full.get(key3(x, 0, LADDER_Z)) != Material.AIR) errors.add("landing blocked at x=" + x);
            if (full.get(key3(x, 0, -19)) != Material.AIR) errors.add("alcove blocked at x=" + x);
            Material f18 = full.get(key3(x, -1, LADDER_Z));
            Material f19 = full.get(key3(x, -1, -19));
            if (f18 == null || f18 == Material.AIR) errors.add("landing has no floor at x=" + x);
            if (f19 == null || f19 == Material.AIR) errors.add("alcove has no floor at x=" + x);
        }
        Material backWall = full.get(key3(-2, 1, -20));
        if (backWall == null || backWall == Material.AIR) errors.add("alcove has no west back wall");
    }

    private static void verifyOres(List<String> errors, Map<Long, Material> full) {
        verifySeams(errors, full, Material.RING_ORE, CLUSTERS.length);
        verifySeams(errors, full, Material.PYRION_ORE, PYRION_FACES.length);
        verifySeams(errors, full, Material.RICH_ORE, 2);
        for (int[] c : CLUSTERS) {
            if (full.get(key3(c[0], c[1], c[2])) != Material.RING_ORE) errors.add("cluster centre missing at " + c[0] + "," + c[1] + "," + c[2]);
            if (full.get(key3(c[0], c[1] + 1, c[2])) != Material.RING_ORE) errors.add("cluster upper block missing at " + c[0] + "," + c[2]);
            if (full.get(key3(c[0] + c[3], c[1] + c[4], c[2] + c[5])) != Material.RING_ORE) errors.add("cluster inner block missing at " + c[0] + "," + c[2]);
        }
    }

    private static void verifySeams(List<String> errors, Map<Long, Material> full, Material ore, int expected) {
        var visited = new java.util.HashSet<Long>();
        var frontier = new java.util.ArrayDeque<Long>();
        int seams = 0;
        for (var entry : full.entrySet()) {
            if (entry.getValue() != ore || !visited.add(entry.getKey())) continue;
            seams++;
            frontier.add(entry.getKey());
            boolean fork = false;
            int size = 0, buried = 0;
            while (!frontier.isEmpty()) {
                long cell = frontier.remove();
                size++;
                int neighbours = 0;
                boolean exposed = false;
                for (long step : NEIGHBOURS) {
                    Material next = full.get(cell + step);
                    if (next == Material.AIR || next == null) exposed = true;
                    if (next != ore) continue;
                    neighbours++;
                    if (visited.add(cell + step)) frontier.add(cell + step);
                }
                if (!exposed) buried++;
                if (neighbours >= 3) fork = true;
            }
            if (!fork || size < 16 || buried * 2 < size)
                errors.add("broken " + ore + " seam, size=" + size + ", buried=" + buried + ", fork=" + fork);
        }
        if (seams != expected) errors.add("expected " + expected + " connected " + ore + " seams, found " + seams);
    }

    private static List<String> verifyPieces(Map<Long, Material> full) {
        List<String> errors = new ArrayList<>();
        int originX = 8, originZ = 8;
        Map<Long, Material> union = new HashMap<>();
        int pieces = 0;
        boolean negative = false;
        for (int[] box : pieceBoxes(originX, originZ)) {
            int x0 = box[0], x1 = box[1], z0 = box[2], z1 = box[3];
            if (((originX + x0) >> 4) != ((originX + x1) >> 4) || ((originZ + z0) >> 4) != ((originZ + z1) >> 4))
                errors.add("piece crosses a chunk: " + x0 + ".." + x1 + ", " + z0 + ".." + z1);
            Map<Long, Material> clipped = record(sink -> build(sink, x0, MIN_Y, z0, x1, MAX_Y, z1));
            Map<Long, Material> expected = clip(full, x0, MIN_Y, z0, x1, MAX_Y, z1);
            if (!clipped.equals(expected)) errors.add("chunk clip changed the layout in " + x0 + ".." + x1 + ", " + z0 + ".." + z1);
            union.putAll(clipped);
            pieces++;
            if (x0 < 0 || z0 < 0) negative = true;
        }
        if (pieces != 9) errors.add("expected a 3x3 chunk split, made " + pieces + " pieces");
        if (!negative) errors.add("no clipped piece used negative local coordinates");
        if (!union.equals(full)) errors.add("clipped pieces do not rebuild the full layout");
        return errors;
    }

    /** Local X/Z extents of the chunk-aligned pieces, one per chunk cell, ordered X then Z. */
    static List<int[]> pieceBoxes(int originX, int originZ) {
        List<int[]> boxes = new ArrayList<>(9);
        int minX = originX + MIN_X, maxX = originX + MAX_X;
        int minZ = originZ + MIN_Z, maxZ = originZ + MAX_Z;
        int chunkX0 = Math.floorDiv(minX, 16), chunkX1 = Math.floorDiv(maxX, 16);
        int chunkZ0 = Math.floorDiv(minZ, 16), chunkZ1 = Math.floorDiv(maxZ, 16);
        for (int cx = chunkX0; cx <= chunkX1; cx++) {
            int x0 = Math.max(minX, cx * 16), x1 = Math.min(maxX, cx * 16 + 15);
            if (x0 > x1) continue;
            for (int cz = chunkZ0; cz <= chunkZ1; cz++) {
                int z0 = Math.max(minZ, cz * 16), z1 = Math.min(maxZ, cz * 16 + 15);
                if (z0 > z1) continue;
                boxes.add(new int[]{x0 - originX, x1 - originX, z0 - originZ, z1 - originZ});
            }
        }
        return boxes;
    }

    // ---------------------------------------------------------------- keys

    static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    static long key3(int x, int y, int z) {
        return ((long) (x + 64) << 42) | ((long) (y + 128) << 21) | (z + 64);
    }

    static int key3X(long k) {
        return (int) (k >>> 42) - 64;
    }

    static int key3Y(long k) {
        return (int) ((k >>> 21) & 0x1FFFFF) - 128;
    }

    static int key3Z(long k) {
        return (int) (k & 0x1FFFFF) - 64;
    }
}

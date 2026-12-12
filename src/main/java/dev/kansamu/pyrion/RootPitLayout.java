package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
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
 * [-22, 21] x [-27, 4] x [-22, 21].</p>
 */
final class RootPitLayout {
    enum Material {
        AIR, DEEPSLATE, TILES, BRICKS, COBBLE, TUFF, POLISHED_DIORITE, CALCITE, COARSE_DIRT,
        PLANK, DARK_PLANK, DARK_LOG, FENCE, LANTERN, LADDER,
        LOG_Y, LOG_X, LOG_Z, RING_ORE, RICH_ORE, TRAIL, SPUR,
        /** Sealed rich {@code RainCache}, front to the east, i.e. to the west descent. */
        RAIN_CACHE_EAST, ROOT_CACHE_EAST,
        /** Ripe {@code SapKnot}, mounted on a bannerfig log and facing the west descent. */
        SAP_KNOT_EAST
    }

    interface Sink {
        void put(int x, int y, int z, Material material);
    }

    static final int MIN_X = -22, MAX_X = 21, MIN_Z = -22, MAX_Z = 21, MIN_Y = -27, MAX_Y = 4;

    private static final int IN_MIN_X = -16, IN_MAX_X = 14, IN_MIN_Z = -18, IN_MAX_Z = 14;
    private static final int BOTTOM = -27;
    private static final int LADDER_X = -3, LADDER_Z = -18;

    /** cx, cy, cz, hidden dx, dy, dz: two visible blocks plus one block into the rock. */
    static final int[][] CLUSTERS = {
        {-16, -6, -8, -1, 0, 0},
        {-16, -9, 4, -1, 0, 0},
        {14, -16, 3, 1, 0, 0},
        {2, -22, -12, 0, 0, -1}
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
    private static final Map<Long, TreeSet<Integer>> WALK_LEVELS = new TreeMap<>();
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
        WALK_LEVELS.computeIfAbsent(key(x, z), k -> new TreeSet<>()).add(y);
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
        // The entrance walls own z -22..-19; only the pit rim gets a hand rail.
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
        if (x < IN_MIN_X || x > IN_MAX_X || z < IN_MIN_Z || z > IN_MAX_Z) return;
        if (chamfer(x, z)) return;
        RAIL.add(key3(x, y, z));
    }

    // ---------------------------------------------------------------- geometry

    private static boolean chamfer(int x, int z) {
        return (x - IN_MIN_X) + (z - IN_MIN_Z) < 2
            || (IN_MAX_X - x) + (z - IN_MIN_Z) < 2
            || (x - IN_MIN_X) + (IN_MAX_Z - z) < 2
            || (IN_MAX_X - x) + (IN_MAX_Z - z) < 2;
    }

    private static boolean isBridge(int x, int z) {
        return z >= 10 && z <= 14 && x >= -15 && x <= 14;
    }

    private static void bottom(Out out) {
        for (int x = IN_MIN_X; x <= IN_MAX_X; x++)
            for (int z = IN_MIN_Z; z <= IN_MAX_Z; z++) out.put(x, BOTTOM, z, Material.TILES);
    }

    private static void walls(Out out) {
        for (int y = BOTTOM; y <= 1; y++) {
            for (int x = -18; x <= -17; x++) for (int z = -20; z <= 16; z++) wall(out, x, y, z);
            for (int x = 15; x <= 16; x++) for (int z = -20; z <= 16; z++) wall(out, x, y, z);
            for (int z = -20; z <= -19; z++) for (int x = -16; x <= 14; x++) wall(out, x, y, z);
            for (int z = 15; z <= 16; z++) for (int x = -16; x <= 14; x++) wall(out, x, y, z);
        }
    }

    private static void wall(Out out, int x, int y, int z) {
        if (y >= -1 && y <= 2) {
            if ((z == -19 || z == -20) && x >= -1 && x <= 1) return;      // entrance
            if (z == -19 && x >= -2 && x <= 0) return;                    // ladder landing alcove
        }
        boolean inner = x == -17 || x == 15 || z == -19 || z == 15;
        Material m = inner ? Material.TILES
                : Math.floorMod(x * 7 + z * 13 + y * 3, 17) == 0 ? Material.COBBLE : Material.DEEPSLATE;
        out.put(x, y, z, m);
    }

    private static void carve(Out out) {
        // Clear to +3: the rim may sit up to three blocks above the origin, and a leftover
        // natural block over the open pit would read as a floating island.
        for (int y = BOTTOM + 1; y <= 3; y++)
            for (int x = IN_MIN_X; x <= IN_MAX_X; x++)
                for (int z = IN_MIN_Z; z <= IN_MAX_Z; z++)
                    if (!chamfer(x, z)) out.put(x, y, z, Material.AIR);
    }

    private static void chamfers(Out out) {
        for (int x = IN_MIN_X; x <= IN_MAX_X; x++)
            for (int z = IN_MIN_Z; z <= IN_MAX_Z; z++)
                if (chamfer(x, z))
                    for (int y = BOTTOM + 1; y <= 1; y++)
                        out.put(x, y, z, y >= -3 ? Material.COARSE_DIRT : Material.TILES);
    }

    private static void entrance(Out out) {
        for (int y = 0; y <= 2; y++)
            for (int x = -1; x <= 1; x++)
                for (int z = -22; z <= -19; z++) out.put(x, y, z, Material.AIR);
        for (int z = -22; z <= -20; z++)
            for (int y = -1; y <= 2; y++) {
                out.put(-2, y, z, Material.TILES);
                out.put(2, y, z, Material.TILES);
            }
        for (int z = -22; z <= -19; z++)
            for (int x = -2; x <= 2; x++) out.put(x, 3, z, Material.CALCITE);
        for (int y = 0; y <= 2; y++)
            for (int x = -2; x <= 0; x++) out.put(x, y, -19, Material.AIR);
    }

    private static void decks(Out out) {
        for (long cell : WALK) {
            int x = key3X(cell), y = key3Y(cell), z = key3Z(cell);
            boolean bridge = isBridge(x, z);
            out.put(x, y - 1, z, bridge ? Material.PLANK : Material.TILES);
            if (y - 2 > BOTTOM) out.put(x, y - 2, z, bridge ? Material.DARK_PLANK : Material.BRICKS);
        }
        for (long cell : RAIL) {
            if (WALK.contains(cell)) continue;
            int x = key3X(cell), y = key3Y(cell), z = key3Z(cell);
            boolean bridge = isBridge(x, z);
            out.put(x, y - 1, z, bridge ? Material.PLANK : Material.TILES);
            if (y - 2 > BOTTOM) out.put(x, y - 2, z, bridge ? Material.DARK_PLANK : Material.BRICKS);
        }
    }

    private static void railBlocks(Out out) {
        for (long cell : RAIL) {
            if (WALK.contains(cell)) continue;
            int x = key3X(cell), y = key3Y(cell), z = key3Z(cell);
            if (x == LADDER_X && z == LADDER_Z) continue;
            if (railOre(x, y, z)) continue;
            Material m = isBridge(x, z) ? Material.FENCE : Material.TILES;
            out.put(x, y, z, m);
            out.put(x, y + 1, z, m);
        }
    }

    private static boolean railOre(int x, int y, int z) {
        for (int[] c : CLUSTERS)
            if (x == c[0] && z == c[2] && (y == c[1] || y == c[1] + 1)) return true;
        return false;
    }

    private static void supports(Out out) {
        for (int i = 1; i < SEGMENTS.length; i++) {
            Segment s = SEGMENTS[i];
            boolean wood = i == 3;
            for (int j = 0; j <= s.length; j += 4) {
                int y = s.y - dropsAt(s.drops, j);
                int x = s.x + s.dx * j;
                int z = s.z + s.dz * j;
                if (s.dx == 0) {
                    support(out, x - 2, y - 3, z, wood);
                    support(out, x + 2, y - 3, z, wood);
                } else {
                    support(out, x, y - 3, z - 2, wood);
                    support(out, x, y - 3, z + 2, wood);
                }
            }
        }
    }

    private static void support(Out out, int x, int startY, int z, boolean wood) {
        if (x == LADDER_X && z == LADDER_Z) return;
        if (z == -13 && x >= -1 && x <= 5) return;   // ore outcrop
        if (z == -12 && x >= 0 && x <= 4) return;    // ore face
        TreeSet<Integer> levels = WALK_LEVELS.get(key(x, z));
        for (int y = startY; y > BOTTOM; y--) {
            boolean blocked = false;
            if (levels != null) {
                for (int level : levels) {
                    if (y >= level && y <= level + 2) {
                        blocked = true;
                        break;
                    }
                }
            }
            if (blocked) break;
            out.put(x, y, z, wood ? Material.DARK_LOG : Material.BRICKS);
        }
    }

    private static void ladder(Out out) {
        for (int y = BOTTOM + 1; y <= 0; y++) out.put(LADDER_X, y, LADDER_Z, Material.AIR);
        for (int y = BOTTOM + 1; y <= 0; y++) out.put(LADDER_X, y, LADDER_Z, Material.LADDER);
        for (int y = BOTTOM; y <= 2; y++) out.put(LADDER_X, y, LADDER_Z - 1, Material.BRICKS);
    }

    private static void outcrop(Out out) {
        for (int y = BOTTOM + 1; y <= -20; y++) {
            for (int x = 0; x <= 4; x++) out.put(x, y, -13, Material.TUFF);
            if (y <= -24) {
                out.put(-1, y, -13, Material.TUFF);
                out.put(5, y, -13, Material.TUFF);
            }
        }
    }

    private static void mineral(Out out) {
        for (int z = -16; z <= 10; z++) {
            for (int y = -20; y <= -5; y++) {
                int n = Math.floorMod((z + 16) / 3 + (y + 20) / 4, 4);
                out.put(-17, y, z, n == 0 ? Material.TILES : Material.POLISHED_DIORITE);
            }
        }
        rib(out, -16, -20, -4, -12);
        rib(out, -16, -20, -8, -2);
        rib(out, -16, -20, -6, 8);
    }

    private static void rib(Out out, int x, int fromY, int toY, int z) {
        for (int y = fromY; y <= toY; y++) out.put(x, y, z, Material.CALCITE);
    }

    /**
     * The sealed cache niche: a short pale calcite shelf, one sealed rich rain cache and one
     * lantern, all in the x=-17 inner course. The rail at x=-16, the road at x=-15..-13 and
     * the outer shell at x=-18 are untouched, so nothing is narrowed and the pit stays dry.
     * Runs after {@link #mineral} so it is the last writer in this neighbourhood.
     */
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

    private static void ores(Out out) {
        for (int[] c : CLUSTERS) {
            out.put(c[0], c[1], c[2], Material.RING_ORE);
            out.put(c[0], c[1] + 1, c[2], Material.RING_ORE);
            out.put(c[0] + c[3], c[1] + c[4], c[2] + c[5], Material.RING_ORE);
        }
    }

    private static void richOre(Out out) {
        out.put(-16, -26, 8, Material.RICH_ORE);
        out.put(-16, -25, 8, Material.RICH_ORE);
        out.put(-17, -26, 8, Material.RICH_ORE);
        out.put(-8, -26, -19, Material.RICH_ORE);
        out.put(-8, -25, -19, Material.RICH_ORE);
        out.put(-8, -26, -20, Material.RICH_ORE);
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
        out.put(6, -12, 14, Material.LANTERN);
        out.put(-4, -25, -19, Material.LANTERN);
    }

    private static void post(Out out, int x, int z, int y0, int y1, Material m) {
        for (int y = y0; y <= y1; y++) out.put(x, y, z, m);
    }

    private static void root(Out out) {
        for (int y = BOTTOM + 1; y <= 3; y++) {
            double t = (y - (BOTTOM + 1)) / 29.0;
            double rw = 2.0 - 0.5 * t, rz = 4.0 - 0.5 * t;
            double re = 1.05 - 0.15 * t, rze = 3.5 - 0.5 * t;
            for (int x = -3; x <= 4; x++) {
                for (int z = -3; z <= 5; z++) {
                    boolean west = sq((x + 2) / rw) + sq((z - 1) / rz) <= 1.0;
                    boolean east = sq((x - 3.5) / re) + sq((z - 1) / rze) <= 1.0;
                    if (west || east) out.put(x, y, z, Material.LOG_Y);
                }
            }
        }
        for (int x = 0; x <= 2; x++) {
            out.put(x, 3, 1, Material.LOG_X);
            out.put(x, 3, 4, Material.LOG_X);
        }
    }

    // A snapped limb on the east face of the central root, away from the perimeter walk.
    // The narrow end leaves space for a player-built bridge or a landing from above.
    private static void brokenLimb(Out out) {
        for (int x = 5; x <= 7; x++) {
            out.put(x, -8, 1, Material.LOG_X);
            if (x < 7) out.put(x, -8, 0, Material.LOG_X);
        }
        out.put(5, -8, 2, Material.LOG_X);
        out.put(5, -9, 1, Material.LOG_X);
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
        Out out = new Out(sink, clipMinX, clipMinY, clipMinZ, clipMaxX, clipMaxY, clipMaxZ);
        bottom(out);
        walls(out);
        carve(out);
        chamfers(out);
        entrance(out);
        decks(out);
        railBlocks(out);
        supports(out);
        ladder(out);
        outcrop(out);
        mineral(out);
        ores(out);
        richOre(out);
        posts(out);
        root(out);
        brokenLimb(out);
        westKnot(out);
        westNiche(out);
    }

    private static final class Out {
        private final Sink sink;
        private final int x0, y0, z0, x1, y1, z1;

        Out(Sink sink, int x0, int y0, int z0, int x1, int y1, int z1) {
            this.sink = sink;
            this.x0 = x0;
            this.y0 = y0;
            this.z0 = z0;
            this.x1 = x1;
            this.y1 = y1;
            this.z1 = z1;
        }

        void put(int x, int y, int z, Material m) {
            if (x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1) sink.put(x, y, z, m);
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
                errors.add("block outside the 44x44x32 box at " + x + "," + y + "," + z);
        }
        for (long cell : WALK) {
            int x = key3X(cell), y = key3Y(cell), z = key3Z(cell);
            Material floor = full.get(key3(x, y - 1, z));
            if (floor == null || floor == Material.AIR) errors.add("missing floor under " + x + "," + y + "," + z);
            for (int d = 0; d < 3; d++) {
                Material m = full.get(key3(x, y + d, z));
                if (m != Material.AIR) errors.add("headroom blocked above " + x + "," + y + "," + z + " at +" + d + ": " + m);
            }
        }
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
        for (int x = IN_MIN_X; x <= IN_MAX_X; x++)
            for (int z = IN_MIN_Z; z <= IN_MAX_Z; z++) {
                Material m = full.get(key3(x, BOTTOM, z));
                if (m == null || m == Material.AIR) errors.add("bottom cap hole at " + x + "," + z);
            }
        for (int y = BOTTOM + 1; y <= -2; y++) {
            for (int x = -18; x <= -17; x++)
                for (int z = -20; z <= 16; z++) wallHole(errors, full, x, y, z);
            for (int z = -20; z <= -19; z++)
                for (int x = -16; x <= 14; x++) wallHole(errors, full, x, y, z);
            for (int x = 15; x <= 16; x++)
                for (int z = -20; z <= 16; z++) wallHole(errors, full, x, y, z);
            for (int z = 15; z <= 16; z++)
                for (int x = -16; x <= 14; x++) wallHole(errors, full, x, y, z);
        }
        for (int x = IN_MIN_X; x <= IN_MAX_X; x++)
            for (int z = IN_MIN_Z; z <= IN_MAX_Z; z++)
                if (chamfer(x, z))
                    for (int y = BOTTOM + 1; y <= 1; y++)
                        if (full.get(key3(x, y, z)) == Material.AIR) errors.add("chamfer hole at " + x + "," + y + "," + z);
    }

    private static void wallHole(List<String> errors, Map<Long, Material> full, int x, int y, int z) {
        Material m = full.get(key3(x, y, z));
        if (m == null || m == Material.AIR) errors.add("outer wall hole at " + x + "," + y + "," + z);
    }

    private static void verifyFeatures(List<String> errors, Map<Long, Material> full) {
        expect(errors, full, "bridge deck", 0, -14, 12, Material.PLANK);
        expect(errors, full, "bridge rail", 0, -13, 10, Material.FENCE);
        expect(errors, full, "bridge pier", 2, -16, 10, Material.DARK_LOG);
        expect(errors, full, "west calcite rib", -16, -5, -12, Material.CALCITE);
        expect(errors, full, "root west lobe", -2, 0, 1, Material.LOG_Y);
        expect(errors, full, "support above loop", -8, -23, -18, Material.BRICKS);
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
        int ring = 0, rich = 0;
        for (Material m : full.values()) {
            if (m == Material.RING_ORE) ring++;
            if (m == Material.RICH_ORE) rich++;
        }
        if (ring != 12) errors.add("expected 12 ring iron ore blocks, found " + ring);
        if (rich != 6) errors.add("expected two rich ore pockets of three, found " + rich);
        for (int[] c : CLUSTERS) {
            if (full.get(key3(c[0], c[1], c[2])) != Material.RING_ORE) errors.add("cluster centre missing at " + c[0] + "," + c[1] + "," + c[2]);
            if (full.get(key3(c[0], c[1] + 1, c[2])) != Material.RING_ORE) errors.add("cluster upper block missing at " + c[0] + "," + c[2]);
            if (full.get(key3(c[0] + c[3], c[1] + c[4], c[2] + c[5])) != Material.RING_ORE) errors.add("cluster inner block missing at " + c[0] + "," + c[2]);
        }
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
        return ((long) (x + 64) << 42) | ((long) (y + 64) << 21) | (z + 64);
    }

    static int key3X(long k) {
        return (int) (k >>> 42) - 64;
    }

    static int key3Y(long k) {
        return (int) ((k >>> 21) & 0x1FFFFF) - 64;
    }

    static int key3Z(long k) {
        return (int) (k & 0x1FFFFF) - 64;
    }
}

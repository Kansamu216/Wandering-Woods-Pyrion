package dev.kansamu.pyrion;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * Deterministic local-coordinate layout of the boatyard.
 *
 * <p>Local space is  64x56,
 * +X east, +Y up, +Z south, origin at the north-west corner, the dry-dock floor top at
 * Y=0 and the entry at Y=7.  The boss centre is (32,0,29).  Both the structure pieces and
 * the game test read this one class, so chunk order, seeds and reloads cannot change the
 * result.</p>
 *
 * <p>The build order is fixed: foundations, carving, floors, walls, decks, stairs, the
 * return corridor, headroom clearing, then props.  The sink clips every write to the
 * requested local box, which is what keeps each chunk piece independent.</p>
 */
final class BoatyardLayout {
    enum Material {
        AIR, SANDSTONE, CUT_SANDSTONE, PLANK, DARK_PLANK, PEELED_OAK,
        BEAM_Y, BEAM_X, BEAM_Z, FENCE, TERRACOTTA, CALCITE, LANTERN, HANGING_LANTERN,
        LADDER, BELL, FLAG, NET, BARREL, FIG_LEAVES, MOSS, OCHRE
    }

    interface Sink {
        void put(int x, int y, int z, Material material);
    }

    static final int MIN_X = 0, MAX_X = 63, MIN_Z = 0, MAX_Z = 55, MIN_Y = -5, MAX_Y = 20;
    static final int ENTRY_X = 32, ENTRY_Y = 7, ENTRY_Z = 2;
    static final int CENTER_X = 32, CENTER_Y = 0, CENTER_Z = 29;
    static final int BELL_X = 32, BELL_Z = 41;
    static final int POOL_MIN_X = 18, POOL_MAX_X = 46, POOL_MIN_Z = 17, POOL_MAX_Z = 41;
    static final int LADDER_X = 49, LADDER_Z = 13;
    static final int RETURN_MIN_X = 48, RETURN_MAX_X = 50;

    private static final int UPPER_Y = 7;
    private static final int MID_Y = 3;
    private static final int LOWER_Y = 0;

    /** Two descending lines.  The west line has a half landing at the hanging-basket room. */
    private record Segment(int x, int y, int z, int dx, int dz, int length, int[] drops) {}

    private static final Segment WEST_UPPER = new Segment(9, UPPER_Y, 16, 0, 1, 12, new int[]{3, 6, 9, 12});
    private static final Segment WEST_LOWER = new Segment(9, MID_Y, 32, 0, 1, 10, new int[]{3, 6, 9});
    private static final Segment EAST_STAIRS = new Segment(53, UPPER_Y, 16, 0, 1, 21, new int[]{3, 6, 9, 12, 15, 18, 21});

    private static final TreeSet<Long> WALK = new TreeSet<>();
    private static final List<int[]> WEST_ROUTE = new ArrayList<>();
    private static final List<int[]> EAST_ROUTE = new ArrayList<>();
    private static final long LADDER_HOLE = key3(LADDER_X, 7, LADDER_Z);
    private static final long LADDER_BACK_WALL = key3(LADDER_X + 1, 7, LADDER_Z);

    static {
        // Entry platform and its two steps down to the approach ground.
        pad(30, 7, 2, 34, 2);
        pad(30, 6, 1, 34, 1);
        pad(30, 5, 0, 34, 0);
        pad(31, 7, 3, 33, 10);

        // Stand, both upper galleries, the west net rack and the east rib alley.
        pad(27, 7, 11, 37, 15);
        pad(8, 7, 11, 26, 13);
        pad(8, 7, 10, 10, 16);
        pad(37, 7, 11, 50, 13);
        pad(50, 7, 11, 54, 13);
        pad(52, 7, 10, 54, 16);
        pad(48, 7, 13, 49, 13);
        pad(48, 7, 14, 50, 15);

        // West half landing and the east bottom landing.
        pad(8, MID_Y, 28, 10, 32);
        pad(52, LOWER_Y, 37, 54, 42);

        // Lower court, repair platform and the return corridor beside the pool.
        pad(8, LOWER_Y, 42, 56, 44);
        pad(27, LOWER_Y, 42, 37, 47);
        pad(48, LOWER_Y, 14, 50, 42);
        walk(48, LOWER_Y, 13);

        // Dense route samples for the game test and for the connectivity check.
        WEST_ROUTE.add(new int[]{ENTRY_X, 7, 13});
        WEST_ROUTE.add(new int[]{ENTRY_X, 7, 12});
        for (int x = 31; x >= 9; x--) route(WEST_ROUTE, x, 7, 12);
        for (int z = 13; z <= 16; z++) route(WEST_ROUTE, 9, 7, z);
        addSegment(WEST_UPPER, WEST_ROUTE);
        for (int z = 29; z <= 31; z++) route(WEST_ROUTE, 9, MID_Y, z);
        addSegment(WEST_LOWER, WEST_ROUTE);
        route(WEST_ROUTE, 9, LOWER_Y, 43);

        EAST_ROUTE.add(new int[]{ENTRY_X, 7, 13});
        EAST_ROUTE.add(new int[]{ENTRY_X, 7, 12});
        for (int x = 33; x <= 53; x++) route(EAST_ROUTE, x, 7, 12);
        for (int z = 13; z <= 16; z++) route(EAST_ROUTE, 53, 7, z);
        addSegment(EAST_STAIRS, EAST_ROUTE);
        for (int z = 38; z <= 42; z++) route(EAST_ROUTE, 53, LOWER_Y, z);
        route(EAST_ROUTE, 53, LOWER_Y, 43);
    }

    private BoatyardLayout() {}

    // ---------------------------------------------------------------- route generation

    private static int dropsAt(int[] drops, int step) {
        int n = 0;
        for (int drop : drops) if (drop <= step) n++;
        return n;
    }

    private static void pad(int x0, int y, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) walk(x, y, z);
    }

    private static void walk(int x, int y, int z) {
        long key = key3(x, y, z);
        if (key == LADDER_HOLE || key == LADDER_BACK_WALL) return;
        WALK.add(key);
    }

    private static void addSegment(Segment segment, List<int[]> route) {
        for (int i = 0; i <= segment.length; i++) {
            int y = segment.y - dropsAt(segment.drops, i);
            int x = segment.x + segment.dx * i;
            int z = segment.z + segment.dz * i;
            for (int side = -1; side <= 1; side++) {
                if (segment.dx == 0) walk(x + side, y, z);
                else walk(x, y, z + side);
            }
            route(route, x, y, z);
        }
    }

    private static void route(List<int[]> route, int x, int y, int z) {
        if (!route.isEmpty()) {
            int[] last = route.get(route.size() - 1);
            if (last[0] == x && last[1] == y && last[2] == z) return;
        }
        route.add(new int[]{x, y, z});
    }

    // ---------------------------------------------------------------- placement

    static void build(Sink sink) {
        build(sink, MIN_X, MIN_Y, MIN_Z, MAX_X, MAX_Y, MAX_Z);
    }

    /** Emit only cells inside the given local box, in the same fixed order as the full pass. */
    static void build(Sink sink, int clipMinX, int clipMinY, int clipMinZ,
                      int clipMaxX, int clipMaxY, int clipMaxZ) {
        Out out = new Out(sink, clipMinX, clipMinY, clipMinZ, clipMaxX, clipMaxY, clipMaxZ);
        foundations(out);
        carve(out);
        poolFloor(out);
        poolWalls(out);
        lowerCourt(out);
        upperDecks(out);
        stairs(out, WEST_UPPER, true);
        stairs(out, WEST_LOWER, true);
        stairs(out, EAST_STAIRS, false);
        landings(out);
        returnCorridor(out);
        clearWalk(out);
        supports(out);
        roofs(out);
        stand(out);
        westRack(out);
        eastAlley(out);
        repairPlatform(out);
        ladder(out);
        overgrownLookout(out);
        tornSail(out);
        mast(out);
        fourCornerPosts(out);
        bell(out);
        centre(out);
    }

    private static void foundations(Out out) {
        // Solid under the dry dock and the lower quay so no cave or water pocket opens below.
        fill(out, POOL_MIN_X, -4, POOL_MIN_Z, POOL_MAX_X, -2, POOL_MAX_Z, Material.SANDSTONE);
        fill(out, 8, -3, 42, 56, -2, 48, Material.SANDSTONE);
        fill(out, RETURN_MIN_X, -3, 13, RETURN_MAX_X, -2, 42, Material.SANDSTONE);
        // Entry steps get a short plinth instead of floating over lower ground.
        fill(out, 30, 3, 0, 34, 5, 2, Material.SANDSTONE);
    }

    private static void carve(Out out) {
        // The dry dock is open to the sky: no natural block may roof it or fill it.
        clear(out, POOL_MIN_X, 0, POOL_MIN_Z, POOL_MAX_X, 16, POOL_MAX_Z);
        clear(out, 8, 0, 42, 56, 2, 48);
        clear(out, RETURN_MIN_X, 0, 13, RETURN_MAX_X, 2, 42);
        clear(out, 52, 0, 37, 54, 2, 42);
        clear(out, 7, 7, 10, 56, 9, 16);
        clear(out, 30, 4, 0, 34, 9, 10);
        clear(out, 8, MID_Y, 28, 13, MID_Y + 2, 32);
        clear(out, 27, 7, 11, 37, 10, 16);
    }

    private static void poolFloor(Out out) {
        for (int x = POOL_MIN_X; x <= POOL_MAX_X; x++) {
            for (int z = POOL_MIN_Z; z <= POOL_MAX_Z; z++) {
                int dx = Math.abs(x - CENTER_X);
                int dz = Math.abs(z - CENTER_Z);
                int rim = Math.min(POOL_MAX_X - x, x - POOL_MIN_X);
                rim = Math.min(rim, Math.min(POOL_MAX_Z - z, z - POOL_MIN_Z));
                // A continuous clay boundary and a pale inner lip read from the upper gallery.
                // The broken lozenge repeats the eye woven into the ferry's pennant.
                Material material;
                if (rim == 0) {
                    material = Material.TERRACOTTA;
                } else if (rim == 1) {
                    material = Material.CALCITE;
                } else if (Math.abs(dx - 11) + Math.abs(dz - 9) == 1) {
                    material = Material.PLANK;
                } else if (dx + dz == 6 || dx == 0 && dz > 6 || dz == 0 && dx > 6) {
                    material = Material.TERRACOTTA;
                } else if (dx + dz == 5 || dx + dz == 2) {
                    material = Material.CALCITE;
                } else if (dx + dz <= 1) {
                    material = Material.PLANK;
                } else if (dx + dz < 5 || dx + dz == 7) {
                    material = Material.DARK_PLANK;
                } else if (dx <= 2 || (dz == 3 || dz == 9) && dx <= 10) {
                    material = Material.PLANK;
                } else {
                    material = Material.CUT_SANDSTONE;
                }
                out.put(x, -1, z, material);
            }
        }
    }

    private static void poolWalls(Out out) {
        fill(out, 17, -3, 16, 17, 6, 41, Material.SANDSTONE);
        fill(out, 47, -3, 16, 47, 6, 41, Material.SANDSTONE);
        fill(out, 17, -3, 16, 47, 6, 16, Material.SANDSTONE);

        // Ivory calcite ribs and dark bannerfig walings on the retaining faces.
        for (int z : new int[]{20, 24, 28, 32, 36, 40}) {
            column(out, 17, 0, 5, z, Material.CALCITE);
            column(out, 47, 0, 5, z, Material.CALCITE);
        }
        for (int x : new int[]{21, 25, 29, 33, 37, 41, 45}) column(out, x, 0, 5, 16, Material.CALCITE);
        for (int z = 17; z <= 41; z++) {
            out.put(17, 5, z, Material.BEAM_Z);
            out.put(47, 5, z, Material.BEAM_Z);
        }
        for (int x = 18; x <= 47; x++) out.put(x, 5, 16, Material.BEAM_X);
    }

    private static void lowerCourt(Out out) {
        for (int x = 8; x <= 56; x++) {
            for (int z = 42; z <= 48; z++) {
                Material material;
                if (z == 42 || z == 48) material = Material.CUT_SANDSTONE;
                else if (z == 43 || z == 44) material = Material.PLANK;
                else material = Material.SANDSTONE;
                out.put(x, -1, z, material);
            }
        }
    }

    private static void upperDecks(Out out) {
        // Entry landing: Y7 at Z2, one step down at Z1 and Z0 so the deck meets the bank.
        floor(out, 30, 6, 2, 34, 2, Material.PLANK);
        floor(out, 30, 5, 1, 34, 1, Material.PLANK);
        floor(out, 30, 4, 0, 34, 0, Material.PLANK);
        floor(out, 31, 6, 3, 33, 10, Material.PLANK);

        // Stand and both long galleries, built as five-wide decks with a three-wide centre.
        floor(out, 27, 6, 11, 37, 15, Material.PLANK);
        floor(out, 14, 6, 10, 26, 14, Material.PLANK);
        floor(out, 7, 6, 10, 13, 16, Material.PLANK);
        floor(out, 38, 6, 10, 49, 14, Material.PLANK);
        floor(out, 50, 6, 10, 56, 16, Material.PLANK);
        floor(out, 48, 6, 13, 49, 13, Material.PLANK);
        floor(out, 48, 6, 14, 50, 15, Material.PLANK);
    }

    private static void stairs(Out out, Segment segment, boolean bothSides) {
        for (int i = 0; i <= segment.length; i++) {
            int y = segment.y - dropsAt(segment.drops, i);
            int x = segment.x + segment.dx * i;
            int z = segment.z + segment.dz * i;
            for (int side = -1; side <= 1; side++) {
                if (segment.dx == 0) floor(out, x + side, y - 1, z, x + side, z, Material.PLANK);
                else floor(out, x, y - 1, z + side, x, z + side, Material.PLANK);
            }
            int[] sides = bothSides ? new int[]{-2, 2} : new int[]{2};
            for (int side : sides) {
                int sx = x + side;
                if (segment.dx == 0) {
                    if (sx < MIN_X || sx > MAX_X) continue;
                    floor(out, sx, y - 1, z, sx, z, Material.CUT_SANDSTONE);
                    // The last west step opens into the lower court; a fence would block it.
                    if (!(z == 42 && sx == 11)) out.put(sx, y, z, Material.FENCE);
                } else {
                    int sz = z + side;
                    if (sz < MIN_Z || sz > MAX_Z) continue;
                    floor(out, x, y - 1, sz, x, sz, Material.CUT_SANDSTONE);
                    out.put(x, y, sz, Material.FENCE);
                }
            }
        }
    }

    private static void landings(Out out) {
        // The half landing between the two west flights and the bottom landing of the east
        // flight are wider than the stair runs; without these slabs the walk cells would
        // hang one block above the generated floor.
        floor(out, 8, 2, 28, 13, 32, Material.PLANK);
        floor(out, 52, -1, 37, 54, 42, Material.CUT_SANDSTONE);
        // A small hanging-basket niche off the west half landing.
        out.put(12, 3, 30, Material.BARREL);
        for (int y = 3; y <= 4; y++) out.put(13, y, 29, Material.BEAM_Y);
        out.put(13, 5, 29, Material.LANTERN);
        out.put(13, 3, 30, Material.NET);
    }

    private static void returnCorridor(Out out) {
        for (int x = RETURN_MIN_X; x <= RETURN_MAX_X; x++) {
            for (int z = 13; z <= 42; z++) {
                out.put(x, -1, z, x == 49 ? Material.PLANK : Material.SANDSTONE);
            }
        }
        // Inner wall between the return corridor and the east stair flight.  It stops at
        // Z41 so the lower court stays open at the stairs' foot.
        fill(out, 51, -1, 16, 51, 6, 41, Material.SANDSTONE);
        for (int z : new int[]{20, 26, 32, 38}) column(out, 51, 0, 5, z, Material.CALCITE);
        for (int z = 16; z <= 41; z++) out.put(51, 5, z, Material.BEAM_Z);
        // Ladder back wall (the ladder faces west).
        column(out, 50, 0, 8, 13, Material.BEAM_Y);
    }

    private static void clearWalk(Out out) {
        for (long cell : WALK) {
            int x = key3X(cell), y = key3Y(cell), z = key3Z(cell);
            out.put(x, y, z, Material.AIR);
            out.put(x, y + 1, z, Material.AIR);
            out.put(x, y + 2, z, Material.AIR);
        }
    }

    private static void supports(Out out) {
        // Gallery posts: both sides of the covered upper walks.
        for (int x : new int[]{14, 20, 26}) {
            column(out, x, -1, 5, 10, Material.BEAM_Y);
            column(out, x, -1, 5, 14, Material.BEAM_Y);
        }
        for (int x : new int[]{38, 44}) {
            column(out, x, -1, 5, 10, Material.BEAM_Y);
            column(out, x, -1, 5, 14, Material.BEAM_Y);
        }
        column(out, 49, -1, 5, 10, Material.BEAM_Y);
        column(out, 51, -1, 5, 14, Material.BEAM_Y);
        // Upper-deck posts standing on the galleries, carrying the roof beams.  They sit
        // in the Z=10 and Z=14 rows, outside the three-wide centre walk.
        for (int x : new int[]{14, 20, 26}) {
            column(out, x, 7, 9, 10, Material.BEAM_Y);
            column(out, x, 7, 9, 14, Material.BEAM_Y);
        }
        for (int x : new int[]{38, 44}) {
            column(out, x, 7, 9, 10, Material.BEAM_Y);
            column(out, x, 7, 9, 14, Material.BEAM_Y);
        }
        column(out, 49, 7, 9, 10, Material.BEAM_Y);
        column(out, 51, 7, 9, 14, Material.BEAM_Y);
        // Rack, alley and stand posts stand on the upper deck, so they never cut through
        // the lower return corridor or its three-block headroom.
        for (int x : new int[]{7, 13}) {
            column(out, x, 7, 9, 10, Material.BEAM_Y);
            column(out, x, 7, 9, 16, Material.BEAM_Y);
        }
        for (int x : new int[]{50, 56}) {
            column(out, x, 7, 9, 10, Material.BEAM_Y);
            column(out, x, 7, 9, 16, Material.BEAM_Y);
        }
        for (int x : new int[]{26, 38}) {
            column(out, x, 7, 10, 10, Material.BEAM_Y);
            column(out, x, 7, 10, 16, Material.BEAM_Y);
        }
    }

    private static void roofs(Out out) {
        // West gallery roof, open skylight over the middle.
        roof(out, 14, 10, 10, 26, 14, 18, 11, 20, 13);
        // East gallery roof, skylight before the rib alley.
        roof(out, 38, 10, 10, 49, 14, 43, 11, 45, 13);
        // East rib alley roof and its 3x3 opening.
        roof(out, 50, 10, 10, 56, 16, 52, 12, 54, 14);
        // Higher stand canopy with the five-wide central oculus.
        roof(out, 26, 11, 11, 38, 16, 30, 12, 34, 14);
    }

    private static void stand(Out out) {
        // Old ship beams across the lookout, with calcite inlays on the four posts.
        for (int x = 26; x <= 38; x++) {
            out.put(x, 10, 10, Material.BEAM_X);
            out.put(x, 10, 11, Material.BEAM_X);
            out.put(x, 10, 16, Material.BEAM_X);
        }
        for (int z = 10; z <= 16; z++) {
            out.put(26, 10, z, Material.BEAM_Z);
            out.put(38, 10, z, Material.BEAM_Z);
        }
        for (int[] post : new int[][]{{26, 10}, {26, 16}, {38, 10}, {38, 16}})
            out.put(post[0], 8, post[1], Material.CALCITE);

        // Southern rail with the documented five-block window over the boss centre.
        for (int x : new int[]{27, 28, 29, 35, 36, 37}) out.put(x, 7, 16, Material.FENCE);
        out.put(28, 9, 16, Material.HANGING_LANTERN);
        out.put(36, 9, 16, Material.HANGING_LANTERN);
    }

    private static void westRack(Out out) {
        // Net-drying frame: four dark beams, a white net sheet and two barrels.
        for (int x = 7; x <= 13; x++) {
            out.put(x, 10, 10, Material.BEAM_X);
            out.put(x, 10, 16, Material.BEAM_X);
        }
        for (int z = 10; z <= 16; z++) {
            out.put(7, 10, z, Material.BEAM_Z);
            out.put(13, 10, z, Material.BEAM_Z);
        }
        for (int y = 7; y <= 9; y++) {
            for (int z = 15; z <= 16; z++) out.put(13, y, z, Material.NET);
            out.put(12, y, 16, Material.NET);
        }
        out.put(7, 8, 13, Material.CALCITE);
        for (int x : new int[]{7, 13}) {
            out.put(x, 10, 10, Material.TERRACOTTA);
            out.put(x, 10, 16, Material.TERRACOTTA);
        }
        out.put(11, 7, 15, Material.BARREL);
        out.put(12, 7, 15, Material.BARREL);
        out.put(12, 9, 10, Material.HANGING_LANTERN);
    }

    private static void eastAlley(Out out) {
        // Rib alley: calcite ribs, barrels, red tile eaves and a roofed walk.
        for (int x = 50; x <= 56; x++) {
            out.put(x, 10, 10, Material.TERRACOTTA);
            out.put(x, 10, 16, Material.TERRACOTTA);
        }
        for (int y = 7; y <= 9; y++) {
            for (int z : new int[]{11, 13, 15}) out.put(56, y, z, Material.CALCITE);
        }
        out.put(55, 7, 15, Material.BARREL);
        out.put(55, 7, 14, Material.BARREL);
        out.put(56, 9, 12, Material.HANGING_LANTERN);
        out.put(56, 10, 10, Material.TERRACOTTA);
        out.put(56, 10, 16, Material.TERRACOTTA);
    }

    private static void repairPlatform(Out out) {
        // Bright plank deck with a dark cradle outline and two beams for the return ladder.
        floor(out, 27, -1, 42, 37, 47, Material.PLANK);
        for (int x = 27; x <= 37; x++) {
            out.put(x, -1, 42, Material.DARK_PLANK);
            out.put(x, -1, 47, Material.DARK_PLANK);
        }
        for (int z = 43; z <= 46; z++) {
            out.put(29, -1, z, Material.DARK_PLANK);
            out.put(30, -1, z, Material.DARK_PLANK);
            out.put(34, -1, z, Material.DARK_PLANK);
            out.put(35, -1, z, Material.DARK_PLANK);
        }
        for (int[] post : new int[][]{{26, 41}, {38, 41}, {26, 48}, {38, 48}})
            column(out, post[0], 0, 2, post[1], Material.BEAM_Y);
        for (int x = 26; x <= 38; x++) {
            out.put(x, 3, 41, Material.BEAM_X);
            out.put(x, 3, 48, Material.BEAM_X);
        }
        for (int z = 41; z <= 48; z++) {
            out.put(26, 3, z, Material.BEAM_Z);
            out.put(38, 3, z, Material.BEAM_Z);
        }
        out.put(27, 2, 41, Material.HANGING_LANTERN);
        out.put(37, 2, 41, Material.HANGING_LANTERN);
        out.put(27, 2, 48, Material.HANGING_LANTERN);
        out.put(37, 2, 48, Material.HANGING_LANTERN);
        // Mooring posts along the south edge, clear of the walk.
        for (int x : new int[]{24, 28, 36, 40}) column(out, x, 0, 1, 48, Material.PEELED_OAK);
    }

    private static void ladder(Out out) {
        for (int y = 0; y <= 7; y++) out.put(LADDER_X, y, LADDER_Z, Material.LADDER);
        // The back wall column is already placed by returnCorridor; keep the top clear.
        out.put(LADDER_X, 8, LADDER_Z, Material.AIR);
        out.put(LADDER_X, 9, LADDER_Z, Material.AIR);
        // A side lamp niche at the foot of the ladder, outside the three-wide corridor.
        out.put(51, 1, 20, Material.LANTERN);
        out.put(51, 0, 20, Material.SANDSTONE);
    }

    // A fig has grown through the west end of the old drying rack. Its roots wrap
    // the outer pilings, leaving the observation window and the dry dock open.
    private static void overgrownLookout(Out out) {
        for (int x = 4; x <= 6; x++) {
            for (int z = 10; z <= 12; z++) {
                if (x == 4 && z == 10) continue;
                column(out, x, MIN_Y, 15 + (x == 5 ? 2 : 0), z, Material.BEAM_Y);
            }
        }
        for (int i = 0; i < 5; i++) {
            column(out, 5, MIN_Y, 12 - i * 2, 9 - i, Material.BEAM_Y);
            column(out, 6, MIN_Y, 11 - i * 2, 13 + i, Material.BEAM_Y);
            out.put(5, 13 - i * 2, 9 - i, Material.MOSS);
        }
        for (int x = 6; x <= 16; x++) {
            int y = 14 + (x - 6) / 4;
            if ((x - 6) % 4 == 0) out.put(x, y - 1, 11, Material.BEAM_Y);
            out.put(x, y, 11, Material.BEAM_X);
        }
        for (int z = 12; z <= 20; z++) out.put(5, 14, z, Material.BEAM_Z);
        column(out, 5, 10, 13, 19, Material.BEAM_Y);
        column(out, 14, 12, 15, 11, Material.BEAM_Y);
        out.put(14, 11, 11, Material.HANGING_LANTERN);
        crown(out, 5, 18, 10, 5);
        crown(out, 13, 17, 11, 4);
        crown(out, 5, 15, 18, 4);
    }

    private static void crown(Out out, int x, int y, int z, int radius) {
        for (int h = 0; h <= 2; h++) {
            int r = radius - h;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int fringe = Math.floorMod(13 * dx + 7 * dz + x + h, 5);
                    if (dx * dx + dz * dz <= r * r + fringe) {
                        out.put(x + dx, y + h, z + dz, Material.FIG_LEAVES);
                    }
                }
            }
        }
    }

    // A split ochre sail above the eastern gallery repeats the diamond on the pool floor.
    private static void tornSail(Out out) {
        column(out, 49, 11, 19, 10, Material.BEAM_Y);
        for (int x = 43; x <= 55; x++) {
            out.put(x, 17, 10, Material.BEAM_X);
            if (x == 43 || x == 55) {
                out.put(x, 16, 10, Material.HANGING_LANTERN);
                continue;
            }
            int dx = Math.abs(x - 49);
            int hem = 11 + Math.floorMod(x * 7, 3) + (x == 51 ? 2 : 0);
            for (int y = 16; y >= hem; y--) {
                int diamond = dx + Math.abs(y - 14);
                Material cloth = diamond == 2 ? Material.NET : diamond < 2 || dx == 5 ? Material.FLAG : Material.OCHRE;
                out.put(x, y, 9, cloth);
            }
            out.put(x, 17, 9, Material.BEAM_X);
        }
    }

    private static void mast(Out out) {
        // One slanted broken mast near the east rim; the top carries a small red flag.
        int[][] logs = {
            {44, 0, 25}, {44, 1, 24}, {43, 2, 23}, {43, 3, 22},
            {42, 4, 21}, {42, 5, 20}, {41, 6, 19}, {41, 7, 18}
        };
        for (int[] log : logs) out.put(log[0], log[1], log[2], Material.BEAM_Y);
        out.put(41, 8, 18, Material.FENCE);
        out.put(40, 8, 18, Material.FLAG);
        out.put(39, 8, 18, Material.FLAG);
    }

    private static void fourCornerPosts(Out out) {
        for (int x : new int[]{21, 43}) {
            for (int z : new int[]{20, 38}) {
                out.put(x, 0, z, Material.PEELED_OAK);
                out.put(x, 1, z, Material.PEELED_OAK);
            }
        }
    }

    private static void bell(Out out) {
        out.put(BELL_X, 0, BELL_Z, Material.BELL);
    }

    private static void centre(Out out) {
        // Keep the boss's feet and the sightline from the stand absolutely clear.
        clear(out, CENTER_X - 1, CENTER_Y, CENTER_Z - 1, CENTER_X + 1, CENTER_Y + 2, CENTER_Z + 1);
    }

    // ---------------------------------------------------------------- primitives

    private static void floor(Out out, int x0, int y, int z0, int x1, int z1, Material material) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (y == 6 && x == LADDER_X && z == LADDER_Z) continue;
                out.put(x, y, z, material);
            }
        }
    }

    private static void fill(Out out, int x0, int y0, int z0, int x1, int y1, int z1, Material material) {
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++)
                for (int z = z0; z <= z1; z++) out.put(x, y, z, material);
    }

    private static void clear(Out out, int x0, int y0, int z0, int x1, int y1, int z1) {
        fill(out, x0, y0, z0, x1, y1, z1, Material.AIR);
    }

    private static void column(Out out, int x, int y0, int y1, int z, Material material) {
        for (int y = y0; y <= y1; y++) out.put(x, y, z, material);
    }

    private static void roof(Out out, int x0, int y, int z0, int x1, int z1,
                             int skyX0, int skyZ0, int skyX1, int skyZ1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (x >= skyX0 && x <= skyX1 && z >= skyZ0 && z <= skyZ1) continue;
                out.put(x, y, z, Material.DARK_PLANK);
                if (x == x0 || x == x1 || z == z0 || z == z1) out.put(x, y, z, Material.TERRACOTTA);
            }
        }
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

        void put(int x, int y, int z, Material material) {
            if (x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1) {
                sink.put(x, y, z, material);
            }
        }
    }

    // ---------------------------------------------------------------- verification

    static Map<Long, Material> snapshot() {
        return record(BoatyardLayout::build);
    }

    static Map<Long, Material> clip(Map<Long, Material> full, int x0, int y0, int z0, int x1, int y1, int z1) {
        Map<Long, Material> out = new HashMap<>();
        for (Map.Entry<Long, Material> entry : full.entrySet()) {
            int x = key3X(entry.getKey()), y = key3Y(entry.getKey()), z = key3Z(entry.getKey());
            if (x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1) {
                out.put(entry.getKey(), entry.getValue());
            }
        }
        return out;
    }

    static Map<Long, Material> record(Consumer<Sink> action) {
        Map<Long, Material> map = new HashMap<>();
        action.accept((x, y, z, material) -> map.put(key3(x, y, z), material));
        return map;
    }

    /** Every invariant the first delivery must hold, checked against the same layout data. */
    static List<String> verify() {
        List<String> errors = new ArrayList<>();
        Map<Long, Material> full = snapshot();
        verifyBounds(errors, full);
        verifyWalk(errors, full);
        verifyRoutes(errors, full);
        verifyWidths(errors, full);
        verifyArena(errors, full);
        verifyLadder(errors, full);
        verifyFeatures(errors, full);
        verifySightline(errors, full);
        errors.addAll(verifyPieces(full));
        return errors;
    }

    private static void verifyBounds(List<String> errors, Map<Long, Material> full) {
        for (long key : full.keySet()) {
            int x = key3X(key), y = key3Y(key), z = key3Z(key);
            if (x < MIN_X || x > MAX_X || y < MIN_Y || y > MAX_Y || z < MIN_Z || z > MAX_Z) {
                errors.add("block outside the 64x56x26 box at " + x + "," + y + "," + z);
            }
        }
    }

    private static void verifyWalk(List<String> errors, Map<Long, Material> full) {
        for (long cell : WALK) {
            int x = key3X(cell), y = key3Y(cell), z = key3Z(cell);
            Material floor = full.get(key3(x, y - 1, z));
            if (!isFloor(floor)) errors.add("missing floor under walk cell " + x + "," + y + "," + z);
            for (int d = 0; d < 3; d++) {
                Material material = full.get(key3(x, y + d, z));
                if (material != Material.AIR) {
                    errors.add("headroom blocked above " + x + "," + y + "," + z + " at +" + d + ": " + material);
                }
            }
        }
    }

    private static void verifyRoutes(List<String> errors, Map<Long, Material> full) {
        if (WEST_ROUTE.size() < 40) errors.add("west route is too short: " + WEST_ROUTE.size());
        if (EAST_ROUTE.size() < 40) errors.add("east route is too short: " + EAST_ROUTE.size());
        verifyRoute(errors, full, WEST_ROUTE, "west");
        verifyRoute(errors, full, EAST_ROUTE, "east");

        Set<Long> reachable = reachable(full, ENTRY_X, 7, ENTRY_Z);
        expectReachable(errors, reachable, ENTRY_X, 7, ENTRY_Z, "entry");
        expectReachable(errors, reachable, 9, 7, 13, "west rack");
        expectReachable(errors, reachable, 53, 7, 13, "east alley");
        expectReachable(errors, reachable, 32, 7, 13, "stand");
        expectReachable(errors, reachable, 9, LOWER_Y, 43, "west lower ground");
        expectReachable(errors, reachable, 53, LOWER_Y, 43, "east waterline");
        expectReachable(errors, reachable, 32, LOWER_Y, 43, "repair platform");
        expectReachable(errors, reachable, 49, LOWER_Y, 30, "return corridor");
        expectReachable(errors, reachable, 49, 7, 14, "ladder landing");
        expectReachable(errors, reachable, CENTER_X, CENTER_Y, CENTER_Z, "boss centre");
    }

    private static void verifyRoute(List<String> errors, Map<Long, Material> full, List<int[]> route, String name) {
        if (route.isEmpty()) {
            errors.add(name + " route is empty");
            return;
        }
        int[] first = route.get(0);
        if (first[0] != ENTRY_X || first[1] != 7 || first[2] != 13) {
            errors.add(name + " route does not start at the stand");
        }
        for (int i = 0; i < route.size(); i++) {
            int[] point = route.get(i);
            if (!standable(full, point[0], point[1], point[2])) {
                errors.add(name + " route step " + i + " is not walkable at " + point[0] + "," + point[1] + "," + point[2]);
            }
            if (i == 0) continue;
            int[] previous = route.get(i - 1);
            int dx = Math.abs(point[0] - previous[0]);
            int dz = Math.abs(point[2] - previous[2]);
            int dy = point[1] - previous[1];
            if (dx + dz != 1) errors.add(name + " route gap at step " + i);
            if (dy < -1 || dy > 1) errors.add(name + " route jumped " + dy + " at step " + i);
        }
    }

    private static void verifyWidths(List<String> errors, Map<Long, Material> full) {
        width(errors, full, 20, 7, 12, 0, "west upper gallery");
        width(errors, full, 45, 7, 12, 0, "east upper gallery");
        width(errors, full, 9, 6, 20, 1, "west descending stair");
        width(errors, full, 53, 5, 23, 1, "east descending stair");
        width(errors, full, 30, LOWER_Y, 43, 1, "lower court");
        width(errors, full, 49, LOWER_Y, 30, 0, "return corridor");
        width(errors, full, 49, 7, 14, 1, "ladder landing");
    }

    /** axis 0 walks across Z, axis 1 walks across X. */
    private static void width(List<String> errors, Map<Long, Material> full,
                              int x, int y, int z, int axis, String what) {
        for (int side = -1; side <= 1; side++) {
            int cx = axis == 0 ? x : x + side;
            int cz = axis == 0 ? z + side : z;
            if (!standable(full, cx, y, cz)) errors.add(what + " is not three wide at " + cx + "," + y + "," + cz);
        }
    }

    private static Set<Long> reachable(Map<Long, Material> full, int sx, int sy, int sz) {
        Set<Long> seen = new HashSet<>();
        if (!standable(full, sx, sy, sz)) return seen;
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{sx, sy, sz});
        seen.add(key3(sx, sy, sz));
        while (!queue.isEmpty()) {
            int[] cell = queue.removeFirst();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) != 1) continue;
                    for (int dy = -1; dy <= 1; dy++) {
                        int x = cell[0] + dx, y = cell[1] + dy, z = cell[2] + dz;
                        long key = key3(x, y, z);
                        if (seen.contains(key) || !standable(full, x, y, z)) continue;
                        seen.add(key);
                        queue.addLast(new int[]{x, y, z});
                    }
                }
            }
        }
        return seen;
    }

    private static void expectReachable(List<String> errors, Set<Long> reachable,
                                        int x, int y, int z, String what) {
        if (!reachable.contains(key3(x, y, z))) {
            errors.add(what + " is not connected to the entry at " + x + "," + y + "," + z);
        }
    }

    private static void verifyArena(List<String> errors, Map<Long, Material> full) {
        for (int x = POOL_MIN_X; x <= POOL_MAX_X; x++) {
            for (int z = POOL_MIN_Z; z <= POOL_MAX_Z; z++) {
                if (!isFloor(full.get(key3(x, -1, z)))) {
                    errors.add("dry dock floor hole at " + x + "," + z);
                }
                for (int y = 9; y <= 16; y++) {
                    if (full.get(key3(x, y, z)) != Material.AIR) {
                        errors.add("dry dock is roofed at " + x + "," + y + "," + z);
                    }
                }
            }
        }
        // The boss's feet cell and a 3x3x3 envelope around it stay empty.
        for (int x = CENTER_X - 1; x <= CENTER_X + 1; x++) {
            for (int z = CENTER_Z - 1; z <= CENTER_Z + 1; z++) {
                for (int y = CENTER_Y; y <= CENTER_Y + 2; y++) {
                    if (full.get(key3(x, y, z)) != Material.AIR) {
                        errors.add("boss centre is blocked at " + x + "," + y + "," + z);
                    }
                }
            }
        }
        if (!isFloor(full.get(key3(CENTER_X, -1, CENTER_Z)))) errors.add("boss centre has no floor");
        if (full.get(key3(BELL_X, 0, BELL_Z)) != Material.BELL) errors.add("floor bell is missing at the south rim");
        if (!isFloor(full.get(key3(BELL_X, -1, BELL_Z)))) errors.add("floor bell has no support");
        for (int x : new int[]{21, 43}) {
            for (int z : new int[]{20, 38}) {
                if (full.get(key3(x, 0, z)) != Material.PEELED_OAK
                        || full.get(key3(x, 1, z)) != Material.PEELED_OAK) {
                    errors.add("two-block peeled oak post missing at " + x + "," + z);
                }
                if (!isFloor(full.get(key3(x, -1, z)))) errors.add("oak post has no floor at " + x + "," + z);
            }
        }
    }

    private static void verifyLadder(List<String> errors, Map<Long, Material> full) {
        for (int y = 0; y <= 7; y++) {
            if (full.get(key3(LADDER_X, y, LADDER_Z)) != Material.LADDER) {
                errors.add("ladder gap at y=" + y);
            }
            Material back = full.get(key3(LADDER_X + 1, y, LADDER_Z));
            if (!isSolid(back)) errors.add("ladder has no back wall at y=" + y);
        }
        if (full.get(key3(LADDER_X, 8, LADDER_Z)) != Material.AIR
                || full.get(key3(LADDER_X, 9, LADDER_Z)) != Material.AIR) {
            errors.add("no headroom above the top of the ladder");
        }
        if (!isFloor(full.get(key3(LADDER_X, -1, LADDER_Z)))) errors.add("ladder foot has no floor");
        if (!isFloor(full.get(key3(LADDER_X, 6, LADDER_Z - 1)))) errors.add("ladder has no top landing");
        if (!isFloor(full.get(key3(LADDER_X - 1, 6, LADDER_Z)))) errors.add("ladder cannot be exited to the west");
        if (!isFloor(full.get(key3(LADDER_X, -1, LADDER_Z + 1)))) errors.add("ladder foot is not connected to the corridor");
    }

    private static void verifyFeatures(List<String> errors, Map<Long, Material> full) {
        int lanterns = 0, flags = 0, calcite = 0, terracotta = 0, beams = 0, nets = 0, barrels = 0;
        for (Map.Entry<Long, Material> entry : full.entrySet()) {
            Material material = entry.getValue();
            switch (material) {
                case LANTERN, HANGING_LANTERN -> {
                    lanterns++;
                    int x = key3X(entry.getKey()), y = key3Y(entry.getKey()), z = key3Z(entry.getKey());
                    if (material == Material.HANGING_LANTERN) {
                        if (!isSolid(full.get(key3(x, y + 1, z)))) errors.add("hanging lantern has no beam at " + x + "," + y + "," + z);
                    } else if (!isSolid(full.get(key3(x, y - 1, z)))) {
                        errors.add("standing lantern has no support at " + x + "," + y + "," + z);
                    }
                }
                case FLAG -> flags++;
                case CALCITE -> calcite++;
                case TERRACOTTA -> terracotta++;
                case BEAM_X, BEAM_Y, BEAM_Z -> beams++;
                case NET -> nets++;
                case BARREL -> barrels++;
                default -> { }
            }
        }
        if (lanterns < 6) errors.add("expected at least six lanterns, found " + lanterns);
        if (flags < 2) errors.add("the small red flag is missing from the broken mast");
        if (calcite < 20) errors.add("not enough ivory calcite ribs: " + calcite);
        if (terracotta < 20) errors.add("not enough red terracotta eaves: " + terracotta);
        if (beams < 80) errors.add("not enough dark bannerfig beams: " + beams);
        if (nets < 6) errors.add("the net-drying frame is missing its net");
        if (barrels < 3) errors.add("the rib alley and net rack need barrels");
        if (!full.containsValue(Material.BELL)) errors.add("the vanilla bell is missing");
    }

    private static void verifySightline(List<String> errors, Map<Long, Material> full) {
        // Eye height on the stand (Y=8) to the boss's feet; the five-wide opening and the
        // open dry dock must leave this line empty.
        int steps = 32;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            int x = CENTER_X;
            int y = (int) Math.round(8 + (1 - 8) * t);
            int z = (int) Math.round(13 + (29 - 13) * t);
            Material material = full.get(key3(x, y, z));
            if (material != Material.AIR) {
                errors.add("stand sightline blocked at " + x + "," + y + "," + z + ": " + material);
            }
        }
    }

    private static List<String> verifyPieces(Map<Long, Material> full) {
        List<String> errors = new ArrayList<>();
        for (int[] origin : new int[][]{{8, 8}, {-40, -40}}) {
            int originX = origin[0], originZ = origin[1];
            Map<Long, Material> union = new HashMap<>();
            List<int[]> boxes = pieceBoxes(originX, originZ);
            boolean negative = false;
            for (int[] box : boxes) {
                int x0 = box[0], x1 = box[1], z0 = box[2], z1 = box[3];
                if (Math.floorDiv(originX + x0, 16) != Math.floorDiv(originX + x1, 16)
                        || Math.floorDiv(originZ + z0, 16) != Math.floorDiv(originZ + z1, 16)) {
                    errors.add("piece crosses a chunk at origin " + originX + "," + originZ);
                }
                Map<Long, Material> clipped = record(sink -> build(sink, x0, MIN_Y, z0, x1, MAX_Y, z1));
                Map<Long, Material> expected = clip(full, x0, MIN_Y, z0, x1, MAX_Y, z1);
                if (!clipped.equals(expected)) {
                    errors.add("chunk clip changed the layout at " + x0 + ".." + x1 + "," + z0 + ".." + z1);
                }
                union.putAll(clipped);
                if (originX + x0 < 0 || originZ + z0 < 0) negative = true;
            }
            if (!union.equals(full)) errors.add("clipped pieces do not rebuild the full layout at origin " + originX);
            if (originX < 0 && !negative) errors.add("negative origin did not exercise a negative piece");
        }
        // A deliberately negative local box exercises clipping with real content (the
        // west rack sits at local X=7, Z=10..15).
        int x0 = -8, x1 = 7, z0 = -8, z1 = 16;
        Map<Long, Material> clipped = record(sink -> build(sink, x0, MIN_Y, z0, x1, MAX_Y, z1));
        Map<Long, Material> expected = clip(full, x0, MIN_Y, z0, x1, MAX_Y, z1);
        if (!clipped.equals(expected)) errors.add("negative local clip changed the layout");
        if (clipped.isEmpty()) errors.add("negative local clip produced no blocks");
        for (long key : clipped.keySet()) {
            int x = key3X(key), y = key3Y(key), z = key3Z(key);
            if (x < x0 || x > x1 || y < MIN_Y || y > MAX_Y || z < z0 || z > z1) {
                errors.add("negative local clip wrote outside its box");
                break;
            }
        }
        if (x0 >= 0 || z0 >= 0) errors.add("negative clip test is not negative");
        return errors;
    }

    /** Local X/Z extents of the chunk-aligned pieces, one per chunk cell, ordered X then Z. */
    static List<int[]> pieceBoxes(int originX, int originZ) {
        List<int[]> boxes = new ArrayList<>(25);
        int minX = originX + MIN_X, maxX = originX + MAX_X;
        int minZ = originZ + MIN_Z, maxZ = originZ + MAX_Z;
        int chunkX0 = Math.floorDiv(minX, 16), chunkX1 = Math.floorDiv(maxX, 16);
        int chunkZ0 = Math.floorDiv(minZ, 16), chunkZ1 = Math.floorDiv(maxZ, 16);
        for (int cx = chunkX0; cx <= chunkX1; cx++) {
            int bx0 = Math.max(minX, cx * 16), bx1 = Math.min(maxX, cx * 16 + 15);
            if (bx0 > bx1) continue;
            for (int cz = chunkZ0; cz <= chunkZ1; cz++) {
                int bz0 = Math.max(minZ, cz * 16), bz1 = Math.min(maxZ, cz * 16 + 15);
                if (bz0 > bz1) continue;
                boxes.add(new int[]{bx0 - originX, bx1 - originX, bz0 - originZ, bz1 - originZ});
            }
        }
        return boxes;
    }

    // ---------------------------------------------------------------- material helpers

    private static boolean isFloor(Material material) {
        return material == Material.SANDSTONE || material == Material.CUT_SANDSTONE
                || material == Material.PLANK || material == Material.DARK_PLANK
                || material == Material.PEELED_OAK
                || material == Material.TERRACOTTA || material == Material.CALCITE;
    }

    private static boolean isSolid(Material material) {
        return material != null && material != Material.AIR
                && material != Material.LANTERN && material != Material.HANGING_LANTERN
                && material != Material.LADDER && material != Material.BELL
                && material != Material.FENCE && material != Material.NET;
    }

    private static boolean standable(Map<Long, Material> full, int x, int y, int z) {
        if (full.get(key3(x, y, z)) != Material.AIR) return false;
        if (full.get(key3(x, y + 1, z)) != Material.AIR) return false;
        if (full.get(key3(x, y + 2, z)) != Material.AIR) return false;
        return isFloor(full.get(key3(x, y - 1, z)));
    }

    // ---------------------------------------------------------------- keys

    static long key3(int x, int y, int z) {
        return ((long) (x + 64) << 42) | ((long) (y + 64) << 21) | (z + 64);
    }

    static int key3X(long key) {
        return (int) (key >>> 42) - 64;
    }

    static int key3Y(long key) {
        return (int) ((key >>> 21) & 0x1FFFFF) - 64;
    }

    static int key3Z(long key) {
        return (int) (key & 0x1FFFFF) - 64;
    }
}

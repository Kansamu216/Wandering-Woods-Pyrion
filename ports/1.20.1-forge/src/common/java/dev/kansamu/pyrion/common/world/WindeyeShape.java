package dev.kansamu.pyrion.common.world;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Procedural local shape for the windeye tree feature. */
public final class WindeyeShape {
    public enum Part { UPRIGHT, ALONG_WIND, CROSSWIND, LEAF }
    public record Cell(int x, int y, int z) {}

    private static final String[][] PROFILES = {
            {"---", "|.--", "|..|", "--.|", " ---"},
            {"---", "|.--", "|..--", "--..|", " --.|", "  ---"},
            {"---", "|.--", "--.--", " |..--", " --..|", "  --.|", "   ---"}
    };

    public final Map<Cell, Part> blocks = new LinkedHashMap<>();
    public final Set<Cell> passage = new LinkedHashSet<>();

    public WindeyeShape(int fork, int profile, int flank, int sweep) {
        if (profile < 0 || profile >= PROFILES.length) {
            throw new IllegalArgumentException("profile must be between 0 and 2");
        }
        if (flank == 0) {
            throw new IllegalArgumentException("flank must be non-zero");
        }
        for (int y = 0; y < fork - 1; y++) {
            wood(0, y, 0, Part.UPRIGHT);
        }
        String[] rows = PROFILES[profile];
        for (int row = 0; row < rows.length; row++) {
            int y = fork - 1 + row;
            for (int column = 0; column < rows[row].length(); column++) {
                int x = column - 1;
                switch (rows[row].charAt(column)) {
                    case '-' -> wood(x, y, 0, Part.ALONG_WIND);
                    case '|' -> wood(x, y, 0, Part.UPRIGHT);
                    case '.' -> {
                        for (int z = -2; z <= 2; z++) {
                            passage.add(new Cell(x, y, z));
                        }
                    }
                    default -> {
                    }
                }
            }
        }
        int join = fork + rows.length - 2;
        int tip = rows[rows.length - 1].length() - 2;
        crown(join, tip, flank, sweep, profile);
        if (profile == 0 || profile == 2 && sweep == 1) {
            int height = fork + (profile == 0 ? 1 : 2);
            int anchor = profile == 0 ? -1 : 0;
            lowBranch(anchor, height, flank);
        }
    }

    private void lowBranch(int anchor, int height, int flank) {
        wood(anchor, height, flank, Part.CROSSWIND);
        wood(anchor - 1, height, flank, Part.ALONG_WIND);
        wood(anchor - 2, height, flank, Part.ALONG_WIND);
        wood(anchor - 2, height + 1, flank, Part.UPRIGHT);
        fan(anchor - 2, height + 1, 2 * flank, flank, 2);
        leaf(anchor - 3, height + 1, flank);
        leaf(anchor - 3, height, flank);
        leaf(anchor - 2, height + 2, flank);
    }

    private void wood(int x, int y, int z, Part part) {
        blocks.put(new Cell(x, y, z), part);
    }

    private void leaf(int x, int y, int z) {
        Cell cell = new Cell(x, y, z);
        if (!passage.contains(cell)) {
            blocks.putIfAbsent(cell, Part.LEAF);
        }
    }

    private void fan(int x, int y, int z, int side, int reach) {
        for (int dx = -1; dx <= reach; dx++) {
            leaf(x + dx, y, z);
            if (dx < reach) {
                leaf(x + dx, y, z + side);
            }
            if (dx >= 0 && dx < reach) {
                leaf(x + dx, y, z - side);
                leaf(x + dx, y + 1, z);
            }
        }
        leaf(x + 1, y + 1, z + side);
        leaf(x + reach, y - 1, z);
    }

    private void crown(int y, int tip, int flank, int sweep, int profile) {
        int spur = tip - 2;
        wood(spur, y + 1, 0, Part.UPRIGHT);
        wood(spur - 1, y + 1, 0, Part.ALONG_WIND);
        wood(spur - 1, y + 1, flank, Part.CROSSWIND);
        wood(tip, y + 1, 0, Part.UPRIGHT);
        wood(tip + 1, y + 1, 0, Part.ALONG_WIND);
        wood(tip + 1, y + 1, -flank, Part.CROSSWIND);
        wood(tip + 2, y + 1, -flank, Part.ALONG_WIND);
        int crest = profile == 2 ? tip - 1 : tip;
        wood(crest, y + 1, 0, Part.UPRIGHT);
        wood(crest, y + 2, 0, Part.UPRIGHT);
        wood(crest, y + 2, flank, Part.CROSSWIND);
        fan(spur - 1, y + 1, flank, -flank, 2);
        fan(tip + 1, y + 1, -flank, flank, 2 + sweep);
        fan(crest, y + 2, flank, -flank, 2 + sweep);
        fan(crest + 1, y + 3, 0, flank, profile == 1 ? 3 : 2);
        if (profile != 1) {
            fan(spur, y + 2, -flank, -flank, 2);
        }
        if (profile != 0) {
            wood(tip, y, flank, Part.CROSSWIND);
            fan(tip + 1, y, flank, flank, 2);
        }
    }
}

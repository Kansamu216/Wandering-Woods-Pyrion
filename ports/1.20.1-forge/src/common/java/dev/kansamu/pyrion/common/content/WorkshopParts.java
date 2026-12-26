package dev.kansamu.pyrion.common.content;

/** Model part descriptors shared by block and item render adapters. */
public final class WorkshopParts {
    public record Part(String material, int x, int y, int z, int maxX, int maxY, int maxZ) {}

    public static final Part[] BELL = {
            new Part("indigo", 18, 23, 8, 30, 25, 20),
            new Part("die_face", 17, 22, 7, 31, 23, 21),
            new Part("madder", 19, 21, 9, 29, 22, 19),
            new Part("steel_edge", 22, 20, 12, 26, 21, 16),
            new Part("rolled_bronze", 20, 23, 7, 28, 25, 8),
            new Part("indigo", 23, 23, 6, 25, 25, 7)
    };

    public static final Part[] RAM = {
            new Part("die_face", 28, 19, 11, 37, 21, 21),
            new Part("indigo", 26, 21, 10, 39, 22, 13),
            new Part("indigo", 26, 21, 19, 39, 22, 22),
            new Part("indigo", 27, 21, 13, 39, 22, 19),
            new Part("indigo", 27, 22, 10, 38, 28, 22),
            new Part("rolled_bronze", 26, 28, 10, 38, 29, 22),
            new Part("indigo", 27, 29, 11, 37, 30, 21),
            new Part("steel_edge", 28, 30, 12, 36, 31, 20),
            new Part("reed", 30, 31, 14, 34, 32, 18),
            new Part("madder", 38, 23, 12, 39, 27, 20),
            new Part("copper", 27, 22, 9, 29, 28, 10),
            new Part("copper", 36, 22, 9, 38, 28, 10),
            new Part("steel_edge", 29, 22, 9, 36, 23, 10),
            new Part("bark", 29, 24, 9, 36, 28, 10),
            new Part("loom", 30, 25, 8, 35, 28, 9),
            new Part("copper", 27, 22, 22, 29, 28, 23),
            new Part("copper", 36, 22, 22, 38, 28, 23),
            new Part("steel_edge", 29, 22, 22, 36, 23, 23),
            new Part("bark", 29, 24, 22, 36, 28, 23),
            new Part("loom", 30, 25, 23, 35, 28, 24)
    };

    public static final Part[] HAMMER = {
            new Part("bark", 2, 22, 14, 14, 26, 18),
            new Part("indigo", 1, 21, 13, 2, 27, 19),
            new Part("copper", 2, 26, 14, 5, 27, 18),
            new Part("copper", 2, 21, 14, 5, 22, 18),
            new Part("steel_edge", 7, 22, 13, 11, 26, 14),
            new Part("steel_edge", 7, 22, 18, 11, 26, 19),
            new Part("wood", 14, 22, 14, 27, 26, 18),
            new Part("bark", 14, 21, 14, 27, 22, 18),
            new Part("reed", 14, 26, 14, 27, 27, 18),
            new Part("lashing", 14, 21, 13, 17, 27, 14),
            new Part("madder", 17, 22, 13, 23, 24, 14),
            new Part("copper", 23, 21, 13, 25, 27, 14),
            new Part("indigo", 25, 21, 13, 27, 27, 14),
            new Part("lashing", 14, 21, 18, 17, 27, 19),
            new Part("madder", 17, 22, 18, 23, 24, 19),
            new Part("copper", 23, 21, 18, 25, 27, 19),
            new Part("indigo", 25, 21, 18, 27, 27, 19)
    };

    private WorkshopParts() {
    }
}

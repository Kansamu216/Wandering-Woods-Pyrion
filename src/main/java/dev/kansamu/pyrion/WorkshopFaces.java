package dev.kansamu.pyrion;

import net.minecraft.core.Direction;

/** Visibility of whole texel-aligned faces in one rigid assembly. */
final class WorkshopFaces {
    private WorkshopFaces() {}

    static int[] bake(WorkshopParts.Part[] pieces) {
        int[] masks = new int[pieces.length];
        for (int i = 0; i < pieces.length; i++) {
            for (Direction face : Direction.values()) {
                if (exposed(pieces, pieces[i], face)) masks[i] |= bit(face);
            }
        }
        return masks;
    }

    static int bit(Direction face) {
        return 1 << face.ordinal();
    }

    // Probe the adjacent voxel at every texel. Keep the original quad and UVs
    // whenever even one texel can be seen. A different moving group cannot occlude it.
    private static boolean exposed(WorkshopParts.Part[] pieces, WorkshopParts.Part part, Direction face) {
        int dx = face.getStepX(), dy = face.getStepY(), dz = face.getStepZ();
        int x0 = dx > 0 ? part.maxX() : part.x() + dx;
        int y0 = dy > 0 ? part.maxY() : part.y() + dy;
        int z0 = dz > 0 ? part.maxZ() : part.z() + dz;
        int x1 = dx == 0 ? part.maxX() : x0 + 1;
        int y1 = dy == 0 ? part.maxY() : y0 + 1;
        int z1 = dz == 0 ? part.maxZ() : z0 + 1;
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                for (int z = z0; z < z1; z++) {
                    if (!occupied(pieces, x, y, z)) return true;
                }
            }
        }
        return false;
    }

    private static boolean occupied(WorkshopParts.Part[] pieces, int x, int y, int z) {
        for (var part : pieces) {
            if (x >= part.x() && x < part.maxX() && y >= part.y() && y < part.maxY()
                    && z >= part.z() && z < part.maxZ()) return true;
        }
        return false;
    }
}

package dev.kansamu.pyrion;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Clip the forge into its individual cells before rotating. */
final class WorkshopShapes {
    private static final VoxelShape[][] SHAPES = forge();

    static VoxelShape get(int cell, Direction front) {
        return SHAPES[cell][front.get2DDataValue()];
    }

    private static VoxelShape[][] forge() {
        int[][] boxes = {
            {3,0,4,45,7,28}, {1,7,3,47,10,29}, {20,3,29,28,11,32},
            {3,10,5,17,27,27}, {23,10,8,42,16,24}, {22,16,9,48,19,23},
            {1,16,13,17,29,19}, {13,21,13,29,32,19}, {26,19,9,39,33,23},
            {14,32,13,23,39,19}, {20,32,8,34,43,24}, {22,43,11,32,48,21}
        };
        return build(3, 2, 3, boxes);
    }

    static VoxelShape[][] build(int width, int depth, int height, int[][] boxes) {
        VoxelShape[][] shapes = new VoxelShape[width * depth * height][4];
        for (int i = 0; i < shapes.length; i++) {
            int x = 16 * (i % width), y = 16 * (i / (depth * width)), z = 16 * (i / width % depth);
            for (Direction front : Direction.Plane.HORIZONTAL) {
                VoxelShape shape = Shapes.empty();
                for (int[] b : boxes) {
                    int a = Math.max(b[0]-x, 0), c = Math.max(b[1]-y, 0), e = Math.max(b[2]-z, 0);
                    int A = Math.min(b[3]-x, 16), C = Math.min(b[4]-y, 16), E = Math.min(b[5]-z, 16);
                    if (a >= A || c >= C || e >= E) continue;
                    for (Direction d = Direction.NORTH; d != front; d = d.getClockWise()) {
                        int old = a, end = A;
                        a = 16-E;
                        A = 16-e;
                        e = old;
                        E = end;
                    }
                    shape = Shapes.or(shape, Block.box(a,c,e,A,C,E));
                }
                shapes[i][front.get2DDataValue()] = shape;
            }
        }
        return shapes;
    }
}

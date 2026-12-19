package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A windthrow caught between the two shoulders of the western river bend. */
final class FallenCloudcrown {
    private static final int ROOT = -391, BREAK = -315;
    private final WorldGenLevel world;
    private final ChunkPos chunk;
    private final BlockState bark = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState()
            .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
    private final BlockState split = WorkshopTrees.CLOUDCROWN.log.get().defaultBlockState()
            .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);

    private FallenCloudcrown(WorldGenLevel world, ChunkPos chunk) {
        this.world = world;
        this.chunk = chunk;
    }

    private static double axis(int x) {
        double t = (x - ROOT) / (double) (BREAK - ROOT);
        return 483 - 25 * t + 1.8 * Math.sin(Math.PI * 2 * t);
    }

    private static int crest(int x) {
        double t = (x - ROOT) / (double) (BREAK - ROOT);
        return (int) Math.round(85 - 5 * t - 1.65 * Math.sin(Math.PI * t));
    }

    static BlockPos ridge(int x) {
        return new BlockPos(x, crest(x), (int) Math.round(axis(Math.min(x, BREAK - 4))));
    }

    static boolean near(int x, int z, int margin) {
        if (x < ROOT - 9 - margin || x > BREAK + 7 + margin || z < 443 - margin || z > 500 + margin) {
            return false;
        }
        int along = Mth.clamp(x, ROOT, BREAK);
        double radius = along < ROOT + 6 ? 9 : 5;
        return Math.hypot(x - along, z - axis(along)) < radius + margin;
    }

    static boolean blocksTree(BlockPos pos) {
        return pos.getY() < 93 && near(pos.getX(), pos.getZ(), 1);
    }

    // Blend the two landings into the noise surface before trees grow. Leave the channel intact.
    static double grade(int x, int z, double natural) {
        if (x < ROOT - 26 || x > BREAK + 26 || z < 433 || z > 508) return natural;
        if (x >= ROOT && x <= BREAK) {
            // A high shoulder can otherwise bury the log in a steep bank on wetter seeds.
            double notch = WoodlandAtlas.fade(Math.abs(z - axis(x)), 4, 14);
            natural = Mth.lerp(notch, Math.min(natural, crest(x) - 3), natural);
        }
        boolean west = x < (ROOT + BREAK) / 2;
        int end = west ? ROOT : BREAK;
        int inland = west ? end - x : x - end;
        double off = z - axis(end);
        double radius = Math.hypot(inland * (inland < 0 ? 1.4 : .88), off);
        if (radius >= 22) return natural;
        double ridge = crest(end) + .5 - 6 * WoodlandAtlas.fade(-inland, -2, 10);
        double weathered = ForestFloor.noise(0x49abL, x, z, 5);
        ridge += WoodlandAtlas.fade(Math.abs(off), 2, 10) * (3 * weathered - 2);
        return Mth.lerp(WoodlandAtlas.fade(radius, 7, 19 + 3 * weathered), ridge, natural);
    }

    static void place(WorldGenLevel world, ChunkPos chunk) {
        if (chunk.getMaxBlockX() < ROOT - 12 || chunk.getMinBlockX() > BREAK + 8
                || chunk.getMaxBlockZ() < 443 || chunk.getMinBlockZ() > 500) return;
        var slice = new FallenCloudcrown(world, chunk);
        slice.limbs();
        for (int x = Math.max(ROOT, chunk.getMinBlockX()); x <= Math.min(BREAK + 3, chunk.getMaxBlockX()); x++) {
            int middle = ridge(x).getZ();
            for (int z = Math.max(middle - 7, chunk.getMinBlockZ()); z <= Math.min(middle + 7, chunk.getMaxBlockZ()); z++) {
                slice.trunk(x, z, z - middle);
            }
        }
    }

    private void trunk(int x, int z, int side) {
        double t = (x - ROOT) / (double) (BREAK - ROOT);
        long key = RootWalk.siteKey(world.getSeed(), x, z);
        double rib = .47 * Math.sin(.26 * x + side) + .32 * Math.sin(.55 * x);
        double radius = 4.65 - 1.85 * t + 1.55 * (1 - WoodlandAtlas.fade(x, ROOT, ROOT + 9));
        double width = radius + rib * Math.signum(side);
        if (Math.abs(side) > width) return;
        double half = radius * Math.sqrt(1 - side * side / (width * width));
        boolean path = Math.abs(side) <= 1;
        int top = crest(x) - (path ? 0 : (int) Math.round(radius - half));
        int base = crest(x) - (int) Math.round(radius + half + rib * .5);
        // The break follows the grain. Individual splinters expose their end grain at different lengths.
        int last = BREAK + (int) Math.round(1.55 * Math.sin(side * 2.5) - .45 * side);
        double damp = ForestFloor.noise(world.getSeed() ^ 0x7382L, x, z, 4.7);
        boolean moss = damp + .18 * rib > -.16 && x < last - 1;
        var pos = new BlockPos.MutableBlockPos();
        for (int y = base; y <= top; y++) {
            int tip = last - Math.floorMod(y + side, 3);
            if (path && y == top) tip = BREAK;
            if (x > tip) continue;
            var state = x == tip ? split : y == top && moss ? Blocks.MOSS_BLOCK.defaultBlockState() : bark;
            world.setBlock(pos.set(x, y, z), state, Block.UPDATE_CLIENTS);
        }
        var cap = new BlockPos(x, top, z);
        if (path) {
            if (x <= BREAK) ForestSanctuary.clear(world, cap.above(), 3);
            return;
        }
        if (x > last - 2) return;
        if (moss && world.isEmptyBlock(cap.above()) && (key & 7) < 5) {
            Block green = (key & 7) < 2 ? WorkshopTrees.FAN_FERN.get() : Blocks.MOSS_CARPET;
            world.setBlock(cap.above(), green.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        if (x <= ROOT + 5) return;
        if (Math.abs(side) + 1 > width && (key & 7) < 2) {
            var face = side < 0 ? Direction.NORTH : Direction.SOUTH;
            var shelf = new BlockPos(x, (base + top) / 2, z);
            if ((shelf.relative(face).getZ() >> 4) == chunk.z) ApricotBracket.attach(world, shelf, face);
        }
        // Groups of vines, broken by dry gaps, keep the centre of the river navigable.
        if (damp > -.12 && (key >>> 7 & 7) < 3) {
            int length = 3 + (int) (key >>> 16 & 7) + (int) (4 * damp);
            LeafdropVine.hang(world, cap.atY(base), Math.min(length, base - 68), (key >>> 25 & 3) == 0);
        }
    }

    private void limbs() {
        // The split root plate rises on either side of the worn saddle.
        for (int side : new int[]{-1, 1}) {
            int rise = side < 0 ? 94 : 91;
            limb(ROOT + 3, 81, side * 3, ROOT - 1, 86, side * 6, 3.8, 2.7);
            limb(ROOT - 1, 86, side * 6, ROOT - 6, rise, side * 9, 2.7, .9);
            limb(ROOT - 2, 87, side * 6, ROOT - 7, 87, side * 13, 1.8, .85);
            limb(ROOT - 4, rise - 3, side * 8, ROOT - 9, rise - 1, side * 6, 1.35, .85);
            limb(ROOT + 2, 82, side * 5, ROOT - 3, 77, side * 12, 2.4, 1.2);
        }
        // Wind-snapped limbs. The last fork is jammed into the far bank.
        limb(-374, 80, -2, -369, 86, -8, 2.4, 1.45);
        limb(-369, 86, -8, -370, 91, -11, 1.45, .81);
        limb(-369, 86, -8, -365, 87, -12, 1.27, .81);
        limb(-352, 78, 2, -345, 74, 8, 2.1, .92);
        limb(-345, 74, 8, -342, 69, 8, 1.12, .9);
        limb(-340, 78, -2, -335, 77, -9, 1.75, .89);
        limb(-333, 78, 2, -326, 84, 5, 1.8, 1.14);
        limb(-326, 84, 5, -321, 86, 8, 1.14, .84);
        limb(-329, 78, -1, -315, 74, -7, 2.1, 1.18);
    }

    // Both endpoints are local offsets from the trunk axis. Clip every voxel to the owning chunk.
    private void limb(int x0, int y0, int side0, int x1, int y1, int side1, double start, double end) {
        int margin = Mth.ceil(start);
        if (Math.min(x0, x1) > chunk.getMaxBlockX() + margin || Math.max(x0, x1) < chunk.getMinBlockX() - margin) return;
        double z0 = axis(x0) + side0, z1 = axis(x1) + side1;
        int steps = 2 * Mth.ceil(Math.max(Math.abs(z1 - z0), Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0))));
        var cursor = new BlockPos.MutableBlockPos();
        for (int step = 0; step <= steps; step++) {
            double t = step / (double) steps;
            double cx = Mth.lerp(t, x0, x1), cy = Mth.lerp(t, y0, y1), cz = Mth.lerp(t, z0, z1);
            double r = Mth.lerp(t, start, end);
            for (int x = Math.max(chunk.getMinBlockX(), Mth.ceil(cx - r)); x <= Math.min(chunk.getMaxBlockX(), cx + r); x++) {
                for (int z = Math.max(chunk.getMinBlockZ(), Mth.ceil(cz - r)); z <= Math.min(chunk.getMaxBlockZ(), cz + r); z++) {
                    double h2 = r * r - (x - cx) * (x - cx) - (z - cz) * (z - cz);
                    if (h2 < 0) continue;
                    double h = Math.sqrt(h2);
                    for (int y = Mth.ceil(cy - h); y <= cy + h; y++) {
                        cursor.set(x, y, z);
                        if (!world.isEmptyBlock(cursor)) continue;
                        boolean tuft = y + 1 > cy + h && r > 1.6 && ForestFloor.bed(world.getSeed(), x, z) > .1;
                        world.setBlock(cursor, tuft ? Blocks.MOSS_BLOCK.defaultBlockState() : bark, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }
}

package dev.kansamu.pyrion;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Replay a seeded tree skeleton in each intersecting chunk. Only the owning slice writes voxels. */
final class HangingCrown {
    private final UndergroveFeature.Slice slice;
    private final int x, z;
    private final boolean mother;
    private final RandomSource shape;
    private final BlockState log, leaf;

    private HangingCrown(UndergroveFeature.Slice slice, int x, int z, boolean mother) {
        this.slice = slice;
        this.x = x;
        this.z = z;
        this.mother = mother;
        shape = RandomSource.create(RootWalk.siteKey(slice.world.getSeed(), x, z));
        var species = mother ? WorkshopTrees.BANNERFIG : WorkshopTrees.CLOUDCROWN;
        log = mother ? species.log.get().defaultBlockState() : WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState();
        leaf = species.leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    static void grow(UndergroveFeature.Slice slice) {
        int cx = slice.chunk.getMiddleBlockX(), cz = slice.chunk.getMiddleBlockZ();
        if (Math.hypot(cx - Underwood.TREE_X, cz - Underwood.TREE_Z) < 53) {
            new HangingCrown(slice, Underwood.TREE_X, Underwood.TREE_Z, true).build(111, 49);
        }
        // Two recognizable crowns flank the branch crossing, the smaller trees follow the seed.
        for (int[] point : new int[][]{{-40,136}, {43,180}, {-200,307}}) {
            if (Math.hypot(point[0] - cx, point[1] - cz) < 43) plant(slice, point[0], point[1], true);
        }
        for (int gx = Math.floorDiv(cx - 40, 36); gx <= Math.floorDiv(cx + 40, 36); gx++) {
            for (int gz = Math.floorDiv(cz - 40, 36); gz <= Math.floorDiv(cz + 40, 36); gz++) {
                long site = RootWalk.siteKey(slice.world.getSeed(), gx, gz);
                int x = gx * 36 + 7 + Math.floorMod(site, 22);
                int z = gz * 36 + 7 + Math.floorMod(site >>> 23, 22);
                if (Math.hypot(x - cx, z - cz) > 40 || Math.hypot(x + 40, z - 136) < 25
                        || Math.hypot(x - 43, z - 180) < 25 || Math.hypot(x + 200, z - 307) < 25
                        || Math.hypot(x + 104, z - 232) < 49 || Math.hypot(x - 104, z - 200) < 47
                        || LuminousFungi.inGrotto(x, z) || DeepWonders.inClearing(x, z)
                        || Math.hypot(x - Underwood.SINK_X, z - Underwood.SINK_Z) < 22
                        || Math.hypot(x - Underwood.TREE_X, z - Underwood.TREE_Z) < 26) continue;
                plant(slice, x, z, false);
            }
        }
    }

    private static void plant(UndergroveFeature.Slice slice, int x, int z, boolean landmark) {
        var site = slice.column(x, z);
        int height = site.roof() - Math.max(site.floor(), Underwood.WATER);
        if (height < 32) return;
        var tree = new HangingCrown(slice, x, z, false);
        int reach = landmark ? Math.min(height - 10, 60) : 16 + tree.shape.nextInt(height / 2);
        tree.build(site.roof() + 2, -reach);
    }

    private void build(int start, int length) {
        int sign = Integer.signum(length);
        int height = Math.abs(length);
        int branches = mother ? 16 : 7;
        double phase = shape.nextDouble() * Math.PI * 2;
        int[] stemX = new int[height + 1], stemZ = new int[height + 1];
        for (int step = 0; step <= height; step++) {
            int radius = mother ? 6 - step * 4 / height : step < 5 ? 3 : step < height * .68 ? 2 : 1;
            double sway = mother ? 0 : 5.5 * step / height;
            stemX[step] = x + (int) Math.round(sway * Math.cos(phase + step * .077));
            stemZ[step] = z + (int) Math.round(sway * Math.sin(phase + step * .077));
            limb(stemX[step], start + sign * step, stemZ[step], radius, Direction.Axis.Y);
        }
        for (int i = 0; i < branches; i++) {
            double angle = phase + i * 2.4;
            int reach = mother ? 18 + shape.nextInt(11) : 7 + shape.nextInt(8);
            int split = (int)(height * (.28 + .62 * i / branches));
            int base = start + sign * split;
            int bx = stemX[split], bz = stemZ[split], by = base;
            var axis = Math.abs(Math.cos(angle)) > .7 ? Direction.Axis.X : Direction.Axis.Z;
            for (int t = 1; t <= reach; t++) {
                bx = stemX[split] + Mth.floor(t * Math.cos(angle) + .5);
                bz = stemZ[split] + Mth.floor(t * Math.sin(angle) + .5);
                by = base + sign * Mth.floor(t * .46 + 1.7 * Math.sin(t * .32));
                limb(bx, by, bz, mother && t < 14 ? 2 : 1, axis);
                if (t == reach / 2) fan(bx, by + sign, bz, mother ? 9 : 4);
            }
            fan(bx, by, bz, mother ? 11 : 6);
        }
        fan(stemX[height], start + length, stemZ[height], mother ? 13 : 7);
    }

    private boolean inside(int px, int py, int pz) {
        if (mother) return true;
        var cave = slice.column(px, pz);
        return cave.open() && py > Math.max(cave.floor() + 3, Underwood.WATER) && py <= cave.roof() + 2;
    }

    private void limb(int bx, int by, int bz, int radius, Direction.Axis axis) {
        var state = log.setValue(RotatedPillarBlock.AXIS, axis);
        for (int px = bx - radius; px <= bx + radius; px++) {
            for (int pz = bz - radius; pz <= bz + radius; pz++) {
                if (!slice.owns(px, pz) || Mth.square(px - bx) + Mth.square(pz - bz) > radius * radius + 1) continue;
                if (inside(px, by, pz)) slice.set(px, by, pz, state);
            }
        }
    }

    private void fan(int bx, int by, int bz, int radius) {
        int minX = Math.max(slice.chunk.getMinBlockX(), bx - radius);
        int minZ = Math.max(slice.chunk.getMinBlockZ(), bz - radius);
        for (int px = minX; px <= Math.min(slice.chunk.getMaxBlockX(), bx + radius); px++) {
            for (int pz = minZ; pz <= Math.min(slice.chunk.getMaxBlockZ(), bz + radius); pz++) {
                long key = RootWalk.siteKey(slice.world.getSeed() ^ by, px, pz);
                double r = Math.hypot(px - bx, pz - bz) / radius;
                if (r > .88 + Math.floorMod(key, 16) * .009) continue;
                int depth = 1 + (int)((mother ? 4 : 2) * (1 - r * r));
                int bottom = mother ? by - 1 : by - depth;
                int top = mother ? by + depth : by + 1;
                for (int py = bottom; py <= top; py++) {
                    if (inside(px, py, pz) && slice.empty(px, py, pz)) slice.set(px, py, pz, leaf);
                }
                if (!inside(px, bottom - 2, pz) || slice.empty(px, bottom, pz)
                        || !slice.empty(px, bottom - 1, pz)) continue;
                int roll = Math.floorMod(key >>> 9, 35);
                if (!mother && roll == 0) {
                    slice.set(px, bottom - 1, pz, Pyrion.DRIFTFRUIT.get().defaultBlockState());
                    if (slice.world.getBlockState(new net.minecraft.core.BlockPos(px, Underwood.WATER, pz))
                            .is(net.minecraft.world.level.block.Blocks.WATER)
                            && slice.empty(px, Underwood.WATER + 1, pz) && (key & 7) == 0) {
                        slice.set(px, Underwood.WATER + 1, pz, Pyrion.STRANDED_FRUIT.get().defaultBlockState());
                    }
                } else if (!mother && roll == 1) {
                    slice.set(px, bottom - 1, pz, GroveCutting.ripe(Pyrion.HANGING_SHOOT.get()));
                } else if (!mother && roll == 5 && r > .65) {
                    slice.drape(px, bottom, pz, 2, true);
                } else if (roll < 5) {
                    int length = 2 + Math.floorMod(key >>> 16, 16);
                    if (!mother) {
                        if (r < .65 || roll == 4) continue;
                        int clear = slice.column(px, pz).floor() + 3;
                        if (px >= -166 && px <= 80 && Math.abs(pz - Underwood.bridgeZ(px)) <= 6) {
                            clear = Math.max(clear, Underwood.bridgeY(px) + 5);
                        }
                        length = Math.min(length, bottom - clear);
                    }
                    slice.drape(px, bottom, pz, length, roll == 3);
                }
            }
        }
    }
}

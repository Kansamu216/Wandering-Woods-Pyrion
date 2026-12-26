package dev.kansamu.pyrion;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The lower canopy. Repeat the same branch paths in every chunk that intersects a grove. */
final class CaveThickets {
    private static final int CELL = 19;
    private static final int REACH = 15;
    private final UndergroveFeature.Slice slice;
    private final RandomSource shape;
    private final int x, y, z;
    private final BlockState bark = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState();
    private final BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();

    private CaveThickets(UndergroveFeature.Slice slice, long key, int x, int y, int z) {
        this.slice = slice;
        this.shape = RandomSource.create(key);
        this.x = x;
        this.y = y;
        this.z = z;
    }

    static void grow(UndergroveFeature.Slice slice) {
        int cx = slice.chunk.getMinBlockX(), cz = slice.chunk.getMinBlockZ();
        for (int gx = Math.floorDiv(cx - REACH, CELL); gx <= Math.floorDiv(cx + 15 + REACH, CELL); gx++) {
            for (int gz = Math.floorDiv(cz - REACH, CELL); gz <= Math.floorDiv(cz + 15 + REACH, CELL); gz++) {
                long key = RootWalk.siteKey(slice.world.getSeed() ^ 0x5EED6L, gx, gz);
                int x = gx * CELL + 3 + Math.floorMod(key, 13);
                int z = gz * CELL + 3 + Math.floorMod(key >>> 21, 13);
                if (x < cx - REACH || x > cx + 15 + REACH || z < cz - REACH || z > cz + 15 + REACH) continue;
                var cave = slice.column(x, z);
                int y = cave.floor();
                if (cave.roof() - y < 29 || y < Underwood.WATER - 1 || cave.wall() > .33
                        || Underwood.rockFace(x, z) || Math.hypot(x + 104, z - 232) < 29
                        || LuminousFungi.inGrotto(x, z) || DeepWonders.inClearing(x, z)
                        || Math.hypot(x - Underwood.TREE_X, z - Underwood.TREE_Z) < 22
                        || Math.hypot(x - Underwood.SINK_X, z - Underwood.SINK_Z) < 19
                        || Math.hypot(x - 104, z - 200) < 47) continue;
                var grove = new CaveThickets(slice, key, x, y, z);
                if (Underwood.wetWall(x, z, slice.humidity(x, z))) grove.shelves();
                else if (cave.shore() && y < -51) grove.riverTree();
                else {
                    double cover = slice.relief.patch(x / 2, z / 2);
                    if (cover > -.34) grove.fernStand(cover > .32);
                }
            }
        }
    }

    // The trunk bends over the lower bank. A second, shorter fork carries the inside crown.
    private void riverTree() {
        int height = 8 + shape.nextInt(9);
        double angle = shape.nextDouble() * Math.PI * 2;
        double lowest = y;
        for (int i = 0; i < 8; i++) {
            double test = i * Math.PI / 4;
            var bank = slice.column(x + offset(test, 8), z + offset(test - Math.PI / 2, 8));
            if (bank.open() && bank.floor() < lowest) {
                lowest = bank.floor();
                angle = test;
            }
        }
        var leaves = (shape.nextInt(4) == 0 ? WorkshopTrees.INKPLUME : WorkshopTrees.SILVERWILLOW)
                .leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        int bx = x, bz = z;
        for (int h = 0; h <= height; h++) {
            double lean = 4.5 * h * h / (height * height);
            int nx = x + offset(angle, lean), nz = z + offset(angle - Math.PI / 2, lean);
            trunk(bx, y + h, bz, h < 4 ? 1 : 0);
            trunk(nx, y + h, nz, h < 3 ? 1 : 0);
            bx = nx;
            bz = nz;
            if (h == height / 2 || h == height - 2 || h == height) {
                double direction = angle + .25;
                if (h == height / 2) direction = angle + 2.3;
                if (h == height - 2) direction = angle - 1.6;
                int ax = bx, az = bz;
                for (int d = 1; d <= 4; d++) {
                    ax = bx + offset(direction, d);
                    az = bz + offset(direction - Math.PI / 2, d);
                    trunk(ax, y + h + d / 3, az, 0);
                    if (d == 3) trunk(ax, y + h, az, 0);
                }
                crown(ax, y + h + 1, az, 4 + shape.nextInt(3), leaves, true);
            }
        }
        buttresses(angle);
    }

    private static int offset(double angle, double distance) {
        return (int) Math.round(Math.cos(angle) * distance);
    }

    private void buttresses(double angle) {
        for (int i = 0; i < 4; i++) {
            double a = angle + i * 1.57 + shape.nextDouble() * .5;
            for (int d = 1; d <= 5; d++) {
                int px = x + offset(a, d), pz = z + offset(a - Math.PI / 2, d);
                if (!slice.owns(px, pz)) continue;
                int base = slice.column(px, pz).floor();
                int top = y + 4 - d;
                if (base > top || base < top - 11) continue;
                for (int py = d == 5 ? base : Math.max(base, top - 2); py <= top; py++) {
                    slice.set(px, py, pz, bark);
                }
            }
        }
    }

    private void trunk(int px, int py, int pz, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (Math.abs(dx) + Math.abs(dz) > radius || !slice.owns(px + dx, pz + dz)) continue;
                var cave = slice.column(px + dx, pz + dz);
                if (py >= cave.floor() && py < cave.roof()) slice.set(px + dx, py, pz + dz, bark);
            }
        }
    }

    // A single glowing gill lights each shelf from below. Moss favours the sheltered center.
    private void shelves() {
        int height = 10 + shape.nextInt(13);
        double phase = shape.nextDouble() * Math.PI * 2;
        for (int h = 0; h <= height; h++) trunk(x, y + h, z, h < 5 ? 2 : 1);
        buttresses(phase);
        for (int h = height; h >= 4; h -= 3 + shape.nextInt(4)) {
            phase += 2.42;
            int radius = 3 + shape.nextInt(4);
            int bx = x + offset(phase, radius - 1), bz = z + offset(phase - Math.PI / 2, radius - 1);
            int lightX = bx + offset(phase, radius * .34);
            int lightZ = bz + offset(phase - Math.PI / 2, radius * .34);
            for (int px = bx - radius; px <= bx + radius; px++) {
                for (int pz = bz - radius; pz <= bz + radius; pz++) {
                    if (!slice.owns(px, pz)) continue;
                    double r = Math.hypot(px - bx, (pz - bz) * 1.2) / radius;
                    long key = RootWalk.siteKey(slice.world.getSeed() ^ h, px, pz);
                    if (r > .92 + .03 * (key & 3)) continue;
                    int top = y + h + (r < .7 ? 1 : 0);
                    var cave = slice.column(px, pz);
                    if (top < cave.floor() + 3 || top >= cave.roof() - 1) continue;
                    boolean light = px == lightX && pz == lightZ;
                    int gill = top - (r < .55 ? 2 : 1);
                    for (int py = gill; py <= top; py++) {
                        var cap = Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState();
                        if (py == gill && r < .77) {
                            cap = light ? Blocks.SHROOMLIGHT.defaultBlockState() : Blocks.MUSHROOM_STEM.defaultBlockState();
                        }
                        if (py == top && r < .52 && (light || (key & 3) != 0)) cap = moss;
                        slice.set(px, py, pz, cap);
                        if (cap == moss && slice.empty(px, py + 1, pz)) {
                            if (light) slice.set(px, py + 1, pz, GroveCutting.ripe(Pyrion.LANTERN_BED.get()));
                            else if ((key & 7) == 1) slice.set(px, py + 1, pz, WorkshopTrees.FAN_FERN.get().defaultBlockState());
                        }
                    }
                    if (r > .72 && (key & 7) == 1) slice.drape(px, gill, pz, 2 + (int)(key >>> 5 & 3), false);
                }
            }
        }
    }

    private void fernStand(boolean tall) {
        int height = (tall ? 11 : 3) + shape.nextInt(6);
        var leaves = WorkshopTrees.JADEVEIN.leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int h = 0; h <= height; h++) trunk(x, y + h, z, tall && h < 6 ? 1 : 0);
        crown(x, y + height, z, 3 + shape.nextInt(3), leaves, false);
        double phase = shape.nextDouble() * Math.PI * 2;
        if (tall) buttresses(phase);
        for (int i = 0; i < 3; i++) {
            double angle = phase + i * 2.4;
            int reach = tall ? 4 + shape.nextInt(3) : 3;
            int px = x + offset(angle, reach), pz = z + offset(angle - Math.PI / 2, reach);
            if (tall) {
                int fork = y + height - 3 - 2 * i;
                for (int d = 1; d <= reach; d++) {
                    int bx = x + offset(angle, d), bz = z + offset(angle - Math.PI / 2, d);
                    trunk(bx, fork + d / 3, bz, 0);
                    if (d % 3 == 0) trunk(bx, fork + d / 3 - 1, bz, 0);
                }
                crown(px, fork + reach / 3, pz, 3 + shape.nextInt(2), leaves, true);
            } else {
                var site = slice.column(px, pz);
                if (site.open() && Math.abs(site.floor() - y) < 4) crown(px, site.floor() + 1, pz, 2, leaves, false);
            }
        }
    }

    private void crown(int bx, int by, int bz, int radius, BlockState leaves, boolean droop) {
        for (int px = bx - radius; px <= bx + radius; px++) {
            for (int pz = bz - radius; pz <= bz + radius; pz++) {
                if (!slice.owns(px, pz)) continue;
                long key = RootWalk.siteKey(slice.world.getSeed() ^ by, px, pz);
                double r = Math.hypot(px - bx, pz - bz) / radius;
                if (r > .87 + .022 * (key & 7)) continue;
                int top = by + (int) (2.3 * (1 - r * r));
                int low = by - (droop && r > .58 ? Math.floorMod(key >>> 9, 4) : 0);
                var cave = slice.column(px, pz);
                if (top >= cave.roof() || low <= cave.floor()) continue;
                for (int py = low; py <= top; py++) {
                    if (slice.empty(px, py, pz)) slice.set(px, py, pz, leaves);
                }
                if (low <= cave.floor() + 2 || !slice.leavesAt(px, low, pz, leaves)) continue;
                if ((key & 31) == 7 && slice.empty(px, low - 1, pz)) {
                    slice.set(px, low - 1, pz, WorkshopTrees.LEAFDROP.get().defaultBlockState()
                            .setValue(LeafdropVine.TIP, true).setValue(LeafdropVine.BLOOM, true));
                } else if ((key & 15) == 3 && slice.empty(px, low - 1, pz)) {
                    slice.set(px, low - 1, pz, GroveCutting.ripe(Pyrion.HANGING_SHOOT.get()));
                } else if (droop && r > .58 && (key & 7) == 2) {
                    slice.drape(px, low, pz, 3 + Math.floorMod(key >>> 12, 6), (key & 48) == 0);
                }
            }
        }
    }
}

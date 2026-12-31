package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;

/** The western pool, the northern fruit tree and the seam above the stag clearing. */
enum ForestDetours {
    BACKWATER(-58, 77, 48, 11),
    ORCHARD(-345, 87, -103, 23),
    SPLIT_RIDGE(-164, 84, 147, 20);

    private static final ForestDetours[] SITES = values();
    final BlockPos center;
    private final int clearance;

    ForestDetours(int x, int y, int z, int clearance) {
        center = new BlockPos(x, y, z);
        this.clearance = clearance;
    }

    private static double cleft(int x, int z) {
        return x - .31 * z - 1.4 * Math.sin(z * .42);
    }

    private double edge(int x, int z) {
        if (this == BACKWATER) return springEdge(x, z);
        if (this == ORCHARD) {
            double canopy = Math.min(Math.hypot((x + 4) * .9, z) - 8,
                    Math.hypot(x - 4, z + 2) - 6.2);
            double ramp = Math.hypot(x + 2 - z * .5, Math.max(0, Math.abs(z - 5) - 5)) - 2.3;
            return Math.min(canopy, ramp);
        }
        double line = cleft(x, z);
        double face = Math.hypot((Math.abs(line) - 4.1) * 1.8, z + Math.signum(line) * 2);
        double trail = Math.hypot(line, Math.max(0, Math.abs(z) - 10)) - 2.2;
        return Math.min(face - (line < 0 ? 11 : 9), trail);
    }

    static boolean near(int x, int z, int margin) {
        return near(x, z, margin, Integer.MIN_VALUE);
    }

    static boolean blocksTree(BlockPos pos) {
        return near(pos.getX(), pos.getZ(), 1, pos.getY());
    }

    private static boolean near(int x, int z, int margin, int height) {
        for (var site : SITES) {
            if (height >= site.center.getY() + site.clearance) continue;
            int dx = x - site.center.getX(), dz = z - site.center.getZ();
            if (margin <= 1) {
                if (Math.abs(dx) <= 18 && Math.abs(dz) <= 18 && site.edge(dx, dz) <= margin) return true;
                continue;
            }
            if (Math.abs(dx) < 19 + margin && Math.abs(dz) < 19 + margin
                    && dx * dx + dz * dz < (19 + margin) * (19 + margin)) return true;
        }
        return false;
    }

    static double grade(int x, int z, double natural) {
        for (var site : SITES) {
            int dx = x - site.center.getX(), dz = z - site.center.getZ();
            if (Math.abs(dx) > 35 || Math.abs(dz) > 35) continue;
            double edge = site.edge(dx, dz);
            double slope = site == BACKWATER ? springSlope(dx, dz)
                    : site == ORCHARD ? orchardBank(dx, dz, edge) : 0;
            return Mth.lerp(WoodlandAtlas.fade(edge, -1, 15), site.center.getY() - .5 + slope, natural);
        }
        return natural;
    }

    static void place(WorldGenLevel world, ChunkPos chunk) {
        for (var site : SITES) {
            if (Math.abs(chunk.getMiddleBlockX() - site.center.getX()) > 25
                    || Math.abs(chunk.getMiddleBlockZ() - site.center.getZ()) > 25) continue;
            for (int i = 0; i < 256; i++) {
                int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
                int u = x - site.center.getX(), v = z - site.center.getZ();
                double edge = site.edge(u, v);
                if (edge > 0) continue;
                var foot = new BlockPos(x, site.center.getY(), z);
                ForestSanctuary.clear(world, foot, site.clearance);
                if (site == BACKWATER) {
                    backwater(world, foot, u, v, edge);
                    continue;
                }
                double noise = ForestFloor.noise(world.getSeed() ^ 0x6d75L,x,z,4.5);
                long key = RootWalk.siteKey(world.getSeed(), x,z);
                for (int y = -4; y < -1; y++) put(world,foot,y,Blocks.DIRT);
                put(world,foot,-1,noise < -.1 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
                boolean occupied = site == ORCHARD ? orchard(world,foot,u,v,noise,key)
                        : ridge(world,foot,u,v,noise,key,edge);
                if (!occupied) {
                    // The foundation pass above replaces the density surface. Restore its low banks.
                    if (site == ORCHARD && orchardBank(u, v, edge) > .5) {
                        put(world, foot, -1, Blocks.DIRT);
                        put(world, foot, 0, noise < -.1 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
                        foot = foot.above();
                    }
                    ForestFloor.cover(world,foot,ForestFlora.MOTH_LILY.block.get(),1.15);
                }
            }
        }
    }

    private static void put(WorldGenLevel world, BlockPos base, int y, Block block) {
        world.setBlock(base.above(y),block.defaultBlockState(),Block.UPDATE_CLIENTS);
    }

    // The density router and the decorators both know these banks before trees are placed.
    private static double shore(int x, int z) {
        double pool = Math.hypot((x + 1 + .38 * z) * .84, z - 2) - 4.8;
        double inlet = Math.hypot(x - 1.6 * Math.sin(-z * .47), (z + 4) * .46) - 2.3;
        double bay = Math.hypot(x - 4, (z - 3) * 1.4) - 3;
        return Math.min(Math.min(pool, inlet), bay) + 1.35 * ForestFloor.noise(0x6d75L, x, z, 3.6);
    }

    private static double springEdge(int x, int z) {
        double outcrop = Math.hypot((x + 2) * .8, z + 7) - 6.7;
        return Math.min(Math.max(shore(x, z) - 2.5, -z - 14), outcrop);
    }

    private static double springSlope(int x, int z) {
        double rise = WoodlandAtlas.fade(-z - .35 * x, 3, 16);
        return rise * 6 * WoodlandAtlas.fade(shore(x, z), 0, 5);
    }

    private static void backwater(WorldGenLevel world, BlockPos pos, int x, int z, double edge) {
        long key = RootWalk.siteKey(world.getSeed(), pos.getX(), pos.getZ());
        double noise = ForestFloor.noise(world.getSeed() ^ 0x6d75L, x, z, 3.1);
        double bank = shore(x, z);
        boolean wet = bank < 0;
        for (int y = -5; y < -1; y++) put(world, pos, y, Pyrion.CREEKSTONE.get());
        if (wet) {
            int depth = Mth.clamp(2 + (int)(-bank * .8 + noise), 2, 5);
            boolean seam = Math.abs(x + .65 * z - 1 + noise) < .85 && bank < -1.4 && (key & 3) == 0;
            if (x == 0 && z == 2) depth = 5;
            if (seam || x == 0 && z == 2) put(world, pos, -depth, Pyrion.GLOW_AMBER.get());
            for (int y = 1 - depth; y < 0; y++) put(world, pos, y, Blocks.WATER);
            if (bank > -1.7 && (key & 7) == 0) put(world, pos, 0, Blocks.LILY_PAD);
        } else {
            put(world, pos, -1, bank < .75 && noise > .1 ? Pyrion.CREEKSTONE.get() : Blocks.MOSS_BLOCK);
        }

        double hollow = Math.hypot(x + .35 * (z + 7), (z + 6) * 1.23) + noise;
        boolean undercut = hollow < 4.4 && z >= -9 || wet;
        double spur = Math.hypot((x + 1.5) * .76, z + 8 + .32 * x);
        double rock = (9 - spur * 1.22 + 1.8 * noise) * WoodlandAtlas.fade(-edge, 0, 2.5);
        int top = (int)Math.round(Math.max(springSlope(x, z), rock));
        int lip = undercut ? Math.max(2, 4 + (int)Math.round(noise - .23 * hollow)) : 0;
        if (x == 0 && z == -7) top = Math.max(top, lip + 2);
        if (top <= lip) {
            if (!wet) ForestFloor.cover(world, pos, noise > 0 ? ForestFlora.POND_STAR.block.get() : WorkshopTrees.FAN_FERN.get(), 2.5);
            return;
        }
        for (int y = lip; y < top; y++) {
            Block stone = y + noise < 3 ? Pyrion.DUSK_SLATE.get() : Pyrion.CREEKSTONE.get();
            put(world, pos, y, y == top - 1 ? Blocks.MOSS_BLOCK : stone);
        }
        // A buttress runs down the western face and splits just above the waterline.
        double root = x + 5.7 + .9 * Math.sin(.59 * z);
        if (z >= -12 && z <= -2 && (Math.abs(root) < .95 || z > -7 && Math.abs(root + .55 * (z + 7)) < .8)) {
            for (int y = Math.max(lip, top - 2); y <= top; y++) put(world, pos, y, WorkshopTrees.CLOUDCROWN_WOOD.get());
            if (noise > .1) put(world, pos, top + 1, Blocks.MOSS_CARPET);
        } else {
            ForestFloor.cover(world, pos.above(top), ForestFlora.HONEY_CAP.block.get(), 1.8);
        }
        if (lip > 0) {
            if (x == 0 && z == -7 || (key & 15) == 0) {
                world.setBlock(pos.above(lip - 1), Pyrion.RING_BLOOM.get().defaultBlockState()
                        .setValue(AmethystClusterBlock.FACING, Direction.DOWN), Block.UPDATE_CLIENTS);
            } else if (hollow > 2 && (key & 3) == 0) {
                LeafdropVine.hang(world, pos.above(lip), Math.min(lip - 1, 1 + (int)(key >> 4 & 3)), false);
            }
            if (!wet && (key & 3) == 0) put(world, pos, 0, ForestFlora.HONEY_CAP.block.get());
        }
    }

    private static double orchardBank(int x, int z, double edge) {
        if (edge >= 8 || Math.abs(z) <= 2) return 0;
        double ramp = Math.hypot(x + 2 - z * .5, Math.max(0, Math.abs(z - 5) - 5));
        double flank = WoodlandAtlas.fade(ramp, 2.5, 5) * WoodlandAtlas.fade(Math.abs(z), 2, 5);
        return flank * (1 - WoodlandAtlas.fade(edge, 1, 8))
                * (.54 + .45 * ForestFloor.noise(0x3521L, x, z, 5));
    }

    private static boolean orchard(WorldGenLevel world, BlockPos pos, int x, int z, double noise, long key) {
        // A fallen limb leads up from the south bank. Each step touches the previous riser.
        var wood = WorkshopTrees.CLOUDCROWN_WOOD.get();
        int ramp = 10 - z;
        boolean path = ramp >= 0 && ramp <= 10 && Math.abs(x - 3 + ramp * .5) <= 1.2;
        boolean trunk = Math.hypot(x + 4,z) <= 2.3;
        boolean arm = x >= -4 && x <= 8 && Math.abs(z) <= 1;
        if (path) {
            int rise = 1 + ramp * 3 / 5;
            for (int y = Math.max(0,rise-3); y < rise; y++) put(world,pos,y,wood);
        }
        if (arm) {
            put(world,pos,5,wood);
            put(world,pos,6,wood);
        }
        if (trunk) {
            for (int y = 0; y <= 17 - (x + 4); y++) put(world,pos,y,wood);
        }
        boolean fork = x >= -3 && x <= 7 && z >= -2 && z <= -1;
        if (fork) {
            for (int y = 11; y <= 12; y++) put(world,pos,y,wood);
            if (z == -1 && (x == 0 || x == 3 || x == 6)) put(world,pos,10,Pyrion.DRIFTFRUIT.get());
        }
        double mass = Math.min(Math.hypot((x+4)*.9,z),Math.hypot(x-4,z+2)+1.8) + noise;
        if (mass < 7) {
            var leaf = WorkshopTrees.CLOUDCROWN.leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            int low = x <= 0 ? 15 : 13;
            for (int y = low; y <= low + (int)((7 - mass) * .9); y++) {
                if (world.isEmptyBlock(pos.above(y))) world.setBlock(pos.above(y),leaf,Block.UPDATE_CLIENTS);
            }
            if (mass > 4 && Math.abs(z) >= 4 && !path && (key & 3) == 0)
                LeafdropVine.hang(world,pos.above(low),4 + (int)(key >> 8 & 7),false);
        }
        return path || arm || trunk;
    }

    private static boolean ridge(WorldGenLevel world, BlockPos pos, int x, int z, double noise, long key, double edge) {
        double line = cleft(x, z);
        double gap = Math.abs(line);
        double reach = Math.hypot((gap-4.1)*2.2, z + Math.signum(line)*2);
        int height = (int)(14 - reach * 1.36 + 3 * noise + (line < 0 ? 3 : 0));
        height = Math.min(height, (int)Math.ceil(-3 * edge));
        if (gap < 1.8 || height <= 0) {
            if (gap < 1.6 && Math.abs(z) < 11 && (key & 3) == 0) put(world,pos,-1,Pyrion.CREEKSTONE.get());
            return false;
        }
        for (int y = 0; y < height; y++) {
            Block stone = Math.abs(y - 3 - .35*z + noise) < .7 ? Blocks.CALCITE : Pyrion.DUSK_SLATE.get();
            if (y == height-1 && noise > -.25) stone = Blocks.MOSS_BLOCK;
            if (x == 2 && z == 0 && y == 1) stone = Pyrion.CHIME_STONE.get();
            if (z == 0 && x >= 3 && x <= 4 && y == 1) stone = Pyrion.RING_ORE.get();
            if (gap < 3 && y == 4 && (key & 7) == 0) stone = Pyrion.GLOW_AMBER.get();
            put(world,pos,y,stone);
        }
        if (height >= 4 && (key & 31) == 0) put(world,pos,height,Pyrion.RING_BLOOM.get());
        return true;
    }
}

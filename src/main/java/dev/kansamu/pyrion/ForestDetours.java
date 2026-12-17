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
    BACKWATER(-58, 77, 48),
    ORCHARD(-345, 87, -103),
    SPLIT_RIDGE(-164, 84, 147);

    private static final ForestDetours[] SITES = values();
    final BlockPos center;

    ForestDetours(int x, int y, int z) {
        center = new BlockPos(x, y, z);
    }

    static boolean near(int x, int z, int margin) {
        for (var site : SITES) {
            int dx = x - site.center.getX(), dz = z - site.center.getZ();
            if (Math.abs(dx) < 19 + margin && Math.abs(dz) < 19 + margin
                    && dx * dx + dz * dz < (19 + margin) * (19 + margin)) return true;
        }
        return false;
    }

    static double grade(int x, int z, double natural) {
        for (var site : SITES) {
            double r = Math.hypot(x - site.center.getX(), z - site.center.getZ());
            if (r < 34) return Mth.lerp(WoodlandAtlas.fade(r, 16, 34), site.center.getY() - .5, natural);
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
                double noise = ForestFloor.noise(world.getSeed() ^ 0x6d75L,x,z,4.5);
                double edge = Math.hypot(u,v) + noise * 1.75;
                if (edge > 14) continue;
                var foot = new BlockPos(x,site.center.getY(),z);
                ForestSanctuary.clear(world,foot);
                long key = RootWalk.siteKey(world.getSeed(), x,z);
                for (int y = -4; y < -1; y++) put(world,foot,y,Blocks.DIRT);
                put(world,foot,-1,noise < -.1 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
                boolean occupied = switch (site) {
                    case BACKWATER -> backwater(world,foot,u,v,noise,key);
                    case ORCHARD -> orchard(world,foot,u,v,noise,key);
                    case SPLIT_RIDGE -> ridge(world,foot,u,v,noise,key);
                };
                if (!occupied) ForestFloor.cover(world,foot,ForestFlora.MOTH_LILY.block.get(),.68);
            }
        }
    }

    private static void put(WorldGenLevel world, BlockPos base, int y, Block block) {
        world.setBlock(base.above(y),block.defaultBlockState(),Block.UPDATE_CLIENTS);
    }

    private static boolean backwater(WorldGenLevel world, BlockPos pos, int x, int z, double noise, long key) {
        // A crooked spring continues under a stone lip. Dry shelves flank the submerged amber.
        double basin = Math.hypot(x * .82,z - 2) + 1.5 * noise;
        boolean inlet = z < 1 && z >= -8 && Math.abs(x + Math.sin(z * .5)) < 2.1;
        boolean wet = basin < 6 || inlet;
        if (wet) {
            int floor = basin < 3 ? -5 : inlet ? -3 : -2;
            put(world,pos,floor,(key & 15) == 0 || x == 0 && z == 2 ? Pyrion.GLOW_AMBER.get() : Pyrion.CREEKSTONE.get());
            for (int h = floor + 1; h < 0; h++) put(world,pos,h,Blocks.WATER);
        }
        double cliff = Math.hypot(x * .86,z + 7) + noise;
        int height = (int)(10 - cliff * 1.25 + 1.3 * noise);
        if (height <= 0) return wet;
        boolean cave = z >= -9 && Math.abs(x) <= 4 || wet;
        int lip = cave ? 4 + (int)Math.floor(1.5 * noise + .65) : 0;
        if (height <= lip) return wet;
        for (int y = lip; y < height; y++) {
            Block stone = y == height-1 ? Blocks.MOSS_BLOCK : y + noise < 3 ? Pyrion.DUSK_SLATE.get() : Pyrion.CREEKSTONE.get();
            put(world,pos,y,stone);
        }
        if (lip > 2 && ((key & 7) == 0 || x == 0 && z == -7)) {
            world.setBlock(pos.above(lip-1),Pyrion.RING_BLOOM.get().defaultBlockState()
                    .setValue(AmethystClusterBlock.FACING,Direction.DOWN),Block.UPDATE_CLIENTS);
        }
        if (lip > 0 && !wet && (key & 3) == 0) put(world,pos,0,ForestFlora.HONEY_CAP.block.get());
        return true;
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

    private static boolean ridge(WorldGenLevel world, BlockPos pos, int x, int z, double noise, long key) {
        double line = x - .31 * z - 1.4 * Math.sin(z * .42);
        double gap = Math.abs(line);
        double reach = Math.hypot((gap-4.1)*2.2, z + Math.signum(line)*2);
        int height = (int)(14 - reach * 1.36 + 3 * noise + (line < 0 ? 3 : 0));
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

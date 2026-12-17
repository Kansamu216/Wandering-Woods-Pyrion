package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Terrain grading, tree clearance and the final decoration pass share the same footprints. */
final class ForestSanctuary {
    private static final BlockPos POOL=new BlockPos(-218,77,350);
    private static final BlockPos BRIDGE=new BlockPos(203,84,-36);

    static boolean near(int x,int z,int margin) {
        return ForestDetours.near(x,z,margin) || Math.hypot(x-POOL.getX(),z-POOL.getZ())<16+margin
                || Math.hypot((x-BRIDGE.getX())*.7,z-BRIDGE.getZ())<14+margin;
    }

    static double grade(int x,int z,double natural) {
        natural = ForestDetours.grade(x,z,natural);
        double r=Math.hypot(x-POOL.getX(),z-POOL.getZ());
        if (r<29) return net.minecraft.util.Mth.lerp(WoodlandAtlas.fade(r,14,29),POOL.getY()-.5,natural);
        double d=Math.hypot((x-BRIDGE.getX())*.7,z-BRIDGE.getZ());
        return net.minecraft.util.Mth.lerp(WoodlandAtlas.fade(d,13,26),BRIDGE.getY()-.5,natural);
    }

    static void place(WorldGenLevel world, ChunkPos chunk) {
        int cx=chunk.getMiddleBlockX(),cz=chunk.getMiddleBlockZ();
        if (!near(cx,cz,13)) return;
        ForestDetours.place(world,chunk);
        var site=cz>100 ? POOL : BRIDGE;
        for (int i=0;i<256;i++) {
            int x=chunk.getBlockX(i&15),z=chunk.getBlockZ(i>>4);
            int u=x-site.getX(),v=z-site.getZ();
            var base=new BlockPos(x,site.getY(),z);
            double rough = ForestFloor.noise(world.getSeed() ^ 41L, x, z, 4.3);
            double edge = Math.hypot(site == POOL ? u : u * .7, v) + 1.4 * rough;
            if (edge>13) continue;
            long key=RootWalk.siteKey(world.getSeed(),x,z);
            clear(world,base);
            double soil = ForestFloor.drift(world.getSeed() ^ 29L, x, z);
            Block surface = soil < -.58 ? Blocks.ROOTED_DIRT : soil < .12 ? Blocks.GRASS_BLOCK : Blocks.MOSS_BLOCK;
            for (int h=-4;h<0;h++) put(world,base,h,h==-1 ? surface : Blocks.DIRT);
            if (site==POOL) spring(world,base,u,v,edge,key);
            else crossing(world,base,u,v,edge,key);
        }
    }

    static void clear(WorldGenLevel world,BlockPos base) {
        int top=world.getHeight(Heightmap.Types.WORLD_SURFACE_WG,base.getX(),base.getZ());
        for (int y=base.getY();y<top;y++) {
            var p=base.atY(y);
            if (!world.isEmptyBlock(p)) world.setBlock(p,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
        }
    }

    private static void put(WorldGenLevel world,BlockPos base,int height,Block block) {
        world.setBlock(base.above(height),block.defaultBlockState(),Block.UPDATE_CLIENTS);
    }

    private static void spring(WorldGenLevel world,BlockPos base,int u,int v,double edge,long key) {
        double shore = ForestFloor.noise(world.getSeed() ^ 875L, u, v, 4);
        double pool = Math.hypot(u*.84, v) + shore * 1.25;
        if ((pool < 6 || u == 4 && v == 0) && !(v <= -6 && Math.abs(u) <= 3)) {
            int depth=pool<3 ? 3 : 2;
            put(world,base,-depth,(key&7)==0 ? Pyrion.GLOW_AMBER.get() : Pyrion.CREEKSTONE.get());
            for (int h=1;h<depth;h++) put(world,base,-h,Blocks.WATER);
            if (Math.abs(u + Math.round(1.6 * shore)) <= 1 && (key & 3) != 0 && u != 4) put(world,base,-1,Pyrion.CREEKSTONE.get());
            else if ((key&15)==0) put(world,base,0,Blocks.LILY_PAD);
            return;
        }
        if (v <= -5 && Math.abs(u) <= 8 && Math.abs(u) - shore*2 < 8) {
            int height = (int)(9 - .82*Math.abs(u+1) - .84*Math.abs(v+8) + 1.6*shore);
            if (Math.abs(u)<=2 && v>=-10) height = Math.max(5, height);
            if (height>0) {
                for (int h=0;h<height;h++) {
                    boolean niche=Math.abs(u)<=2 && h<4 && v>=-9;
                    if (!niche) put(world,base,h,h==3 && v==-10 && u==0 ? Pyrion.GLOW_AMBER.get() :
                            shore + .2*h < .26 ? Pyrion.DUSK_SLATE.get() : Pyrion.CREEKSTONE.get());
                }
                put(world,base,height,Blocks.MOSS_BLOCK);
                ForestFloor.cover(world, base.above(height+1), ForestFlora.HONEY_CAP.block.get(), .9);
                if (v == -9 && u == 1) {
                    world.setBlock(base, RainCache.state(Direction.SOUTH, 0, true), Block.UPDATE_CLIENTS);
                }
                if (v==-9 && u==0) put(world,base,0,Pyrion.RING_ORE.get());
                return;
            }
        }
        double bank = Math.min(Math.hypot(u+9, (v-2)*.65), Math.hypot(u-8, v-6));
        int rise = (int)Math.max(0, 3.7 - bank + shore);
        for (int i=0; i<rise; i++) put(world, base, i, i+1 == rise ? Blocks.MOSS_BLOCK : Pyrion.CREEKSTONE.get());
        Block plant = pool < 7.6 ? ForestFlora.POND_STAR.block.get() :
                shore > .2 ? ForestFlora.EMBER_TIP.block.get() : ForestFlora.HONEY_CAP.block.get();
        ForestFloor.cover(world, base.above(rise), plant, pool < 7.6 ? 1.3 : .85);
    }

    private static void crossing(WorldGenLevel world,BlockPos base,int u,int v,double edge,long key) {
        int a = Math.abs(u), b = Math.abs(v);
        double erosion = ForestFloor.noise(world.getSeed() ^ 0x286L, u, v, 3.6);
        if (b <= 2 && a <= 16) {
            int span = u < 0 ? Math.abs(u + 6) : Math.abs(u - 5);
            int top = a <= 9 ? 9 : Math.max(1, 18-a);
            if (u > 7 && v != 0) top -= Math.min(3, (u-7)/2);
            if (b == 2 && (erosion < -.12 || (key & 7) == 0)) top--;
            if (v == -2 && u >= -9 && u <= -5) top = 9;
            int underside = a >= 10 || span == 0 ? 0 : Math.min(7, 2 * span + 1);
            if (a == 0) underside = 7;
            if (u == 0 && v == 0) top = 9;
            if (top > underside) {
                for (int y=underside; y<top; y++) {
                    Block block = erosion + .08*y < .1 ? Blocks.MOSSY_STONE_BRICKS : Pyrion.CREEKSTONE.get();
                    if (y == top-1) block = Blocks.MOSS_BLOCK;
                    if (y == 5 && v == 2 && u == -6) block = Pyrion.CHIME_STONE.get();
                    put(world, base, y, block);
                }
                if (u == -5 && v == -1) {
                    world.setBlock(base.above(top), RainCache.state(Direction.EAST, 1, false), Block.UPDATE_CLIENTS);
                } else if (b > 0) ForestFloor.cover(world, base.above(top), ForestFlora.PEACH_BELL.block.get(), .7);
                if (b == 2 && underside > 3 && (key&3)==0) vine(world,base.above(underside),1+(int)(key>>4&3));
                return;
            }
        }
        if (v < -2 && v >= -10 && Math.abs(u + 7 + (int)Math.round(erosion)) <= 1) {
            int rise = 11 + v;
            for (int i=0; i<rise; i++) put(world, base, i, i==rise-1 ? Blocks.MOSS_BLOCK : WorkshopTrees.CLOUDCROWN_WOOD.get());
            return;
        }
        int hill = (int)Math.max(0, (edge-7) * (.23+.36*erosion));
        for (int i=0; i<hill; i++) put(world,base,i,i+1==hill ? Blocks.MOSS_BLOCK : Blocks.DIRT);
        if (b > 2) {
            Block bloom = erosion > .25 ? ForestFlora.GOLD_POPPY.block.get() : ForestFlora.CREAM_STAR.block.get();
            ForestFloor.cover(world, base.above(hill), bloom, .95);
        }
    }

    static void vine(WorldGenLevel world,BlockPos support,int count) {
        var vine=WorkshopTrees.LEAFDROP.get().defaultBlockState();
        for (int i=1;i<=count;i++) world.setBlock(support.below(i),vine.setValue(LeafdropVine.TIP,i==count)
                .setValue(LeafdropVine.BLOOM,i==count),Block.UPDATE_CLIENTS);
    }
}

package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Terrain grading, tree clearance and the final decoration pass share the same footprints. */
final class ForestSanctuary {
    private static final BlockPos POOL=new BlockPos(-218,77,350);
    private static final BlockPos BRIDGE=new BlockPos(203,84,-36);
    private static final int CLEARANCE = 13;

    private static double edge(BlockPos site, int x, int z) {
        int u = x - site.getX(), v = z - site.getZ();
        if (site == POOL) {
            double ledge = Math.hypot((u + 1) * .75, v + 8) - 5.8;
            return Math.min(ledge, poolEdge(u, v) - 2.4);
        }
        // Keep the old ascent and the space beneath the two arches open to the player.
        double deck = Math.hypot(Math.max(0, Math.abs(u) - 14), v) - 3.5;
        double ascent = Math.hypot(u + 7, Math.max(0, Math.abs(v + 6) - 4)) - 3;
        double passage = Math.hypot((u + 1) * 1.3, v) - 7.4;
        return Math.min(deck, Math.min(ascent, passage));
    }

    private static double poolEdge(int u, int v) {
        double bay = Math.hypot((u - 3) * .85, v + .42 * u - 2) - 4.4;
        double inlet = Math.hypot(u + 3, (v + 1) * .76) - 3.9;
        return Math.min(bay, inlet) + 1.25 * ForestFloor.noise(875L, u, v, 3.7);
    }

    static boolean near(int x, int z, int margin) {
        return FallenCloudcrown.near(x, z, margin) || ForestDetours.near(x, z, margin) || nearSanctuary(x, z, margin);
    }

    private static boolean nearSanctuary(int x, int z, int margin) {
        BlockPos site = z > 100 ? POOL : BRIDGE;
        int dx = x - site.getX(), dz = z - site.getZ();
        if (margin > 1) {
            // Large neighbouring structures need a setback around the full hill.
            return site == POOL ? Math.hypot(dx, dz) < 16 + margin : Math.hypot(dx * .7, dz) < 14 + margin;
        }
        if (Math.abs(dx) > 20 + margin || Math.abs(dz) > 16 + margin) return false;
        return edge(site, x, z) <= margin;
    }

    static boolean blocksTree(BlockPos pos) {
        if (ForestDetours.blocksTree(pos) || FallenCloudcrown.blocksTree(pos)) return true;
        BlockPos site = pos.getZ() > 100 ? POOL : BRIDGE;
        return pos.getY() < site.getY() + CLEARANCE && nearSanctuary(pos.getX(), pos.getZ(), 1);
    }

    static double grade(int x,int z,double natural) {
        natural = FallenCloudcrown.grade(x, z, natural);
        natural = ForestDetours.grade(x,z,natural);
        BlockPos site = z > 100 ? POOL : BRIDGE;
        if (Math.abs(x - site.getX()) > 38 || Math.abs(z - site.getZ()) > 34) return natural;
        double distance = edge(site, x, z);
        double back = WoodlandAtlas.fade(site.getZ() - z, 4, 19);
        double slope = site.getY() - .5 + back * WoodlandAtlas.fade(distance, -2, 9) * 7;
        double surface = Mth.lerp(WoodlandAtlas.fade(distance, 0, 18), slope, natural);
        if (site == POOL) return springGrade(x - site.getX(), z - site.getZ(), distance, natural, surface);
        if (distance <= 3 || distance >= 18) return surface;
        double shoulder = WoodlandAtlas.fade(distance, 3, 9) * (1 - WoodlandAtlas.fade(distance, 9, 18));
        return surface + shoulder * (.35 + 1.4 * ForestFloor.noise(0x855dL, x, z, 5.7));
    }

    private static double springRib(int u, int v) {
        return ForestFloor.noise(0x2891L, u + .45 * v, .56 * v, 6.5);
    }

    private static double springGrade(int u, int v, double distance, double natural, double original) {
        double level = POOL.getY() - .5;
        if (distance <= 0) return level;
        // A ledge across the long west fall line exposes a low rib above the water.
        // Its two lobes die at the old bank seam. Hold the pool and the cache shelf fixed.
        if (u < -6 && u > -30 && Math.abs(v) < 15 && distance > 1) {
            double across = u + 15 + 2.7 * Math.sin(v * .34);
            double rib = 1.55 * (1 - WoodlandAtlas.fade(Math.abs(across), 0, 5))
                    - 1.25 * (1 - WoodlandAtlas.fade(Math.abs(across + 6), 0, 5));
            double envelope = WoodlandAtlas.fade(distance, 1, 6) * WoodlandAtlas.fade(u, -30, -23)
                    * (1 - WoodlandAtlas.fade(Math.abs(v), 7, 15))
                    * WoodlandAtlas.fade(Math.abs(v - 2), 0, 4);
            original += envelope * rib;
        }
        // Ease the southern approach independently of the west rib.
        if (v <= 3 || v >= 30 || Math.abs(u) >= 20) return original;
        double approach = WoodlandAtlas.fade(v, 3, 14) * (1 - WoodlandAtlas.fade(v, 20, 30))
                * (1 - WoodlandAtlas.fade(Math.abs(u + .32 * v - 4), 4, 18))
                * (1 - WoodlandAtlas.fade(Math.abs(u), 12, 20));
        double climb = WoodlandAtlas.fade(Math.hypot(.92 * u, v), 6, 32) * WoodlandAtlas.fade(distance, 0, 7);
        double change = Mth.lerp(climb, level, natural) - original;
        return original + approach * Mth.clamp(change, -1.7, 1.7);
    }

    static void place(WorldGenLevel world, ChunkPos chunk) {
        int cx=chunk.getMiddleBlockX(),cz=chunk.getMiddleBlockZ();
        ForestDetours.place(world,chunk);
        FallenCloudcrown.place(world, chunk);
        var site=cz>100 ? POOL : BRIDGE;
        if (Math.abs(cx - site.getX()) > (site == POOL ? 34 : 28)
                || Math.abs(cz - site.getZ()) > (site == POOL ? 34 : 24)) return;
        for (int i=0;i<256;i++) {
            int x=chunk.getBlockX(i&15),z=chunk.getBlockZ(i>>4);
            int u=x-site.getX(),v=z-site.getZ();
            double inset = -edge(site, x, z);
            if (inset < 0) {
                if (site == POOL && u*u + v*v < 26*26) springSlope(world, x, z, u, v);
                continue;
            }
            var base=new BlockPos(x,site.getY(),z);
            long key=RootWalk.siteKey(world.getSeed(),x,z);
            clear(world, base, CLEARANCE);
            double soil = ForestFloor.drift(world.getSeed() ^ 29L, x, z);
            Block surface = soil < -.58 ? Blocks.ROOTED_DIRT : soil < .12 ? Blocks.GRASS_BLOCK : Blocks.MOSS_BLOCK;
            for (int h=-4;h<0;h++) put(world,base,h,h==-1 ? surface : Blocks.DIRT);
            if (site==POOL) spring(world,base,u,v,key);
            else crossing(world,base,u,v,key,inset);
        }
    }

    static void clear(WorldGenLevel world,BlockPos base) {
        clear(world, base, world.getMaxBuildHeight() - base.getY());
    }

    static void clear(WorldGenLevel world, BlockPos base, int clearance) {
        int top = Math.min(base.getY() + clearance,
                world.getHeight(Heightmap.Types.WORLD_SURFACE_WG, base.getX(), base.getZ()));
        for (int y=base.getY();y<top;y++) {
            var p=base.atY(y);
            if (!world.isEmptyBlock(p)) world.setBlock(p,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS);
        }
    }

    private static void put(WorldGenLevel world,BlockPos base,int height,Block block) {
        world.setBlock(base.above(height),block.defaultBlockState(),Block.UPDATE_CLIENTS);
    }

    private static void springSlope(WorldGenLevel world, int x, int z, int u, int v) {
        int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        if (y < POOL.getY()) return;
        var pos = new BlockPos(x, y, z);
        var ground = world.getBlockState(pos.below());
        if (!(ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.DIRT) || ground.is(Blocks.MOSS_BLOCK))
                || !world.isEmptyBlock(pos) || WoodlandClearance.reserved(world, pos)) return;
        double bed = ForestFloor.bed(world.getSeed(), x, z);
        double rib = springRib(u, v) + .3 * bed;
        // Diagonal seeps cut across the long west-facing grass steps. Keep the old height
        // and a full block over every foundation, including the seam through the ridge.
        if (u < -10 && Math.abs(v) < 17 && y > POOL.getY() + 1 && rib <= .59
                && world.getBlockState(pos.below(2)).is(Blocks.DIRT)
                && !FigSite.protectedColumn(world, x, z) && !RainUnderstory.resinAccess(world, pos)) {
            double seep = ForestFloor.noise(world.getSeed() ^ 0xac27L, u + .72 * v, .55 * v, 4.8)
                    + .32 * bed - .45 * WoodlandAtlas.fade(Math.abs(v), 10, 17);
            if (seep > .08) {
                put(world, pos, -2, seep > .42 ? Pyrion.CREEKSTONE.get() : Pyrion.LEAF_MOULD.get());
                if (seep > .56) {
                    put(world, pos, -1, Pyrion.LEAF_MOULD.get());
                    return;
                }
                put(world, pos, -1, Blocks.MOSS_BLOCK);
                ForestFloor.cover(world, pos, WorkshopTrees.FAN_FERN.get(), 3.3 + seep);
                return;
            }
        }
        if (rib > .24) {
            // Face the dirt wall in place without raising the crest or filling cavities.
            for (int i = 2; i <= 3 && world.getBlockState(pos.below(i)).is(Blocks.DIRT); i++) {
                put(world, pos, -i, Pyrion.CREEKSTONE.get());
            }
            put(world, pos, -1, rib > .59 ? Blocks.MOSSY_COBBLESTONE : Blocks.MOSS_BLOCK);
        }
        if (rib <= .59 && bed > -.32) {
            ForestFloor.cover(world, pos, Blocks.FERN, 2.3 + 1.5 * bed);
        }
    }

    private static void spring(WorldGenLevel world,BlockPos base,int u,int v,long key) {
        double shore = ForestFloor.noise(world.getSeed() ^ 875L, u, v, 4);
        double pool = poolEdge(u, v);
        if (pool < 0 && !(v <= -5 && Math.abs(u) <= 3)) {
            int depth = Mth.clamp(2 + (int)(-pool * .66 + shore), 2, 4);
            boolean amber = Math.abs(u - 3 - .6 * v + 2 * shore) < 1 && pool < -1.2 && (key & 3) != 0;
            double bar = Math.min(Math.hypot(u + 3, v - .4 * u - 4), Math.hypot(u - 1, v + 3));
            if (bar + shore < 1.85) depth = 2;
            put(world,base,-depth,amber ? Pyrion.GLOW_AMBER.get() : Pyrion.CREEKSTONE.get());
            for (int h=1;h<depth;h++) put(world,base,-h,Blocks.WATER);
            if (bar + shore < 1.35) put(world,base,-1,(key & 1) == 0 ? Blocks.MOSS_BLOCK : Blocks.MOSSY_COBBLESTONE);
            else if ((key&15)==0) put(world,base,0,Blocks.LILY_PAD);
            return;
        }
        if (v <= -4) {
            double ledge = Math.hypot((u + 1) * .75, v + 8);
            int height = (int)Math.round((9 - 1.17 * ledge + 1.7 * shore) * WoodlandAtlas.fade(5.8 - ledge, 0, 2));
            double arch = Math.hypot(u - .22 * (v + 7), (v + 6) * .8) - .5 * shore;
            boolean niche = v >= -9 && (arch < 3.7 || Math.abs(u) <= 2);
            if (Math.abs(u) <= 2 && v >= -10 && v <= -6) height = Math.max(6, height);
            if (height>0) {
                int ceiling = niche ? Math.max(2, (int)Math.round(4.6 - .87 * arch + shore)) : 0;
                if (height <= ceiling) return;
                for (int h = ceiling; h < height; h++) {
                    put(world,base,h,h==3 && v==-10 && u==0 ? Pyrion.GLOW_AMBER.get() :
                            shore + .2*h < .26 ? Pyrion.DUSK_SLATE.get() : Pyrion.CREEKSTONE.get());
                }
                put(world,base,height,Blocks.MOSS_BLOCK);
                if (niche && Math.abs(u) >= 2 && (key & 1) == 0) {
                    LeafdropVine.hang(world, base.above(ceiling), ceiling - 1, (key & 12) == 0);
                }
                ForestFloor.cover(world, base.above(height+1), ForestFlora.HONEY_CAP.block.get(), .9);
                if (v == -9 && u == 1) {
                    world.setBlock(base, RainCache.state(Direction.SOUTH, 0, true), Block.UPDATE_CLIENTS);
                }
                if (v==-9 && u==0) put(world,base,0,Pyrion.RING_ORE.get());
                return;
            }
        }
        double bank = Math.min(Math.hypot(u+8, (v-2)*.65), Math.hypot(u-7, v-5));
        int rise = (int)Math.max(0, (3.6 - bank + shore) * WoodlandAtlas.fade(pool, 0, 1.6));
        for (int i=0; i<rise; i++) put(world, base, i, i+1 == rise ? Blocks.MOSS_BLOCK : Pyrion.CREEKSTONE.get());
        if (rise == 0 && pool >= 0 && pool < 1.4 && shore < -.16) {
            put(world, base, -1, shore < -.5 ? Pyrion.CREEKSTONE.get() : Blocks.MOSS_BLOCK);
            if (shore < -.5) return;
        }
        if (rise > 0 || pool > .5 && shore > -.4) {
            ForestFloor.cover(world, base.above(rise), WorkshopTrees.FAN_FERN.get(), 2.6);
            return;
        }
        Block plant = pool < 1.6 ? ForestFlora.POND_STAR.block.get() :
                shore > .2 ? ForestFlora.EMBER_TIP.block.get() : ForestFlora.HONEY_CAP.block.get();
        ForestFloor.cover(world, base.above(rise), plant, pool < 1.6 ? 1.6 : 1.15);
    }

    private static void crossing(WorldGenLevel world,BlockPos base,int u,int v,long key,double inset) {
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
        int hill = (int)Math.max(0, (a-7) * (.23+.36*erosion));
        // Feather only the exposed apron. Leave the deck, abutments and ascent intact.
        if (b > 2) hill = Math.max(hill - 2, Math.min(hill, 1 + (int)inset));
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

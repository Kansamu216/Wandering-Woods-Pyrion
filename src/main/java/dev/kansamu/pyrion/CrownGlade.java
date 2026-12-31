package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** A single break in the canopy above the root valley. Each chunk owns its part of the clearing. */
final class CrownGlade extends Feature<NoneFeatureConfiguration> {
    CrownGlade() { super(NoneFeatureConfiguration.CODEC); }

    static void clearOvergrowth(net.minecraft.server.level.ServerLevel world) {
        var site = CrownStone.SITE;
        for (var pos : BlockPos.betweenClosed(site.offset(-25,0,-25), site.offset(25,4,25))) {
            if (!CrownStone.within(pos.getX(), pos.getZ(), 25) || !world.hasChunkAt(pos)) continue;
            var state = world.getBlockState(pos);
            if (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.TALL_GRASS)
                    || state.is(Blocks.LARGE_FERN) || state.is(WorkshopTrees.FAN_FERN.get())) {
                world.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var world = context.level();
        var chunk = new ChunkPos(context.origin());
        if (world.getLevel().dimension() != GroveTravel.WOODS || !CrownStone.within(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), 41)) return false;
        var site = CrownStone.SITE;
        var moss = Blocks.MOSS_BLOCK.defaultBlockState();
        var bark = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState();
        var leaf = WorkshopTrees.HONEYPLUM.leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        var cursor = new BlockPos.MutableBlockPos();
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                int dx = x - site.getX(), dz = z - site.getZ();
                double radius = Math.hypot(dx, dz);
                double rough = ForestFloor.noise(world.getSeed() ^ 78L, x, z, 5.5);
                double edge = radius + 2.6 * rough;
                if (edge > 25 && !(dz<=-13 && dz>=-22 && Math.abs(dx)<=16)) continue;
                long key = RootWalk.siteKey(world.getSeed(), x, z);
                int y = site.getY();
                ForestSanctuary.clear(world,new BlockPos(x,y,z));
                double patch = ForestFloor.drift(world.getSeed() ^ 9L, x, z);
                var ground = patch > .35 ? moss : Blocks.GRASS_BLOCK.defaultBlockState();
                // Shallow exposed soil and moss tongues merge into the surrounding forest.
                // No extra collision or change of height on the fighting floor.
                double soil = patch + .52 * rough + .16 * Math.sin(dx * .45 + dz * .21);
                if (radius > 4 && soil < -.50) {
                    ground = (soil < -.88 ? Blocks.COARSE_DIRT : Blocks.PODZOL).defaultBlockState();
                } else if (soil > .20) ground = moss;
                if (radius <= 1.65 + .65 * patch || edge > 16 && patch < -.82) ground = Pyrion.CREEKSTONE.get().defaultBlockState();
                world.setBlock(cursor.set(x, y - 2, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                world.setBlock(cursor.set(x, y - 1, z), ground, Block.UPDATE_CLIENTS);
                if (radius == 0) {
                    world.setBlock(site, Pyrion.CROWN_STONE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                    continue;
                }
                if (radius < 3 || Math.abs(dx) <= 2 && dz < 0 && dz >= -9) continue;
                if (dz<-12 && crown(world,new BlockPos(x,y,z),dx,dz,key)) continue;
                // Flatten only the fighting floor. Off-centre buttresses frame the approach.
                double root = Math.min(Math.hypot((dx + 20) * .64, dz + 3 + rough * 2),
                        Math.hypot(dx - 15 - rough * 2, (dz - 14) * .63));
                if (radius > 16 && root < 3.6 && edge > 17) {
                    int height = (int)Math.min(7, (3.7 - root) * (edge - 16) * .32);
                    for (int i = 0; i <= height; i++) world.setBlock(cursor.set(x,y+i,z), bark, Block.UPDATE_CLIENTS);
                    world.setBlock(cursor.set(x,y+height+1,z), height >= 4 ? leaf : moss, Block.UPDATE_CLIENTS);
                    continue;
                }
                if (ground.is(Pyrion.CREEKSTONE.get())) continue;
                if (radius < 20) {
                    // Only species already removed by clearOvergrowth at fight start.
                    double tuft = WoodlandAtlas.fade(radius + 3 * rough, 5, 19)
                            * WoodlandAtlas.fade(soil, -.48, .65);
                    if (radius > 18 && (key & 255) < 130 * tuft && world.isEmptyBlock(cursor.set(x,y,z))) {
                        var plant = ((key & 512) == 0 ? Blocks.SHORT_GRASS : Blocks.FERN).defaultBlockState();
                        if (plant.canSurvive(world, cursor)) world.setBlock(cursor, plant, Block.UPDATE_CLIENTS);
                    }
                    continue;
                }
                int rise = (int)Math.max(0, (edge - 17) * (.23 + .25 * patch));
                for (int h=0; h<rise; h++) {
                    world.setBlock(cursor.set(x,y+h,z), h+1==rise ? moss : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                var bloom = patch > .45 ? ForestFlora.MOTH_LILY.block.get() : ForestFlora.CREAM_STAR.block.get();
                if (edge > 22 && (key & 7) == 0)
                    world.setBlock(cursor.set(x,y+rise,z), (patch > .6 ? bloom : Blocks.MOSS_CARPET).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return true;
    }

    // Two old trees meet over the northern end. The forks echo the living crown below them.
    private static boolean crown(WorldGenLevel world,BlockPos foot,int dx,int dz,long key) {
        int x=Math.abs(dx), z=dz+18;
        if (x>16 || Math.abs(z)>4) return false;
        int side=dx<0 ? -1 : 1;
        var bark=WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState();
        var maple=WorkshopTrees.HONEYPLUM.leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        var leaves=WorkshopTrees.BANNERFIG.leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        var heart=Pyrion.GLOW_AMBER.get().defaultBlockState();
        int first=32;
        for (int h=0;h<=25;h++) {
            double bend=9+.9*Math.sin(h*.45+side)-.12*Math.max(0,h-7)*Math.max(0,h-7);
            double trunk=Math.hypot(x-bend,z+.65*Math.sin(h*.33));
            boolean arch=h<=16 && trunk<2.25+Math.max(0,5-h)*.45;
            boolean fork=h>=8 && h<=21+side && Math.hypot(x-9-.48*(h-8),z+1)<2.25-.085*(h-8);
            boolean tip=h>=13 && h<=19 && Math.hypot(x-4-.43*(h-13),z)<1.25;
            boolean twigs=h>=13 && h<=17 && Math.hypot(x-11-.95*(h-13),z-1)<1.13;
            double leafMass=Math.pow((x-10)/5.6,2)+Math.pow((h-15-side)/3.1,2)+z*z/16.0;
            double crest=Math.pow((x-4)/4.7,2)+Math.pow((h-17)/2.0,2)+z*z/12.0;
            var at=foot.above(h);
            if (arch || fork || tip || twigs) {
                boolean seam=(h==5 || h==6) && x>=8 && x<=10 && z==2 || h>=19 && fork;
                world.setBlock(at,seam ? heart : bark,Block.UPDATE_CLIENTS);
            } else if (Math.min(leafMass,crest)<1+.05*(key&7)) {
                world.setBlock(at,crest<.92 ? maple : leaves,Block.UPDATE_CLIENTS);
            } else continue;
            first=Math.min(first,h);
        }
        if (first==32) return false;
        if (first>=6 && dx==0 && z==0) {
            for(int h=first-1;h>first-4;h--) world.setBlock(foot.above(h),bark,Block.UPDATE_CLIENTS);
            world.setBlock(foot.above(first-4),heart,Block.UPDATE_CLIENTS);
        } else if (first>=7 && (key&3)==0) {
            ForestSanctuary.vine(world,foot.above(first),Math.min(first-3,2+(int)(key>>8&7)));
        }
        return true;
    }
}

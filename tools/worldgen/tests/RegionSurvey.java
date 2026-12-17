package dev.kansamu.pyrion;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public class RegionSurvey {
    @GameTest(template="tree_test",timeoutTicks=1200)
    public static void relief(GameTestHelper test) {
        NaturalWorld.enable(test);
        var level = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        var state = level.getChunkSource().randomState();
        var density = state.router().finalDensity();
        var source = level.getChunkSource().getGenerator().getBiomeSource();
        var counts = new EnumMap<RegionMap.Region,Integer>(RegionMap.Region.class);
        int headlandMin = 320, headlandMax = -128;
        // At the four-block lattice points the router exposes (surface height - y) / 8.
        try (var out = Files.newBufferedWriter(Path.of("../regional-relief.csv"))) {
            for (int z=RegionMap.NORTH; z<RegionMap.SOUTH; z+=4) {
                StringBuilder row = new StringBuilder();
                for (int x=RegionMap.WEST; x<RegionMap.EAST; x+=4) {
                    var region = RegionMap.at(x,z);
                    counts.merge(region,1,Integer::sum);
                    int h = (int)Math.floor(8 * density.compute(new DensityFunction.SinglePointContext(x,0,z)));
                    if (x > -370 && x < -260 && z > 2410 && z < 2660 && region == RegionMap.Region.CANYON) {
                        headlandMin = Math.min(headlandMin,h);
                        headlandMax = Math.max(headlandMax,h);
                    }
                    if (region == RegionMap.Region.ELAN) {
                        double noise = ForestFloor.noise(level.getSeed() ^ 0x7f4eL,x,z,8);
                        for (var island : SkyIslands.near(x>>4,z>>4)) h=Math.max(h,island.top(x,z,noise));
                    }
                    if (!row.isEmpty()) row.append(',');
                    row.append(h);
                }
                out.write(row.toString());
                out.newLine();
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
        int total = (RegionMap.SIDE/4)*(RegionMap.SIDE/4);
        test.assertTrue(headlandMax-headlandMin > 25, "Flat southern headland "+headlandMin+".."+headlandMax);
        double start = counts.get(RegionMap.Region.VEYRA)/(double)total;
        double sea = counts.get(RegionMap.Region.LOSSA)/(double)total;
        test.assertTrue(start>.09 && start<.13 && sea>.17 && sea<.24, "Unexpected start or ocean area "+counts);
        double snow = counts.get(RegionMap.Region.SOVA)/(double)total;
        double canyon = counts.get(RegionMap.Region.CANYON)/(double)total;
        test.assertTrue(counts.get(RegionMap.Region.ELAN)>.30*total && snow>.19 && snow<.25
                && canyon>.11 && canyon<.15,"Unexpected outer regions "+counts);
        System.out.println("ATLAS side="+RegionMap.SIDE+" samples="+counts+" seed="+level.getSeed());

        int iceX = -1236, iceZ = 1560;
        int riftZ = 1540, riftX = (int)Horizons.trenchX(riftZ);
        test.assertTrue(source.getNoiseBiome(-586>>2,40,36>>2,state.sampler()).is(Pyrion.id("elan_heights")),"Sky meadow");
        test.assertTrue(source.getNoiseBiome(iceX>>2,16,iceZ>>2,state.sampler()).is(Pyrion.id("sova_glacier")),"Glacier");
        test.assertTrue(source.getNoiseBiome(riftX>>2,-5,riftZ>>2,state.sampler()).is(Pyrion.id("lossa_rift")),"Trench");
        test.assertTrue(level.getFluidState(new BlockPos(riftX,0,riftZ)).isSource(),"Dry trench");
        test.assertTrue(level.getFluidState(new BlockPos(-371,61,304)).isSource(),"Western basin");
        test.assertTrue(level.getFluidState(new BlockPos(387,61,146)).isSource(),"Eastern fault");
        sample(test,level,-586,36,Pyrion.WIND_FLAX.get(),Pyrion.WIND_FLOSS.get());
        sample(test,level,iceX,iceZ,Pyrion.RESIN_ICE.get(),Pyrion.FROST_RESIN.get());
        sample(test,level,riftX,riftZ,Pyrion.PEARL_REEF.get(),Pyrion.TIDE_PEARL.get());
        sample(test,level,-821,2286,HorizonMaterials.SULFUR_CRUST.get(),HorizonMaterials.SULFUR.get());
        test.assertTrue(source.getNoiseBiome(-800>>2,16,2250>>2,state.sampler()).is(Pyrion.id("sinter_springs")), "Missing hot springs");
        test.assertTrue(source.getNoiseBiome(-980>>2,16,2250>>2,state.sampler()).is(Pyrion.id("geothermal_canyon")), "Missing canyon");
        test.assertTrue(level.getFluidState(new BlockPos(-800,62,2250)).isSource(),"Creek under arch is dry");
        test.assertTrue(level.getFluidState(new BlockPos(-802,65,2288)).isSource(),"Dry lower pool");
        test.assertTrue(level.getBlockState(new BlockPos(-821,71,2286)).is(HorizonMaterials.STEAM_VENT.get()),"Lost vent");
        test.assertTrue(level.getBlockState(new BlockPos(-822,91,2262)).is(HorizonMaterials.STONEWOOD.get()),"Missing end grain");
        for (int dx = -38; dx <= 38; dx++) {
            double bend = .006 * dx * dx;
            int y = (int)Math.round(92 - bend - .08 * bend * bend + .8 * Math.sin(dx / 7.0));
            int z = 2250 + (int)Math.round(1.7 * Math.sin(dx / 10.0) + .06 * dx);
            test.assertTrue(level.getBlockState(new BlockPos(-800+dx,y,z)).is(HorizonMaterials.STONEWOOD.get()),"Broken crossing at "+dx);
        }
        if (level.getSeed() == 0) {
            find(test,level,-568,40,100,156,HorizonMaterials.SKY_ROOT.get());
            find(test,level,-1240,1560,55,75,HorizonMaterials.FROZEN_WOOD.get());
            find(test,level,8,920,10,62,HorizonMaterials.REEF_WOOD.get());
            find(test,level,-568,40,140,173,HorizonTrees.Species.WINDPLUM.log.get());
            find(test,level,-1272,1560,63,125,HorizonTrees.Species.SNOWCEDAR.log.get());
            find(test,level,-40,776,63,85,HorizonTrees.Species.BRINEWOOD.log.get());
            find(test,level,-952,2120,66,125,HorizonTrees.Species.EMBERTHORN.log.get());
        }
        System.out.println("REGIONS samples=4 drops=4");
        test.succeed();
    }

    private static void find(GameTestHelper test, ServerLevel level, int x, int z, int low, int high, Block block) {
        var center = new net.minecraft.world.level.ChunkPos(x>>4,z>>4);
        for (var offset : BlockPos.spiralAround(new BlockPos(center.x,0,center.z),1,
                net.minecraft.core.Direction.EAST,net.minecraft.core.Direction.SOUTH)) {
            var chunk = level.getChunk(offset.getX(),offset.getZ());
            var bounds = chunk.getPos();
            for (var p : BlockPos.betweenClosed(bounds.getMinBlockX(),low,bounds.getMinBlockZ(),
                    bounds.getMaxBlockX(),high,bounds.getMaxBlockZ())) {
                if (chunk.getBlockState(p).is(block)) {
                    System.out.println("REGION landmark="+block+" at "+p);
                    return;
                }
            }
        }
        test.fail("Missing "+block+" near "+x+","+z);
    }

    private static void sample(GameTestHelper test,ServerLevel level,int x,int z,Block source,ItemLike expected) {
        var pos = new BlockPos.MutableBlockPos();
        level.getChunkAt(pos.set(x,64,z));
        for (int radius = 0; radius <= 41; radius++) {
            for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                if (Math.max(Math.abs(dx),Math.abs(dz)) != radius) continue;
                int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR,x+dx,z+dz);
                for (int dy=-2;dy<=1;dy++) {
                    pos.set(x+dx,y+dy,z+dz);
                    var state = level.getBlockState(pos);
                    if (!state.is(source)) continue;
                    var loot = Block.getDrops(state,level,pos.immutable(),null,null,new ItemStack(Items.IRON_PICKAXE));
                    test.assertTrue(loot.size()==1 && loot.getFirst().is(expected.asItem()),"Bad loot "+loot);
                    System.out.println("REGION sample="+source+" at "+pos+" loot="+loot);
                    return;
                }
            }
        }
        test.fail("Missing resource "+source);
    }
}

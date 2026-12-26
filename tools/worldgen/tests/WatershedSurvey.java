package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public class WatershedSurvey {
    @GameTest(template="tree_test",timeoutTicks=1200)
    public static void survey(GameTestHelper test) {
        NaturalWorld.enable(test);
        var level = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        var source = level.getChunkSource().getGenerator().getBiomeSource();
        test.assertTrue(source instanceof WoodlandBiomes,"BiomeSource not active");
        var sampler = level.getChunkSource().randomState().sampler();
        var rows = new ArrayList<String>();
        for (int z = RegionMap.NORTH-8; z <= RegionMap.SOUTH; z += 8) {
            var row = new StringBuilder();
            for (int x = RegionMap.WEST-8; x <= RegionMap.EAST; x += 8) {
                var biome = source.getNoiseBiome(x>>2,16,z>>2,sampler);
                String key = biome.unwrapKey().orElseThrow().location().getPath();
                char mark = switch(key) {
                    case "highwood", "banyan_grove", "plum_glade", "firefly_wood" -> 'H';
                    case "fig_bank" -> 'B';
                    case "flooded_valley" -> 'V';
                    case "sova", "sova_glacier" -> 'S';
                    case "geothermal_canyon" -> 'C';
                    case "sinter_springs" -> 'T';
                    case "lossa" -> 'L';
                    case "elan" -> 'E';
                    case "outer_sea" -> '~';
                    default -> throw new IllegalStateException(key);
                };
                var region = RegionMap.at(x,z);
                test.assertTrue((mark == 'C' || mark == 'T') == (region == RegionMap.Region.CANYON), "Thermal boundary leak");
                test.assertTrue(("HBV".indexOf(mark)>=0) == (region == RegionMap.Region.VEYRA), "Region leak");
                test.assertTrue((RegionMap.interior(x+.01,z+.01) >= 0) ==
                        (RegionMap.at(x+.01,z+.01) == RegionMap.Region.VEYRA), "Frontier disagrees with terrain");
                row.append(mark);
            }
            rows.add(row.toString());
        }
        try {
            java.nio.file.Files.write(java.nio.file.Path.of("../watershed.txt"), rows);
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        for (int i=0; i<rows.size(); i++) {
            StringBuilder col = new StringBuilder();
            for (String row : rows) col.append(row.charAt(i));
            for (String line : java.util.List.of(rows.get(i),col.toString())) {
                test.assertTrue(!line.contains("HV") && !line.contains("VH"), "Missing bank buffer");
            }
        }
        var visited = new LinkedHashSet<String>();
        for (int z=0; z<=832; z+=16) {
            var p = new BlockPos(0,64,z);
            level.getChunkAt(p);
            String name = level.getBiome(p).unwrapKey().orElseThrow().location().getPath();
            if (visited.add(name)) System.out.println("WATERSHED z="+z+" biome="+name);
        }
        test.assertTrue(String.join(",",visited).equals("highwood,fig_bank,flooded_valley,lossa"),"Actual transition "+visited);
        test.assertTrue(level.getBlockState(new BlockPos(-574,120,36)).is(Blocks.WATER), "Missing island fall");
        test.assertTrue(level.getBlockState(new BlockPos(-586,136,36)).is(Pyrion.WIND_TUFF.get())
                || level.getBlockState(new BlockPos(-586,136,36)).is(Blocks.TUFF), "Missing sky island");
        test.assertTrue(level.getFluidState(new BlockPos(0,54,918)).isSource(), "Missing southern inlet");
        level.getChunkAt(new BlockPos(-613,80,534));
        int snow = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,-613,534);
        test.assertTrue(snow >= 63 && level.getBiome(new BlockPos(-613,80,534)).is(Pyrion.id("sova")), "Missing snow country");
        for (var crossing : java.util.List.of(new Vec3(-650,2,0), new Vec3(0,2,869),
                new Vec3(-1250,2,1300), new Vec3(-1500,2,2200))) {
            test.assertTrue(ForestFrontier.clip(0,0,crossing).equals(crossing), "Internal border " + crossing);
        }
        for (var step : java.util.List.of(new Vec3(600,2,0),new Vec3(-2600,2,0),new Vec3(0,2,-300),new Vec3(0,2,2850))) {
            var clipped = ForestFrontier.clip(0,0,step);
            double gap = RegionMap.outer(clipped.x,clipped.z);
            test.assertTrue(gap >= .35 && gap < .6 && clipped.y == 2, "Frontier crossing "+clipped);
        }
        var spring = ForestDetours.BACKWATER.center;
        var tree = ForestDetours.ORCHARD.center;
        var seam = ForestDetours.SPLIT_RIDGE.center.east(2).above();
        test.assertTrue(level.getBlockState(spring.south(2).below(5)).is(Pyrion.GLOW_AMBER.get()),"Missing spring floor");
        int flowers = 0, pool = 0, roots = 0, open = 0;
        for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) {
            var bank = spring.offset(x, 0, z);
            if (!ForestDetours.near(bank.getX(), bank.getZ(), 0)) {
                open++;
                continue;
            }
            if (level.getFluidState(bank.below()).isSource()) {
                pool++;
                for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    test.assertTrue(!level.isEmptyBlock(bank.below().relative(direction)), "Leaking bank at " + bank);
                }
            }
            for (int h = 0; h <= 10; h++) {
                var state = level.getBlockState(bank.above(h));
                if (state.is(Pyrion.RING_BLOOM.get())) flowers++;
                if (state.is(WorkshopTrees.CLOUDCROWN_WOOD.get())) roots++;
            }
        }
        System.out.println("PLAN spring water=" + pool + " free=" + open + " roots=" + roots + " blooms=" + flowers);
        test.assertTrue(pool > 50 && open > 400 && roots > 0 && flowers > 0, "Bare or dry backwater");
        test.assertTrue(level.getBlockState(tree.north().above(10)).is(Pyrion.DRIFTFRUIT.get()),"Missing fruit");
        test.assertTrue(level.getBlockState(seam).is(Pyrion.CHIME_STONE.get()) && ChimeStone.resonates(level,seam),"Unreachable seam");
        for (var p : BlockPos.betweenClosed(CrownStone.SITE.offset(-18,0,-18),CrownStone.SITE.offset(18,2,18))) {
            if (!CrownStone.within(p.getX(),p.getZ(),18)) continue;
            var b = level.getBlockState(p);
            test.assertTrue(!b.is(Blocks.LARGE_FERN) && !b.is(Blocks.FERN) && !b.is(Blocks.SHORT_GRASS)
                    && !b.is(WorkshopTrees.FAN_FERN.get()),"Arena overgrown at "+p);
        }
        System.out.println("FRONTIER verified bounds, five regions, three detours and stag floor");
        for (int x = -391; x <= -315; x++) {
            var ridge = FallenCloudcrown.ridge(x);
            for (int dz = -1; dz <= 1; dz++) {
                var path = ridge.offset(0, 0, dz);
                var tread = level.getBlockState(path);
                test.assertTrue(tread.is(WorkshopTrees.CLOUDCROWN_WOOD.get()) || tread.is(Blocks.MOSS_BLOCK)
                        || tread.is(WorkshopTrees.CLOUDCROWN.log.get()), "Broken windthrow at " + path);
                test.assertTrue(level.isEmptyBlock(path.above()) && level.isEmptyBlock(path.above(2)),
                        "Blocked windthrow at " + path);
            }
        }
        int glow = 0, skin = 0;
        for (var pos : BlockPos.betweenClosed(-204, -82, 174, -184, 25, 194)) {
            var state = level.getBlockState(pos);
            if (state.is(FungalBlocks.GILLS.get()) && state.getLightEmission(level, pos) >= 12) glow++;
            if (state.is(FungalBlocks.VEIL_CAP.get())) skin++;
        }
        test.assertTrue(glow > 0 && skin > 150, "Grotto missing lit caps");
        for (int y = -79; y <= -76; y++) {
            var waterway = new BlockPos(30, y, 357);
            test.assertTrue(level.getBlockState(waterway).getCollisionShape(level, waterway).isEmpty(),
                    "Blocked underground river at " + waterway);
        }
        int spar = 0;
        for (int y = -80; y < 20; y++) {
            if (level.getBlockState(new BlockPos(149, y, 292)).is(Blocks.CALCITE)) spar++;
        }
        test.assertTrue(spar > 5, "Eastern spar missing");
        System.out.println("WONDERS crossing=77x3 gills=" + glow + " caps=" + skin + " spar=" + spar);
        test.succeed();
    }
}

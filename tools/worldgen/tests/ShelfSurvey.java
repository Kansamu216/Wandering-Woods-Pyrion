package dev.kansamu.pyrion;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public class ShelfSurvey {
    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void survey(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        var gen = (NoiseBasedChunkGenerator) world.getChunkSource().getGenerator();
        var noises = world.registryAccess().lookupOrThrow(Registries.NOISE);
        var floor = Heightmap.Types.OCEAN_FLOOR_WG;
        var surface = Heightmap.Types.WORLD_SURFACE_WG;
        int below = 0;
        int samples = 0;
        var placement = new HollowHill.Placement();
        var crossing = world.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Pyrion.id("creek_tree"));
        var creekPlacement = new CreekTree.Placement();
        var varied = new java.util.HashSet<net.minecraft.world.level.ChunkPos>();
        long[] seeds = {0, 1, 2, 3, 4, 5, 6, 7, 123456789, -999, Long.MIN_VALUE, Long.MAX_VALUE};
        for (long seed : new long[]{20261219L, 0L, 1L, -999L, Long.MAX_VALUE}) {
            var state = RandomState.create(gen.generatorSettings().value(), noises, seed);
            int bridges = 0;
            for (int reach : new int[]{1, 2, 4, 5}) {
                int z = CreekTree.crossingZ(seed, reach);
                int x = (int)Math.round(WoodlandAtlas.inletX(z));
                var chunk = creekPlacement.getPotentialStructureChunk(seed, x >> 4, z >> 4);
                var start = crossing.generate(world.registryAccess(), gen, gen.getBiomeSource(), state,
                        world.getStructureManager(), seed, chunk, 0, world, crossing.biomes()::contains);
                if (reach == 1) test.assertTrue(start.isValid(), "Missing early crossing, seed " + seed);
                if (!start.isValid()) continue;
                bridges++;
                if (seed == 20261219L) System.out.println("PLAN bridge seed=" + seed + " x=" + x + " z=" + z);
            }
            test.assertTrue(bridges >= 3, "Missing root crossings, seed " + seed);
        }
        for (long seed : seeds) {
            for (var site : java.util.List.of(HollowHill.WET_SITE, HollowHill.ORE_SITE)) {
                test.assertTrue(site.equals(placement.getPotentialStructureChunk(seed, site.x, site.z)),
                        "Entry hill drift, seed " + seed);
            }
            var far = placement.getPotentialStructureChunk(seed, -32, 40);
            test.assertTrue(far.equals(placement.getPotentialStructureChunk(seed, -25, 47)),
                    "Hill placement depends on query order, seed " + seed);
            varied.add(far);
            var state = RandomState.create(gen.generatorSettings().value(), noises, seed);
            for (int z = 296; z <= 488; z += 32) {
                for (int x = -120; x <= 136; x += 32) {
                    samples++;
                    if (gen.getBaseHeight(x, z, floor, world, state) < gen.getSeaLevel()) below++;
                }
            }
            var spawn = HighwoodPlan.ARRIVAL;
            int y = gen.getBaseHeight(spawn.getX(), spawn.getZ(), floor, world, state);
            test.assertTrue(y == spawn.getY() && y == gen.getBaseHeight(spawn.getX(), spawn.getZ(), surface, world, state),
                    "Unsafe landing terrain, seed " + seed);
            int last = y;
            for (int z = spawn.getZ(); z < HighwoodPlan.TRAIL_END; z++) {
                int x = HighwoodPlan.roadX(z);
                int ground = gen.getBaseHeight(x, z, floor, world, state);
                test.assertTrue(ground >= gen.getSeaLevel() && Math.abs(ground - last) <= 1,
                        "Terrain step at " + x + "," + z + " seed " + seed);
                last = ground;
            }
            int highestRim = QuarryTrail.HEIGHT;
            for (int dx : new int[]{-22, 0, 21}) for (int dz : new int[]{-22, 0, 21}) {
                int x = QuarryTrail.X + dx, z = QuarryTrail.Z + dz;
                int ground = gen.getBaseHeight(x, z, floor, world, state);
                test.assertTrue(ground > gen.getSeaLevel() && ground == gen.getBaseHeight(x, z, surface, world, state),
                        "Flooded quarry shoulder seed " + seed + " x=" + x + " z=" + z);
                highestRim = Math.max(highestRim, ground);
            }
            test.assertTrue(highestRim > QuarryTrail.HEIGHT, "Flat quarry apron seed " + seed);
            for (int dx = -1; dx <= 1; dx++) {
                int x = QuarryTrail.X + dx;
                int approach = gen.getBaseHeight(x, QuarryTrail.MOUTH - 1, floor, world, state);
                int top = gen.getBaseHeight(x, QuarryTrail.MOUTH - 1, surface, world, state);
                test.assertTrue(RootPit.approachFits(QuarryTrail.HEIGHT, approach, top), "Quarry approach seed " + seed);
            }
            int stream = 0;
            for (int z = 96; z < 1100; z += 8) {
                int x = (int) Math.round(WoodlandAtlas.inletX(z));
                if (z > WoodlandAtlas.channel(x)) break;
                int bed = gen.getBaseHeight(x, z, floor, world, state);
                int water = gen.getBaseHeight(x, z, surface, world, state);
                test.assertTrue(water == gen.getSeaLevel() && water > bed, "Dry inlet, seed " + seed + " z=" + z);
                stream++;
            }
            test.assertTrue(stream >= 32, "Short inlet, seed " + seed);
            // Sample between noise-cell boundaries too. A single dry pillar can split a narrow bend.
            for (int z = 416; z < 608; z++) {
                int x = (int) Math.round(WoodlandAtlas.inletX(z));
                int bed = gen.getBaseHeight(x, z, floor, world, state);
                test.assertTrue(bed < gen.getSeaLevel(), "Dry creek bend, seed " + seed + " z=" + z);
            }
            System.out.println("PLAN seed=" + seed + " spawn=" + y + " end=" + last + " stream=" + stream);
        }
        System.out.println("PLAN below=" + below + " samples=" + samples);
        test.assertTrue(varied.size() > 1, "Distant hills must vary by seed");
        System.out.println("HILLS seeds=" + seeds.length + " distinct=" + varied.size());
        TreeOrderSurvey.check(test);
        test.succeed();
    }
}

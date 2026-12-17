package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Optional --groves pass. Only counts logs actually placed in a natural Overworld sample. */
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WindLanternSurvey {
    @GameTest(template = "kiln_test")
    public static void workshopTimber(GameTestHelper test) {
        var world = test.getLevel().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Pyrion.id("grove_survey")));
        if (world != null) {
            NaturalWorld.enable(test);
            survey(world, Biomes.PLAINS);
            survey(world, Biomes.FOREST);
        }
        test.succeed();
    }

    private static ChunkPos find(ServerLevel world, ResourceKey<Biome> biome) {
        for (int ring = 0; ring <= 20; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    int x = dx * 16, z = dz * 16;
                    if (world.getUncachedNoiseBiome(x * 4, 18, z * 4).is(biome)) return new ChunkPos(x, z);
                }
            }
        }
        throw new AssertionError("No sample for " + biome);
    }

    private static boolean near(BlockPos a, BlockPos b, int range) {
        int dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz <= range * range;
    }

    private static void survey(ServerLevel world, ResourceKey<Biome> biome) {
        var center = find(world, biome);
        var wind = WorkshopTrees.REDHEART.log.get();
        var lamp = WorkshopTrees.JADEVEIN.log.get();
        var windLogs = new ArrayList<BlockPos>();
        var lampLogs = new ArrayList<BlockPos>();
        var samples = new ArrayList<BlockPos>();
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                var chunk = world.getChunk(center.x + dx, center.z + dz);
                chunk.findBlocks(state -> state.is(wind) || state.is(lamp), (pos, state) ->
                        (state.is(wind) ? windLogs : lampLogs).add(pos.immutable()));
                var pos = world.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, chunk.getPos().getMiddleBlockPosition(0));
                if (world.getBiome(pos).is(biome)) samples.add(pos);
            }
        }
        // A visible pair must be in one clearing, with enough wood for the frame and first two machines.
        var clearings = windLogs.stream().filter(p -> enough(windLogs, p) && enough(lampLogs, p)).toList();
        long found = samples.stream().filter(p -> clearings.stream().anyMatch(q -> near(p, q, 300))).count();
        System.out.println("GROVES " + biome.location().getPath() + " seed=" + world.getSeed() + " center=" + center
                + " inSample=" + found + "/" + samples.size() + " logs=" + windLogs.size() + "/" + lampLogs.size());
        if (samples.isEmpty() || clearings.isEmpty()) throw new AssertionError("No usable mixed grove in " + biome);
    }

    private static boolean enough(List<BlockPos> logs, BlockPos center) {
        return logs.stream().filter(p -> near(p, center, 32)).limit(6).count() == 6;
    }
}

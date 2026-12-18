package dev.kansamu.pyrion;

import dev.kansamu.pyrion.RegionMap.Region;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Distribute trees over the finished islands, ice margins and strand. */
final class HorizonGroves {
    private HorizonGroves() {}

    static void decorate(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos, Region region) {
        int cx = chunk.getMiddleBlockX(), cz = chunk.getMiddleBlockZ();
        if (region == Region.ELAN && SkyIslands.near(chunk.x, chunk.z).isEmpty()) return;
        if (RegionMap.thermal(cx, cz) > -20 && RegionMap.shore(cx, cz) < 20) return;

        long seed = world.getSeed();
        var random = RandomSource.create(RootWalk.siteKey(seed ^ 0x735d94L, chunk.x, chunk.z));
        // One early example of each silhouette stays within sight of a major route.
        boolean landmark;
        switch (region) {
            case ELAN -> {
                landmark = cx == -568 && cz == 40;
                if (landmark || random.nextInt(24) == 0) {
                    AncientTimber.skyRoots(world, chunk, random, landmark);
                }
            }
            case SOVA -> {
                landmark = cx == -1272 && cz == 1560;
                double distance = Horizons.iceDistance(cx, cz);
                if (cx == -1240 && cz == 1560 || distance > 10 && distance < 33 && random.nextInt(13) == 0) {
                    AncientTimber.frozen(world, chunk, random);
                }
            }
            case LOSSA -> {
                landmark = cx == -40 && cz == 776;
                double shore = RegionMap.shore(cx, cz);
                if (shore > 44 && world.getHeight(Heightmap.Types.OCEAN_FLOOR, cx, cz) < Lossa.SEA) {
                    boolean channel = Horizons.deepChannel(cx, cz);
                    if (cx == 8 && cz == 920 || channel && random.nextInt(5) == 0) {
                        AncientTimber.reef(world, chunk, random);
                    }
                    if (channel || random.nextInt(3) != 0) return;
                }
            }
            default -> { return; }
        }

        // Broad, continuous patches with smaller breaks between stands.
        double cover = ForestFloor.noise(seed ^ 0x9d4fL, cx, cz, 53) + .35 * random.nextDouble();
        int trees = switch (region) {
            case ELAN -> cover > .61 ? 1 + random.nextInt(2) : 0;
            case SOVA -> Mth.clamp(Mth.floor(1.2 + cover * 4), 0, 4);
            default -> cover > -.28 ? 2 + random.nextInt(2) : 1;
        };
        if (landmark) trees = region == Region.ELAN ? 1 : 3;
        if (trees > 0) stand(world, chunk, pos, region, random, trees, landmark);
        if (landmark || random.nextInt(region == Region.SOVA ? 5 : 2) == 0) {
            flowers(world, chunk, pos, region, random);
        }
    }

    private static void stand(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos,
                              Region region, RandomSource random, int target, boolean landmark) {
        var species = switch (region) {
            case ELAN -> HorizonTrees.Species.WINDPLUM;
            case SOVA -> HorizonTrees.Species.SNOWCEDAR;
            default -> HorizonTrees.Species.BRINEWOOD;
        };
        var planted = new BlockPos[target];
        int count = 0;
        for (int i = 0; i < 3 * target + 2 && count < target; i++) {
            // Three cells of clearance cover the widest crown and all prop roots.
            int x = i == 0 && landmark ? chunk.getMiddleBlockX() : chunk.getBlockX(3 + random.nextInt(10));
            int z = i == 0 && landmark ? chunk.getMiddleBlockZ() : chunk.getBlockZ(3 + random.nextInt(10));
            if (crowded(planted, count, x, z) || !site(world, pos, region, x, z)) continue;
            long key = RootWalk.siteKey(world.getSeed() ^ 0xf05bL, x, z);
            if (region == Region.ELAN) key = (key & ~3L) | Direction.EAST.get2DDataValue();
            if (!HorizonTrees.grow(world, pos, species, key)) continue;
            planted[count++] = pos.immutable();
            if (region == Region.ELAN && (landmark || random.nextInt(3) == 0)) {
                // Driftfruit catches under the windward bough. Only the island's live shoots regrow it.
                for (int height = 3; height <= 5; height++) {
                    var branch = pos.east().above(height);
                    if (!world.getBlockState(branch).is(BlockTags.LOGS)) continue;
                    hangFruit(world, branch.below(), random);
                    break;
                }
            }
        }
    }

    static void hangFruit(WorldGenLevel world, BlockPos pos, RandomSource random) {
        var fruit = Pyrion.DRIFTFRUIT.get();
        if (world.isEmptyBlock(pos) && fruit.defaultBlockState().canSurvive(world, pos)
                && world.setBlock(pos, fruit.defaultBlockState(), Block.UPDATE_CLIENTS)) {
            world.scheduleTick(pos, fruit, 20 + random.nextInt(40));
        }
    }

    private static boolean crowded(BlockPos[] planted, int count, int x, int z) {
        for (int i = 0; i < count; i++) {
            int dx = x - planted[i].getX(), dz = z - planted[i].getZ();
            if (dx * dx + dz * dz < 25) return true;
        }
        return false;
    }

    private static void flowers(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos,
                                Region region, RandomSource random) {
        Block flower = switch (region) {
            case ELAN -> HorizonMaterials.CLOUD_BLOOM.get();
            case SOVA -> HorizonMaterials.RIME_BELL.get();
            default -> HorizonMaterials.DUNE_REED.get();
        };
        int px = chunk.getBlockX(3 + random.nextInt(10)), pz = chunk.getBlockZ(3 + random.nextInt(10));
        int tries = 5 + random.nextInt(7);
        for (int i = 0; i < tries; i++) {
            int x = px + random.nextInt(4) - random.nextInt(4);
            int z = pz + random.nextInt(4) - random.nextInt(4);
            if (!site(world, pos, region, x, z)) continue;
            var state = region == Region.SOVA && random.nextInt(7) == 0
                    ? RegionalCraft.ORCHID.get().defaultBlockState() : flower.defaultBlockState();
            if (state.canSurvive(world, pos)) world.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }

    /** Leave the cursor in the first plantable cell, including a replaceable dusting of snow. */
    private static boolean site(WorldGenLevel world, BlockPos.MutableBlockPos pos, Region region, int x, int z) {
        // Only the final heightmaps track the rock, ice and reef placed during decoration.
        int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        if (world.getBlockState(pos.set(x, y, z)).is(Blocks.SNOW)) y--;
        var floor = world.getBlockState(pos.set(x, y, z));
        boolean suitable = switch (region) {
            case ELAN -> floor.is(Pyrion.GOLDEN_SOD.get());
            case SOVA -> y <= 123 && floor.is(Blocks.SNOW_BLOCK);
            case LOSSA -> y >= 62 && y <= 90 && (floor.is(Blocks.GRASS_BLOCK) || floor.is(Blocks.SAND)
                    || floor.is(Pyrion.SHELLSTONE.get()) || floor.is(Blocks.MUD));
            default -> false;
        };
        if (!suitable || RegionMap.at(x, z) != region) return false;
        var space = world.getBlockState(pos.set(x, y + 1, z));
        return space.isAir() || space.is(Blocks.SNOW) || space.is(Blocks.SHORT_GRASS);
    }
}

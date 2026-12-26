package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Read natural columns only, away from the ladder, loft, seam windows and other surveys. */
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ElanEcologySurvey {
    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void eastWind(GameTestHelper test) {
        NaturalWorld.enable(test);
        var level = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        var counts = new Samples();
        counts.island(test, level, -1946, 731);
        counts.island(test, level, -995, 218);
        counts.valley(test, level);
        test.assertTrue(counts.flax > 0 && counts.shrubs > 0 && counts.open > 50, "Lost meadow or clearings");
        test.assertTrue(counts.lichen > 0 && counts.roots > 10, "Dark or bare undercroft");
        if (level.getSeed() == 0 || level.getSeed() == 20261225L) {
            test.assertTrue(counts.fruit > 0, "No harvest on the hanging roots");
        }
        System.out.println("ELAN ecology seed=" + level.getSeed() + " flax=" + counts.flax
                + " shrubs=" + counts.shrubs + " open=" + counts.open + " roots=" + counts.roots
                + " fruit=" + counts.fruit + " glow=" + counts.lichen + " valley=" + counts.soil
                + " strata=" + counts.strata);
        test.succeed();
    }

    private static final class Samples {
        int flax, shrubs, open, roots, fruit, lichen, soil, strata;

        void island(GameTestHelper test, ServerLevel level, int cx, int cz) {
            var island = SkyIslands.near(cx >> 4, cz >> 4).stream()
                    .filter(i -> i.x() == cx && i.z() == cz).findFirst().orElseThrow();
            int fall = cx + island.width() / 3;
            int before = roots;
            var pos = new BlockPos.MutableBlockPos();
            for (int x = fall + 19; x >= fall - 19; x--) {
                for (int z = cz + 19; z >= cz - 19; z--) {
                    double noise = ForestFloor.noise(level.getSeed() ^ 0x7f4eL, x, z, 8);
                    int top = island.top(x, z, noise);
                    if (top == 0) continue;
                    var plant = level.getBlockState(pos.set(x, top + 1, z));
                    if (plant.is(Pyrion.WIND_FLAX.get())) {
                        test.assertTrue(plant.canSurvive(level, pos) && FieldStudy.at(plant) == FieldStudy.DRIFT,
                                "Unsupported flax " + pos);
                        flax++;
                    }
                    if (plant.is(HorizonTrees.Species.WINDPLUM.leaves.get()) && plant.getValue(LeavesBlock.PERSISTENT)) shrubs++;
                    if (plant.isAir() && level.isEmptyBlock(pos.above())) open++;
                    if (x == fall && z == cz) {
                        for (int y = top - 5; y >= 134; y--) {
                            test.assertTrue(level.getFluidState(pos.set(x, y, z)).is(FluidTags.WATER), "Plugged fall " + pos);
                        }
                    }
                    for (int y = top - 4; y >= top - 84; y--) {
                        var state = level.getBlockState(pos.set(x, y, z));
                        if (state.is(HorizonMaterials.SKY_ROOT.get())) roots++;
                        if (state.is(Pyrion.DRIFTFRUIT.get()) && Driftfruit.host(level.getBlockState(pos.above()))) {
                            test.assertTrue(state.canSurvive(level, pos), "Detached fruit " + pos);
                            if (level.getBlockState(pos.above(2)).is(HorizonMaterials.SKY_ROOT.get())) fruit++;
                        }
                        if (state.is(Blocks.GLOW_LICHEN) && state.getValue(BlockStateProperties.UP)) {
                            test.assertTrue(state.canSurvive(level, pos), "Loose lichen " + pos);
                            lichen++;
                        }
                    }
                }
            }
            test.assertTrue(roots > before, "Missing pendant grove at " + cx);
        }

        void valley(GameTestHelper test, ServerLevel level) {
            var pos = new BlockPos.MutableBlockPos();
            for (var chunk : new ChunkPos[]{
                    new ChunkPos(-123, 23), new ChunkPos(-118, 28),
                    new ChunkPos(-103, 25), new ChunkPos(-78, 23)}) {
                test.assertTrue(SkyIslands.near(chunk.x, chunk.z).isEmpty(), "Island over valley sample " + chunk);
                // getHeight returns the build minimum for an unloaded chunk. The subsequent
                // out-of-bounds block read cannot trigger generation either.
                level.getChunk(chunk.x, chunk.z);
                for (int i = 0; i < 256; i++) {
                    int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
                    int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
                    test.assertTrue(y >= level.getMinBuildHeight(), "Missing valley height in " + chunk);
                    var state = level.getBlockState(pos.set(x, y, z));
                    if (state.is(Pyrion.GOLDEN_SOD.get()) || state.is(Blocks.MOSS_BLOCK)
                            || state.is(Blocks.ROOTED_DIRT)) soil++;
                    if (state.is(Pyrion.WIND_TUFF.get()) && level.getBlockState(pos.below(2)).is(Pyrion.WIND_TUFF.get())) strata++;
                }
            }
            test.assertTrue(soil > 8 && strata > 8, "Empty valley or veneer " + soil + "/" + strata);
        }
    }
}

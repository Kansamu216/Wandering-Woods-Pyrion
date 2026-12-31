package dev.kansamu.pyrion;

import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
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
        if (level.getSeed() == 729123L) {
            tassels(test, level, -1005, 215, 147);
            tassels(test, level, -939, 75, 193);
        }
        if (level.getSeed() == 0 || level.getSeed() == 20261225L || level.getSeed() == 729123L) {
            test.assertTrue(counts.flowers > 0, "Missing lee flowers");
            eastRim(test, level);
            hood(test, level);
            wingedPlum(test, level);
        }
        test.assertTrue(counts.flax > 0 && counts.shrubs > 0 && counts.open > 50, "Lost meadow or clearings");
        test.assertTrue(counts.lichen > 0 && counts.roots > 10, "Dark or bare undercroft");
        if (level.getSeed() == 0 || level.getSeed() == 20261225L) {
            test.assertTrue(counts.fruit > 0, "No harvest on the hanging roots");
        }
        System.out.println("ELAN ecology seed=" + level.getSeed() + " flax=" + counts.flax
                + " shrubs=" + counts.shrubs + " open=" + counts.open + " roots=" + counts.roots
                + " fruit=" + counts.fruit + " glow=" + counts.lichen + " valley=" + counts.soil
                + " strata=" + counts.strata + " blueQuill=" + counts.flowers);
        test.succeed();
    }

    private static void tassels(GameTestHelper test, ServerLevel level, int x, int y, int z) {
        var grass = HorizonMaterials.WIND_TASSEL.get();
        var patch = new HashSet<BlockPos>();
        for (var p : BlockPos.betweenClosed(x - 6, y - 7, z - 6, x + 6, y + 7, z + 6)) {
            var state = level.getBlockState(p);
            if (!state.is(grass)) continue;
            test.assertTrue(state.canSurvive(level, p) && level.getFluidState(p).isEmpty(), "Loose tassel " + p);
            patch.add(p.immutable());
        }
        int joins = 0;
        for (var p : patch) {
            for (int dy = -1; dy <= 1; dy++) {
                if (patch.contains(p.offset(1, dy, 0))) joins++;
                if (patch.contains(p.offset(0, dy, 1))) joins++;
            }
        }
        test.assertTrue(joins >= 2 && patch.size() < 85, "Sparse or choked tassels at " + x + "," + z);
        System.out.println("ELAN tassels x=" + x + " z=" + z + " stems=" + patch.size() + " joins=" + joins);
    }

    /** Trace finished timber from the stump, then verify decay distances without cutting the tree. */
    private static void wingedPlum(GameTestHelper test, ServerLevel level) {
        var foot = level.getSeed() == 0 ? new BlockPos(-1578, 241, 1111)
                : level.getSeed() == 729123L ? new BlockPos(-1001, 215, 184) : new BlockPos(-1948, 238, 663);
        int fork = level.getSeed() == 0 ? 8 : 7;
        var species = HorizonTrees.Species.WINDPLUM;
        var soil = level.getBlockState(foot);
        test.assertTrue((soil.is(Blocks.MOSS_BLOCK) || soil.is(Blocks.GRASS_BLOCK))
                && level.getBlockState(foot.below()).is(Blocks.DIRT), "Unrooted windplum " + foot);
        var wood = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(foot.above());
        while (!queue.isEmpty()) {
            var p = queue.removeFirst();
            if (wood.contains(p)) continue;
            var state = level.getBlockState(p);
            if (!state.is(species.log.get())) continue;
            test.assertTrue(state.is(BlockTags.LOGS) && state.is(BlockTags.MINEABLE_WITH_AXE)
                    && (p.getX() >> 4) == (foot.getX() >> 4) && (p.getZ() >> 4) == (foot.getZ() >> 4),
                    "Unharvestable or clipped wood " + p);
            wood.add(p);
            for (var dir : Direction.values()) queue.add(p.relative(dir));
        }
        int tip = fork + (fork == 8 ? 2 : 1);
        test.assertTrue(wood.size() >= 29 && wood.contains(foot.offset(3, fork + 1, -5))
                && wood.contains(foot.offset(0, fork - 1, 2))
                && wood.contains(foot.offset(3, tip, 5)), "Broken wing " + foot);
        var foliage = new HashSet<BlockPos>();
        queue.addAll(wood);
        for (int distance = 1; distance <= 6; distance++) {
            for (int n = queue.size(); n > 0; n--) {
                var center = queue.removeFirst();
                for (var dir : Direction.values()) {
                    var p = center.relative(dir);
                    var state = level.getBlockState(p);
                    if (!state.is(species.leaves.get()) || state.getValue(LeavesBlock.PERSISTENT)
                            || state.getValue(LeavesBlock.DISTANCE) != distance || !foliage.add(p)) continue;
                    queue.addLast(p);
                }
            }
        }
        test.assertTrue(foliage.size() >= 155 && foliage.contains(foot.offset(4, fork + 1, -6))
                && foliage.contains(foot.offset(4, tip, 6)), "Clipped plum wings " + foot);
        for (int drop = 1; drop <= 3; drop++) {
            test.assertTrue(foliage.contains(foot.offset(3, fork + 1 - drop, -5)), "Detached tassel " + foot);
        }
        test.assertTrue(foliage.contains(foot.offset(3, fork - 3, -6)), "Missing swept tip " + foot);
        System.out.println("ELAN plum foot=" + foot + " logs=" + wood.size() + " leaves=" + foliage.size());
    }

    private static void hood(GameTestHelper test, ServerLevel level) {
        // Fixed first-choice sites. Check finished blocks independently of the generator.
        var fruit = level.getSeed() == 0 ? new BlockPos(-1240, 197, 70)
                : level.getSeed() == 729123L ? new BlockPos(-1368, 185, 869) : new BlockPos(-1530, 167, 372);
        var state = level.getBlockState(fruit);
        test.assertTrue(state.is(Pyrion.DRIFTFRUIT.get()) && state.canSurvive(level, fruit)
                && level.getBlockState(fruit.above()).is(WorkshopTrees.CLOUDCROWN_WOOD.get())
                && level.getBlockState(fruit.above(2)).is(Pyrion.WIND_TUFF.get()), "Missing hood harvest " + fruit);
        test.assertTrue(level.isEmptyBlock(fruit.below()) && level.isEmptyBlock(fruit.below(2))
                && level.getBlockState(fruit.below(3)).isCollisionShapeFullBlock(level, fruit.below(3)),
                "Blocked hood landing " + fruit);
        var foot = fruit.west(3).below(3);
        test.assertTrue(level.getBlockState(foot.above()).is(Pyrion.LICHEN_TUFF.get())
                && level.getBlockState(foot).isCollisionShapeFullBlock(level, foot), "Loose hood " + foot);
    }

    private static void eastRim(GameTestHelper test, ServerLevel level) {
        // Two chunks on the eastern lip of the high island at (-995, 218).
        int stained = 0, anchors = 0;
        var p = new BlockPos.MutableBlockPos();
        for (int x = -928; x <= -913; x++) {
            for (int z = 240; z <= 271; z++) {
                for (int y = 185; y <= 236; y++) {
                    var state = level.getBlockState(p.set(x, y, z));
                    test.assertTrue(state.getFluidState().isEmpty(), "Unexpected rim stream " + p);
                    if (state.is(Pyrion.LICHEN_TUFF.get())) stained++;
                    if (state.is(HorizonMaterials.SKY_ROOT.get())
                            && level.getBlockState(p.above()).is(Pyrion.LICHEN_TUFF.get())) {
                        anchors++;
                    }
                }
            }
        }
        test.assertTrue(stained > 0 && anchors > 0, "Missing east rim lichen or roots " + stained + "/" + anchors);
    }

    private static final class Samples {
        int flax, shrubs, open, roots, fruit, lichen, soil, strata, flowers;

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
                    if (plant.is(ForestFlora.BLUE_QUILL.block.get())) {
                        test.assertTrue(plant.canSurvive(level, pos)
                                && level.getBlockState(pos.below()).is(Pyrion.GOLDEN_SOD.get()), "Loose flower " + pos);
                        flowers++;
                    }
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

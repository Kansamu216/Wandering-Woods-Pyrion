package dev.kansamu.pyrion;

import java.util.LinkedHashSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Read only naturally generated blocks. No manual ticks or changes to shared route chunks. */
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ElanBasinSurvey {
    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void plungePools(GameTestHelper test) {
        NaturalWorld.enable(test);
        var level = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        var falls = new LinkedHashSet<SkyIslands.Island>();
        for (int cx = RegionMap.WEST >> 4; cx < RegionMap.EAST >> 4; cx++) {
            for (int cz = RegionMap.NORTH >> 4; cz < RegionMap.SOUTH >> 4; cz++) {
                for (var island : SkyIslands.near(cx, cz)) {
                    if (island.falls()) falls.add(island);
                }
            }
        }
        test.assertTrue(falls.size() == 10, "Unexpected spring count " + falls.size());
        int seams = 0, stained = 0;
        for (var island : falls) {
            int x = island.x() + island.width() / 3, z = island.z();
            double noise = ForestFloor.noise(level.getSeed() ^ 0x7f4eL, x, z, 8);
            var spring = new BlockPos(x, island.top(x, z, noise) - 5, z);
            source(test, level, spring);
            solid(test, level, spring.above());
            for (var side : Direction.Plane.HORIZONTAL) solid(test, level, spring.relative(side));

            // Find impact from real liquid states, independently of the basin height/shape formula.
            int exposed = 0;
            var impact = spring.below();
            while (impact.getY() > 90 && !level.getFluidState(impact).isSource()) {
                var state = level.getBlockState(impact);
                test.assertTrue(state.is(Blocks.WATER) && state.getValue(LiquidBlock.LEVEL) == 8,
                        "Broken falling water " + impact);
                for (var side : Direction.Plane.HORIZONTAL) {
                    var beside = impact.relative(side);
                    test.assertTrue(level.getFluidState(beside).isEmpty(), "Side stream " + beside);
                    if (level.isEmptyBlock(beside)) exposed++;
                }
                impact = impact.below();
            }
            test.assertTrue(impact.getY() > 90 && exposed >= 12, "No open waterfall " + spring);
            source(test, level, impact);
            boolean floating = false;
            for (int down = 3; down <= 16; down++) {
                if (level.isEmptyBlock(impact.below(down))) floating = true;
            }
            test.assertTrue(floating, "Pool fused to valley floor " + impact);
            if (pool(test, level, impact)) seams++;
            for (int dx = -8; dx <= 8; dx++) {
                for (int dz = -8; dz <= 8; dz++) {
                    var lip = impact.offset(dx, 0, dz);
                    if (!level.getBlockState(lip).is(Pyrion.LICHEN_TUFF.get())) continue;
                    solid(test, level, lip);
                    solid(test, level, lip.below());
                    solid(test, level, lip.above());
                    stained++;
                }
            }
        }
        test.assertTrue(seams >= 5, "Too few cross-chunk pools " + seams);
        test.assertTrue(stained > 0, "No lichen tuff on plunge pool walls");
        System.out.println("ELAN basins seed=" + level.getSeed() + " falls=" + falls.size() + " seams=" + seams
                + " stained=" + stained);
        test.succeed();
    }

    private static boolean pool(GameTestHelper test, ServerLevel level, BlockPos impact) {
        int area = 0;
        boolean seam = false;
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                var p = impact.offset(dx, 0, dz);
                for (int down = 2; down <= 15; down++) {
                    if (!level.getFluidState(p.below(down)).isEmpty()) {
                        test.fail("Leak below pool " + p.below(down));
                    }
                }
                if (!p.equals(impact)) {
                    test.assertTrue(level.getFluidState(p.above()).isEmpty(), "Splash over rim " + p);
                }
                if (level.getFluidState(p).isEmpty()) {
                    test.assertTrue(level.getFluidState(p.below()).isEmpty(), "Buried outlet " + p);
                    continue;
                }
                area++;
                seam |= (p.getX() >> 4) != (impact.getX() >> 4) || (p.getZ() >> 4) != (impact.getZ() >> 4);
                source(test, level, p);
                source(test, level, p.below());
                solid(test, level, p.below(2));
                for (var side : Direction.Plane.HORIZONTAL) {
                    var bank = p.relative(side);
                    if (level.getFluidState(bank).isEmpty()) {
                        solid(test, level, bank.below());
                        solid(test, level, bank);
                        solid(test, level, bank.above());
                    }
                }
            }
        }
        test.assertTrue(area >= 15 && area <= 75, "Bad pool area " + area + " at " + impact);
        return seam;
    }

    private static void source(GameTestHelper test, ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        test.assertTrue(state.is(Blocks.WATER) && state.getFluidState().isSource(), "Missing source " + pos);
    }

    private static void solid(GameTestHelper test, ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        test.assertTrue(state.isCollisionShapeFullBlock(level, pos) && state.getFluidState().isEmpty(),
                "Open water boundary " + pos);
    }
}

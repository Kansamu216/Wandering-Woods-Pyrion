package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class GroveLegacyLandingGameTest {
    private static GroveLanding legacy(ServerLevel level, BlockPos anchor) {
        var tag = new CompoundTag();
        tag.putLong("Anchor", anchor.asLong());
        return GroveLanding.load(tag, level.registryAccess());
    }

    private static void platform(ServerLevel level, BlockPos feet) {
        level.setBlockAndUpdate(feet.below(), Blocks.STONE.defaultBlockState());
        for (int i = -1; i <= 2; i++) {
            level.setBlockAndUpdate(feet.north(3).east(i).below(), Blocks.STONE.defaultBlockState());
        }
    }

    @GameTest(template = "root_walk_test")
    public static void blockedLegacyGateKeepsSearchingAndSharesReplacement(GameTestHelper test) {
        var level = test.getLevel();
        var old = test.absolutePos(new BlockPos(15, 8, 15));
        var landing = legacy(level, old);
        platform(level, old);
        var obstruction = old.north(3);
        level.setBlockAndUpdate(obstruction, Blocks.BARREL.defaultBlockState());
        var barrel = level.getBlockEntity(obstruction);
        var search = new GroveArrival(level, old, old, landing);
        var waiting = new GroveArrival(level, old, old.east(), landing);
        try {
            test.assertTrue(!waiting.advance(), "Expected a pending legacy arrival");
            // The loaded 25x25 window takes at most one anchor tick and three neighbor batches.
            for (int i = 0; i < 4; i++) {
                test.assertTrue(!search.advance(), "Failed legacy frame ended the entrance search");
            }
            test.assertTrue(search.result() == null && old.equals(landing.anchor()) && landing.exit() == null,
                    "Failed search changed the saved route");
            var next = old.above(10);
            platform(level, next);
            test.assertTrue(landing.establishCandidate(level, next, old), "Safe replacement failed");
            var exit = next.north(3);
            test.assertTrue(search.advance() && waiting.advance() && next.equals(search.result())
                    && next.equals(waiting.result()), "Concurrent arrivals did not follow the completed gate");
            var saved = landing.save(new CompoundTag(), level.registryAccess());
            var reload = GroveLanding.load(saved, level.registryAccess());
            test.assertTrue(next.equals(reload.anchor()) && exit.equals(reload.exit())
                    && level.getBlockState(exit).is(Pyrion.GROVE_SILL.get()) && GroveFrame.matches(level, exit),
                    "Replacement did not persist one complete gate");
            test.assertTrue(barrel != null && level.getBlockEntity(obstruction) == barrel,
                    "Recovery replaced a player building");
        } finally {
            search.release();
            waiting.release();
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void failedCandidatesAndLateSearchLeaveRouteIntact(GameTestHelper test) {
        var level = test.getLevel();
        var old = test.absolutePos(new BlockPos(15, 8, 15));
        var landing = legacy(level, old);
        var next = old.above(10);
        level.setBlockAndUpdate(next.below(), Blocks.STONE.defaultBlockState());
        test.assertTrue(!landing.establish(level, old) && GroveTravel.safe(level, next)
                && !landing.establishCandidate(level, next, old), "Missing foundation accepted");
        platform(level, next);
        level.setBlockAndUpdate(next.above(), Blocks.GLASS.defaultBlockState());
        test.assertTrue(!landing.establishCandidate(level, next, old) && level.isEmptyBlock(next.north(3))
                && old.equals(landing.anchor()) && landing.exit() == null, "Unsafe feet committed a gate");
        level.setBlockAndUpdate(next.above(), Blocks.AIR.defaultBlockState());
        test.assertTrue(!landing.establishCandidate(level, next, null)
                && !landing.establishCandidate(level, next, old.east()), "Unrelated search moved the anchor");
        platform(level, old);
        test.assertTrue(landing.establish(level, old) && !landing.establishCandidate(level, next, old)
                && old.equals(landing.anchor()) && old.north(3).equals(landing.exit())
                && level.isEmptyBlock(next.north(3)), "Late search duplicated the repaired gate");
        test.succeed();
    }
}

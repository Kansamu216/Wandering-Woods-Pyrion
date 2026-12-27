package dev.kansamu.pyrion.forge.encounter;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.Map;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeChallengeApproachGameTests {
    private static final String BATCH = "pyrion_challenge_approach";

    // Simulate buried columns without loading or changing any persistent arena chunks.
    private static Map<Integer, Block> column(GameTestHelper test, ChallengeSite site, int x, int z) {
        Map<Integer, Block> blocks = new HashMap<>();
        ChallengeApproach.place(site, x, z, 119, 63, blocks::put);
        var chunk = new ChunkPos(site.center.offset(x, 0, z));
        test.assertTrue(!blocks.isEmpty() && ChallengeTerrain.near(chunk, site),
                "Missing approach chunk for " + site + " at " + x + "," + z);
        return blocks;
    }

    private static int walk(GameTestHelper test, ChallengeSite site, int x, int z, int floor) {
        var blocks = column(test, site, x, z);
        for (int y = floor - 1; y <= floor + 1; y++) {
            Block ground = blocks.get(y);
            if (ground != null && ground != Blocks.AIR && ground != Blocks.WATER
                    && blocks.get(y + 1) == Blocks.AIR && blocks.get(y + 2) == Blocks.AIR
                    && blocks.get(y + 3) == Blocks.AIR) return y;
        }
        throw new AssertionError("Unwalkable step at " + site + " " + x + "," + floor + "," + z);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void approachCrownFromSeaLevel(GameTestHelper test) {
        var site = ChallengeSite.STAG;
        int y = 62;
        for (int x = 44; x > 0; x--) y = walk(test, site, x, 0, y);
        var crown = column(test, site, 0, 0);
        test.assertTrue(y == 81 && crown.get(82) == site.block() && crown.get(118) == Blocks.AIR,
                "Crown clearing is still buried or the seal is missing");
        for (int x = -1; x >= -44; x--) y = walk(test, site, x, 0, y);
        test.assertTrue(y == 100, "Missing upper bank exit");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void approachForgeWalkEveryTurn(GameTestHelper test) {
        var site = ChallengeSite.GOLEM;
        int y = 81;
        for (int z = 1; z <= 26; z++) y = walk(test, ChallengeSite.STAG, 0, z, y);
        y = walk(test, site, 0, 27, y);
        y = walk(test, site, 0, 28, y);
        for (int turn = 0; turn < 10; turn++) {
            for (int x = 1; x <= 4; x++) y = walk(test, site, x, 28, y);
            for (int z = 29; z <= 36; z++) y = walk(test, site, 4, z, y);
            for (int x = 3; x >= -4; x--) y = walk(test, site, x, 36, y);
            for (int z = 35; z >= 28; z--) y = walk(test, site, -4, z, y);
            for (int x = -3; x <= 0; x++) y = walk(test, site, x, 28, y);
        }
        for (int z = 27; z > 14; z--) y = walk(test, site, 0, z, y);
        test.assertTrue(y == -39 && column(test, site, 0, 14).get(-38) == site.block(),
                "Spiral did not reach the forge seal");
        test.succeed();
    }

    private static void dive(GameTestHelper test, ChallengeSite site) {
        var cache = column(test, site, 0, -8);
        test.assertTrue(cache.get(site.seal.getY()) == site.block(), "Missing " + site + " cache");
        for (int y = site.seal.getY() + 1; y < 119; y++) {
            test.assertTrue(cache.get(y) == (y < 63 ? Blocks.WATER : Blocks.AIR),
                    "Blocked dive at " + site + " Y=" + y);
        }
        test.assertTrue(column(test, site, 4, -8).get(62) == Blocks.SEA_LANTERN,
                "Missing surface waymark");
        int floor = 62;
        for (int i = 6; i <= site.radius + 4; i++) {
            int x = site == ChallengeSite.GUARD ? -i : 2;
            int z = site == ChallengeSite.GUARD ? (int)Math.round(i * .21) - 2 : -i;
            floor = walk(test, site, x, z, floor);
        }
        test.assertTrue(floor == 63 + site.radius - 2, "Broken bank steps");
        for (int z = -8; z <= 0; z++) {
            test.assertTrue(column(test, site, 0, z).get(site.center.getY()) == Blocks.WATER,
                    "Cache disconnected from swimming volume");
        }
        for (int i = 1; i <= site.radius + 4; i++) {
            int x = site == ChallengeSite.GUARD ? -i : 0;
            int z = site == ChallengeSite.GUARD ? (int)Math.round(i * .21) : -i;
            test.assertTrue(column(test, site, x, z).get(site.center.getY()) == Blocks.WATER,
                    "Sealed approach at " + site + " distance " + i);
            if (site == ChallengeSite.DUET)
                test.assertTrue(column(test, site, i, 0).get(46) == Blocks.WATER, "Sealed east arcade");
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void approachGuardFromWest(GameTestHelper test) {
        dive(test, ChallengeSite.GUARD);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void approachEelFromNorth(GameTestHelper test) {
        dive(test, ChallengeSite.EEL);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void approachDuetBothChannels(GameTestHelper test) {
        dive(test, ChallengeSite.DUET);
    }
}

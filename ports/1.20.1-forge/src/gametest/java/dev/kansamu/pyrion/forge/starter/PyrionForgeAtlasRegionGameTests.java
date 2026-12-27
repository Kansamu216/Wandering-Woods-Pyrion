package dev.kansamu.pyrion.forge.starter;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.Objects;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeAtlasRegionGameTests {
    private PyrionForgeAtlasRegionGameTests() {}

    @GameTest(template = "empty", batch = "pyrion_atlas_regions")
    public static void atlasLossaCentersAndSealsStayOffWoodland(GameTestHelper test) {
        ServerLevel woods = woods(test);
        // ChallengeSite centers and the actual cache offset, including negative quart rounding.
        trial(test, woods, new BlockPos(23, 26, 910), "lossa");
        trial(test, woods, new BlockPos(-38, -25, 998), "lossa_rift");
        trial(test, woods, new BlockPos(-81, 46, 899), "lossa");
        test.succeed();
    }

    private static void trial(GameTestHelper test, ServerLevel woods, BlockPos center, String biome) {
        for (BlockPos pos : new BlockPos[]{center, center.offset(0, -8, -8)}) {
            check(test, woods, pos.getX(), pos.getY(), pos.getZ(), biome, "lossa");
            ResourceLocation actual = woods.getBiome(pos).unwrapKey().orElseThrow().location();
            test.assertTrue("lossa".equals(SurvivalProgressionRuntime.regionForBiome(actual)),
                    "Unexpected trial biome at " + pos + " -> " + actual);
        }
    }

    @GameTest(template = "empty", batch = "pyrion_atlas_regions")
    public static void atlasFiveRegionsAndExclusiveEdges(GameTestHelper test) {
        ServerLevel woods = woods(test);
        check(test, woods, 0, 64, 0, "highwood", "woodland");
        check(test, woods, -500, 64, 0, "forest_edge", "woodland");
        check(test, woods, -2560, 64, -256, "elan", "elan");
        check(test, woods, -1000, 64, 1000, "sova", "sova");
        check(test, woods, 0, 64, 1000, "lossa", "lossa");
        check(test, woods, -1000, 64, 2000, "geothermal_canyon", "geothermal_canyon");
        check(test, woods, -2561, 64, -256, "outer_sea", null);
        check(test, woods, 0, 64, -257, "outer_sea", null);
        check(test, woods, 512, 64, 0, "outer_sea", null);
        check(test, woods, 0, 64, 2816, "outer_sea", null);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_atlas_regions")
    public static void atlasHabitatAndElevationProbes(GameTestHelper test) {
        ServerLevel woods = woods(test);
        check(test, woods, -1200, 127, 0, "elan", "elan");
        check(test, woods, -1200, 128, 0, "elan_heights", "elan");
        check(test, woods, -1004, 64, 1100, "sova_glacier", "sova");
        check(test, woods, -32, 31, 900, "lossa_rift", "lossa");
        check(test, woods, -32, 32, 900, "lossa", "lossa");
        check(test, woods, -212, 64, 36, "fig_bank", "woodland");
        check(test, woods, 228, 64, -40, "plum_glade", "woodland");
        check(test, woods, -220, 64, 352, "ridgewood", "woodland");
        check(test, woods, 0, 64, 640, "flooded_valley", "woodland");
        check(test, woods, -32, 64, 180, "forest_bank", "woodland");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_atlas_regions")
    public static void atlasOptionalHabitatsAndForeignKeys(GameTestHelper test) {
        for (String path : new String[]{"banyan_grove", "firefly_wood", "glowroot_grotto",
                "hanging_forest", "underriver"}) {
            test.assertTrue("woodland".equals(SurvivalProgressionRuntime.regionForBiome(id(path))), path);
        }
        test.assertTrue("geothermal_canyon".equals(SurvivalProgressionRuntime.regionForBiome(id("sinter_springs"))),
                "Springs must count toward the canyon");
        test.assertTrue(SurvivalProgressionRuntime.regionForBiome(new ResourceLocation("other", "lossa")) == null,
                "A foreign biome must not award Lossa");
        test.succeed();
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(PyrionIds.MOD_ID, path);
    }

    private static ServerLevel woods(GameTestHelper test) {
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, id("wandering_woods"));
        ServerLevel woods = test.getLevel().getServer().getLevel(key);
        test.assertTrue(woods != null, "Missing wandering_woods");
        return woods;
    }

    private static void check(GameTestHelper test, ServerLevel woods, int x, int y, int z,
                              String biome, String region) {
        var chunks = woods.getChunkSource();
        var source = chunks.getGenerator().getBiomeSource();
        ResourceLocation actual = source.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y),
                QuartPos.fromBlock(z), chunks.randomState().sampler()).unwrapKey().orElseThrow().location();
        test.assertTrue(actual.equals(id(biome)), x + "," + y + "," + z + " expected " + biome + " got " + actual);
        test.assertTrue(Objects.equals(region, SurvivalProgressionRuntime.regionForBiome(actual)),
                "Unexpected progress region for " + actual);
    }
}

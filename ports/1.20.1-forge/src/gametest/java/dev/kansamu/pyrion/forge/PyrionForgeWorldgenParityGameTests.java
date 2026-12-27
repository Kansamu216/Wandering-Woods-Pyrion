package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Set;

/** Runtime parity checks for the Forge 1.20.1 world-generation slice. */
@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeWorldgenParityGameTests {
    private static final ResourceLocation WANDERING_WOODS =
            new ResourceLocation(PyrionIds.MOD_ID, "wandering_woods");
    private static final ResourceLocation WOODLAND_SETTINGS =
            new ResourceLocation(PyrionIds.MOD_ID, "woodland");
    private static final ResourceLocation FOREST_WAYSTONE =
            new ResourceLocation(PyrionIds.MOD_ID, "forest_waystone");
    private static final String[] ACTIVE_BIOMES = {
            "highwood", "forest_edge", "forest_bank", "fig_bank", "plum_glade",
            "flooded_valley", "ridgewood", "elan", "sova", "lossa", "outer_sea",
            "elan_heights", "sova_glacier", "lossa_rift", "geothermal_canyon"
    };
    private static final String[] ACTIVE_PLACED_FEATURES = {
            "highwood_bannerfig", "highwood_honeyplum", "veyran_coal", "veyran_copper",
            "veyran_iron", "veyran_pyrion", "veyran_rich_pyrion", "fig_bank_honeyplum",
            "plum_glade_honeyplum", "elan_native_horizon", "elan_heights_native_horizon",
            "sova_native_horizon", "sova_glacier_native_horizon",
            "lossa_native_horizon", "lossa_rift_native_horizon",
            "geothermal_canyon_native_horizon"
    };

    private PyrionForgeWorldgenParityGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_worldgen")
    public static void forgeWorldgenRegistriesAreLoaded(GameTestHelper test) {
        ServerLevel woods = wanderingWoods(test);
        var access = test.getLevel().getServer().registryAccess();
        var biomes = access.registryOrThrow(Registries.BIOME);
        var settings = access.registryOrThrow(Registries.NOISE_SETTINGS);
        var configured = access.registryOrThrow(Registries.CONFIGURED_FEATURE);
        var placed = access.registryOrThrow(Registries.PLACED_FEATURE);
        var structures = access.registryOrThrow(Registries.STRUCTURE);
        var structureSets = access.registryOrThrow(Registries.STRUCTURE_SET);

        test.assertTrue(woods != null, "pyrion:wandering_woods server level was not created");
        test.assertTrue(settings.containsKey(WOODLAND_SETTINGS),
                "pyrion:woodland noise settings were not loaded");
        for (String biomeId : ACTIVE_BIOMES) {
            test.assertTrue(biomes.containsKey(new ResourceLocation(PyrionIds.MOD_ID, biomeId)),
                    "pyrion:" + biomeId + " biome was not loaded");
        }
        for (String featureId : new String[]{"bannerfig_tree", "honeyplum_tree", "pyrion_ore", "rich_pyrion_ore"}) {
            test.assertTrue(configured.containsKey(new ResourceLocation(PyrionIds.MOD_ID, featureId)),
                    "pyrion:" + featureId + " configured feature was not loaded");
        }
        for (String featureId : ACTIVE_PLACED_FEATURES) {
            test.assertTrue(placed.containsKey(new ResourceLocation(PyrionIds.MOD_ID, featureId)),
                    "pyrion:" + featureId + " placed feature was not loaded");
        }
        test.assertTrue(structures.containsKey(FOREST_WAYSTONE),
                "pyrion:forest_waystone structure was not loaded");
        test.assertTrue(structureSets.containsKey(FOREST_WAYSTONE),
                "pyrion:forest_waystone structure set was not loaded");
        test.assertTrue(structures.containsKey(new ResourceLocation(PyrionIds.MOD_ID, "woodland_waypoint")),
                "pyrion:woodland_waypoint structure was not loaded");
        test.assertTrue(structureSets.containsKey(new ResourceLocation(PyrionIds.MOD_ID, "woodland_waypoint")),
                "pyrion:woodland_waypoint structure set was not loaded");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_worldgen")
    public static void regionalBiomeTransitionsAreReachable(GameTestHelper test) {
        ServerLevel woods = wanderingWoods(test);
        Set<ResourceLocation> sampled = new HashSet<>();
        for (int x = -3_200; x <= 3_200 && sampled.size() < ACTIVE_BIOMES.length; x += 64) {
            for (int z = -3_200; z <= 3_200 && sampled.size() < ACTIVE_BIOMES.length; z += 64) {
                woods.getBiome(new BlockPos(x, 64, z)).unwrapKey()
                        .map(ResourceKey::location)
                        .ifPresent(sampled::add);
            }
        }
        for (String biomeId : ACTIVE_BIOMES) {
            test.assertTrue(sampled.contains(new ResourceLocation(PyrionIds.MOD_ID, biomeId)),
                    "regional sample did not reach pyrion:" + biomeId + ", sampled=" + sampled);
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_worldgen")
    public static void outerRegionsGeneratePlayableSurface(GameTestHelper test) {
        ServerLevel woods = wanderingWoods(test);
        int[][] probes = {{-2_000, 0}, {0, -2_000}, {2_000, 0}, {0, 2_000}};
        for (int[] probe : probes) {
            int x = probe[0];
            int z = probe[1];
            woods.getChunkAt(new BlockPos(x, 64, z));
            int surfaceY = woods.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            BlockPos surface = new BlockPos(x, surfaceY - 1, z);
            test.assertTrue(surfaceY > woods.getMinBuildHeight() && surfaceY <= woods.getMaxBuildHeight(),
                    "outer region surface height is outside build bounds at " + x + "," + z + ": " + surfaceY);
            test.assertTrue(woods.getBlockState(surface).getBlock() != Blocks.AIR,
                    "outer region surface resolved to air at " + x + "," + z);
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_worldgen")
    public static void originHasPlayableSurfaceLayer(GameTestHelper test) {
        ServerLevel woods = wanderingWoods(test);
        woods.getChunkAt(new BlockPos(0, 64, 0));
        int surfaceY = woods.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0);
        BlockPos surface = new BlockPos(0, surfaceY - 1, 0);
        test.assertTrue(surfaceY >= 48 && surfaceY <= 192,
                "origin surface height is outside the playable band: " + surfaceY);
        test.assertTrue(woods.getBlockState(surface).getBlock() != Blocks.AIR,
                "origin surface resolved to air");
        test.assertTrue(woods.getBlockState(new BlockPos(0, 64, 0)).getBlock() != Blocks.BEDROCK,
                "origin playable layer is bedrock");
        test.succeed();
    }

    private static ServerLevel wanderingWoods(GameTestHelper test) {
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, WANDERING_WOODS);
        ServerLevel level = test.getLevel().getServer().getLevel(key);
        test.assertTrue(level != null, "pyrion:wandering_woods was not available");
        return level;
    }
}

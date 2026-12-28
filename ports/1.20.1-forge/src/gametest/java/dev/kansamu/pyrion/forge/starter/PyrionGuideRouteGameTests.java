package dev.kansamu.pyrion.forge.starter;

import dev.kansamu.pyrion.common.world.RegionMap;
import dev.kansamu.pyrion.forge.guide.WorkshopGuideItem.Page;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionGuideRouteGameTests {
    @GameTest(template = "empty", batch = "pyrion_guide_route")
    public static void journalTargetsMatchAtlasBiomeAndProgress(GameTestHelper test) {
        var woods = test.getLevel().getServer().getLevel(ResourceKey.create(Registries.DIMENSION,
                new ResourceLocation(PyrionIds.MOD_ID, "wandering_woods")));
        test.assertTrue(woods != null, "Missing woods");
        var chunks = woods.getChunkSource();
        var source = chunks.getGenerator().getBiomeSource();
        record Target(RegionMap.Region area, String biome, String progress) {}
        var expected = Map.of(
                Page.WOODLAND, new Target(RegionMap.Region.VEYRA, "highwood", "woodland"),
                Page.ELAN, new Target(RegionMap.Region.ELAN, "elan", "elan"),
                Page.SOVA, new Target(RegionMap.Region.SOVA, "sova_glacier", "sova"),
                Page.CANYON, new Target(RegionMap.Region.CANYON, "geothermal_canyon", "geothermal_canyon"),
                Page.LOSSA, new Target(RegionMap.Region.LOSSA, "lossa", "lossa"));
        expected.forEach((page, target) -> {
            var pos = page.waypoint;
            test.assertTrue(pos != null && RegionMap.at(pos.getX(), pos.getZ()) == target.area(),
                    "Wrong journal marker for " + page);
            var biome = source.getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()),
                    QuartPos.fromBlock(pos.getZ()), chunks.randomState().sampler()).unwrapKey().orElseThrow().location();
            test.assertTrue(biome.equals(new ResourceLocation(PyrionIds.MOD_ID, target.biome()))
                    && target.progress().equals(SurvivalProgressionRuntime.regionForBiome(biome)),
                    "Wrong biome or discovery for " + page + " at " + pos + " -> " + biome);
            for (boolean chinese : List.of(true, false)) {
                var text = page.body(chinese).getString();
                test.assertTrue(text.contains("X " + pos.getX()) && text.contains("Z " + pos.getZ()),
                        "Directions disagree with marker for " + page + " -> " + text);
            }
        });
        test.succeed();
    }
}

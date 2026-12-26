package dev.kansamu.pyrion.verification;

import com.google.gson.JsonParser;
import dev.kansamu.pyrion.recipes.domain.ResearchRecipeSpec;
import dev.kansamu.pyrion.recipes.forge1201.ForgeResearchRecipe;
import dev.kansamu.pyrion.recipes.forge1201.ForgeResearchRecipeSerializer;
import dev.kansamu.pyrion.recipes.forge1201.PyrionForgeRecipeRegistries;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.VanillaIngredientSerializer;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;

/** Offline checks for the integrated Forge ResearchRecipe path. */
public final class ResearchRecipeVerification {
    private static final ResourceLocation RESEARCH_ID =
            ResourceLocation.fromNamespaceAndPath("pyrion", "research_probe");

    public static void main(String[] args) {
        verifyResearchDomainValidation();
        verifyResearchJsonAndNetworkRoundTrip();
        verifyResearchRegistryDefinitions();
        System.out.println("recipe.research_json=true");
        System.out.println("recipe.research_network=true");
        System.out.println("recipe.research_registries=true");
        System.out.println("Pyrion 1.20.1 integrated ResearchRecipe verification passed");
    }

    private static void verifyResearchDomainValidation() {
        ResearchRecipeSpec spec = new ResearchRecipeSpec(
                "pyrion:field_sample",
                "windeye",
                "observation",
                java.util.List.of(
                        new dev.kansamu.pyrion.recipes.domain.ResearchCellSpec(
                                0, 0, ingredient("minecraft:oak_sapling"), false, 0),
                        new dev.kansamu.pyrion.recipes.domain.ResearchCellSpec(
                                1, 0, ingredient("minecraft:stick"), false, 0)),
                java.util.List.of(
                        new dev.kansamu.pyrion.recipes.domain.ResearchBeatSpec(0, 0, "rest", 1),
                        new dev.kansamu.pyrion.recipes.domain.ResearchBeatSpec(2, 1, "wave", 3)),
                java.util.Optional.empty());
        require(spec.cells().size() == 2, "ResearchRecipeSpec cell validation changed");
        require(spec.beats().size() == 2, "ResearchRecipeSpec beat validation changed");

        boolean rejected = false;
        try {
            new ResearchRecipeSpec(
                    "pyrion:invalid",
                    "windeye",
                    "observation",
                    java.util.List.of(
                            new dev.kansamu.pyrion.recipes.domain.ResearchCellSpec(
                                    0, 0, ingredient("minecraft:oak_sapling"), false, 0),
                            new dev.kansamu.pyrion.recipes.domain.ResearchCellSpec(
                                    0, 0, ingredient("minecraft:stick"), false, 0)),
                    java.util.List.of(
                            new dev.kansamu.pyrion.recipes.domain.ResearchBeatSpec(0, 0, "rest", 1)),
                    java.util.Optional.empty());
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        require(rejected, "duplicate ResearchRecipe cells must be rejected");
    }

    private static void verifyResearchJsonAndNetworkRoundTrip() {
        bootstrapVanillaRegistries();
        if (CraftingHelper.getID(VanillaIngredientSerializer.INSTANCE) == null) {
            CraftingHelper.register(
                    ResourceLocation.fromNamespaceAndPath("minecraft", "item"),
                    VanillaIngredientSerializer.INSTANCE);
        }

        ForgeResearchRecipeSerializer serializer = new ForgeResearchRecipeSerializer();
        ForgeResearchRecipe parsed = serializer.fromJson(RESEARCH_ID, readResearchJson());
        require(parsed.spec().study().equals("resonance"), "Research JSON lost the study");
        require(parsed.spec().finding().equals("control"), "Research JSON lost the finding");
        require(parsed.spec().cells().size() == 2, "Research JSON lost cells");
        require(parsed.spec().cells().get(1).consume(), "Research JSON lost consume");
        require(parsed.spec().beats().size() == 2, "Research JSON lost beats");
        require(parsed.spec().result().isPresent(), "Research JSON lost result");

        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            serializer.toNetwork(buffer, parsed);
            ForgeResearchRecipe decoded = serializer.fromNetwork(RESEARCH_ID, buffer);
            require(decoded.spec().equals(parsed.spec()),
                    "Research network round-trip changed the validated spec");
        } finally {
            buffer.release();
        }
    }

    private static com.google.gson.JsonObject readResearchJson() {
        try (InputStream stream = ResearchRecipeVerification.class.getResourceAsStream(
                "/data/pyrion/recipes/research_probe.json")) {
            if (stream == null) {
                throw new AssertionError("integrated ResearchRecipe JSON resource is missing");
            }
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (IOException exception) {
            throw new AssertionError("could not read integrated ResearchRecipe JSON", exception);
        }
    }

    private static void bootstrapVanillaRegistries() {
        try {
            SharedConstants.tryDetectVersion();
            Class<?> bootstrapClass = Class.forName("net.minecraft.server.Bootstrap");
            Field bootstrapped = bootstrapClass.getDeclaredField("isBootstrapped");
            bootstrapped.setAccessible(true);
            bootstrapped.setBoolean(null, true);
            BuiltInRegistries.bootStrap();
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(
                    "could not prepare vanilla registries for the ResearchRecipe probe", exception);
        }
    }

    private static void verifyResearchRegistryDefinitions() {
        PyrionForgeRecipeRegistries.verifyDefinitions();
        require(PyrionForgeRecipeRegistries.RESEARCH_TYPE.getId().equals(
                        ResourceLocation.fromNamespaceAndPath("pyrion", "research")),
                "Research RecipeType id is not pyrion:research");
        require(PyrionForgeRecipeRegistries.RESEARCH_SERIALIZER.getId().equals(
                        ResourceLocation.fromNamespaceAndPath("pyrion", "research")),
                "Research RecipeSerializer id is not pyrion:research");
    }

    private static dev.kansamu.pyrion.recipes.domain.IngredientSpec ingredient(String itemId) {
        return new dev.kansamu.pyrion.recipes.domain.IngredientSpec(java.util.Set.of(itemId));
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private ResearchRecipeVerification() {
    }
}

package dev.kansamu.pyrion.recipes.forge1201;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** Forge 1.20.1 recipe registrations shared by the main mod bootstrap. */
public final class PyrionForgeRecipeRegistries {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, PyrionIds.MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, PyrionIds.MOD_ID);

    public static final RegistryObject<RecipeType<ForgeResearchRecipe>> RESEARCH_TYPE =
            RECIPE_TYPES.register("research", () -> new RecipeType<ForgeResearchRecipe>() {
                @Override
                public String toString() {
                    return PyrionIds.MOD_ID + ":research";
                }
            });
    public static final RegistryObject<RecipeSerializer<ForgeResearchRecipe>> RESEARCH_SERIALIZER =
            RECIPE_SERIALIZERS.register("research", ForgeResearchRecipeSerializer::new);

    public static final RegistryObject<RecipeType<ForgeForgingRecipe>> FORGING_TYPE =
            RECIPE_TYPES.register("forging", () -> new RecipeType<ForgeForgingRecipe>() {
                @Override
                public String toString() {
                    return PyrionIds.MOD_ID + ":forging";
                }
            });
    public static final RegistryObject<RecipeSerializer<ForgeForgingRecipe>> FORGING_SERIALIZER =
            RECIPE_SERIALIZERS.register("forging", ForgeForgingRecipeSerializer::new);

    public static void verifyDefinitions() {
        requireId(RESEARCH_TYPE, PyrionIds.MOD_ID + ":research");
        requireId(RESEARCH_SERIALIZER, PyrionIds.MOD_ID + ":research");
        requireId(FORGING_TYPE, PyrionIds.MOD_ID + ":forging");
        requireId(FORGING_SERIALIZER, PyrionIds.MOD_ID + ":forging");
    }

    private static void requireId(RegistryObject<?> object, String expected) {
        ResourceLocation actual = object.getId();
        if (!ResourceLocation.parse(expected).equals(actual)) {
            throw new IllegalStateException(
                    "unexpected Pyrion recipe registry id " + actual + ", expected " + expected);
        }
    }

    private PyrionForgeRecipeRegistries() {
    }
}

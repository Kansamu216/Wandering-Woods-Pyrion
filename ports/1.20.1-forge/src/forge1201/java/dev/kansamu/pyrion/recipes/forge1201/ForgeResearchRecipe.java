package dev.kansamu.pyrion.recipes.forge1201;

import dev.kansamu.pyrion.recipes.domain.ResearchRecipeSpec;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/** Minimal Forge 1.20.1 Recipe<Container> bridge for the shared research model. */
public final class ForgeResearchRecipe implements Recipe<Container> {
    private final ResourceLocation id;
    private final ResearchRecipeSpec spec;
    private final NonNullList<Ingredient> ingredients;
    private final ItemStack result;

    public ForgeResearchRecipe(
            ResourceLocation id,
            String study,
            String finding,
            List<Integer> forwards,
            List<Integer> rights,
            List<Ingredient> ingredients,
            List<Boolean> consumes,
            List<Integer> pyrionCosts,
            List<Integer> beatTicks,
            List<Integer> beatCells,
            List<String> beatMotions,
            List<Integer> beatDurations,
            Optional<ItemStack> result) {
        if (id == null) {
            throw new IllegalArgumentException("research recipe id must not be null");
        }
        if (forwards.size() != rights.size()
                || forwards.size() != ingredients.size()
                || forwards.size() != consumes.size()
                || forwards.size() != pyrionCosts.size()) {
            throw new IllegalArgumentException("research cell field sizes differ");
        }
        if (beatTicks.size() != beatCells.size()
                || beatTicks.size() != beatMotions.size()
                || beatTicks.size() != beatDurations.size()) {
            throw new IllegalArgumentException("research beat field sizes differ");
        }

        this.id = id;
        this.ingredients = NonNullList.create();
        List<dev.kansamu.pyrion.recipes.domain.ResearchCellSpec> cells =
                new java.util.ArrayList<>(ingredients.size());
        for (int index = 0; index < ingredients.size(); index++) {
            Ingredient ingredient = ingredients.get(index);
            this.ingredients.add(ingredient);
            cells.add(new dev.kansamu.pyrion.recipes.domain.ResearchCellSpec(
                    forwards.get(index),
                    rights.get(index),
                    ForgeIngredientAdapter.toDomain(ingredient),
                    consumes.get(index),
                    pyrionCosts.get(index)));
        }

        List<dev.kansamu.pyrion.recipes.domain.ResearchBeatSpec> beats =
                new java.util.ArrayList<>(beatTicks.size());
        for (int index = 0; index < beatTicks.size(); index++) {
            beats.add(new dev.kansamu.pyrion.recipes.domain.ResearchBeatSpec(
                    beatTicks.get(index),
                    beatCells.get(index),
                    beatMotions.get(index),
                    beatDurations.get(index)));
        }

        this.result = result.map(ItemStack::copy).orElse(ItemStack.EMPTY);
        this.spec = new ResearchRecipeSpec(
                id.toString(), study, finding, cells, beats,
                this.result.isEmpty()
                        ? Optional.empty()
                        : Optional.of(new dev.kansamu.pyrion.recipes.domain.ItemStackSpec(
                                net.minecraft.core.registries.BuiltInRegistries.ITEM
                                        .getKey(this.result.getItem()).toString(),
                                this.result.getCount())));
    }

    public ResearchRecipeSpec spec() {
        return spec;
    }

    @Override
    public boolean matches(Container input, Level level) {
        return spec.matches(ForgeRecipeContainerAdapter.toDomain(input));
    }

    @Override
    public ItemStack assemble(Container input, RegistryAccess registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return result.copy();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return ingredients;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return PyrionForgeRecipeRegistries.RESEARCH_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return PyrionForgeRecipeRegistries.RESEARCH_TYPE.get();
    }
}

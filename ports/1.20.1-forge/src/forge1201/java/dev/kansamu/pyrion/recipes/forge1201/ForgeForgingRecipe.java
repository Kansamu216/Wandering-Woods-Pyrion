package dev.kansamu.pyrion.recipes.forge1201;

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

/** Data-driven forging plan used by the Forge 1.20.1 port. */
public final class ForgeForgingRecipe implements Recipe<Container> {
    public record Material(Ingredient ingredient, int count) {
        public Material {
            if (ingredient == null || ingredient.isEmpty()) {
                throw new IllegalArgumentException("forging ingredient must not be empty");
            }
            if (count < 1 || count > 99) {
                throw new IllegalArgumentException("forging ingredient count out of range: " + count);
            }
        }
    }

    private final ResourceLocation id;
    private final List<Material> inputs;
    private final int pyrionCost;
    private final int ticks;
    private final ItemStack result;
    private final String operation;
    private final boolean upgrade;

    public ForgeForgingRecipe(
            ResourceLocation id,
            List<Material> inputs,
            int pyrionCost,
            int ticks,
            ItemStack result,
            String operation,
            boolean upgrade) {
        if (inputs.isEmpty() || inputs.size() > 4) {
            throw new IllegalArgumentException("forging recipe input count must be between 1 and 4");
        }
        this.id = id;
        this.inputs = List.copyOf(inputs);
        this.pyrionCost = pyrionCost;
        this.ticks = ticks;
        this.result = result.copy();
        this.operation = operation;
        this.upgrade = upgrade;
    }

    public List<Material> inputs() { return inputs; }
    public int pyrionCost() { return pyrionCost; }
    public int ticks() { return ticks; }
    public String operation() { return operation; }
    public boolean upgrade() { return upgrade; }

    @Override
    public boolean matches(Container container, Level level) {
        if (container.getContainerSize() < inputs.size()) return false;
        for (int i = 0; i < inputs.size(); i++) {
            ItemStack stack = container.getItem(i);
            Material material = inputs.get(i);
            if (stack.isEmpty() || stack.getCount() < material.count() || !material.ingredient().test(stack)) {
                return false;
            }
        }
        for (int i = inputs.size(); i < container.getContainerSize(); i++) {
            if (!container.getItem(i).isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess registryAccess) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) { return false; }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) { return result.copy(); }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> values = NonNullList.create();
        for (Material input : inputs) values.add(input.ingredient());
        return values;
    }

    @Override
    public boolean isSpecial() { return true; }

    @Override
    public ResourceLocation getId() { return id; }

    @Override
    public RecipeSerializer<?> getSerializer() { return PyrionForgeRecipeRegistries.FORGING_SERIALIZER.get(); }

    @Override
    public RecipeType<?> getType() { return PyrionForgeRecipeRegistries.FORGING_TYPE.get(); }
}

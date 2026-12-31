package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredRegister;

final class CulinarySeasoning extends CustomRecipe {
    static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, Pyrion.ID);
    private static final Supplier<RecipeSerializer<CulinarySeasoning>> SERIALIZER = SERIALIZERS.register(
            "culinary_seasoning", () -> new SimpleCraftingRecipeSerializer<>(CulinarySeasoning::new));

    private static final String SEASONING = "pyrion_seasoning";

    record Dish(String key, String region) {
        ResourceLocation recipeId() {
            return Pyrion.id("kaleidoscope_cookery/regional_" + key);
        }
    }

    // Append only. CreateKitchen saves the next index and the active dish's region.
    static final List<Dish> DISHES = List.of(
            new Dish("grove", "grove"), new Dish("lossa", "lossa"), new Dish("elan", "elan"),
            new Dish("sova", "sova"), new Dish("canyon", "canyon"), new Dish("elan_congee", "elan"));
    private static final Set<String> REGIONS = DISHES.stream().map(Dish::region).collect(Collectors.toUnmodifiableSet());
    private static final Map<Alchemy.Essence, FoodProperties.PossibleEffect> EFFECTS = Map.of(
            Infusion.ECHO.essence(), effect(MobEffects.DIG_SPEED, 15),
            Infusion.TIDE.essence(), effect(MobEffects.DOLPHINS_GRACE, 10),
            Infusion.DRIFT.essence(), effect(MobEffects.SLOW_FALLING, 10),
            Infusion.RIME.essence(), effect(MobEffects.REGENERATION, 4),
            Infusion.CINDER.essence(), effect(MobEffects.FIRE_RESISTANCE, 10));

    static Set<Alchemy.Essence> samples() {
        return EFFECTS.keySet();
    }

    private static FoodProperties.PossibleEffect effect(Holder<MobEffect> type, int seconds) {
        return new FoodProperties.PossibleEffect(() -> new MobEffectInstance(type, seconds * 20), 1F);
    }

    private CulinarySeasoning(CraftingBookCategory category) {
        super(category);
    }

    private record Pair(ItemStack dish, Alchemy.Essence sample) {}

    private static Pair ingredients(CraftingInput input) {
        if (input.ingredientCount() != 2) return null;
        ItemStack dish = ItemStack.EMPTY;
        Alchemy.Essence sample = null;
        for (var stack : input.items()) {
            if (stack.isEmpty()) continue;
            var essence = Alchemy.Essence.of(stack);
            if (essence != null && EFFECTS.containsKey(essence)) {
                sample = essence;
                continue;
            }
            var data = stack.get(DataComponents.CUSTOM_DATA);
            if (data == null || data.contains(SEASONING) || !stack.has(DataComponents.FOOD)
                    || !REGIONS.contains(data.copyTag().getString("pyrion_region"))
                    || !BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("kaleidoscope_cookery")) {
                return null;
            }
            dish = stack;
        }
        return dish.isEmpty() || sample == null ? null : new Pair(dish, sample);
    }

    @Override public boolean matches(CraftingInput input, Level level) {
        return ingredients(input) != null;
    }

    @Override public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        var pair = ingredients(input);
        if (pair == null) return ItemStack.EMPTY;
        var result = pair.dish().copyWithCount(1);
        var food = result.get(DataComponents.FOOD);
        var effects = new ArrayList<>(food.effects());
        effects.add(EFFECTS.get(pair.sample()));
        result.set(DataComponents.FOOD, new FoodProperties(food.nutrition(), food.saturation(),
                food.canAlwaysEat(), food.eatSeconds(), food.usingConvertsTo(), List.copyOf(effects)));
        CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> tag.putString(SEASONING, pair.sample().key()));
        return result;
    }

    @Override public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override public RecipeSerializer<?> getSerializer() {
        return SERIALIZER.get();
    }
}

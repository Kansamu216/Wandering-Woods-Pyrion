package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CookeryGameTest {
    private static final String COOKERY = "kaleidoscope_cookery";
    private static final String STEW = "honey_cap_chicken_stew";
    private static final String TEA = "grove_flower_tea";
    private static final String CAKE = "glowfruit_rice_cake";

    private static ResourceLocation cookery(String path) {
        return ResourceLocation.fromNamespaceAndPath(COOKERY, path);
    }

    @GameTest(template = "kiln_test")
    public static void optionalForestCooking(GameTestHelper test) throws ReflectiveOperationException {
        if (available(test, STEW, "stockpot", "chicken_and_mushroom_stew")) stew(test);
        if (available(test, TEA, "teapot", "flower_tea")) {
            tea(test, 1, ForestFlora.PEACH_BELL);
            tea(test, 2, ForestFlora.CREAM_STAR);
        }
        if (available(test, CAKE, "pot", "sticky_rice_cake", "cooked_rice")) cake(test);
        test.succeed();
    }

    private static boolean available(GameTestHelper test, String recipe, String kitchen, String dish, String... inputs) {
        var holder = test.getLevel().getRecipeManager().byKey(Pyrion.id(COOKERY + "/" + recipe));
        var items = BuiltInRegistries.ITEM;
        boolean enabled = ModList.get().isLoaded(COOKERY) && items.containsKey(cookery(kitchen))
                && items.containsKey(cookery(dish));
        for (String input : inputs) enabled &= items.containsKey(cookery(input));
        test.assertTrue(holder.isPresent() == enabled, "Unexpected availability for " + recipe);
        if (!enabled) return false;
        var result = holder.orElseThrow().value().getResultItem(test.getLevel().registryAccess());
        test.assertTrue(result.is(items.get(cookery(dish))) && result.getCount() == 1, "Wrong output for " + recipe);
        return true;
    }

    // Use the optional mod's public kitchen methods without linking its classes on a standalone server.
    private static BlockEntity kitchen(GameTestHelper test, String name, int x, int z) {
        var pos = test.absolutePos(new BlockPos(x, 2, z));
        var level = test.getLevel();
        level.setBlockAndUpdate(pos.below(), Blocks.FURNACE.defaultBlockState()
                .setValue(BlockStateProperties.LIT, true));
        level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.getOptional(cookery(name)).orElseThrow().defaultBlockState());
        var kitchen = level.getBlockEntity(pos);
        test.assertTrue(kitchen != null, "Missing kitchen " + name);
        return kitchen;
    }

    private static void add(GameTestHelper test, BlockEntity kitchen, ItemStack... ingredients)
            throws ReflectiveOperationException {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var insert = kitchen.getClass().getMethod("addIngredient", Level.class, LivingEntity.class, ItemStack.class);
        for (var stack : ingredients) {
            var item = stack.getItem();
            test.assertTrue((boolean) insert.invoke(kitchen, test.getLevel(), player, stack) && stack.isEmpty(),
                    kitchen.getType() + " rejected or failed to consume " + item);
        }
    }

    // Check every fixed match, since a successful first match can hide a second recipe after reload.
    @SuppressWarnings("unchecked")
    private static ItemStack assemble(GameTestHelper test, ResourceLocation id, RecipeInput input) {
        var level = test.getLevel();
        var manager = level.getRecipeManager();
        var type = (RecipeType<Recipe<RecipeInput>>) manager.byKey(id).orElseThrow().value().getType();
        var matches = manager.getRecipesFor(type, input, level);
        test.assertTrue(matches.size() == 1 && matches.getFirst().id().equals(id),
                "Expected only " + id + ", found " + matches.stream().map(h -> h.id().toString()).toList());
        return matches.getFirst().value().assemble(input, level.registryAccess());
    }

    private static void stew(GameTestHelper test) throws ReflectiveOperationException {
        var pot = kitchen(test, "stockpot", 1, 2);
        var type = pot.getClass();
        var bucket = type.getMethod("addSoupBaseByDispenser", Level.class, ItemStack.class)
                .invoke(pot, test.getLevel(), new ItemStack(Items.WATER_BUCKET));
        test.assertTrue(bucket instanceof ItemStack stack && stack.is(Items.BUCKET), "Stockpot rejected water");
        var cap = ForestFlora.HONEY_CAP.block.get();
        add(test, pot, new ItemStack(Items.CHICKEN), new ItemStack(cap), new ItemStack(cap),
                new ItemStack(Items.CHICKEN), new ItemStack(cap));
        var input = (RecipeInput) type.getMethod("getInput").invoke(pot);
        var expected = assemble(test, Pyrion.id(COOKERY + "/" + STEW), input);
        var original = new ArrayList<ItemStack>();
        for (int i = 0; i < input.size(); i++) {
            var item = input.getItem(i);
            original.add(item.is(cap.asItem()) ? new ItemStack(Items.BROWN_MUSHROOM) : item.copy());
        }
        var control = input.getClass().getConstructor(List.class, ResourceLocation.class)
                .newInstance(original, ResourceLocation.withDefaultNamespace("water"));
        assemble(test, cookery("stockpot/chicken_and_mushroom_stew"), control);
        type.getMethod("setRecipe", Level.class).invoke(pot, test.getLevel());
        var actual = (ItemStack) type.getMethod("getResult").invoke(pot);
        test.assertTrue(ItemStack.matches(expected, actual) && named(actual), "Stockpot lost the honey cap name");
    }

    private static void tea(GameTestHelper test, int x, ForestFlora flower) throws ReflectiveOperationException {
        var pot = kitchen(test, "teapot", x, 1);
        var type = pot.getClass();
        test.assertTrue((boolean) type.getMethod("receiveDripstoneFluid", Fluid.class).invoke(pot, Fluids.WATER),
                "Teapot rejected water");
        add(test, pot, new ItemStack(flower.block.get()));
        var constructor = Class.forName("com.github.ysbbbbbb.kaleidoscopecookery.crafting.container.TeapotInput")
                .getConstructor(ItemStack.class, ResourceLocation.class);
        var water = type.getMethod("getTeaFluidId").invoke(pot);
        var input = (RecipeInput) constructor.newInstance(type.getMethod("getInput").invoke(pot), water);
        var tea = assemble(test, Pyrion.id(COOKERY + "/" + TEA), input);
        test.assertTrue(tea.is(BuiltInRegistries.ITEM.get(cookery("flower_tea"))) && tea.getCount() == 12,
                "Expected a full teapot for " + flower);
        var original = (RecipeInput) constructor.newInstance(new ItemStack(Items.LILAC), water);
        assemble(test, cookery("teapot/flower_tea"), original);
    }

    private static boolean named(ItemStack stack) {
        return !stack.getHoverName().equals(stack.getItem().getDefaultInstance().getHoverName());
    }

    private static void cake(GameTestHelper test) throws ReflectiveOperationException {
        var level = test.getLevel();
        var pot = kitchen(test, "pot", 2, 2);
        var type = pot.getClass();
        test.assertTrue((boolean) type.getMethod("insertOilByAutomation", Level.class).invoke(pot, level),
                "Pot rejected oil");
        add(test, pot, new ItemStack(Pyrion.GLOWFRUIT.get()), new ItemStack(BuiltInRegistries.ITEM.get(cookery("cooked_rice"))));
        var input = (RecipeInput) type.getMethod("getContainer").invoke(pot);
        var expected = assemble(test, Pyrion.id(COOKERY + "/" + CAKE), input);
        var rice = new ArrayList<ItemStack>();
        for (int i = 0; i < input.size(); i++) {
            rice.add(input.getItem(i).isEmpty() ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(cookery("cooked_rice"))));
        }
        var control = input.getClass().getConstructor(List.class).newInstance(rice);
        var plain = assemble(test, cookery("pot/cooked_rice_to_sticky_rice_cake_2"), control);
        test.assertTrue(plain.getCount() == 2 && !named(plain), "Plain rice recipe changed");
        var stir = type.getMethod("stirFryByRedstone", Level.class);
        for (int i = 0; i < 3; i++) test.assertTrue((boolean) stir.invoke(pot, level), "Stir failed");
        var tick = type.getMethod("tick", Level.class);
        for (int i = 0; i < 200; i++) tick.invoke(pot, level);
        var take = type.getMethod("takeOutProductByDispenser", Level.class, ItemStack.class);
        var shovel = new ItemStack(BuiltInRegistries.ITEM.get(cookery("kitchen_shovel")));
        var cake = (ItemStack) take.invoke(pot, level, shovel);
        test.assertTrue(ItemStack.matches(expected, cake) && named(cake) && cake.has(DataComponents.LORE)
                && ((ItemStack) take.invoke(pot, level, shovel)).isEmpty(), "Cake changed or duplicated on takeout");
        var food = cake.get(DataComponents.FOOD);
        test.assertTrue(food != null && food.canAlwaysEat() && food.effects().stream().anyMatch(effect ->
                        effect.effect().getEffect().equals(MobEffects.NIGHT_VISION)
                                && effect.effect().getDuration() == 2400 && effect.probability() == 1.0F),
                "Glowfruit rice cake lost its guaranteed night vision");
        var eater = test.makeMockPlayer(GameType.SURVIVAL);
        cake.finishUsingItem(level, eater);
        var vision = eater.getEffect(MobEffects.NIGHT_VISION);
        test.assertTrue(vision != null && vision.getDuration() == 2400, "Eating the cake failed to grant night vision");
    }
}

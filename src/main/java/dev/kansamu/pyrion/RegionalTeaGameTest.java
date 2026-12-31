package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RegionalTeaGameTest {
    private static final String COOKERY = "kaleidoscope_cookery";

    @GameTest(template = "root_walk_test", timeoutTicks = 650)
    public static void regionalFruitTea(GameTestHelper test) throws ReflectiveOperationException {
        var level = test.getLevel();
        var recipes = level.getRecipeManager();
        boolean loaded = ModList.get().isLoaded(COOKERY);
        for (RegionalTea tea : RegionalTea.values()) {
            for (String name : List.of(tea.blend(), tea.tea())) {
                test.assertTrue(recipes.byKey(Pyrion.id(COOKERY + "/" + name)).isPresent() == loaded,
                        "Unexpected recipe availability " + name);
            }
            if (!loaded) continue;
            var plant = BuiltInRegistries.ITEM.getOptional(Pyrion.id(tea.plant)).orElseThrow();
            var input = CraftingInput.of(2, 1, List.of(new ItemStack(Pyrion.DRIED_DRIFTFRUIT.get()), new ItemStack(plant)));
            var recipe = recipes.getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
            var mix = recipe.value().assemble(input, level.registryAccess());
            test.assertTrue(mix.getCount() == 1 && mix.is(BuiltInRegistries.ITEM.get(Pyrion.id(tea.blend()))), tea.blend());
            var pos = position(test, tea);
            level.setBlockAndUpdate(pos.below(), HorizonMaterials.STEAM_VENT.get().defaultBlockState());
            level.setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(ResourceLocation.parse(COOKERY + ":teapot")).defaultBlockState());
            var pot = level.getBlockEntity(pos);
            var type = pot.getClass();
            test.assertTrue((boolean) type.getMethod("receiveDripstoneFluid", Fluid.class).invoke(pot, Fluids.WATER), "Water");
            test.assertTrue((boolean) type.getMethod("addIngredient", Level.class, LivingEntity.class, ItemStack.class)
                    .invoke(pot, level, test.makeMockPlayer(GameType.SURVIVAL), mix) && mix.isEmpty(), "Tea input");
        }
        if (!loaded) {
            test.succeed();
            return;
        }
        test.runAfterDelay(560, () -> {
            try {
                for (var tea : RegionalTea.values()) serve(test, tea);
                test.succeed();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static BlockPos position(GameTestHelper test, RegionalTea tea) {
        return test.absolutePos(new BlockPos(2 + tea.ordinal(), 3, 3));
    }

    private static void serve(GameTestHelper test, RegionalTea tea) throws ReflectiveOperationException {
        var level = test.getLevel();
        var pos = position(test, tea);
        var pot = level.getBlockEntity(pos);
        var drops = (List<?>) pot.getClass().getMethod("getDrops").invoke(pot);
        var kettle = (ItemStack) drops.getFirst();
        var pour = kettle.getItem().getClass().getMethod("getPourOut", ItemStack.class, Level.class);
        var full = (ItemStack) pour.invoke(null, kettle, level);
        var cup = BuiltInRegistries.ITEM.getOptional(Pyrion.id(tea.tea())).orElseThrow();
        test.assertTrue(full.is(cup) && full.getCount() == 12, tea.tea() + " got " + full);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, kettle);
        var at = pos.south();
        var empty = ResourceLocation.parse(COOKERY + ":empty_cup");
        level.setBlockAndUpdate(at, BuiltInRegistries.BLOCK.get(empty).defaultBlockState());
        level.getBlockState(at).useItemOn(kettle, level, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        var served = level.getBlockState(at).getBlock().asItem();
        test.assertTrue(served == cup && ((ItemStack) pour.invoke(null, kettle, level)).getCount() == 11, "Pour " + tea.tea());
        var vessel = new ItemStack(served).finishUsingItem(level, player);
        var effect = player.getEffect(tea.effect);
        test.assertTrue(vessel.is(BuiltInRegistries.ITEM.get(empty)) && effect != null && effect.getDuration() == tea.seconds * 20
                && effect.getAmplifier() == 0, "Container and effect " + tea.tea());
    }
}

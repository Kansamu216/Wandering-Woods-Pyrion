package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class OrchardCookingGameTest {
    private static final String COOKERY = "kaleidoscope_cookery";

    @GameTest(template = "kiln_test")
    public static void driftfruitBoard(GameTestHelper test) {
        var level = test.getLevel();
        var recipes = level.getRecipeManager();
        var fruit = new ItemStack(Pyrion.DRIFTFRUIT.get(), 2);
        var input = CraftingInput.of(1, 1, List.of(fruit.copyWithCount(1)));
        var peel = recipes.getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var husk = peel.value().assemble(input, level.registryAccess());
        test.assertTrue(peel.id().equals(Pyrion.id("peel_driftfruit"))
                && husk.is(Pyrion.FRUIT_HUSK.get().asItem()) && husk.getCount() == 1, "Peeling changed");

        var recipe = recipes.byKey(Pyrion.id(COOKERY + "/driftfruit"));
        test.assertTrue(recipe.isPresent() == ModList.get().isLoaded(COOKERY), "Wrong board recipe availability");
        if (recipe.isEmpty()) {
            test.succeed();
            return;
        }

        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var board = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(
                COOKERY, "chopping_board")).orElseThrow();
        level.setBlockAndUpdate(pos, board.defaultBlockState());
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        Runnable use = () -> level.getBlockState(pos).useItemOn(player.getMainHandItem(), level, player,
                InteractionHand.MAIN_HAND, hit);
        player.setItemInHand(InteractionHand.MAIN_HAND, fruit);
        use.run();
        use.run();
        test.assertTrue(fruit.getCount() == 1, "Board must accept exactly one cluster");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
        use.run();
        var knife = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(
                COOKERY, "iron_kitchen_knife")).orElseThrow();
        var blade = new ItemStack(knife);
        player.setItemInHand(InteractionHand.MAIN_HAND, blade);
        use.run();
        use.run();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        use.run();
        var area = new AABB(pos);
        test.assertTrue(level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(), "Shears counted as a cut");

        player.setItemInHand(InteractionHand.MAIN_HAND, blade);
        use.run();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        use.run();
        use.run();
        var drops = level.getEntitiesOfClass(ItemEntity.class, area).stream().map(ItemEntity::getItem).toList();
        test.assertTrue(drops.size() == 2 && drops.stream().allMatch(stack -> stack.getCount() == 1)
                && drops.stream().anyMatch(stack -> stack.is(Items.SWEET_BERRIES))
                && drops.stream().anyMatch(stack -> stack.is(Pyrion.FRUIT_HUSK.get().asItem())),
                "Expected one berry and one husk even after repeated collection");
        test.succeed();
    }
}

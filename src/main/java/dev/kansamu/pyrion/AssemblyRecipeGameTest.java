package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class AssemblyRecipeGameTest {
    private static CraftingInput grid(ItemStack tank) {
        return CraftingInput.of(3, 3, List.of(
                new ItemStack(Pyrion.STEEL_PLATE.get()), new ItemStack(Pyrion.PRECISION_TRANSMISSION.get()),
                new ItemStack(Pyrion.STEEL_PLATE.get()), new ItemStack(Pyrion.RING_INGOT.get()),
                new ItemStack(Blocks.CRAFTING_TABLE), new ItemStack(Pyrion.RING_INGOT.get()),
                new ItemStack(Pyrion.FRAME.get()), tank, new ItemStack(Pyrion.FRAME.get())));
    }

    private static void checkDrop(GameTestHelper test, BlockPos pos, int expected) {
        var level = test.getLevel();
        var tank = (Tank) test.getBlockEntity(pos);
        var drop = Block.getDrops(tank.getBlockState(), level, tank.getBlockPos(), tank).getFirst();
        test.assertTrue(drop.is(Pyrion.TANK.get().asItem()) && tank.stored().getAmount() == expected
                && drop.has(DataComponents.BLOCK_ENTITY_DATA) == (expected > 0), "Invalid tank fixture " + expected);
        var before = drop.copy();
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid(drop), level);
        test.assertTrue(recipe.isPresent() == (expected == 0) && ItemStack.matches(before, drop),
                "Assembly recipe accepted stored fuel or rejected a drained tank " + expected);
    }

    @GameTest(template = "kiln_test")
    public static void onlyEmptyTankCraftsStation(GameTestHelper test) {
        var pos = new BlockPos(2, 2, 2);
        test.setBlock(pos, Pyrion.TANK.get());
        var tank = (Tank) test.getBlockEntity(pos);
        checkDrop(test, pos, 0);
        tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), 1), FluidAction.EXECUTE);
        checkDrop(test, pos, 1);
        var inventory = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL).getInventory();
        var empty = new ItemStack(Pyrion.TANK.get());
        inventory.setItem(0, Block.getDrops(tank.getBlockState(), test.getLevel(), tank.getBlockPos(), tank).getFirst());
        inventory.setItem(1, empty.copy());
        test.assertTrue(inventory.findSlotMatchingUnusedItem(empty) == 1, "Recipe book chose the filled tank");
        tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), Tank.UNIT - 1), FluidAction.EXECUTE);
        checkDrop(test, pos, Tank.UNIT);
        tank.port().drain(Tank.UNIT, FluidAction.EXECUTE);
        checkDrop(test, pos, 0);

        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            if (x + z > 0) test.setBlock(pos.offset(x, 0, z), Pyrion.TANK.get());
        }
        tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), 4001), FluidAction.EXECUTE);
        checkDrop(test, pos, 1001);
        checkDrop(test, pos.offset(1, 0, 1), 1000);
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void stationRecipeVisible(GameTestHelper test) {
        var level = test.getLevel();
        var empty = new ItemStack(Pyrion.TANK.get());
        var input = grid(empty);
        var holder = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var recipe = holder.value();
        var output = recipe.assemble(input, level.registryAccess());
        test.assertTrue(holder.id().equals(Pyrion.id("assembly_table")) && recipe instanceof ShapedRecipe
                && !recipe.isSpecial() && !recipe.isIncomplete() && output.is(Pyrion.ASSEMBLY_TABLE.get().asItem()),
                "Station missing from the crafting book");
        test.assertTrue(input.stackedContents().canCraft(recipe, null), "Empty tank missing from recipe book matching");
        var examples = recipe.getIngredients().get(7).getItems();
        test.assertTrue(examples.length == 1 && ItemStack.matches(empty, examples[0]), "Missing empty tank example");
        var journal = new JournalRecipes(level, GuideRoute.routes());
        test.assertTrue(journal.making(output).stream().anyMatch(page -> page.layout() == JournalRecipes.Layout.GRID
                && page.cells().get(7).alternatives().stream().anyMatch(stack -> ItemStack.matches(empty, stack))),
                "Missing empty tank in the journal recipe");
        test.succeed();
    }
}

package dev.kansamu.pyrion;

import java.util.ArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SteelGameTest {
    @GameTest(template = "kiln_test", timeoutTicks = 300)
    public static void smeltSteelFromTank(GameTestHelper test) {
        var pos = new BlockPos(3, 2, 3);
        test.setBlock(pos, Pyrion.STEEL_FURNACE.get());
        test.setBlock(pos.south(), Pyrion.TANK.get());
        var furnace = (SteelFurnace) test.getBlockEntity(pos);
        var tank = (Tank) test.getBlockEntity(pos.south());
        tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), 1000), FluidAction.EXECUTE);
        furnace.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL, 2));
        var port = test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(pos), Direction.SOUTH);
        test.assertTrue(port != null, "Rear face must expose a fluid inlet");
        test.assertTrue(port.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000), FluidAction.EXECUTE) == 0,
                "High furnace must reject water");
        test.runAfterDelay(15, () -> {
            test.assertTrue(furnace.data.get(0) == 0 && tank.port().getFluidInTank(0).getAmount() == 1000,
                    "Idle furnace must not pull from storage");
            furnace.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT, 1));
        });
        test.runAfterDelay(165, () -> {
            var output = furnace.inventory.getItem(SteelFurnace.OUTPUT);
            test.assertTrue(output.is(SteelGear.INGOT.get()) && output.getCount() == 1, "Produce one steel ingot");
            test.assertTrue(furnace.inventory.getItem(SteelFurnace.IRON).isEmpty()
                    && furnace.inventory.getItem(SteelFurnace.COAL).getCount() == 1, "Consume one iron and one coal");
            test.assertTrue(furnace.data.get(1) == 0 && tank.port().getFluidInTank(0).getAmount() == 750,
                    "Draw from tank and consume exactly one batch of liquid Pyrion");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test")
    public static void craftAllSteelGear(GameTestHelper test) {
        expectRecipe(test, "pyrion_steel_helmet", SteelGear.INGOT.get(), 'I', "III", "I I");
        expectRecipe(test, "pyrion_steel_chestplate", SteelGear.INGOT.get(), 'I', "I I", "III", "III");
        expectRecipe(test, "pyrion_steel_leggings", SteelGear.INGOT.get(), 'I', "III", "I I", "I I");
        expectRecipe(test, "pyrion_steel_boots", SteelGear.INGOT.get(), 'I', "I I", "I I");
        expectRecipe(test, "pyrion_steel_sword", SteelGear.INGOT.get(), 'I', "I", "I", "S");
        expectRecipe(test, "pyrion_steel_pickaxe", SteelGear.INGOT.get(), 'I', "III", " S ", " S ");
        expectRecipe(test, "pyrion_steel_axe", SteelGear.INGOT.get(), 'I', "II", "IS", " S");
        expectRecipe(test, "pyrion_steel_shovel", SteelGear.INGOT.get(), 'I', "I", "S", "S");
        expectRecipe(test, "pyrion_steel_hoe", SteelGear.INGOT.get(), 'I', "II", " S", " S");
        test.assertTrue(new ItemStack(SteelGear.PICKAXE.get()).getMaxDamage() == 320, "Tool durability must be 320");
        test.assertTrue(SteelGear.CHEST.get().getDefense() == 7 && new ItemStack(SteelGear.CHEST.get()).getMaxDamage() == 304,
                "Steel chestplate protection and durability must match the trial balance");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void replacementGuideContainsChapters(GameTestHelper test) {
        var input = CraftingInput.of(2, 1, java.util.List.of(new ItemStack(Items.BOOK), new ItemStack(Pyrion.RAW.get())));
        var level = test.getLevel();
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var guide = recipe.value().assemble(input, level.registryAccess());
        var contents = guide.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
        test.assertTrue(guide.is(Pyrion.GUIDE.get()) && contents != null && contents.pages().size() == 12,
                "A replacement guide must contain the index and all eleven chapters");
        test.assertTrue(contents.title().raw().length() <= WrittenBookContent.TITLE_MAX_LENGTH,
                "The guide title must fit the written book title limit");
        test.assertTrue(mentions(contents.pages().get(0).raw(), "manual.pyrion.cache"),
                "The index must link the cache chapter");
        var keys = java.util.List.of("gate", "walk", "gather", "cache");
        for (int i = 0; i < keys.size(); i++) {
            String key = "manual.pyrion." + keys.get(i);
            var page = contents.pages().get(8 + i).raw();
            test.assertTrue(page.contains(Component.translatable(key + ".body")),
                    "Missing forest chapter body for " + key);
            test.assertTrue(page.contains(Component.translatable(key).withStyle(ChatFormatting.BOLD)),
                    "Missing forest chapter title for " + key);
        }
        test.succeed();
    }

    private static boolean mentions(Component component, String key) {
        if (component.getContents() instanceof TranslatableContents contents && contents.getKey().equals(key)) {
            return true;
        }
        for (Component sibling : component.getSiblings()) {
            if (mentions(sibling, key)) return true;
        }
        return false;
    }

    private static void expectRecipe(GameTestHelper test, String result, Item material, char symbol, String... rows) {
        var stacks = new ArrayList<ItemStack>();
        for (String row : rows) {
            for (char cell : row.toCharArray()) {
                stacks.add(cell == symbol ? new ItemStack(material) : cell == 'S' ? new ItemStack(WorkshopTrees.GRIP.get()) : ItemStack.EMPTY);
            }
        }
        var input = CraftingInput.of(rows[0].length(), rows.length, stacks);
        var level = test.getLevel();
        var match = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        test.assertTrue(match.isPresent() && match.get().value().assemble(input, level.registryAccess())
                .is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(Pyrion.id(result))), "Crafting output mismatch for " + result);
    }
}

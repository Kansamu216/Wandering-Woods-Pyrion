package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.equipment.ForgeEquipmentState;
import dev.kansamu.pyrion.forge.machine.AssemblyTableBlockEntity;
import dev.kansamu.pyrion.forge.machine.WorkshopMachine;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionWorkshopSurvivalRecipeParityGameTests {
    private static final String BATCH = "pyrion_workshop_survival_recipe_parity";

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, path);
    }

    private static ItemStack stack(String path) {
        var key = path.startsWith("minecraft:") ? ResourceLocation.parse(path) : id(path);
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(key).orElseThrow());
    }

    private static CraftingContainer grid(GameTestHelper test) {
        return new TransientCraftingContainer(new CraftingMenu(0, test.makeMockPlayer().getInventory()), 3, 3);
    }

    private static void layOut(CraftingContainer grid, String rows, String symbols, String... materials) {
        grid.clearContent();
        int y = 0;
        for (String row : rows.split("/")) {
            for (int x = 0; x < row.length(); x++) {
                char symbol = row.charAt(x);
                if (symbol != ' ') grid.setItem(3 * y + x, stack(materials[symbols.indexOf(symbol)]));
            }
            y++;
        }
    }

    private static ItemStack craft(GameTestHelper test, CraftingContainer grid, String path, int count) {
        var level = test.getLevel();
        var match = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level);
        test.assertTrue(match.isPresent() && match.get().getId().equals(id(path)), "Wrong recipe for " + path);
        var result = match.orElseThrow().assemble(grid, level.registryAccess());
        test.assertTrue(result.is(stack(path).getItem()) && result.getCount() == count, "Wrong yield for " + path);
        return result;
    }

    private static void reject(GameTestHelper test, CraftingContainer grid, String path) {
        var level = test.getLevel();
        test.assertTrue(level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, grid, level).stream()
                .noneMatch(recipe -> recipe.getId().equals(id(path))), "Unexpected input accepted by " + path);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void regionalTimberFeedsFramesAndResearch(GameTestHelper test) {
        var grid = grid(test);
        var collector = TagKey.create(Registries.ITEM, id("collector_planks"));
        for (String wood : new String[]{"jadevein", "redheart", "silverwillow", "inkplume"}) {
            layOut(grid, "L", "L", wood + "_log");
            var planks = craft(test, grid, wood + "_planks", 4);
            test.assertTrue(planks.is(collector) == !wood.equals("jadevein"), "Wrong collector wood " + wood);
        }
        layOut(grid, "P P/S S/P P", "PS", "jadevein_planks", "minecraft:stick");
        craft(test, grid, "wooden_frame", 2);
        grid.setItem(0, stack("minecraft:oak_planks"));
        reject(test, grid, "wooden_frame");
        layOut(grid, "PPP/SFS", "PSF", "redheart_planks", "minecraft:stick", "wooden_frame");
        craft(test, grid, "research_table", 1);
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void copperAndGlueFeedBothWorkshopTables(GameTestHelper test) {
        var grid = grid(test);
        layOut(grid, "P P/ P ", "P", "copper_plate");
        craft(test, grid, "copper_band", 2);
        layOut(grid, "P P/ P ", "P", "minecraft:copper_ingot");
        reject(test, grid, "copper_band");
        layOut(grid, "CAC", "CA", "minecraft:copper_ingot", "amber_glue");
        craft(test, grid, "pyrion_pipe", 6);
        layOut(grid, "FBF/GAG/ B ", "FBGA", "wooden_frame", "copper_band", "minecraft:glass", "amber_glue");
        var tank = craft(test, grid, "pyrion_tank", 1);
        layOut(grid, "SSS/IPI/WRW", "SIPWR", "pyrion_steel_ingot", "ring_iron_ingot", "pyrion_pipe",
                "redheart_planks", "ring_resin");
        craft(test, grid, "forging_table", 1);
        layOut(grid, "IPI/WWW/ W ", "IPW", "minecraft:iron_ingot", "iron_plate", "minecraft:oak_planks");
        reject(test, grid, "forging_table");
        layOut(grid, "STS/ICI/F F", "STICF", "pyrion_steel_plate", "precision_transmission", "ring_iron_ingot",
                "minecraft:crafting_table", "wooden_frame");
        grid.setItem(7, tank);
        craft(test, grid, "assembly_table", 1);
        tank.getOrCreateTagElement("BlockEntityTag").putInt("Amount", 1000);
        reject(test, grid, "assembly_table");
        layOut(grid, "IPI/FWF/ F ", "IPFW", "minecraft:iron_ingot", "pyrion_steel_plate",
                "minecraft:oak_planks", "minecraft:crafting_table");
        reject(test, grid, "assembly_table");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void regionalInlaysRequireMatchingTimber(GameTestHelper test) {
        var grid = grid(test);
        String[][] pairs = {
                {"windplum", "wind_floss"}, {"snowcedar", "frost_resin"},
                {"brinewood", "tide_pearl"}, {"emberthorn", "sulfur_crystal"}
        };
        for (var pair : pairs) {
            String wood = pair[0];
            layOut(grid, "L", "L", wood + "_log");
            craft(test, grid, wood + "_planks", 4);
            layOut(grid, "AP/PM", "APM", "glow_amber", wood + "_planks", pair[1]);
            craft(test, grid, wood + "_inlay", 2);
            grid.setItem(1, stack("minecraft:oak_planks"));
            reject(test, grid, wood + "_inlay");
        }
        test.succeed();
    }

    private static ItemStack steel(GameTestHelper test, CraftingContainer grid, String name, String pattern) {
        layOut(grid, pattern, "ISTHLPG", "pyrion_steel_ingot", "redheart_grip", "tough_thread",
                "minecraft:tripwire_hook", "wind_leather", "redheart_planks", "amber_glue");
        return craft(test, grid, "pyrion_steel_" + name, 1);
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void steelEquipmentUsesRegionalComponents(GameTestHelper test) {
        var grid = grid(test);
        layOut(grid, "P/T/P", "PT", "redheart_planks", "tough_thread");
        craft(test, grid, "redheart_grip", 2);
        steel(test, grid, "sword", "I/I/S");
        grid.setItem(6, stack("minecraft:stick"));
        reject(test, grid, "pyrion_steel_sword");
        steel(test, grid, "axe", "II/IS");
        steel(test, grid, "hoe", "II/ S");
        steel(test, grid, "pickaxe", "III/ S ");
        steel(test, grid, "shovel", "I/S");
        steel(test, grid, "spear", "  I/ I /S  ");
        steel(test, grid, "bow", " I /S T/ I ");
        steel(test, grid, "crossbow", "SIS/ H / IT");
        steel(test, grid, "shield", "PIP/IGI/ P ");
        steel(test, grid, "helmet", "III/ILI");
        steel(test, grid, "chestplate", "ILI/III/III");
        steel(test, grid, "leggings", "III/ILI/I I");
        steel(test, grid, "boots", "I I/ILI");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void craftedSwordAcceptsFittingThenStreakSteel(GameTestHelper test) {
        var sword = steel(test, grid(test), "sword", "I/I/S");
        test.setBlock(BlockPos.ZERO, PyrionForgeMachineRegistries.ASSEMBLY_TABLE);
        var table = (AssemblyTableBlockEntity) test.getBlockEntity(BlockPos.ZERO);
        var slots = table.inventory();
        slots.setStackInSlot(WorkshopMachine.INPUT, sword);
        slots.setStackInSlot(AssemblyTableBlockEntity.materialSlot(0), stack("pyrion_drive_core"));
        slots.setStackInSlot(AssemblyTableBlockEntity.materialSlot(1), stack("glow_amber"));
        slots.setStackInSlot(AssemblyTableBlockEntity.materialSlot(2), stack("ring_resin"));
        table.fluidHandler().fill(new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), 750),
                IFluidHandler.FluidAction.EXECUTE);
        var driven = finish(test, table);
        test.assertTrue(driven.is(stack("driven_sword").getItem()) && !ForgeEquipmentState.read(driven).reinforced()
                && table.fluidAmount() == 0, "Sword fitting failed");
        slots.setStackInSlot(WorkshopMachine.INPUT, driven);
        int slot = AssemblyTableBlockEntity.materialSlot(4);
        slots.setStackInSlot(slot, stack("streak_steel_ingot"));
        var upgraded = finish(test, table);
        test.assertTrue(upgraded.is(stack("driven_sword").getItem()) && ForgeEquipmentState.read(upgraded).reinforced()
                && table.getItem(slot).isEmpty(), "Streak steel reinforcement failed");
        test.succeed();
    }

    private static ItemStack finish(GameTestHelper test, AssemblyTableBlockEntity table) {
        for (int i = 0; i < 160; i++) {
            WorkshopMachine.serverTick(test.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
        return table.inventory().extractItem(WorkshopMachine.OUTPUT, 1, false);
    }
}

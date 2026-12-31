package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ForgeReloadGameTest {
    private static ForgingTable halfway(GameTestHelper test) {
        var pos = new BlockPos(2, 2, 2);
        var level = test.getLevel();
        var frame = Pyrion.FORGING_TABLE.get();
        test.setBlock(pos, frame.defaultBlockState());
        var root = test.absolutePos(pos);
        frame.setPlacedBy(level, root, frame.defaultBlockState(), null, ItemStack.EMPTY);
        DriveGameTest.crank(level, root.west(2));
        var table = (ForgingTable) level.getBlockEntity(root);
        table.inventory.setItem(0, new ItemStack(Pyrion.CRYSTAL.get()));
        table.inventory.setItem(1, new ItemStack(WorkshopMaterials.SAND.get()));
        table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 500), FluidAction.EXECUTE);
        for (int i = 0; i < 30; i++) ForgingTable.tick(level, root, table.getBlockState(), table);
        test.assertTrue(table.progress == 50 && table.data.get(2) == 100, "Expected two completed focus blows");
        return table;
    }

    // Replace the selected holder locally without mutating the recipe manager shared by other tests.
    private static RecipeHolder<ForgingPlan> replacement(ForgingTable table, int cost) {
        var holder = ForgingPlan.find(table.getLevel(), table.inventory);
        var plan = holder.value();
        return new RecipeHolder<>(holder.id(), new ForgingPlan(plan.inputs, cost, plan.ticks,
                plan.result(), plan.upgrade, plan.operation));
    }

    private static void settle(GameTestHelper test, ForgingTable table, RecipeHolder<ForgingPlan> recipe, int ticks) {
        for (int i = 1; i < ticks; i++) table.process(recipe);
        test.assertTrue(table.progress == 99 && table.data.get(0) == 500
                && table.inventory.getItem(0).getCount() == 1 && table.inventory.getItem(1).getCount() == 1
                && table.inventory.getItem(ForgingTable.OUTPUT).isEmpty(), "Early output or debit");
        table.process(recipe);
        var registry = test.getLevel().registryAccess();
        var completed = table.saveWithoutMetadata(registry);
        test.assertTrue(completed.getLong("Batch") == 1 && !completed.contains("Plan")
                && !completed.contains("LiftFraction"), "Completed batch retained work or settled twice");
        table.loadWithComponents(completed, registry);
        ForgingTable.tick(test.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        var result = table.automation.extractItem(ForgingTable.OUTPUT, 64, false);
        test.assertTrue(result.is(Pyrion.FOCUS.get()) && result.getCount() == 1 && table.inventory.isEmpty()
                && table.data.get(0) == 500 - recipe.value().cost && table.progress == 0,
                "Reload must settle exactly one focus at the active recipe cost");
    }

    @GameTest(template = "kiln_test")
    public static void equivalentReloadKeepsWork(GameTestHelper test) {
        var table = halfway(test);
        var recipe = replacement(table, 250);
        table.inventory.setItem(ForgingTable.OUTPUT, new ItemStack(Items.DIRT));
        table.process(recipe);
        test.assertTrue(table.progress == 50, "Equivalent live reload lost work behind blocked output");
        table.inventory.removeItem(ForgingTable.OUTPUT, 1);
        settle(test, table, recipe, 30);
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void changedCostRestartsWork(GameTestHelper test) {
        var table = halfway(test);
        var recipe = replacement(table, 375);
        table.inventory.setItem(ForgingTable.OUTPUT, new ItemStack(Items.DIRT));
        table.process(recipe);
        test.assertTrue(table.progress == 0 && table.data.get(0) == 500, "Changed cost inherited live work");
        table.inventory.removeItem(ForgingTable.OUTPUT, 1);
        settle(test, table, recipe, 60);
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void savedWorkSurvivesPresentationChange(GameTestHelper test) {
        var table = halfway(test);
        var registry = test.getLevel().registryAccess();
        var saved = table.saveWithoutMetadata(registry);
        var holder = ForgingPlan.find(test.getLevel(), table.inventory);
        var plan = holder.value();
        var cosmetic = new ForgingPlan(plan.inputs, plan.cost, plan.ticks, plan.result(),
                plan.upgrade, ForgingPlan.Operation.GENERIC);
        table.loadWithComponents(saved, registry);
        settle(test, table, new RecipeHolder<>(holder.id(), cosmetic), 30);
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void savedWorkRequiresIdAndDefinition(GameTestHelper test) {
        var table = halfway(test);
        var registry = test.getLevel().registryAccess();
        var same = replacement(table, 250);
        table.inventory.setItem(ForgingTable.OUTPUT, new ItemStack(Items.DIRT));
        var saved = table.saveWithoutMetadata(registry);
        saved.putInt("LiftFraction", 375);
        table.loadWithComponents(saved, registry);
        // A second unload can happen before the first recipe lookup.
        table.loadWithComponents(table.saveWithoutMetadata(registry), registry);
        table.process(same);
        test.assertTrue(table.progress == 50 && table.saveWithoutMetadata(registry).getInt("LiftFraction") == 375,
                "Unchanged save lost whole or fractional work");
        table.process(new RecipeHolder<>(Pyrion.id("forging/other"), same.value()));
        test.assertTrue(table.progress == 0 && !table.saveWithoutMetadata(registry).contains("LiftFraction"),
                "Different recipe ID inherited work from the same object");
        table.loadWithComponents(saved, registry);
        var changed = replacement(table, 375);
        table.process(changed);
        test.assertTrue(table.progress == 0 && !table.saveWithoutMetadata(registry).contains("LiftFraction"),
                "Changed definition inherited saved work");
        table.inventory.removeItem(ForgingTable.OUTPUT, 1);
        settle(test, table, changed, 60);
        test.succeed();
    }
}

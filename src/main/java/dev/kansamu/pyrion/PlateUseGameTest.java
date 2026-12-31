package dev.kansamu.pyrion;

import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class PlateUseGameTest {
    @GameTest(template = "kiln_test")
    public static void regionalPlateInputsAndRemainders(GameTestHelper test) {
        var level = test.getLevel();
        var plans = level.getRecipeManager().getAllRecipesFor(ResearchPlan.TYPE.get());
        for (var region : Infusion.values()) {
            var key = region.name().toLowerCase(Locale.ROOT);
            var steel = new ItemStack(Pyrion.STEEL_PLATE.get());
            var crucible = new ItemStack(Pyrion.CRUCIBLE.get());
            var plate = new ItemStack(region.plate.get());
            var raw = new ItemStack(region.sample.get());
            var infusion = plans.stream().filter(p -> p.id().equals(Pyrion.id("research/infuse_" + key)))
                    .findFirst().orElseThrow().value();
            var flask = new FieldFlask.Reservoir(new ItemStack(Pyrion.FIELD_FLASK.get()));
            flask.fill(new FluidStack(Pyrion.SOURCE.get(), 249), FluidAction.EXECUTE);
            test.assertFalse(infusion.matches(new ResearchPlan.Input(List.of(steel, crucible, flask.getContainer(), raw)), level),
                    "Underfilled flask accepted for " + key);
            flask.fill(new FluidStack(Pyrion.SOURCE.get(), 1), FluidAction.EXECUTE);
            test.assertTrue(infusion.matches(new ResearchPlan.Input(List.of(steel, crucible, flask.getContainer(), raw)), level)
                    && !infusion.cells().get(1).consume() && infusion.cells().get(2).pyrion() == 250
                    && infusion.cells().get(3).consume() && ItemStack.matches(plate, infusion.getResultItem(level.registryAccess())),
                    "Wrong specimen, flask cost or plate for " + key);

            var transfer = plans.stream().filter(p -> p.id().equals(Pyrion.id("research/transfer_" + key)))
                    .findFirst().orElseThrow().value();
            var vial = new ItemStack(region.vial.get());
            test.assertTrue(transfer.matches(new ResearchPlan.Input(List.of(steel, crucible, vial)), level)
                    && !transfer.cells().get(1).consume() && transfer.cells().get(2).consume()
                    && ItemStack.matches(vial.getCraftingRemainingItem(), new ItemStack(Pyrion.VIAL.get()))
                    && ItemStack.matches(plate, transfer.getResultItem(level.registryAccess())),
                    "Wrong transfer or bottle return for " + key);
            for (var other : Infusion.values()) {
                if (other == region) continue;
                test.assertFalse(transfer.matches(new ResearchPlan.Input(List.of(steel, crucible,
                        new ItemStack(other.vial.get()))), level), "Cross-region transfer to " + key);
            }
        }
        test.succeed();
    }

    private static void run(ForgingTable table, int ticks) {
        for (int i = 0; i < ticks; i++) {
            ForgingTable.tick(table.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
    }

    @GameTest(template = "kiln_test")
    public static void regionalBatchSurvivesBlockedOutputAndReload(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var frame = Pyrion.FORGING_TABLE.get();
        level.setBlockAndUpdate(pos, frame.defaultBlockState());
        frame.setPlacedBy(level, pos, frame.defaultBlockState(), null, ItemStack.EMPTY);
        DriveGameTest.crank(level, pos.west(2));
        var table = (ForgingTable) level.getBlockEntity(pos);
        var port = table.automation;
        for (var region : List.of(Infusion.DRIFT, Infusion.RIME, Infusion.CINDER)) {
            var inputs = List.of(new ItemStack(region.plate.get()), new ItemStack(region.essence().vial.get()),
                    new ItemStack(Pyrion.GLOW_AMBER.get()), new ItemStack(Pyrion.VIAL.get(), 5));
            for (int i = 0; i < inputs.size(); i++) {
                test.assertTrue(port.insertItem(i, inputs.get(i).copy(), false).isEmpty(), "Rejected input " + i + region);
            }
            table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 249), FluidAction.EXECUTE);
            run(table, 120);
            test.assertTrue(table.data.get(0) == 249 && table.data.get(1) == 0
                    && port.getStackInSlot(ForgingTable.OUTPUT).isEmpty(), "Underpaid batch " + region);
            table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 1), FluidAction.EXECUTE);
            var drink = new ItemStack(region.vial.get());
            int limit = drink.getMaxStackSize();
            table.inventory.setItem(ForgingTable.OUTPUT, drink.copyWithCount(limit - 5));
            run(table, 120);
            test.assertTrue(table.data.get(1) == 0 && table.data.get(0) == 250
                    && ItemStack.matches(port.extractItem(ForgingTable.OUTPUT, 1, false), drink),
                    "Batch ignored output capacity " + region);
            run(table, 30);
            int progress = table.data.get(1);
            test.assertTrue(progress > 0 && table.data.get(2) == 120, "Batch did not start " + region);
            var registry = level.registryAccess();
            table.loadWithComponents(table.saveWithoutMetadata(registry), registry);
            run(table, 1);
            test.assertTrue(table.data.get(1) >= progress && table.data.get(0) == 250,
                    "Lost work or charged early " + region);
            for (int i = 0; i < inputs.size(); i++) {
                test.assertTrue(ItemStack.matches(port.getStackInSlot(i), inputs.get(i)), "Changed input " + i + region);
            }
            run(table, 150);
            test.assertTrue(ItemStack.matches(port.extractItem(ForgingTable.OUTPUT, 64, false), drink.copyWithCount(limit))
                    && table.inventory.isEmpty() && table.data.get(0) == 0, "Wrong batch settlement " + region);
        }
        test.succeed();
    }
}

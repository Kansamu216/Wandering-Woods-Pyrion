package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import dev.kansamu.pyrion.forge.machine.WorkshopJeiPlans.Plan;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionWorkshopJeiPlanGameTests {
    private static final String BATCH = "pyrion_workshop_jei_plans";

    private static Plan find(List<Plan> plans, String path) {
        return plans.stream().filter(p -> p.id().toString().equals("pyrion:" + path)).findFirst()
                .orElseThrow(() -> new AssertionError("Missing JEI plan " + path));
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void jeiWorkshopDatapackRouting(GameTestHelper test) {
        var plans = WorkshopJeiPlans.recipes(test.getLevel());
        test.assertTrue(plans.size() >= 30 && plans.stream().filter(Plan::assembly).count() >= 13,
                "Missing workshop data or driven recipes");
        test.assertTrue(plans.stream().map(Plan::id).distinct().count() == plans.size(), "Duplicate display");
        var focus = find(plans, "forging/focus");
        test.assertTrue(!focus.assembly() && focus.slots().size() == 2 && focus.fluid() == 250
                && focus.ticks() == 100 && find(plans, "forging/plate").fluid() == 0,
                "Wrong inlay or rolling cost");
        var core = find(plans, "forging/core");
        test.assertTrue(!core.assembly() && core.slots().size() == 4 && core.fluid() == 1000
                && core.slots().get(0).get(0).getCount() == 4, "Operation name misrouted the drive core");
        test.assertTrue(!find(plans, "forging/upgrade").assembly(), "Sail upgrade belongs to forging");
        var sword = find(plans, "forging/driven_sword");
        test.assertTrue(sword.assembly() && sword.fluid() == 750 && sword.ticks() == 160, "Driven sword mismatch");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void jeiWorkshopOrderedInputsMatchForge(GameTestHelper test) {
        var plans = WorkshopJeiPlans.recipes(test.getLevel());
        for (var path : List.of("plate", "focus", "core", "upgrade")) {
            var plan = find(plans, "forging/" + path);
            var stacks = new ItemStack[] {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
            for (int i = 0; i < plan.slots().size(); i++) stacks[i] = plan.slots().get(i).get(0).copy();
            var actual = ForgingRecipeAccess.find(test.getLevel(), stacks[0], stacks[1], stacks[2], stacks[3]);
            test.assertTrue(actual != null && actual.recipe().getId().equals(plan.id())
                    && actual.plan().fluidCost().getAmount() == plan.fluid()
                    && actual.plan().duration() == plan.ticks()
                    && ItemStack.matches(actual.plan().result(), plan.result()), "Forging mismatch for " + path);
        }
        var plate = find(plans, "forging/plate");
        test.assertTrue(plate.result().getCount() == 2 && plate.slots().get(0).get(0).getCount() == 2,
                "Lost plate batch size");
        plate.slots().get(0).get(0).shrink(1);
        test.assertTrue(find(WorkshopJeiPlans.recipes(test.getLevel()), "forging/plate")
                .slots().get(0).get(0).getCount() == 2, "Display mutated ingredient");
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void jeiWorkshopAssemblyExamplesSettle(GameTestHelper test) {
        test.setBlock(BlockPos.ZERO, PyrionForgeMachineRegistries.ASSEMBLY_TABLE);
        var table = (AssemblyTableBlockEntity) test.getBlockEntity(BlockPos.ZERO);
        var plans = WorkshopJeiPlans.tables(test.getLevel());
        for (String path : List.of("forging/driven_sword", "jei/reinforce/driven_sword",
                "jei/repair/driven_sword", "jei/spring/driven_sword")) {
            Plan plan = find(plans, path);
            var inventory = table.inventory();
            for (int i = 0; i < inventory.getSlots(); i++) inventory.setStackInSlot(i, ItemStack.EMPTY);
            inventory.setStackInSlot(WorkshopMachine.INPUT, plan.slots().get(0).get(0).copy());
            for (int i = 1; i < plan.slots().size(); i++) {
                inventory.setStackInSlot(AssemblyTableBlockEntity.materialSlot(9 - i), plan.slots().get(i).get(0).copy());
            }
            var actual = DrivenEquipmentAssembly.find(table);
            test.assertTrue(actual != null && actual.ticks() == plan.ticks() && actual.cost() == plan.fluid()
                    && ItemStack.matches(actual.result(), plan.result()), "Assembly mismatch for " + path);
        }
        test.succeed();
    }
}

package dev.kansamu.pyrion;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RepairDisplayGameTest {
    @GameTest(template = "kiln_test")
    public static void repairPagesMatchAssembly(GameTestHelper test) {
        var pages = AssemblyDisplay.repairs(test.getLevel());
        test.assertTrue(pages.size() == 2, "Expected separate spring and gem pages");
        var gems = Set.of(RegionalCraft.Gem.WIND.item.get(), RegionalCraft.Gem.ICE.item.get(),
                RegionalCraft.Gem.GARNET.item.get());
        var plain = new HashSet<Item>();
        var reinforced = new HashSet<Item>();
        boolean half = false;
        for (var page : pages) {
            test.assertTrue(!page.examples().isEmpty() && page.repair() && page.cost() == 250
                    && page.operation() == EquipmentAssembly.Operation.ASSEMBLE, "Wrong repair page");
            boolean full = !page.examples().getFirst().gem().isEmpty();
            for (var example : page.examples()) {
                var gear = example.gear();
                boolean strong = GearCharge.reinforced(gear);
                test.assertTrue(gear.isDamaged() && example.material().is(Pyrion.REED_SPRING.get())
                        && example.returned().isEmpty() && (full ? gems.contains(example.gem().getItem())
                        : example.gem().isEmpty() && strong), "Invalid linked repair inputs " + example);
                var expected = gear.copy();
                expected.setDamageValue(full ? 0 : gear.getDamageValue() - gear.getMaxDamage() / 2);
                test.assertTrue(ItemStack.matches(expected, example.result()), "Wrong repair output " + example);
                if (gear.is(DrivenTools.PICKAXE.get())) {
                    if (full) (strong ? reinforced : plain).add(example.gem().getItem());
                    else half = true;
                }

                var table = new EquipmentAssembly();
                table.setInput(0, gear);
                table.setInput(5, example.material());
                table.setInput(6, example.gem());
                var preview = table.preview(test.getLevel());
                test.assertTrue(preview.cost() == page.cost() && ItemStack.matches(preview.result(), example.result()),
                        "Preview differs from JEI " + example);

                // A fitted core stays on the repaired item, never in the return tray.
                var core = new ItemStack(InlayCore.AMPLIFY.get());
                table.setInput(0, GearModule.with(gear, core));
                table.fill(page.cost(), false);
                test.assertTrue(table.start(test.getLevel(), page.operation()), "Repair rejected " + example);
                for (int i = 0; i < 160 && table.active(); i++) table.tick(test.getLevel(), 32, false);
                test.assertTrue(!table.active() && table.stored() == 0 && table.item(5).isEmpty()
                        && table.item(6).isEmpty() && table.item(EquipmentAssembly.RETURN).isEmpty()
                        && ItemStack.matches(table.item(EquipmentAssembly.OUTPUT), GearModule.with(expected, core)),
                        "Repair settlement differs from JEI " + example);
            }
        }
        test.assertTrue(half && plain.equals(gems) && reinforced.equals(gems), "Incomplete pickaxe repairs");
        test.succeed();
    }
}

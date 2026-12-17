package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class AssemblyGameTest {
    /** Transfer one batch from the supplied stock and run the server clock at crank speed. */
    static ItemStack assemble(GameTestHelper test, EquipmentAssembly machine, int cost, ItemStack... inputs) {
        var level = test.getLevel();
        int before = machine.stored();
        for (int slot = inputs.length - 1; slot >= 0; slot--) {
            var stack = inputs[slot];
            test.assertTrue(machine.item(slot).isEmpty() && !stack.isEmpty()
                    && machine.setInput(slot, stack.split(stack.getCount())), "Assembly rejected slot " + slot);
        }
        test.assertTrue(machine.preview(level).cost() == cost && machine.start(level), "Could not start equipment assembly");
        for (int tick = 0; tick < 160; tick++) machine.tick(level, 32, false);
        var result = machine.removeItem(EquipmentAssembly.OUTPUT, 1);
        test.assertTrue(!result.isEmpty() && !machine.active() && machine.stored() == before - cost,
                "Incorrect assembly settlement");
        return result;
    }

    private static EquipmentAssembly prepare(Item base, boolean armor) {
        var machine = new EquipmentAssembly();
        machine.setInput(0, new ItemStack(base));
        if (armor) {
            machine.setInput(2, new ItemStack(Pyrion.FOCUS.get()));
            machine.setInput(4, new ItemStack(Pyrion.STEEL_PLATE.get(), 3));
            machine.setInput(5, new ItemStack(Pyrion.GOLEM_CORE.get(), 2));
            machine.setInput(6, new ItemStack(Pyrion.STEEL_PLATE.get()));
        } else {
            machine.setInput(1, new ItemStack(Pyrion.RING_RESIN.get()));
            machine.setInput(5, new ItemStack(Pyrion.DRIVE_CORE.get()));
            machine.setInput(9, new ItemStack(Pyrion.GLOW_AMBER.get()));
        }
        return machine;
    }

    @GameTest(template = "kiln_test")
    public static void moduleSwapAndRemoval(GameTestHelper test) {
        var level = test.getLevel();
        var registry = level.registryAccess();
        var table = new EquipmentAssembly();
        var valve = new ItemStack(Pyrion.METERING_VALVE.get());
        valve.set(DataComponents.CUSTOM_NAME, Component.literal("West"));
        var base = new ItemStack(SteelGear.DRIVEN_CHEST.get());
        base.setDamageValue(42);
        table.setInput(0, base);
        table.setInput(3, valve);
        table.fill(99, false);
        test.assertTrue(!table.start(level, EquipmentAssembly.Operation.INSTALL), "Installed without fluid");
        table.fill(101, false);
        test.assertTrue(table.start(level, EquipmentAssembly.Operation.INSTALL), "Valve refused");
        for (int t = 0; t < 39; t++) table.tick(level, 32, false);
        test.assertTrue(table.active() && table.stored() == 200 && table.progress() == 39 * 128,
                "Module installation must run two seconds at 32 RPM and charge only on completion");
        table.tick(level, 32, false);
        var fitted = table.removeItem(10, 1);
        test.assertTrue(GearCharge.cost(fitted, 10) == 8 && table.stored() == 100 && fitted.getDamageValue() == 42,
                "Valve cost, saved gear or assembly cost");
        table.setInput(0, fitted);
        test.assertTrue(!table.start(level), "An ordinary start removed the fitted module");
        table.setInput(7, new ItemStack(Pyrion.RESERVE_CELL.get()));
        test.assertTrue(table.start(level, EquipmentAssembly.Operation.SWAP), "Swap refused");
        table.tick(level, 64, false);
        table.load(table.save(registry), registry);
        for (int t = 0; t < 18; t++) table.tick(level, 64, false);
        test.assertTrue(table.active() && table.progress() == 19 * 256, "Swap did not resume its own clock");
        table.tick(level, 64, false);
        var expanded = table.removeItem(10, 1);
        table.setInput(0, expanded);
        table.load(table.save(registry), registry);
        test.assertTrue(!table.start(level, EquipmentAssembly.Operation.REMOVE) && table.stored() == 0
                && ItemStack.matches(table.removeItem(EquipmentAssembly.RETURN, 1), valve)
                && GearCharge.cost(expanded, 10) == 10 && GearCharge.capacity(expanded) == 1500,
                "Swap lost the old module or stacked bonuses");
        var fluid = new net.neoforged.neoforge.fluids.capability.templates.FluidTank(1500);
        fluid.setFluid(new net.neoforged.neoforge.fluids.FluidStack(Pyrion.SOURCE.get(), 1500));
        GearCharge.refill(expanded, fluid);
        table.setInput(0, expanded);
        test.assertTrue(GearCharge.stored(expanded) == 1500 && !table.start(level, EquipmentAssembly.Operation.REMOVE),
                "Removing a full cell would delete fluid");
        GearCharge.spend(expanded, 500, 10);
        table.setInput(0, expanded);
        test.assertTrue(table.start(level, EquipmentAssembly.Operation.REMOVE), "Removal required fluid");
        for (int t = 0; t < 20; t++) table.tick(level, 64, false);
        var bare = table.removeItem(10, 1);
        test.assertTrue(GearCharge.stored(bare) == 1000 && GearModule.installed(bare).isEmpty()
                && table.removeItem(EquipmentAssembly.RETURN, 1).is(Pyrion.RESERVE_CELL.get())
                && table.removeItem(EquipmentAssembly.RETURN, 1).isEmpty(), "Removal settlement");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void assemblyGearRecipes(GameTestHelper test) {
        var level = test.getLevel();
        var bases = List.of(SteelGear.HELMET, SteelGear.CHEST, SteelGear.LEGS, SteelGear.BOOTS,
                SteelGear.SWORD, SteelGear.PICKAXE, SteelGear.AXE, SteelGear.SHOVEL, SteelGear.HOE, PyrionShield.STEEL,
                HuntingGear.SPEAR, HuntingGear.BOW, HuntingGear.CROSSBOW);
        var outputs = List.of(SteelGear.DRIVEN_HELMET, SteelGear.DRIVEN_CHEST, SteelGear.DRIVEN_LEGS, SteelGear.DRIVEN_BOOTS,
                DrivenTools.SWORD, DrivenTools.PICKAXE, DrivenTools.AXE, DrivenTools.SHOVEL, DrivenTools.HOE, PyrionShield.DRIVEN,
                HuntingGear.DRIVEN_SPEAR, HuntingGear.DRIVEN_BOW, HuntingGear.DRIVEN_CROSSBOW);
        var enchantment = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING);
        for (int i = 0; i < bases.size(); i++) {
            boolean armor = i < 4;
            int cost = armor ? 1000 : 750;
            var machine = prepare(bases.get(i).get(), armor);
            var base = machine.item(0);
            base.set(DataComponents.CUSTOM_NAME, Component.literal("Grove"));
            base.enchant(enchantment, 2);
            base.setDamageValue(19);
            if (base.is(HuntingGear.CROSSBOW.get())) {
                base.set(DataComponents.CHARGED_PROJECTILES, net.minecraft.world.item.component.ChargedProjectiles.of(new ItemStack(Items.ARROW)));
            }
            machine.setInput(0, base);
            var preview = machine.preview(level);
            test.assertTrue(preview.result().is(outputs.get(i).get()) && preview.cost() == cost
                    && preview.missing() == cost && machine.item(10).isEmpty() && !machine.start(level), "Bad preview " + i);
            machine.fill(4000, false);
            test.assertTrue(machine.start(level) && !machine.start(level), "Repeated start " + i);
            int rpm = switch (i) {
                case 0 -> 16;
                case 1 -> -64;
                case 2 -> 128;
                default -> 32;
            };
            int ticks = switch (i) {
                case 0 -> 320;
                case 1, 2 -> 80;
                default -> 160;
            };
            for (int tick = 1; tick < ticks; tick++) machine.tick(level, rpm, false);
            test.assertTrue(machine.active() && machine.item(10).isEmpty() && machine.stored() == 4000
                    && machine.item(0).getDamageValue() == 19, "Early settlement " + i);
            machine.tick(level, rpm, false);
            var result = machine.item(10);
            test.assertTrue(result.is(outputs.get(i).get()) && result.getCount() == 1 && result.getDamageValue() == 19
                    && result.getEnchantments().getLevel(enchantment) == 2 && result.getHoverName().getString().equals("Grove")
                    && GearCharge.stored(result) == 0, "Lost gear components " + i);
            if (base.is(HuntingGear.CROSSBOW.get())) {
                test.assertTrue(result.get(DataComponents.CHARGED_PROJECTILES).contains(Items.ARROW), "Lost a loaded arrow");
            }
            test.assertTrue(!machine.active() && machine.stored() == 4000 - cost && machine.item(0).isEmpty()
                    && machine.item(5).getCount() == (armor ? 1 : 0) && machine.item(4).getCount() == (armor ? 2 : 0)
                    && machine.item(6).isEmpty() && machine.item(2).isEmpty() && machine.item(1).isEmpty()
                    && machine.item(9).isEmpty(), "Incorrect consumption " + i);
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void assemblyLockAndResume(GameTestHelper test) {
        var level = test.getLevel();
        var registry = level.registryAccess();
        var machine = prepare(SteelGear.CHEST.get(), true);
        machine.fill(999, false);
        test.assertTrue(machine.preview(level).missing() == 1 && !machine.start(level), "Underfunded job");
        test.assertTrue(machine.fill(5000, true) == 3001 && machine.stored() == 999
                && machine.fill(5000, false) == 3001, "Tank simulation or capacity");
        machine.setInput(5, new ItemStack(Pyrion.DRIVE_CORE.get()));
        test.assertTrue(!machine.start(level), "Wrong core");
        machine.setInput(5, new ItemStack(Pyrion.GOLEM_CORE.get(), 2));
        machine.setInput(8, new ItemStack(Items.DIRT));
        test.assertTrue(!machine.start(level), "Unrelated material");
        machine.removeItem(8, 1);
        machine.removeItem(6, 1);
        machine.setInput(4, new ItemStack(Pyrion.STEEL_PLATE.get()));
        test.assertTrue(!machine.start(level), "Missing plate");
        machine.setInput(4, new ItemStack(Pyrion.STEEL_PLATE.get(), 4));
        test.assertTrue(machine.start(level) && !machine.setInput(0, ItemStack.EMPTY) && machine.removeItem(5, 1).isEmpty(),
                "Unlocked inputs");
        machine.item(5).shrink(2);
        machine.preview(level).result().setDamageValue(15);
        machine.tick(level, 31.5f, false);
        machine.tick(level, 32, true);
        machine.tick(level, 0, false);
        machine.tick(level, Float.NaN, false);
        var saved = machine.save(registry);
        var restored = new EquipmentAssembly();
        restored.load(saved, registry);
        test.assertTrue(restored.active() && restored.progress() == 31 && !restored.tick(level, 0, false)
                && restored.item(5).getCount() == 2 && restored.stored() == 4000, "Pause or restore lost work");
        restored.tick(level, -32.5f, false);
        for (int tick = 0; tick < 79; tick++) restored.tick(level, 64, false);
        test.assertTrue(restored.item(10).is(SteelGear.DRIVEN_CHEST.get()) && restored.item(10).getDamageValue() == 0
                && restored.item(4).getCount() == 2 && restored.stored() == 3000, "Fractional work or stacked plates");
        restored.load(restored.save(registry), registry);
        restored.setInput(0, new ItemStack(SteelGear.CHEST.get()));
        restored.setInput(2, new ItemStack(Pyrion.FOCUS.get()));
        test.assertTrue(!restored.start(level) && !restored.tick(level, 64, false)
                && restored.removeItem(10, 1).is(SteelGear.DRIVEN_CHEST.get()) && restored.removeItem(10, 1).isEmpty()
                && !restored.tick(level, 64, false) && restored.stored() == 3000, "Repeated settlement or pickup");
        saved.getCompound("Definition").putInt("pyrion", 1);
        restored.load(saved, registry);
        restored.tick(level, 64, false);
        test.assertTrue(!restored.active() && restored.progress() == 0 && restored.item(10).isEmpty()
                && restored.item(0).is(SteelGear.CHEST.get()) && restored.stored() == 4000, "Resumed incompatible job");
        test.succeed();
    }
}

package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPatterns;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class GearContinuityGameTest {
    private static ItemStack named(InlayCore core) {
        var stack = new ItemStack(core.get());
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Spare " + core.name()));
        return stack;
    }

    private static ItemStack finish(GameTestHelper test, EquipmentAssembly job, EquipmentAssembly.Operation op, int cost) {
        var level = test.getLevel();
        var preview = job.preview(level);
        int balance = job.stored();
        test.assertTrue(preview.cost() == cost && job.start(level, op), "Cannot start " + op);
        job.tick(level, 64, false);
        job.load(job.save(level.registryAccess()), level.registryAccess());
        for (int i = 0; i < 120 && job.active(); i++) job.tick(level, 64, false);
        var result = job.removeItem(EquipmentAssembly.OUTPUT, 1);
        test.assertTrue(!result.isEmpty() && ItemStack.matches(result, preview.result())
                && job.stored() == balance - cost && job.item(0).isEmpty()
                && job.item(EquipmentAssembly.OUTPUT).isEmpty(), "Incorrect settlement after reload " + op);
        return result;
    }

    @GameTest(template = "kiln_test")
    public static void fittedArmorConversionAndReinforcement(GameTestHelper test) {
        var registry = test.getLevel().registryAccess();
        var old = named(InlayCore.FLIGHT);
        var base = GearModule.with(new ItemStack(SteelGear.CHEST.get()), old);
        var trim = new ArmorTrim(registry.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(TrimMaterials.DIAMOND),
                registry.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.COAST));
        base.set(DataComponents.TRIM, trim);
        base.set(DataComponents.REPAIR_COST, 3);
        base.set(DataComponents.CUSTOM_NAME, Component.literal("Loft"));
        base.enchant(registry.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 2);
        base.setDamageValue(137);
        var job = new EquipmentAssembly();
        job.setInput(0, base);
        job.setInput(1, new ItemStack(Pyrion.STEEL_PLATE.get(), 2));
        job.setInput(2, new ItemStack(Pyrion.GOLEM_CORE.get()));
        job.setInput(3, new ItemStack(Pyrion.FOCUS.get()));
        job.fill(1000, false);
        var driven = finish(test, job, EquipmentAssembly.Operation.ASSEMBLE, 1000);
        test.assertTrue(driven.is(SteelGear.DRIVEN_CHEST.get()) && GearCharge.stored(driven) == 0
                && GearCharge.capacity(driven) == 1000 && ItemStack.matches(old, GearModule.installed(driven))
                && job.item(EquipmentAssembly.RETURN).isEmpty(), "Conversion lost core or created fuel");
        var tank = new FluidTank(1600);
        tank.setFluid(new FluidStack(Pyrion.SOURCE.get(), 1600));
        GearCharge.refill(driven, tank);
        job.setInput(0, driven);
        job.setInput(1, new ItemStack(RegionalCraft.STEEL.get(), 2));
        var result = finish(test, job, EquipmentAssembly.Operation.ASSEMBLE, 0);
        test.assertTrue(job.item(1).getCount() == 1 && job.item(EquipmentAssembly.RETURN).isEmpty()
                && GearCharge.capacity(result) == 1500 && GearCharge.stored(result) == 1000
                && result.getDamageValue() == 137 && result.getMaxDamage() == driven.getMaxDamage()
                && result.getEnchantments().equals(base.getEnchantments()) && trim.equals(result.get(DataComponents.TRIM))
                && result.getHoverName().equals(base.getHoverName()) && result.get(DataComponents.REPAIR_COST) == 3
                && ItemStack.matches(old, GearModule.installed(result)), "Reinforcement changed gear or payment");
        GearCharge.refill(result, tank);
        test.assertTrue(GearCharge.stored(result) == 1500 && tank.getFluidAmount() == 100, "Wrong refill debit");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void loadedCrossbowRepairAndSwap(GameTestHelper test) {
        var old = named(InlayCore.CHAIN);
        var next = named(InlayCore.SPREAD);
        var bow = GearCharge.reinforce(GearModule.with(new ItemStack(HuntingGear.DRIVEN_CROSSBOW.get()), old));
        bow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStack(Items.FIREWORK_ROCKET)));
        bow.set(DataComponents.CUSTOM_NAME, Component.literal("East"));
        bow.setDamageValue(1700);
        var tank = new FluidTank(1401);
        tank.setFluid(new FluidStack(Pyrion.SOURCE.get(), 1401));
        GearCharge.refill(bow, tank);
        var job = new EquipmentAssembly();
        job.setInput(0, bow);
        job.setInput(1, new ItemStack(Pyrion.REED_SPRING.get()));
        job.fill(350, false);
        var repaired = finish(test, job, EquipmentAssembly.Operation.ASSEMBLE, 250);
        var expected = bow.copy();
        expected.setDamageValue(500);
        test.assertTrue(ItemStack.matches(expected, repaired) && job.item(1).isEmpty()
                && job.item(EquipmentAssembly.RETURN).isEmpty(), "Spring changed more than damage");
        job.setInput(0, repaired);
        job.setInput(1, next);
        var result = finish(test, job, EquipmentAssembly.Operation.SWAP, 100);
        test.assertTrue(ItemStack.matches(GearModule.with(expected, next), result) && job.item(1).isEmpty()
                && GearCharge.stored(result) == 1401 && GearCharge.capacity(result) == 1500
                && ItemStack.matches(old, job.removeItem(EquipmentAssembly.RETURN, 1))
                && job.item(EquipmentAssembly.RETURN).isEmpty(), "Swap changed load, reserve or core balance");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void invalidOrChangedSocketCannotPayOut(GameTestHelper test) {
        var level = test.getLevel();
        var items = NonNullList.withSize(EquipmentAssembly.RETURN + 1, ItemStack.EMPTY);
        var job = new EquipmentAssembly(items);
        var pick = new ItemStack(DrivenTools.PICKAXE.get());
        var old = named(InlayCore.CHAIN);
        var next = named(InlayCore.SPREAD);
        var invalid = pick.copy();
        invalid.set(Pyrion.MODULE.get(), ItemContainerContents.fromItems(List.of(old, next)));
        job.setInput(0, invalid);
        test.assertTrue(!job.start(level, EquipmentAssembly.Operation.REMOVE) && ItemStack.matches(invalid, job.item(0)),
                "Removal would discard the second core");
        job.setInput(0, GearModule.with(pick, old));
        job.setInput(1, next);
        job.fill(100, false);
        test.assertTrue(job.start(level, EquipmentAssembly.Operation.SWAP), "Valid swap refused");
        items.set(0, pick.copy());
        for (int i = 0; i < 20; i++) job.tick(level, 64, false);
        test.assertTrue(!job.active() && job.stored() == 100 && ItemStack.matches(job.item(0), pick)
                && ItemStack.matches(job.item(1), next) && job.item(EquipmentAssembly.OUTPUT).isEmpty()
                && job.item(EquipmentAssembly.RETURN).isEmpty(), "Stale swap returned a missing core");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void craftingCannotEraseNameOrEnchantment(GameTestHelper test) {
        var level = test.getLevel();
        var recipe = new RepairItemRecipe(CraftingBookCategory.MISC);
        var plain = new ItemStack(DrivenTools.PICKAXE.get());
        plain.setDamageValue(1300);
        var named = plain.copy();
        named.set(DataComponents.CUSTOM_NAME, Component.literal("West"));
        var enchanted = plain.copy();
        enchanted.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.UNBREAKING), 1);
        for (var gear : List.of(named, enchanted)) {
            var input = CraftingInput.of(2, 1, List.of(plain, gear));
            test.assertTrue(!recipe.matches(input, level) && recipe.assemble(input, level.registryAccess()).isEmpty(),
                    "Crafting allowed destructive repair");
        }
        test.succeed();
    }
}

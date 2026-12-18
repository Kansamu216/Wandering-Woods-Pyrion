package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.item.armortrim.TrimMaterials;
import net.minecraft.world.item.armortrim.TrimPatterns;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class GearRepairGameTest {
    private static ItemStack pick() {
        var pick = new ItemStack(DrivenTools.PICKAXE.get());
        pick.setDamageValue(1300);
        return pick;
    }

    private static ItemStack chargedPick() {
        var pick = pick();
        var tank = new FluidTank(500);
        tank.setFluid(new FluidStack(Pyrion.SOURCE.get(), 500));
        GearCharge.refill(pick, tank);
        return pick;
    }

    private static ItemStack fittedPick() {
        var core = new ItemStack(InlayCore.AMPLIFY.get());
        core.set(DataComponents.CUSTOM_NAME, Component.literal("West"));
        var pick = GearCharge.reinforce(GearModule.with(chargedPick(), core));
        pick.setDamageValue(1500);
        return pick;
    }

    @GameTest(template = "kiln_test")
    public static void inventoryAndWorkbenchProtectBothInputs(GameTestHelper test) {
        var level = test.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RepairTest"));
        var table = new CraftingMenu(1, player.getInventory(),
                ContainerLevelAccess.create(level, test.absolutePos(new BlockPos(2, 2, 2))));
        var fitted = fittedPick();
        var second = GearModule.with(pick(), new ItemStack(InlayCore.CHAIN.get()));
        var empty = chargedPick();
        test.assertTrue(GearCharge.spend(empty, 500, 1), "Missing initial fuel");
        for (AbstractContainerMenu menu : List.of(player.inventoryMenu, table)) {
            int last = menu == table ? 9 : 4;
            menu.getSlot(1).set(empty.copy());
            menu.getSlot(last).set(pick());
            var result = menu.getSlot(0).getItem();
            test.assertTrue(result.is(DrivenTools.PICKAXE.get()) && result.getDamageValue() == 710,
                    "Plain repair failed after spending the final charge in slot " + last);
            for (var other : List.of(pick(), second)) {
                for (var pair : List.of(List.of(fitted, other), List.of(other, fitted))) {
                    menu.getSlot(1).set(pair.getFirst().copy());
                    menu.getSlot(last).set(pair.getLast().copy());
                    test.assertTrue(!menu.getSlot(0).hasItem()
                            && ItemStack.matches(menu.getSlot(1).getItem(), pair.getFirst())
                            && ItemStack.matches(menu.getSlot(last).getItem(), pair.getLast()),
                            "Unsafe repair preview or changed inputs in slot " + last);
                }
            }
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void repairRecipeRejectsEachComponentAlone(GameTestHelper test) {
        var level = test.getLevel();
        var registry = level.registryAccess();
        var recipe = new RepairItemRecipe(CraftingBookCategory.MISC);
        var trimmed = new ItemStack(SteelGear.CHEST.get());
        trimmed.set(DataComponents.TRIM, new ArmorTrim(
                registry.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(TrimMaterials.DIAMOND),
                registry.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(TrimPatterns.COAST)));
        var loaded = new ItemStack(HuntingGear.DRIVEN_CROSSBOW.get());
        loaded.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStack(Items.FIREWORK_ROCKET)));
        for (var gear : List.of(chargedPick(), GearModule.with(pick(), new ItemStack(InlayCore.CHAIN.get())),
                GearCharge.reinforce(pick()), GearCharge.reinforce(new ItemStack(SteelGear.DRIVEN_CHEST.get())),
                GearCharge.reinforce(new ItemStack(PyrionShield.DRIVEN.get())), trimmed, loaded)) {
            var plain = new ItemStack(gear.getItem());
            for (var pair : List.of(List.of(plain, gear), List.of(gear, plain))) {
                var input = CraftingInput.of(2, 1, pair);
                test.assertTrue(!recipe.matches(input, level) && recipe.assemble(input, registry).isEmpty(),
                        "Direct repair discarded " + gear.getComponentsPatch());
            }
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void anvilAndGrindstonePreservePrimaryOnly(GameTestHelper test) {
        var inventory = test.makeMockPlayer(GameType.SURVIVAL).getInventory();
        var anvil = new AnvilMenu(1, inventory);
        var grindstone = new GrindstoneMenu(2, inventory);
        var fitted = fittedPick();
        for (AbstractContainerMenu menu : List.of(anvil, grindstone)) {
            menu.getSlot(0).set(fitted.copy());
            menu.getSlot(1).set(pick());
            checkRepair(test, fitted, menu.getSlot(2).getItem());
            menu.getSlot(1).set(GearModule.with(pick(), new ItemStack(InlayCore.CHAIN.get())));
            test.assertTrue(!menu.getSlot(2).hasItem(), "Two cores merged or previous result stayed available");
            menu.getSlot(0).set(pick());
            menu.getSlot(1).set(fitted.copy());
            test.assertTrue(!menu.getSlot(2).hasItem() && ItemStack.matches(menu.getSlot(1).getItem(), fitted),
                    "Sacrificed the upgraded donor");
        }
        anvil.getSlot(0).set(fitted.copy());
        anvil.getSlot(1).set(new ItemStack(SteelGear.INGOT.get()));
        checkRepair(test, fitted, anvil.getSlot(2).getItem());
        var enchanted = fitted.copy();
        enchanted.enchant(test.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.UNBREAKING), 1);
        grindstone.getSlot(0).set(ItemStack.EMPTY);
        grindstone.getSlot(1).set(enchanted);
        test.assertTrue(ItemStack.matches(grindstone.getSlot(2).getItem(), fitted), "Lost data on single-item disenchant");
        test.succeed();
    }

    private static void checkRepair(GameTestHelper test, ItemStack input, ItemStack result) {
        var expected = input.copy();
        expected.setDamageValue(result.getDamageValue());
        expected.set(DataComponents.REPAIR_COST, result.get(DataComponents.REPAIR_COST));
        test.assertTrue(result.getDamageValue() < input.getDamageValue() && ItemStack.matches(result, expected),
                "Repair failed to preserve the primary tool's components");
    }
}

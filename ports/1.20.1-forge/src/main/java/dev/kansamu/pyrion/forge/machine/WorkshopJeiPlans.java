package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.common.state.ChargeRules;
import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.equipment.ForgeEquipmentState;
import dev.kansamu.pyrion.forge1201.state.ForgeItemStateAdapter;
import dev.kansamu.pyrion.recipes.forge1201.ForgeForgingRecipe;
import dev.kansamu.pyrion.recipes.forge1201.PyrionForgeRecipeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

/** Display snapshots are rebuilt from the current recipe sync. No JEI or client linkage. */
public final class WorkshopJeiPlans {
    private WorkshopJeiPlans() {}

    public record Plan(ResourceLocation id, boolean assembly, List<List<ItemStack>> slots,
                       ItemStack result, int ticks, int fluid, String hint) {}

    public static List<Plan> recipes(Level level) {
        var plans = new ArrayList<Plan>();
        var recipes = level.getRecipeManager().getAllRecipesFor(PyrionForgeRecipeRegistries.FORGING_TYPE.get());
        for (ForgeForgingRecipe recipe : recipes) {
            ItemStack result = recipe.getResultItem(level.registryAccess());
            if (result.isEmpty() || recipe.ticks() <= 0 || recipe.pyrionCost() < 0) continue;
            boolean assembly = ForgingRecipeAccess.assemblyResult(result);
            if (!assembly && !ForgingRecipeAccess.forForge(recipe, result)) continue;
            if (assembly && (recipe.inputs().get(0).count() != 1 || result.getCount() != 1
                    || !ForgeEquipmentState.canUse(result))) continue;

            var slots = new ArrayList<List<ItemStack>>();
            for (int i = 0; i < recipe.inputs().size(); i++) {
                var material = recipe.inputs().get(i);
                boolean base = !assembly && i == 0;
                slots.add(Arrays.stream(material.ingredient().getItems())
                        .filter(stack -> !stack.isEmpty() && (!base || ForgingRecipeAccess.validBase(recipe, stack)))
                        .map(stack -> stack.copyWithCount(material.count())).toList());
            }
            if (slots.stream().anyMatch(List::isEmpty)) continue;
            plans.add(new Plan(recipe.getId(), assembly, List.copyOf(slots), result, recipe.ticks(), recipe.pyrionCost(),
                    assembly ? "assembly" : recipe.upgrade() ? "upgrade" : "forging"));
        }
        plans.sort(Comparator.comparing(Plan::id));
        return List.copyOf(plans);
    }

    public static List<Plan> tables(Level level) {
        var plans = new ArrayList<>(recipes(level));
        var gear = new LinkedHashMap<ResourceLocation, ItemStack>();
        for (Plan plan : plans) {
            if (plan.assembly()) gear.putIfAbsent(BuiltInRegistries.ITEM.getKey(plan.result().getItem()), plan.result());
        }
        for (var kind : List.of(WorkshopMachine.Kind.FORGING_TABLE, WorkshopMachine.Kind.ASSEMBLY_TABLE)) {
            boolean assembly = kind == WorkshopMachine.Kind.ASSEMBLY_TABLE;
            plans.add(new Plan(id("legacy/" + kind.id()), assembly,
                    List.of(List.of(new ItemStack(kind.input())), List.of(new ItemStack(kind.auxiliary()))),
                    new ItemStack(kind.output()), kind.duration(), 0, assembly ? "assembly" : "forging"));
        }
        gear.forEach((key, stack) -> modifications(plans, key.getPath(), stack));
        return List.copyOf(plans);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "jei/" + path);
    }

    // DrivenEquipmentAssembly.modify accepts reinforcement and two repairs. Only mutate example copies.
    private static void modifications(List<Plan> plans, String path, ItemStack gear) {
        ItemStack reinforced = gear.copy();
        var adapter = ForgeItemStateAdapter.INSTANCE;
        var state = ForgeEquipmentState.read(gear);
        adapter.write(reinforced, ChargeRules.reinforce(state.charge(), ForgeEquipmentState.REINFORCED_CAPACITY));
        adapter.writeUpgradeLevel(reinforced, 1);
        plans.add(new Plan(id("reinforce/" + path), true, List.of(List.of(gear.copy()),
                List.of(new ItemStack(PyrionForgeContentCoverageRegistries.STREAK_STEEL_INGOT.get()))),
                reinforced, 160, 0, "reinforce"));
        if (!gear.isDamageableItem()) return;
        var spring = List.of(new ItemStack(PyrionForgeRegistries.RING_SPRING.get()));
        var gems = List.of(new ItemStack(PyrionForgeContentCoverageRegistries.WIND_EYE.get()),
                new ItemStack(PyrionForgeContentCoverageRegistries.ICE_GEM.get()),
                new ItemStack(PyrionForgeContentCoverageRegistries.GARNET.get()));
        ItemStack damaged = gear.copy();
        damaged.setDamageValue(gear.getMaxDamage() / 2);
        plans.add(new Plan(id("repair/" + path), true, List.of(List.of(damaged), spring, gems),
                gear.copy(), 160, 250, "repair"));
        ItemStack worn = reinforced.copy();
        worn.setDamageValue(worn.getMaxDamage() / 2);
        plans.add(new Plan(id("spring/" + path), true, List.of(List.of(worn), spring),
                reinforced.copy(), 160, 250, "spring"));
    }
}

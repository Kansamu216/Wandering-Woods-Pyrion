package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.equipment.ForgeEquipmentState;
import dev.kansamu.pyrion.recipes.forge1201.ForgeForgingRecipe;
import dev.kansamu.pyrion.recipes.forge1201.PyrionForgeRecipeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;

import java.util.Arrays;

import static dev.kansamu.pyrion.forge.machine.WorkshopMachine.INPUT;
import static dev.kansamu.pyrion.forge.machine.WorkshopMachine.OUTPUT;

/** Builds a settlement without changing the table or its input stacks. */
final class DrivenEquipmentAssembly {
    private DrivenEquipmentAssembly() {}

    record Match(String id, ItemStack result, int ticks, int cost, int[] usage) {
        WorkshopMachine.ProcessingPlan plan() {
            FluidStack fluid = cost == 0 ? FluidStack.EMPTY
                    : new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), cost);
            return new WorkshopMachine.ProcessingPlan(result, ticks, 1, usage[0], fluid,
                    Arrays.copyOfRange(usage, 1, usage.length));
        }

        CompoundTag definition() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Recipe", id);
            tag.putInt("Ticks", ticks);
            tag.putInt("Cost", cost);
            tag.putIntArray("Usage", usage);
            tag.put("Product", result.save(new CompoundTag()));
            return tag;
        }
    }

    private static boolean driven(ItemStack stack) {
        if (!ForgeEquipmentState.canUse(stack)) return false;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return PyrionIds.MOD_ID.equals(id.getNamespace()) && id.getPath().startsWith("driven_");
    }

    private static boolean equipmentRecipe(Level level, ForgeForgingRecipe recipe) {
        if (recipe.inputs().get(0).count() != 1 || recipe.ticks() <= 0 || recipe.pyrionCost() < 0) return false;
        ItemStack result = recipe.getResultItem(level.registryAccess());
        return result.getCount() == 1 && driven(result);
    }

    static boolean accepts(AssemblyTableBlockEntity table, int slot, ItemStack stack) {
        Level level = table.getLevel();
        ItemStack base = slot == INPUT ? stack : table.getItem(INPUT);
        if (driven(base) || base.isEmpty()) {
            if (slot == INPUT) return stack.getCount() == 1;
            if (stack.is(PyrionForgeContentCoverageRegistries.STREAK_STEEL_INGOT.get())
                    || stack.is(PyrionForgeRegistries.RING_SPRING.get()) || repairGem(stack)) return true;
            if (!base.isEmpty()) return false;
        }
        if (level == null || base.getCount() > 1) return false;
        for (var recipe : level.getRecipeManager().getAllRecipesFor(PyrionForgeRecipeRegistries.FORGING_TYPE.get())) {
            if (!base.isEmpty() && !recipe.inputs().get(0).ingredient().test(base)) continue;
            if (equipmentRecipe(level, recipe) && grid(table, recipe, slot, stack) != null) return true;
        }
        return false;
    }

    static Match find(AssemblyTableBlockEntity table) {
        Level level = table.getLevel();
        ItemStack base = table.getItem(INPUT);
        if (level == null || base.getCount() != 1 || !table.getItem(OUTPUT).isEmpty()) return null;
        if (driven(base)) return modify(table, base);

        ForgeForgingRecipe best = null;
        int[] usage = null;
        for (var recipe : level.getRecipeManager().getAllRecipesFor(PyrionForgeRecipeRegistries.FORGING_TYPE.get())) {
            if (!recipe.inputs().get(0).ingredient().test(base) || !equipmentRecipe(level, recipe)) continue;
            if (best != null && recipe.getId().compareTo(best.getId()) >= 0) continue;
            int[] matched = grid(table, recipe, -1, ItemStack.EMPTY);
            if (matched != null) {
                best = recipe;
                usage = matched;
            }
        }
        if (best == null) return null;
        ItemStack result = best.getResultItem(level.registryAccess());
        inherit(base, result);
        return new Match(best.getId().toString(), result, best.ticks(), best.pyrionCost(), usage);
    }

    // Reserve one unit per occupied cell before drawing extras from stacks.
    // During insertion allow incomplete recipes, but never unrelated cells.
    private static int[] grid(AssemblyTableBlockEntity table, ForgeForgingRecipe recipe,
                              int inserting, ItemStack incoming) {
        int[] usage = new int[AssemblyTableBlockEntity.MATERIAL_COUNT];
        for (int i = 1; i < recipe.inputs().size(); i++) {
            var material = recipe.inputs().get(i);
            int needed = material.count();
            for (int cell = 0; cell < usage.length; cell++) {
                int slot = AssemblyTableBlockEntity.materialSlot(cell);
                ItemStack stack = slot == inserting ? incoming : table.getItem(slot);
                if (usage[cell] != 0 || stack.isEmpty() || !material.ingredient().test(stack)) continue;
                usage[cell] = 1;
                if (--needed < 0) return null;
            }
            if (inserting >= 0) continue;
            for (int cell = 0; needed > 0 && cell < usage.length; cell++) {
                ItemStack stack = table.getItem(AssemblyTableBlockEntity.materialSlot(cell));
                if (!material.ingredient().test(stack)) continue;
                int extra = Math.min(needed, stack.getCount() - usage[cell]);
                usage[cell] += extra;
                needed -= extra;
            }
            if (needed > 0) return null;
        }
        for (int cell = 0; cell < usage.length; cell++) {
            int slot = AssemblyTableBlockEntity.materialSlot(cell);
            if (usage[cell] == 0 && (slot == inserting || !table.getItem(slot).isEmpty())) return null;
        }
        return usage;
    }

    // GearCharge.inherit copies selected components only, never fuel, modules or arbitrary input NBT.
    private static void inherit(ItemStack base, ItemStack result) {
        boolean compatible = result.getItem() instanceof ArmorItem ? base.getItem() instanceof ArmorItem
                : result.getItem() instanceof TieredItem ? base.getItem() instanceof TieredItem
                : result.is(PyrionForgeEquipmentRegistries.DRIVEN_SHIELD)
                ? base.is(PyrionForgeEquipmentRegistries.PYRION_STEEL_SHIELD)
                : base.getItem().getClass() == result.getItem().getClass();
        if (!compatible) return;
        result.setDamageValue(base.getDamageValue());
        if (base.hasCustomHoverName()) result.setHoverName(base.getHoverName());
        copyTag(base, result, "Enchantments");
        copyTag(base, result, "RepairCost");
        if (result.getItem() instanceof ArmorItem) copyTag(base, result, "Trim");
        if (result.is(PyrionForgeEquipmentRegistries.DRIVEN_CROSSBOW)) {
            copyTag(base, result, "Charged");
            copyTag(base, result, "ChargedProjectiles");
        }
    }

    private static void copyTag(ItemStack base, ItemStack result, String key) {
        CompoundTag tag = base.getTag();
        if (tag != null && tag.contains(key)) result.getOrCreateTag().put(key, tag.get(key).copy());
    }

    private static boolean repairGem(ItemStack stack) {
        return stack.is(PyrionForgeContentCoverageRegistries.WIND_EYE.get())
                || stack.is(PyrionForgeContentCoverageRegistries.ICE_GEM.get())
                || stack.is(PyrionForgeContentCoverageRegistries.GARNET.get());
    }

    private static Match modify(AssemblyTableBlockEntity table, ItemStack base) {
        int[] usage = new int[AssemblyTableBlockEntity.MATERIAL_COUNT];
        boolean spring = false;
        ItemStack other = ItemStack.EMPTY;
        for (int cell = 0; cell < usage.length; cell++) {
            ItemStack stack = table.getItem(AssemblyTableBlockEntity.materialSlot(cell));
            if (stack.isEmpty()) continue;
            if (stack.is(PyrionForgeRegistries.RING_SPRING.get())) {
                if (spring) return null;
                spring = true;
            } else {
                if (!other.isEmpty()) return null;
                other = stack;
            }
            usage[cell] = 1;
        }
        ItemStack product = base.copy();
        boolean reinforced = ForgeEquipmentState.read(base).reinforced();
        if (spring) {
            if (!base.isDamaged() || (other.isEmpty() ? !reinforced : !repairGem(other))) return null;
            product.setDamageValue(other.isEmpty() ? Math.max(0, base.getDamageValue() - base.getMaxDamage() / 2) : 0);
            return new Match("pyrion:repair", product, 160, 250, usage);
        }
        if (reinforced || !other.is(PyrionForgeContentCoverageRegistries.STREAK_STEEL_INGOT.get())
                || !ForgeEquipmentState.reinforce(table.getLevel(), product)) return null;
        return new Match("pyrion:reinforce", product, 160, 0, usage);
    }
}

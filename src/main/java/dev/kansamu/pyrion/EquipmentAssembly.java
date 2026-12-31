package dev.kansamu.pyrion;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

/** Server-owned inventory and work clock. The owner marks changes dirty whenever a mutator succeeds. */
final class EquipmentAssembly {
    static final int EQUIPMENT = 0, OUTPUT = 10, PREVIEW = 11, RETURN = 12, CAPACITY = 4000, WORK = 5120;
    enum Operation { ASSEMBLE, INSTALL, REMOVE, SWAP }
    record Preview(ItemStack result, int cost, int missing) {}

    private final NonNullList<ItemStack> items;

    EquipmentAssembly() { this(NonNullList.withSize(RETURN + 1, ItemStack.EMPTY)); }

    EquipmentAssembly(NonNullList<ItemStack> items) { this.items = items; }
    private int stored;
    private double work;
    private String recipeId = "";
    private CompoundTag definition;
    private Match locked;

    static boolean isEquipment(ForgingPlan plan) {
        return GearCharge.accepts(plan.result());
    }

    boolean active() { return definition != null; }
    // Recipes specify ticks at native speed. Count shaft work before scaling so a
    // 240-tick job never gains a tick from accumulating rounded 5120/240 steps.
    static int duration(Operation operation, ForgingPlan plan) {
        if (plan != null) return plan.ticks;
        return operation == Operation.ASSEMBLE ? 160 : 40;
    }

    private int target() {
        if (locked == null) return WORK;
        var plan = locked.recipe == null ? null : locked.recipe.value();
        return duration(locked.operation, plan) * MechanicalDrive.RPM;
    }

    // The menu, moving clamps and old saves share the same 0..5120 progress scale.
    private double scaledWork() { return work * WORK / target(); }
    int progress() { return (int) scaledWork(); }

    private static double speed(float rpm) {
        return Float.isFinite(rpm) ? Math.min(Math.abs(rpm), 64) : 0;
    }

    double workRate(float rpm) {
        return locked == null ? 0 : speed(rpm) * WORK / target();
    }

    int stored() { return stored; }
    ItemStack item(int slot) { return items.get(slot).copy(); }

    boolean setInput(int slot, ItemStack stack) {
        if (active() || slot < EQUIPMENT || slot >= OUTPUT || stack.getCount() > stack.getMaxStackSize()) return false;
        if (slot == EQUIPMENT && stack.getCount() > 1) return false;
        items.set(slot, stack.copy());
        return true;
    }

    ItemStack removeItem(int slot, int amount) {
        if (active() || slot < EQUIPMENT || slot == PREVIEW || slot > RETURN || amount <= 0) return ItemStack.EMPTY;
        return items.get(slot).split(amount);
    }

    int fill(int amount, boolean simulate) {
        int accepted = Math.clamp(amount, 0, CAPACITY - stored);
        if (!simulate) stored += accepted;
        return accepted;
    }

    Preview preview(Level level) {
        var match = locked != null ? locked : find(level);
        if (match == null) return new Preview(ItemStack.EMPTY, 0, 0);
        return new Preview(match.product.copy(), match.cost, Math.max(0, match.cost - stored));
    }

    boolean start(Level level) {
        return start(level, Operation.ASSEMBLE);
    }

    boolean start(Level level, Operation requested) {
        if (level.isClientSide || active()) return false;
        var match = find(level);
        if (match == null || stored < match.cost || match.operation != requested) return false;
        definition = match.definition(level);
        recipeId = match.id();
        locked = match;
        work = 0;
        return true;
    }

    /** Returns true for any persistent state change, including completion and invalidation. */
    boolean tick(Level level, float rpm, boolean overloaded) {
        if (level.isClientSide || !active()) return false;
        if (locked == null || locked.recipe != null && level.getRecipeManager().byKey(locked.recipe.id()).orElse(null) != locked.recipe) {
            var match = find(level);
            if (match == null || stored < match.cost || !recipeId.equals(match.id())
                    || !definition.equals(match.definition(level))) {
                reset();
                return true;
            }
            // A loaded job holds normalized work until its saved recipe is validated.
            boolean restoring = locked == null;
            locked = match;
            if (restoring) work = work * target() / WORK;
        }
        double rate = speed(rpm);
        if (overloaded || rate == 0) return false;
        work += rate;
        if (work < target()) return true;

        // The block shares its live inventory with the menu. Never settle a stale preview.
        var current = find(level);
        if (current == null || !current.id().equals(recipeId) || current.cost != locked.cost
                || !java.util.Arrays.equals(current.usage, locked.usage)
                || !ItemStack.matches(current.product, locked.product)
                || !ItemStack.matches(current.returned, locked.returned)) {
            reset();
            return true;
        }

        for (int slot = EQUIPMENT; slot < OUTPUT; slot++) {
            if (locked.usage()[slot] > 0) items.get(slot).shrink(locked.usage()[slot]);
        }
        stored -= locked.cost;
        items.set(OUTPUT, locked.product);
        items.set(RETURN, locked.returned);
        reset();
        return true;
    }

    private void reset() {
        recipeId = "";
        definition = null;
        locked = null;
        work = 0;
    }

    CompoundTag save(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        for (int slot = EQUIPMENT; slot <= RETURN; slot++) {
            if (slot == PREVIEW) continue;
            if (!items.get(slot).isEmpty()) tag.put("Slot" + slot, items.get(slot).saveOptional(registries));
        }
        tag.putInt("Stored", stored);
        if (active()) {
            tag.putString("Recipe", recipeId);
            tag.put("Definition", definition.copy());
            tag.putDouble("Work", scaledWork());
        }
        return tag;
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        reset();
        for (int slot = EQUIPMENT; slot <= RETURN; slot++) {
            if (slot == PREVIEW) continue;
            items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
        stored = Math.clamp(tag.getInt("Stored"), 0, CAPACITY);
        double saved = tag.getDouble("Work");
        if (!items.get(OUTPUT).isEmpty() || !items.get(RETURN).isEmpty() || !(saved >= 0 && saved < WORK)
                || tag.getString("Recipe").isEmpty() || tag.getCompound("Definition").isEmpty()) return;
        recipeId = tag.getString("Recipe");
        definition = tag.getCompound("Definition").copy();
        work = saved;
    }

    private record Match(RecipeHolder<ForgingPlan> recipe, int[] usage, Operation operation,
                         int cost, ItemStack product, ItemStack returned) {
        String id() {
            return recipe != null ? recipe.id().toString() : "pyrion:module/" + operation.name().toLowerCase(java.util.Locale.ROOT);
        }
        CompoundTag definition(Level level) {
            if (recipe != null) return recipe.value().definition(level.registryAccess());
            var tag = new CompoundTag();
            tag.put("Product", product.save(level.registryAccess()));
            tag.put("Returned", returned.saveOptional(level.registryAccess()));
            tag.putInt("Cost", cost);
            return tag;
        }
    }

    static Operation operation(ItemStack input, ItemStack result) {
        if (!GearCharge.accepts(input) || result.isEmpty()) return Operation.ASSEMBLE;
        if (!GearCharge.reinforced(input) && GearCharge.reinforced(result)) return Operation.ASSEMBLE;
        if (result.getDamageValue() < input.getDamageValue()) return Operation.ASSEMBLE;
        if (!result.has(Pyrion.MODULE.get())) return Operation.REMOVE;
        return input.has(Pyrion.MODULE.get()) ? Operation.SWAP : Operation.INSTALL;
    }

    private static boolean isRepairGem(ItemStack stack) {
        return stack.is(RegionalCraft.Gem.WIND.item.get()) || stack.is(RegionalCraft.Gem.ICE.item.get())
                || stack.is(RegionalCraft.Gem.GARNET.item.get());
    }

    private static boolean validSocket(ItemStack base) {
        var contents = base.get(Pyrion.MODULE.get());
        if (contents == null) return true;
        var modules = contents.nonEmptyItems().iterator();
        if (!modules.hasNext()) return false;
        var core = modules.next();
        return !modules.hasNext() && core.getCount() == 1 && core.getItem() instanceof GearModule
                && !core.has(Pyrion.MODULE.get());
    }

    private Match module(ItemStack base) {
        var previous = GearModule.installed(base);
        var next = ItemStack.EMPTY;
        boolean spring = false;
        int[] usage = new int[OUTPUT];
        usage[EQUIPMENT] = 1;
        for (int slot = 1; slot < OUTPUT; slot++) {
            var stack = items.get(slot);
            if (stack.isEmpty()) continue;
            if (stack.is(Pyrion.REED_SPRING.get())) {
                if (spring) return null;
                spring = true;
            } else {
                if (!next.isEmpty()) return null;
                next = stack;
            }
            usage[slot] = 1;
        }
        if (spring) {
            if (!base.isDamaged()) return null;
            boolean fullRepair = !next.isEmpty();
            if (fullRepair ? !isRepairGem(next) : !GearCharge.reinforced(base)) return null;
            // Replace the worn spring without extracting the installed core or resetting the reservoir.
            var product = base.copy();
            product.setDamageValue(fullRepair ? 0 : Math.max(0, base.getDamageValue() - base.getMaxDamage() / 2));
            return new Match(null, usage, Operation.ASSEMBLE, 250, product, ItemStack.EMPTY);
        }
        if (next.is(RegionalCraft.STEEL.get())) {
            var product = GearCharge.reinforce(base);
            return product.isEmpty() ? null : new Match(null, usage, Operation.ASSEMBLE, 0, product, ItemStack.EMPTY);
        }
        if (!next.isEmpty() && (!(next.getItem() instanceof GearModule core) || !core.fits(base) || next.getCount() != 1
                || next.has(Pyrion.MODULE.get()) || next.is(previous.getItem()))) return null;
        if (next.isEmpty() && previous.isEmpty()) return null;
        var product = GearModule.with(base, next);
        return new Match(null, usage, operation(base, product), next.isEmpty() ? 0 : 100, product, previous.copy());
    }

    private Match find(Level level) {
        var base = items.get(EQUIPMENT);
        if (base.getCount() != 1 || !items.get(OUTPUT).isEmpty() || !items.get(RETURN).isEmpty()) return null;
        if (!validSocket(base)) return null;
        if (GearCharge.accepts(base)) return module(base);
        Match best = null;
        for (var recipe : ForgingPlan.plans(level)) {
            var plan = recipe.value();
            if (plan.inputs.getFirst().count() != 1 || !plan.allows(0, base)) continue;
            if (!isEquipment(plan) || plan.result().getCount() != 1) continue;
            var usage = matchGrid(plan);
            if (usage != null && (best == null || recipe.id().compareTo(best.recipe().id()) < 0)) {
                var product = plan.assemble(base);
                var previous = GearModule.installed(base);
                if (previous.getItem() instanceof GearModule core && (plan.result().has(Pyrion.MODULE.get())
                        || !core.fits(product) || !ItemStack.matches(previous, GearModule.installed(product)))) continue;
                best = new Match(recipe, usage, Operation.ASSEMBLE, plan.cost, product, ItemStack.EMPTY);
            }
        }
        return best;
    }

    // The forge lists material counts, not a grid pattern. Each occupied cell must contribute,
    // so two plates may flank the core or share a stack, and spare items stay in their cells.
    private int[] matchGrid(ForgingPlan plan) {
        int[] usage = new int[OUTPUT];
        usage[EQUIPMENT] = 1;
        for (int ingredient = 1; ingredient < plan.inputs.size(); ingredient++) {
            int needed = plan.inputs.get(ingredient).count();
            int available = 0;
            for (int slot = 1; slot < OUTPUT; slot++) {
                if (usage[slot] != 0 || !plan.allows(ingredient, items.get(slot))) continue;
                usage[slot] = 1;
                needed--;
                available += items.get(slot).getCount() - 1;
            }
            if (needed < 0 || available < needed) return null;
            for (int slot = 1; needed > 0 && slot < OUTPUT; slot++) {
                if (!plan.allows(ingredient, items.get(slot))) continue;
                int extra = Math.min(needed, items.get(slot).getCount() - usage[slot]);
                usage[slot] += extra;
                needed -= extra;
            }
        }
        for (int slot = 1; slot < OUTPUT; slot++) {
            if (usage[slot] == 0 && !items.get(slot).isEmpty()) return null;
        }
        return usage;
    }
}

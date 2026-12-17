package dev.kansamu.pyrion;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A sealed reservoir shared by driven tools and armour. Never copy fuel from a forge input. */
final class GearCharge {
    static final int CAPACITY = 1000;
    private static final String RESERVOIR = "pyrion_reservoir_mb";
    private static final String PULSE = "pyrion_last_pulse";

    static boolean accepts(ItemStack stack) {
        return stack.getItem() instanceof PyrionArmor || DrivenTools.isTool(stack)
                || stack.is(PyrionShield.DRIVEN.get()) || HuntingGear.driven(stack);
    }

    static void inherit(ItemStack input, ItemStack output) {
        copy(input, output, DataComponents.ENCHANTMENTS);
        copy(input, output, DataComponents.CUSTOM_NAME);
        copy(input, output, DataComponents.REPAIR_COST);
        if (output.getItem() instanceof PyrionArmor) copy(input, output, DataComponents.TRIM);
        if (output.is(HuntingGear.DRIVEN_CROSSBOW.get())) copy(input, output, DataComponents.CHARGED_PROJECTILES);
        output.setDamageValue(input.getDamageValue());
    }

    private static <T> void copy(ItemStack from, ItemStack to, DataComponentType<T> key) {
        T value = from.get(key);
        if (value != null) to.set(key, value);
    }

    static int capacity(ItemStack stack) {
        return GearModule.installed(stack).is(Pyrion.RESERVE_CELL.get()) ? CAPACITY + 500 : CAPACITY;
    }

    static int cost(ItemStack stack, int base) {
        return GearModule.installed(stack).is(Pyrion.METERING_VALVE.get()) ? base - base / 5 : base;
    }

    static int stored(ItemStack stack) {
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        // Read-only in the model and HUD hot paths. All writes go through CustomData.update.
        return Math.clamp(data.getUnsafe().getInt(RESERVOIR), 0, capacity(stack));
    }

    // Read both fields from the same equipment update. An uncharged item has no pulse.
    record State(int amount, float age) {}

    static State state(ItemStack stack, long tick, float partial) {
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).getUnsafe();
        long start = tag.getLong(PULSE);
        float age = tag.contains(PULSE) && start <= tick ? tick - start + partial : Float.POSITIVE_INFINITY;
        return new State(Math.clamp(tag.getInt(RESERVOIR), 0, capacity(stack)), age);
    }

    static void refill(ItemStack stack, IFluidHandler source) {
        if (!accepts(stack)) return;
        int current = stored(stack);
        int space = capacity(stack) - current;
        if (space <= 0) return;
        var request = new FluidStack(Pyrion.SOURCE.get(), space);
        var taken = source.drain(request, IFluidHandler.FluidAction.EXECUTE);
        if (!taken.isEmpty()) CustomData.update(DataComponents.CUSTOM_DATA, stack,
                tag -> tag.putInt(RESERVOIR, current + taken.getAmount()));
    }

    static boolean spend(ItemStack stack, int base, long tick) {
        if (!accepts(stack) || base <= 0) return false;
        int cost = cost(stack, base);
        int current = stored(stack);
        if (current < cost) return false;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putInt(RESERVOIR, current - cost);
            tag.putLong(PULSE, tick);
        });
        return true;
    }

    static Component readout(ItemStack stack) {
        return Component.translatable("pyrion.armor.amount", stored(stack), capacity(stack));
    }
}

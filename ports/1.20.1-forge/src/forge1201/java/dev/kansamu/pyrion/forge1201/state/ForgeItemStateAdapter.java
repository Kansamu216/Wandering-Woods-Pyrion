package dev.kansamu.pyrion.forge1201.state;

import dev.kansamu.pyrion.common.state.ChargeState;
import dev.kansamu.pyrion.common.state.ItemStateAdapter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** Forge 1.20.1 NBT implementation of the shared item-state boundary. */
public final class ForgeItemStateAdapter implements ItemStateAdapter<ItemStack> {
    public static final String REINFORCED_KEY = "pyrion_reinforced";
    public static final String RESERVOIR_KEY = "pyrion_reservoir";
    public static final String PULSE_KEY = "pyrion_last_pulse";

    @Override
    public ChargeState read(ItemStack stack, int baseCapacity) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return new ChargeState(0, baseCapacity, false, ChargeState.NO_PULSE);
        }
        boolean reinforced = tag.getBoolean(REINFORCED_KEY);
        int capacity = reinforced ? Math.max(baseCapacity, baseCapacity + 500) : baseCapacity;
        long pulse = tag.contains(PULSE_KEY) ? tag.getLong(PULSE_KEY) : ChargeState.NO_PULSE;
        return new ChargeState(tag.getInt(RESERVOIR_KEY), capacity, reinforced, pulse);
    }

    @Override
    public void write(ItemStack stack, ChargeState state) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putInt(RESERVOIR_KEY, state.amount());
        tag.putBoolean(REINFORCED_KEY, state.reinforced());
        if (state.lastPulse() == ChargeState.NO_PULSE) {
            tag.remove(PULSE_KEY);
        } else {
            tag.putLong(PULSE_KEY, state.lastPulse());
        }
    }
}

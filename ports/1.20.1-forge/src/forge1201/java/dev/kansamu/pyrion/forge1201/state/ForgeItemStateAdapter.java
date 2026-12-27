package dev.kansamu.pyrion.forge1201.state;

import dev.kansamu.pyrion.common.state.ChargeState;
import dev.kansamu.pyrion.common.state.ItemStateAdapter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Forge 1.20.1 NBT implementation of the shared item-state boundary. */
public final class ForgeItemStateAdapter implements ItemStateAdapter<ItemStack> {
    public static final String REINFORCED_KEY = "pyrion_reinforced";
    public static final String RESERVOIR_KEY = "pyrion_reservoir";
    public static final String PULSE_KEY = "pyrion_last_pulse";
    public static final String MODULE_SLOTS_KEY = "pyrion_module_slots";
    public static final String MODULES_KEY = "pyrion_modules";
    public static final String UPGRADE_LEVEL_KEY = "pyrion_upgrade_level";

    public static final ForgeItemStateAdapter INSTANCE = new ForgeItemStateAdapter();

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

    /** Reads the persisted module-slot count, falling back to the item default. */
    public int readModuleSlots(ItemStack stack, int defaultSlots) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(MODULE_SLOTS_KEY)) {
            return Math.max(0, defaultSlots);
        }
        return Math.max(0, Math.min(8, tag.getInt(MODULE_SLOTS_KEY)));
    }

    /** Reads module identifiers without exposing the mutable NBT list. */
    public List<String> readModules(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(MODULES_KEY, 9)) {
            return List.of();
        }
        ListTag stored = tag.getList(MODULES_KEY, 8);
        List<String> modules = new ArrayList<>(stored.size());
        for (int index = 0; index < stored.size(); index++) {
            String module = stored.getString(index).trim();
            if (!module.isEmpty() && !modules.contains(module)) {
                modules.add(module);
            }
        }
        return List.copyOf(modules);
    }

    /** Writes the module socket state as plain server-owned item NBT. */
    public void writeModules(ItemStack stack, int slots, List<String> modules) {
        CompoundTag tag = stack.getOrCreateTag();
        int normalizedSlots = Math.max(0, Math.min(8, slots));
        tag.putInt(MODULE_SLOTS_KEY, normalizedSlots);
        ListTag stored = new ListTag();
        if (modules != null) {
            for (String module : modules) {
                if (module == null) {
                    continue;
                }
                String normalized = module.trim();
                if (!normalized.isEmpty() && stored.size() < normalizedSlots) {
                    boolean duplicate = false;
                    for (int index = 0; index < stored.size(); index++) {
                        if (stored.getString(index).equals(normalized)) {
                            duplicate = true;
                            break;
                        }
                    }
                    if (!duplicate) {
                        stored.add(StringTag.valueOf(normalized));
                    }
                }
            }
        }
        tag.put(MODULES_KEY, stored);
    }

    public int readUpgradeLevel(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 0 : Math.max(0, Math.min(8, tag.getInt(UPGRADE_LEVEL_KEY)));
    }

    public void writeUpgradeLevel(ItemStack stack, int level) {
        stack.getOrCreateTag().putInt(UPGRADE_LEVEL_KEY, Math.max(0, Math.min(8, level)));
    }
}

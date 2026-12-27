package dev.kansamu.pyrion.forge.equipment;

import dev.kansamu.pyrion.common.state.ChargeRules;
import dev.kansamu.pyrion.common.state.ChargeState;
import dev.kansamu.pyrion.forge1201.state.ForgeItemStateAdapter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Server-owned Forge 1.20.1 equipment state.
 *
 * <p>The state is deliberately kept on the {@link ItemStack}. No capability,
 * player attachment, client singleton or registry mutation is needed to save
 * and restore it. Mutating methods take a level and refuse client-side calls,
 * which keeps charge and upgrade writes on the authoritative server path.</p>
 */
public final class ForgeEquipmentState {
    public static final int BASE_CAPACITY = 1_000;
    public static final int REINFORCED_CAPACITY = 1_500;
    public static final int MAX_UPGRADE_LEVEL = 1;

    private static final ForgeItemStateAdapter ADAPTER = ForgeItemStateAdapter.INSTANCE;

    private ForgeEquipmentState() {
    }

    public record Snapshot(ChargeState charge, int moduleSlots, List<String> modules, int upgradeLevel) {
        public Snapshot {
            charge = charge == null ? new ChargeState(0, 0, false, ChargeState.NO_PULSE) : charge;
            moduleSlots = Math.max(0, Math.min(8, moduleSlots));
            List<String> normalized = new ArrayList<>();
            if (modules != null) {
                for (String module : modules) {
                    if (module != null && !module.trim().isEmpty() && normalized.size() < moduleSlots) {
                        String value = module.trim();
                        if (!normalized.contains(value)) {
                            normalized.add(value);
                        }
                    }
                }
            }
            modules = List.copyOf(normalized);
            upgradeLevel = Math.max(0, Math.min(MAX_UPGRADE_LEVEL, upgradeLevel));
        }

        public boolean reinforced() {
            return upgradeLevel > 0 || charge.reinforced();
        }
    }

    public static Snapshot read(ItemStack stack) {
        if (stack.isEmpty()) {
            return new Snapshot(new ChargeState(0, 0, false, ChargeState.NO_PULSE), 0, List.of(), 0);
        }
        int defaultSlots = SteelGear.defaultModuleSlots(stack);
        ChargeState charge = ADAPTER.read(stack, BASE_CAPACITY);
        return new Snapshot(charge, ADAPTER.readModuleSlots(stack, defaultSlots),
                ADAPTER.readModules(stack), ADAPTER.readUpgradeLevel(stack));
    }

    public static boolean canUse(ItemStack stack) {
        return !stack.isEmpty() && SteelGear.supportsEquipmentState(stack);
    }

    public static boolean refill(Level level, ItemStack stack, int amount) {
        if (!canWrite(level, stack) || amount <= 0) {
            return false;
        }
        Snapshot current = read(stack);
        ChargeState next = ChargeRules.refill(current.charge(), amount);
        if (next.equals(current.charge())) {
            return false;
        }
        write(stack, new Snapshot(next, current.moduleSlots(), current.modules(), current.upgradeLevel()));
        return true;
    }

    public static boolean spend(Level level, ItemStack stack, int cost, long tick) {
        if (!canWrite(level, stack) || cost <= 0) {
            return false;
        }
        Snapshot current = read(stack);
        ChargeState next = ChargeRules.spend(current.charge(), cost, tick);
        if (next.equals(current.charge())) {
            return false;
        }
        write(stack, new Snapshot(next, current.moduleSlots(), current.modules(), current.upgradeLevel()));
        return true;
    }

    /** Applies the first reinforcement exactly once and persists its benefit. */
    public static boolean reinforce(Level level, ItemStack stack) {
        if (!canWrite(level, stack)) {
            return false;
        }
        Snapshot current = read(stack);
        if (current.upgradeLevel() >= MAX_UPGRADE_LEVEL) {
            return false;
        }
        ChargeState next = ChargeRules.reinforce(current.charge(), REINFORCED_CAPACITY);
        write(stack, new Snapshot(next, current.moduleSlots(), current.modules(), current.upgradeLevel() + 1));
        return true;
    }

    public static boolean installModule(Level level, ItemStack stack, String moduleId) {
        if (!canWrite(level, stack) || moduleId == null) {
            return false;
        }
        String normalized = moduleId.trim();
        if (normalized.isEmpty() || !normalized.matches("[a-z0-9_.-]{1,32}")) {
            return false;
        }
        Snapshot current = read(stack);
        if (current.modules().contains(normalized) || current.modules().size() >= current.moduleSlots()) {
            return false;
        }
        List<String> modules = new ArrayList<>(current.modules());
        modules.add(normalized);
        write(stack, new Snapshot(current.charge(), current.moduleSlots(), modules, current.upgradeLevel()));
        return true;
    }

    public static double attackDamageBonus(ItemStack stack) {
        Snapshot state = read(stack);
        if (!SteelGear.isAttackEquipment(stack)) {
            return 0.0D;
        }
        return state.upgradeLevel();
    }

    public static double armorToughnessBonus(ItemStack stack) {
        Snapshot state = read(stack);
        return stack.getItem() instanceof PyrionArmor && SteelGear.supportsEquipmentState(stack)
                ? state.upgradeLevel()
                : 0.0D;
    }

    public static double knockbackResistanceBonus(ItemStack stack) {
        Snapshot state = read(stack);
        return stack.getItem() instanceof PyrionArmor && SteelGear.supportsEquipmentState(stack)
                ? state.upgradeLevel() * 0.05D
                : 0.0D;
    }

    private static boolean canWrite(Level level, ItemStack stack) {
        return level != null && !level.isClientSide && canUse(stack);
    }

    private static void write(ItemStack stack, Snapshot state) {
        ADAPTER.write(stack, state.charge());
        ADAPTER.writeModules(stack, state.moduleSlots(), state.modules());
        ADAPTER.writeUpgradeLevel(stack, state.upgradeLevel());
    }
}

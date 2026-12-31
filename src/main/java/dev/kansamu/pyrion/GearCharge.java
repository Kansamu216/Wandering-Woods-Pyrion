package dev.kansamu.pyrion;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A sealed reservoir shared by driven tools and armour. Never copy fuel from a forge input. */
final class GearCharge {
    static final int CAPACITY = 1000;
    static final int DURABILITY = 1800;
    private static final String REINFORCED = "pyrion_streak_steel";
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
        copy(input, output, Pyrion.MODULE.get());
        if (output.getItem() instanceof PyrionArmor) copy(input, output, DataComponents.TRIM);
        if (output.is(HuntingGear.DRIVEN_CROSSBOW.get())) copy(input, output, DataComponents.CHARGED_PROJECTILES);
        output.setDamageValue(input.getDamageValue());
    }

    private static <T> void copy(ItemStack from, ItemStack to, DataComponentType<T> key) {
        T value = from.get(key);
        if (value != null) to.set(key, value);
    }

    static boolean reinforced(ItemStack gear) {
        return gear.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).getUnsafe().getBoolean(REINFORCED);
    }

    static ItemStack reinforce(ItemStack gear) {
        if (!accepts(gear) || reinforced(gear)) return ItemStack.EMPTY;
        ItemStack result = gear.copy();
        CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> {
            // Raising the cap must not unlock an out-of-range balance from an old stack.
            if (tag.contains(RESERVOIR)) tag.putInt(RESERVOIR, stored(gear));
            tag.putBoolean(REINFORCED, true);
        });
        var attributes = gear.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        if (attributes.modifiers().isEmpty()) attributes = gear.getItem().getDefaultAttributeModifiers(gear);
        if (gear.getItem() instanceof PyrionArmor armor) {
            var slot = EquipmentSlotGroup.bySlot(armor.getEquipmentSlot());
            var id = Pyrion.id("streak_" + armor.getType().getName());
            result.set(DataComponents.ATTRIBUTE_MODIFIERS, attributes
                    .withModifierAdded(Attributes.ARMOR_TOUGHNESS,
                            new AttributeModifier(id, 1, AttributeModifier.Operation.ADD_VALUE), slot)
                    .withModifierAdded(Attributes.KNOCKBACK_RESISTANCE,
                            new AttributeModifier(id, .05, AttributeModifier.Operation.ADD_VALUE), slot));
        } else {
            result.set(DataComponents.MAX_DAMAGE, Math.max(2400, gear.getMaxDamage()));
            if (gear.getItem() instanceof TieredItem || gear.is(HuntingGear.DRIVEN_SPEAR.get())) {
                result.set(DataComponents.ATTRIBUTE_MODIFIERS, attributes.withModifierAdded(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Pyrion.id("streak_weapon"), 1, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND));
            }
            Tool tool = gear.get(DataComponents.TOOL);
            if (tool != null && gear.getItem() instanceof DiggerItem) {
                var rules = tool.rules().stream().map(rule -> new Tool.Rule(rule.blocks(),
                        rule.speed().map(speed -> speed == 8.5f ? 9.5f : speed), rule.correctForDrops())).toList();
                result.set(DataComponents.TOOL, new Tool(rules, tool.defaultMiningSpeed(), tool.damagePerBlock()));
            }
        }
        return result;
    }

    // Apply these on read. Older reinforced pieces already carry a complete snapshot
    // of their modifiers, so a material-only change would leave them behind.
    static void drivenDefense(net.neoforged.neoforge.event.ItemAttributeModifierEvent event) {
        var stack = event.getItemStack();
        if (!(stack.getItem() instanceof PyrionArmor armor)) return;
        var slot = EquipmentSlotGroup.bySlot(armor.getEquipmentSlot());
        var id = Pyrion.id("drive_frame_" + armor.getType().getName());
        event.addModifier(Attributes.ARMOR_TOUGHNESS,
                new AttributeModifier(id, 1, AttributeModifier.Operation.ADD_VALUE), slot);
        if (reinforced(stack)) event.addModifier(Attributes.ARMOR,
                new AttributeModifier(id, .5, AttributeModifier.Operation.ADD_VALUE), slot);
    }

    static int capacity(ItemStack stack) {
        return reinforced(stack) ? CAPACITY + 500 : CAPACITY;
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

    static boolean spend(ItemStack stack, int cost, long tick) {
        if (!accepts(stack) || cost <= 0) return false;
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

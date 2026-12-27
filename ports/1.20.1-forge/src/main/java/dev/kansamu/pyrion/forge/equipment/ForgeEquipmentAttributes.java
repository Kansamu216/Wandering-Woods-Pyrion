package dev.kansamu.pyrion.forge.equipment;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Applies persisted Forge equipment upgrades during the normal attribute event. */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForgeEquipmentAttributes {
    private ForgeEquipmentAttributes() {
    }

    @SubscribeEvent
    public static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        apply(event);
    }

    /** Public for deterministic GameTest verification of the same Forge hook. */
    public static void apply(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        int level = ForgeEquipmentState.read(stack).upgradeLevel();
        if (level <= 0) {
            return;
        }
        if (stack.getItem() instanceof PyrionArmor) {
            add(event, Attributes.ARMOR_TOUGHNESS,
                    new AttributeModifier(id("toughness", event.getSlotType()),
                            ForgeEquipmentState.armorToughnessBonus(stack), AttributeModifier.Operation.ADDITION));
            add(event, Attributes.KNOCKBACK_RESISTANCE,
                    new AttributeModifier(id("knockback", event.getSlotType()),
                            ForgeEquipmentState.knockbackResistanceBonus(stack), AttributeModifier.Operation.ADDITION));
        } else if (event.getSlotType() == EquipmentSlot.MAINHAND && SteelGear.isAttackEquipment(stack)) {
            add(event, Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(id("attack", event.getSlotType()),
                            ForgeEquipmentState.attackDamageBonus(stack), AttributeModifier.Operation.ADDITION));
        }
    }

    private static void add(ItemAttributeModifierEvent event, Attribute attribute, AttributeModifier modifier) {
        if (modifier.getAmount() > 0.0D) {
            event.addModifier(attribute, modifier);
        }
    }

    private static String id(String kind, EquipmentSlot slot) {
        return PyrionIds.MOD_ID + ".equipment_upgrade." + kind + "." + slot.getName();
    }
}

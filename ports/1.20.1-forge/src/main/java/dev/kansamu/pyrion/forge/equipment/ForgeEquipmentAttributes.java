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
        if (stack.isEmpty()) return;
        if (event.getSlotType() == EquipmentSlot.MAINHAND && stack.getItem() instanceof HuntingGear.Spear) {
            add(event, net.minecraftforge.common.ForgeMod.ENTITY_REACH.get(), "reach", 1);
        }
        if (!ForgeEquipmentState.canUse(stack)) return;
        boolean reinforced = ForgeEquipmentState.read(stack).reinforced();
        if (stack.getItem() instanceof PyrionArmor armor && armor.getEquipmentSlot() == event.getSlotType()) {
            add(event, Attributes.ARMOR_TOUGHNESS, "toughness", reinforced ? 2 : 1);
            if (reinforced) {
                add(event, Attributes.ARMOR, "armor", .5);
                add(event, Attributes.KNOCKBACK_RESISTANCE, "knockback", .05);
            }
        } else if (reinforced && event.getSlotType() == EquipmentSlot.MAINHAND && SteelGear.isAttackEquipment(stack)) {
            add(event, Attributes.ATTACK_DAMAGE, "attack", 1);
        }
    }

    private static void add(ItemAttributeModifierEvent event, Attribute attribute, String kind, double amount) {
        String name = PyrionIds.MOD_ID + ".equipment_upgrade." + kind + "." + event.getSlotType().getName();
        var id = java.util.UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        event.addModifier(attribute, new AttributeModifier(id, name, amount, AttributeModifier.Operation.ADDITION));
    }
}

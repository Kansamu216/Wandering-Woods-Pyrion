package dev.kansamu.pyrion.forge.equipment;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.ForgeTier;

import java.util.Map;

/**
 * Loader-local material definitions for the 1.20.1 survival slice.
 */
public final class SteelGear {
    public static final ForgeTier STEEL_TIER = new ForgeTier(
            3, 650, 7.5F, 2.5F, 16, BlockTags.NEEDS_DIAMOND_TOOL,
            () -> Ingredient.of(Items.IRON_INGOT));
    public static final ForgeTier DRIVEN_TIER = new ForgeTier(
            4, 1200, 8.5F, 3.5F, 18, BlockTags.NEEDS_DIAMOND_TOOL,
            () -> Ingredient.of(Items.IRON_INGOT));

    public static final ArmorMaterial STEEL_ARMOR = material(
            "pyrion_steel", 7, 2, 0.75F, 16, 20);
    public static final ArmorMaterial DRIVEN_ARMOR = material(
            "driven", 8, 3, 2.0F, 18, 28);

    private SteelGear() {
    }

    /** Returns true for the driven equipment that owns the persisted state. */
    public static boolean supportsEquipmentState(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof PyrionArmor armor) {
            return armor.getMaterial() == DRIVEN_ARMOR;
        }
        if (stack.getItem() instanceof TieredItem tiered) {
            return tiered.getTier() == DRIVEN_TIER;
        }
        if (stack.getItem() instanceof PyrionShield) {
            return stack.getMaxDamage() >= 896;
        }
        if (stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem) {
            return stack.getMaxDamage() >= 896;
        }
        return false;
    }

    public static int defaultModuleSlots(ItemStack stack) {
        return supportsEquipmentState(stack) ? 1 : 0;
    }

    public static boolean isAttackEquipment(ItemStack stack) {
        return supportsEquipmentState(stack) && stack.getItem() instanceof TieredItem;
    }

    private static ArmorMaterial material(
            String name,
            int chestDefense,
            int bootDefense,
            float toughness,
            int enchantmentValue,
            int durabilityMultiplier) {
        Map<ArmorItem.Type, Integer> defense = Map.of(
                ArmorItem.Type.HELMET, 3,
                ArmorItem.Type.CHESTPLATE, chestDefense,
                ArmorItem.Type.LEGGINGS, 6,
                ArmorItem.Type.BOOTS, bootDefense);
        return new PortArmorMaterial(
                name,
                defense,
                enchantmentValue,
                toughness,
                durabilityMultiplier);
    }

    private record PortArmorMaterial(
            String name,
            Map<ArmorItem.Type, Integer> defense,
            int enchantmentValue,
            float toughness,
            int durabilityMultiplier) implements ArmorMaterial {
        @Override
        public int getDurabilityForType(ArmorItem.Type type) {
            int base = switch (type) {
                case HELMET -> 13;
                case CHESTPLATE -> 16;
                case LEGGINGS -> 15;
                case BOOTS -> 11;
                default -> 0;
            };
            return base * durabilityMultiplier;
        }

        @Override
        public int getDefenseForType(ArmorItem.Type type) {
            return defense.getOrDefault(type, 0);
        }

        @Override
        public int getEnchantmentValue() {
            return enchantmentValue;
        }

        @Override
        public net.minecraft.sounds.SoundEvent getEquipSound() {
            return SoundEvents.ARMOR_EQUIP_IRON;
        }

        @Override
        public Ingredient getRepairIngredient() {
            return Ingredient.of(Items.IRON_INGOT);
        }

        @Override
        public String getName() {
            return "pyrion:" + name;
        }

        @Override
        public float getToughness() {
            return toughness;
        }

        @Override
        public float getKnockbackResistance() {
            return name.equals("driven") ? 0.1F : 0.0F;
        }
    }
}

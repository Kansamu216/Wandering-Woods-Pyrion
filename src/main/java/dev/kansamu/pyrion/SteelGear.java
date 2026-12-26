package dev.kansamu.pyrion;

import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.bus.api.IEventBus;

final class SteelGear {
    static final DeferredItem<Item> INGOT = Pyrion.ITEMS.registerSimpleItem("pyrion_steel_ingot");
    private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, Pyrion.ID);
    static final Tier TIER = new Tier() {
        @Override public int getUses() { return 650; }
        @Override public float getSpeed() { return 7.5F; }
        @Override public float getAttackDamageBonus() { return 2.5F; }
        @Override public TagKey<Block> getIncorrectBlocksForDrops() { return BlockTags.INCORRECT_FOR_DIAMOND_TOOL; }
        @Override public int getEnchantmentValue() { return 16; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(INGOT.get()); }
    };
    private static final Holder<ArmorMaterial> MATERIAL = MATERIALS.register("pyrion_steel", () -> material(7, 2, .75F));
    private static final Holder<ArmorMaterial> DRIVEN_MATERIAL = MATERIALS.register("driven_steel", () -> material(8, 3, 2));

    private static ArmorMaterial material(int chestDefense, int bootDefense, float toughness) {
        return new ArmorMaterial(
                Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, chestDefense,
                        ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.BOOTS, bootDefense),
                16, PyrionSounds.GEAR_EQUIP, () -> Ingredient.of(INGOT.get()),
                List.of(new ArmorMaterial.Layer(Pyrion.id("pyrion_steel"))), toughness, 0.0F);
    }

    static boolean isSteelArmor(ArmorItem armor) {
        return armor.getMaterial().equals(MATERIAL) || armor.getMaterial().equals(DRIVEN_MATERIAL);
    }

    static final DeferredItem<SwordItem> SWORD = Pyrion.ITEMS.register("pyrion_steel_sword", () ->
            new SwordItem(TIER, new Item.Properties().attributes(SwordItem.createAttributes(TIER, 3, -2.3F))));
    static final DeferredItem<PickaxeItem> PICKAXE = Pyrion.ITEMS.register("pyrion_steel_pickaxe", () ->
            new PickaxeItem(TIER, new Item.Properties().attributes(PickaxeItem.createAttributes(TIER, 1, -2.8F))));
    static final DeferredItem<AxeItem> AXE = Pyrion.ITEMS.register("pyrion_steel_axe", () ->
            new AxeItem(TIER, new Item.Properties().attributes(AxeItem.createAttributes(TIER, 5.5F, -3F))));
    static final DeferredItem<ShovelItem> SHOVEL = Pyrion.ITEMS.register("pyrion_steel_shovel", () ->
            new ShovelItem(TIER, new Item.Properties().attributes(ShovelItem.createAttributes(TIER, 1.5F, -3.0F))));
    static final DeferredItem<HoeItem> HOE = Pyrion.ITEMS.register("pyrion_steel_hoe", () ->
            new HoeItem(TIER, new Item.Properties().attributes(HoeItem.createAttributes(TIER, -2.5F, -1.0F))));
    static final DeferredItem<ArmorItem> HELMET = armor("helmet", ArmorItem.Type.HELMET);
    static final DeferredItem<ArmorItem> CHEST = armor("chestplate", ArmorItem.Type.CHESTPLATE);
    static final DeferredItem<ArmorItem> LEGS = armor("leggings", ArmorItem.Type.LEGGINGS);
    static final DeferredItem<ArmorItem> BOOTS = armor("boots", ArmorItem.Type.BOOTS);

    private static DeferredItem<ArmorItem> armor(String name, ArmorItem.Type type) {
        return Pyrion.ITEMS.register("pyrion_steel_" + name,
                () -> new ArmorItem(MATERIAL, type, new Item.Properties().durability(type.getDurability(20))));
    }

    static final DeferredItem<PyrionArmor> DRIVEN_HELMET = driven("helmet", ArmorItem.Type.HELMET);
    static final DeferredItem<PyrionArmor> DRIVEN_CHEST = driven("chestplate", ArmorItem.Type.CHESTPLATE);
    static final DeferredItem<PyrionArmor> DRIVEN_LEGS = driven("leggings", ArmorItem.Type.LEGGINGS);
    static final DeferredItem<PyrionArmor> DRIVEN_BOOTS = driven("boots", ArmorItem.Type.BOOTS);

    private static DeferredItem<PyrionArmor> driven(String part, ArmorItem.Type type) {
        return Pyrion.ITEMS.register("driven_" + part, () -> new PyrionArmor(DRIVEN_MATERIAL, type));
    }

    static void register(IEventBus bus) {
        MATERIALS.register(bus);
        HuntingGear.register();
    }

    static void addToTab(CreativeModeTab.Output output) {
        for (var item : List.of(INGOT, SWORD, PyrionShield.STEEL, HuntingGear.SPEAR, HuntingGear.BOW, HuntingGear.CROSSBOW,
                PICKAXE, AXE, SHOVEL, HOE, HELMET, CHEST, LEGS, BOOTS,
                DRIVEN_HELMET, DRIVEN_CHEST, DRIVEN_LEGS, DRIVEN_BOOTS, PyrionShield.DRIVEN,
                HuntingGear.DRIVEN_SPEAR, HuntingGear.DRIVEN_BOW, HuntingGear.DRIVEN_CROSSBOW,
                DrivenTools.SWORD, DrivenTools.PICKAXE, DrivenTools.AXE, DrivenTools.SHOVEL, DrivenTools.HOE)) output.accept(item.get());
    }
}

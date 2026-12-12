package dev.kansamu.pyrion;

import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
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
    private static final Tier TIER = new Tier() {
        @Override public int getUses() { return 320; }
        @Override public float getSpeed() { return 7.0F; }
        @Override public float getAttackDamageBonus() { return 2.5F; }
        @Override public TagKey<Block> getIncorrectBlocksForDrops() { return BlockTags.INCORRECT_FOR_IRON_TOOL; }
        @Override public int getEnchantmentValue() { return 14; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(INGOT.get()); }
    };
    private static final net.neoforged.neoforge.registries.DeferredHolder<ArmorMaterial, ArmorMaterial> MATERIAL = MATERIALS.register("pyrion_steel", () -> new ArmorMaterial(
            Map.of(ArmorItem.Type.HELMET, 2, ArmorItem.Type.CHESTPLATE, 7,
                    ArmorItem.Type.LEGGINGS, 5, ArmorItem.Type.BOOTS, 2),
            9, SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.of(INGOT.get()),
            List.of(new ArmorMaterial.Layer(Pyrion.id("pyrion_steel"))), 0.0F, 0.0F));

    static final DeferredItem<SwordItem> SWORD = Pyrion.ITEMS.register("pyrion_steel_sword", () ->
            new SwordItem(TIER, new Item.Properties().attributes(SwordItem.createAttributes(TIER, 3, -2.4F))));
    static final DeferredItem<PickaxeItem> PICKAXE = Pyrion.ITEMS.register("pyrion_steel_pickaxe", () ->
            new PickaxeItem(TIER, new Item.Properties().attributes(PickaxeItem.createAttributes(TIER, 1, -2.8F))));
    static final DeferredItem<AxeItem> AXE = Pyrion.ITEMS.register("pyrion_steel_axe", () ->
            new AxeItem(TIER, new Item.Properties().attributes(AxeItem.createAttributes(TIER, 6, -3.1F))));
    static final DeferredItem<ShovelItem> SHOVEL = Pyrion.ITEMS.register("pyrion_steel_shovel", () ->
            new ShovelItem(TIER, new Item.Properties().attributes(ShovelItem.createAttributes(TIER, 1.5F, -3.0F))));
    static final DeferredItem<HoeItem> HOE = Pyrion.ITEMS.register("pyrion_steel_hoe", () ->
            new HoeItem(TIER, new Item.Properties().attributes(HoeItem.createAttributes(TIER, -2, -1.0F))));
    static final DeferredItem<ArmorItem> HELMET = armor("helmet", ArmorItem.Type.HELMET);
    static final DeferredItem<ArmorItem> CHEST = armor("chestplate", ArmorItem.Type.CHESTPLATE);
    static final DeferredItem<ArmorItem> LEGS = armor("leggings", ArmorItem.Type.LEGGINGS);
    static final DeferredItem<ArmorItem> BOOTS = armor("boots", ArmorItem.Type.BOOTS);

    private static DeferredItem<ArmorItem> armor(String name, ArmorItem.Type type) {
        return Pyrion.ITEMS.register("pyrion_steel_" + name,
                () -> new ArmorItem(MATERIAL, type, new Item.Properties().durability(type.getDurability(19))));
    }

    static void register(IEventBus bus) { MATERIALS.register(bus); }

    static void addToTab(CreativeModeTab.Output output) {
        for (var item : List.of(INGOT, SWORD, PICKAXE, AXE, SHOVEL, HOE, HELMET, CHEST, LEGS, BOOTS)) output.accept(item.get());
    }
}

package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.alchemy.AlchemyMaterials;
import dev.kansamu.pyrion.forge.alchemy.FieldFlask;
import dev.kansamu.pyrion.forge.alchemy.SampleVial;
import dev.kansamu.pyrion.forge.equipment.HuntingGear;
import dev.kansamu.pyrion.forge.equipment.PyrionArmor;
import dev.kansamu.pyrion.forge.equipment.PyrionShield;
import dev.kansamu.pyrion.forge.equipment.SteelGear;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Forge 1.20.1 equipment and alchemy registrations.
 *
 * <p>This class uses RegisterEvent instead of a second DeferredRegister so the
 * port can add the slice without changing the already-stable base registry
 * file. The mod bus discovers this subscriber automatically.</p>
 */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PyrionForgeEquipmentRegistries {
    public static Item PYRION_STEEL_INGOT;
    public static Item PYRION_STEEL_SWORD;
    public static Item PYRION_STEEL_PICKAXE;
    public static Item PYRION_STEEL_AXE;
    public static Item PYRION_STEEL_SHOVEL;
    public static Item PYRION_STEEL_HOE;
    public static Item PYRION_STEEL_SPEAR;
    public static Item PYRION_STEEL_BOW;
    public static Item PYRION_STEEL_CROSSBOW;
    public static Item PYRION_STEEL_SHIELD;
    public static Item PYRION_STEEL_HELMET;
    public static Item PYRION_STEEL_CHESTPLATE;
    public static Item PYRION_STEEL_LEGGINGS;
    public static Item PYRION_STEEL_BOOTS;
    public static Item DRIVEN_SWORD;
    public static Item DRIVEN_PICKAXE;
    public static Item DRIVEN_AXE;
    public static Item DRIVEN_SHOVEL;
    public static Item DRIVEN_HOE;
    public static Item DRIVEN_SPEAR;
    public static Item DRIVEN_BOW;
    public static Item DRIVEN_CROSSBOW;
    public static Item DRIVEN_SHIELD;
    public static Item DRIVEN_HELMET;
    public static Item DRIVEN_CHESTPLATE;
    public static Item DRIVEN_LEGGINGS;
    public static Item DRIVEN_BOOTS;
    public static Item FIELD_FLASK;
    public static Item GLOW_VIAL;
    public static Item TIDE_VIAL;
    public static Item PYRION_INK;
    public static Item WIND_LEATHER;

    private PyrionForgeEquipmentRegistries() {
    }

    private static Map<String, Item> createItems() {
        Map<String, Item> items = new LinkedHashMap<>();
        items.put("pyrion_steel_ingot", new Item(new Item.Properties()));
        items.put("pyrion_steel_sword",
                new SwordItem(SteelGear.STEEL_TIER, 3, -2.3F, new Item.Properties()));
        items.put("pyrion_steel_pickaxe",
                new PickaxeItem(SteelGear.STEEL_TIER, 1, -2.8F, new Item.Properties()));
        items.put("pyrion_steel_axe",
                new AxeItem(SteelGear.STEEL_TIER, 5.5F, -3.0F, new Item.Properties()));
        items.put("pyrion_steel_shovel",
                new ShovelItem(SteelGear.STEEL_TIER, 1.5F, -3.0F, new Item.Properties()));
        items.put("pyrion_steel_hoe",
                new HoeItem(SteelGear.STEEL_TIER, -2, -1.0F, new Item.Properties()));
        items.put("pyrion_steel_spear", HuntingGear.spear(HuntingGear.SteelVariant.STEEL));
        items.put("pyrion_steel_bow", HuntingGear.bow(HuntingGear.SteelVariant.STEEL));
        items.put("pyrion_steel_crossbow", HuntingGear.crossbow(HuntingGear.SteelVariant.STEEL));
        items.put("pyrion_steel_shield", new PyrionShield(600));
        items.put("pyrion_steel_helmet", new PyrionArmor(SteelGear.STEEL_ARMOR, ArmorItem.Type.HELMET));
        items.put("pyrion_steel_chestplate", new PyrionArmor(SteelGear.STEEL_ARMOR, ArmorItem.Type.CHESTPLATE));
        items.put("pyrion_steel_leggings", new PyrionArmor(SteelGear.STEEL_ARMOR, ArmorItem.Type.LEGGINGS));
        items.put("pyrion_steel_boots", new PyrionArmor(SteelGear.STEEL_ARMOR, ArmorItem.Type.BOOTS));
        items.put("driven_sword", new SwordItem(SteelGear.DRIVEN_TIER, 3, -2.3F, new Item.Properties()));
        items.put("driven_pickaxe", new PickaxeItem(SteelGear.DRIVEN_TIER, 1, -2.8F, new Item.Properties()));
        items.put("driven_axe", new AxeItem(SteelGear.DRIVEN_TIER, 5.5F, -3.0F, new Item.Properties()));
        items.put("driven_shovel", new ShovelItem(SteelGear.DRIVEN_TIER, 1.5F, -3.0F, new Item.Properties()));
        items.put("driven_hoe", new HoeItem(SteelGear.DRIVEN_TIER, -2, -1.0F, new Item.Properties()));
        items.put("driven_spear", HuntingGear.spear(HuntingGear.SteelVariant.DRIVEN));
        items.put("driven_bow", HuntingGear.bow(HuntingGear.SteelVariant.DRIVEN));
        items.put("driven_crossbow", HuntingGear.crossbow(HuntingGear.SteelVariant.DRIVEN));
        items.put("driven_shield", new PyrionShield(896));
        items.put("driven_helmet", new PyrionArmor(SteelGear.DRIVEN_ARMOR, ArmorItem.Type.HELMET));
        items.put("driven_chestplate", new PyrionArmor(SteelGear.DRIVEN_ARMOR, ArmorItem.Type.CHESTPLATE));
        items.put("driven_leggings", new PyrionArmor(SteelGear.DRIVEN_ARMOR, ArmorItem.Type.LEGGINGS));
        items.put("driven_boots", new PyrionArmor(SteelGear.DRIVEN_ARMOR, ArmorItem.Type.BOOTS));
        items.put("field_flask", new FieldFlask(20 * 45));
        items.put("glow_vial", SampleVial.glow());
        items.put("tide_vial", SampleVial.tide());
        items.put("pyrion_ink", AlchemyMaterials.pyrionInk());
        items.put("wind_leather", AlchemyMaterials.windLeather());
        return Map.copyOf(items);
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        if (event.getRegistryKey().equals(ForgeRegistries.Keys.ITEMS)) {
            Map<String, Item> items = createItems();
            PYRION_STEEL_INGOT = items.get("pyrion_steel_ingot");
            PYRION_STEEL_SWORD = items.get("pyrion_steel_sword");
            PYRION_STEEL_PICKAXE = items.get("pyrion_steel_pickaxe");
            PYRION_STEEL_AXE = items.get("pyrion_steel_axe");
            PYRION_STEEL_SHOVEL = items.get("pyrion_steel_shovel");
            PYRION_STEEL_HOE = items.get("pyrion_steel_hoe");
            PYRION_STEEL_SPEAR = items.get("pyrion_steel_spear");
            PYRION_STEEL_BOW = items.get("pyrion_steel_bow");
            PYRION_STEEL_CROSSBOW = items.get("pyrion_steel_crossbow");
            PYRION_STEEL_SHIELD = items.get("pyrion_steel_shield");
            PYRION_STEEL_HELMET = items.get("pyrion_steel_helmet");
            PYRION_STEEL_CHESTPLATE = items.get("pyrion_steel_chestplate");
            PYRION_STEEL_LEGGINGS = items.get("pyrion_steel_leggings");
            PYRION_STEEL_BOOTS = items.get("pyrion_steel_boots");
            DRIVEN_SWORD = items.get("driven_sword");
            DRIVEN_PICKAXE = items.get("driven_pickaxe");
            DRIVEN_AXE = items.get("driven_axe");
            DRIVEN_SHOVEL = items.get("driven_shovel");
            DRIVEN_HOE = items.get("driven_hoe");
            DRIVEN_SPEAR = items.get("driven_spear");
            DRIVEN_BOW = items.get("driven_bow");
            DRIVEN_CROSSBOW = items.get("driven_crossbow");
            DRIVEN_SHIELD = items.get("driven_shield");
            DRIVEN_HELMET = items.get("driven_helmet");
            DRIVEN_CHESTPLATE = items.get("driven_chestplate");
            DRIVEN_LEGGINGS = items.get("driven_leggings");
            DRIVEN_BOOTS = items.get("driven_boots");
            FIELD_FLASK = items.get("field_flask");
            GLOW_VIAL = items.get("glow_vial");
            TIDE_VIAL = items.get("tide_vial");
            PYRION_INK = items.get("pyrion_ink");
            WIND_LEATHER = items.get("wind_leather");
            event.register(ForgeRegistries.Keys.ITEMS, helper ->
                    items.forEach(helper::register));
        }
    }
}

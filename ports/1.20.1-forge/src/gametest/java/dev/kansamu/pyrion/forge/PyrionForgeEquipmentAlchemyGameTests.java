package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.alchemy.AdvancedBrewing;
import dev.kansamu.pyrion.forge.alchemy.FieldFlask;
import dev.kansamu.pyrion.forge.alchemy.SampleVial;
import dev.kansamu.pyrion.forge.equipment.PyrionArmor;
import dev.kansamu.pyrion.forge.equipment.PyrionShield;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TieredItem;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeEquipmentAlchemyGameTests {
    private static final List<String> GEAR_IDS = List.of(
            "pyrion_steel_ingot",
            "pyrion_steel_sword",
            "pyrion_steel_pickaxe",
            "pyrion_steel_axe",
            "pyrion_steel_shovel",
            "pyrion_steel_hoe",
            "pyrion_steel_spear",
            "pyrion_steel_bow",
            "pyrion_steel_crossbow",
            "pyrion_steel_shield",
            "pyrion_steel_helmet",
            "pyrion_steel_chestplate",
            "pyrion_steel_leggings",
            "pyrion_steel_boots",
            "driven_sword",
            "driven_pickaxe",
            "driven_axe",
            "driven_shovel",
            "driven_hoe",
            "driven_spear",
            "driven_bow",
            "driven_crossbow",
            "driven_shield",
            "driven_helmet",
            "driven_chestplate",
            "driven_leggings",
            "driven_boots",
            "field_flask",
            "glow_vial",
            "tide_vial",
            "pyrion_ink",
            "wind_leather");

    private PyrionForgeEquipmentAlchemyGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_equipment_alchemy")
    public static void equipmentAndAlchemyItemsRegister(GameTestHelper test) {
        for (String id : GEAR_IDS) {
            ResourceLocation key = ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, id);
            Item item = BuiltInRegistries.ITEM.get(key);
            test.assertTrue(item != Items.AIR, id + " was not registered");
        }

        test.assertTrue(
                BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(
                        PyrionIds.MOD_ID, "pyrion_steel_shield")) instanceof PyrionShield,
                "steel shield has the wrong runtime type");
        test.assertTrue(
                BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(
                        PyrionIds.MOD_ID, "driven_chestplate")) instanceof PyrionArmor,
                "driven chestplate has the wrong runtime type");
        test.assertTrue(
                BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(
                        PyrionIds.MOD_ID, "field_flask")) instanceof FieldFlask,
                "field flask has the wrong runtime type");
        test.assertTrue(
                BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(
                        PyrionIds.MOD_ID, "glow_vial")) instanceof SampleVial,
                "glow vial has the wrong runtime type");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_equipment_alchemy")
    public static void toolTiersAndAlchemyHelperAreUsable(GameTestHelper test) {
        Item steelPick = BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "pyrion_steel_pickaxe"));
        Item drivenPick = BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "driven_pickaxe"));
        test.assertTrue(steelPick instanceof TieredItem, "steel pickaxe is not tiered");
        test.assertTrue(drivenPick instanceof TieredItem, "driven pickaxe is not tiered");
        test.assertTrue(
                ((TieredItem) drivenPick).getTier().getUses() > ((TieredItem) steelPick).getTier().getUses(),
                "driven tools must have more durability than steel tools");
        test.assertTrue(
                AdvancedBrewing.canBrew(new ItemStack(Items.GLASS_BOTTLE), new ItemStack(Items.GLOWSTONE_DUST)),
                "glowstone must be accepted as an alchemy catalyst");
        test.assertFalse(
                AdvancedBrewing.canBrew(new ItemStack(Items.STICK), new ItemStack(Items.GLOWSTONE_DUST)),
                "non-bottle bases must not be accepted by the alchemy helper");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_equipment_alchemy")
    public static void survivalRecipesLoad(GameTestHelper test) {
        String[] recipeIds = {
                "pyrion_steel_ingot",
                "pyrion_steel_pickaxe",
                "pyrion_steel_chestplate",
                "driven_pickaxe",
                "driven_chestplate",
                "field_flask",
                "glow_vial",
                "tide_vial"
        };
        for (String id : recipeIds) {
            Optional<?> recipe = test.getLevel().getRecipeManager().byKey(
                    ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, id));
            test.assertTrue(recipe.isPresent(), id + " recipe was not loaded");
        }
        test.succeed();
    }
}

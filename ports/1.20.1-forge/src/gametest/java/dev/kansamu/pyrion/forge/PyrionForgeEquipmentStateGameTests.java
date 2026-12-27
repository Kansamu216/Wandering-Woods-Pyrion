package dev.kansamu.pyrion.forge;

import com.google.common.collect.Multimap;
import dev.kansamu.pyrion.forge.equipment.ForgeEquipmentAttributes;
import dev.kansamu.pyrion.forge.equipment.ForgeEquipmentState;
import dev.kansamu.pyrion.forge1201.state.ForgeItemStateAdapter;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Independent Forge-side acceptance tests for persistent equipment state. */
@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeEquipmentStateGameTests {
    private PyrionForgeEquipmentStateGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_equipment_state")
    public static void chargeModulesAndUpgradeSurviveItemStackRoundTrip(GameTestHelper test) {
        ItemStack sword = new ItemStack(PyrionForgeEquipmentRegistries.DRIVEN_SWORD);
        test.assertTrue(ForgeEquipmentState.canUse(sword), "driven sword must support equipment state");
        test.assertFalse(ForgeEquipmentState.refill(null, sword, 100),
                "state writes must reject a missing server level");
        test.assertTrue(ForgeEquipmentState.refill(test.getLevel(), sword, 400),
                "server refill must write the reservoir");
        test.assertTrue(ForgeEquipmentState.spend(test.getLevel(), sword, 125, 42),
                "server spend must write the reservoir and pulse");
        test.assertTrue(ForgeEquipmentState.installModule(test.getLevel(), sword, "amplify"),
                "the default driven socket must accept one module");
        test.assertFalse(ForgeEquipmentState.installModule(test.getLevel(), sword, "second"),
                "one socket must reject a second module");
        test.assertTrue(ForgeEquipmentState.reinforce(test.getLevel(), sword),
                "first reinforcement must succeed");
        test.assertFalse(ForgeEquipmentState.reinforce(test.getLevel(), sword),
                "reinforcement must be idempotent");

        ForgeEquipmentState.Snapshot beforeSave = ForgeEquipmentState.read(sword);
        CompoundTag raw = sword.getTag();
        test.assertTrue(raw != null && raw.contains(ForgeItemStateAdapter.RESERVOIR_KEY),
                "charge must be stored in ItemStack NBT");
        test.assertTrue(raw != null && raw.contains(ForgeItemStateAdapter.MODULE_SLOTS_KEY),
                "module slots must be stored in ItemStack NBT");
        test.assertTrue(raw != null && raw.contains(ForgeItemStateAdapter.UPGRADE_LEVEL_KEY),
                "upgrade level must be stored in ItemStack NBT");

        ItemStack restored = ItemStack.of(sword.save(new CompoundTag()));
        ForgeEquipmentState.Snapshot afterLoad = ForgeEquipmentState.read(restored);
        test.assertTrue(afterLoad.charge().amount() == beforeSave.charge().amount(),
                "charge amount must survive save/load");
        test.assertTrue(afterLoad.charge().lastPulse() == 42L,
                "charge pulse must survive save/load");
        test.assertTrue(afterLoad.charge().capacity() == ForgeEquipmentState.REINFORCED_CAPACITY,
                "reinforced capacity must survive save/load");
        test.assertTrue(afterLoad.upgradeLevel() == 1, "upgrade level must survive save/load");
        test.assertTrue(afterLoad.moduleSlots() == 1 && afterLoad.modules().contains("amplify"),
                "module socket contents must survive save/load");

        ItemAttributeModifierEvent event = new ItemAttributeModifierEvent(
                restored,
                EquipmentSlot.MAINHAND,
                restored.getItem().getDefaultAttributeModifiers(EquipmentSlot.MAINHAND));
        double before = total(event.getModifiers(), Attributes.ATTACK_DAMAGE);
        ForgeEquipmentAttributes.apply(event);
        double after = total(event.getModifiers(), Attributes.ATTACK_DAMAGE);
        test.assertTrue(after - before >= 0.99D,
                "reinforced driven weapon must gain its attack attribute bonus");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_equipment_state")
    public static void armorUpgradeChangesRuntimeAttributes(GameTestHelper test) {
        ItemStack chest = new ItemStack(PyrionForgeEquipmentRegistries.DRIVEN_CHESTPLATE);
        Item item = chest.getItem();
        ItemAttributeModifierEvent event = new ItemAttributeModifierEvent(
                chest,
                EquipmentSlot.CHEST,
                item.getDefaultAttributeModifiers(EquipmentSlot.CHEST));
        double beforeToughness = total(event.getModifiers(), Attributes.ARMOR_TOUGHNESS);
        double beforeKnockback = total(event.getModifiers(), Attributes.KNOCKBACK_RESISTANCE);
        test.assertTrue(ForgeEquipmentState.reinforce(test.getLevel(), chest),
                "driven chestplate reinforcement must succeed");
        ForgeEquipmentAttributes.apply(event);
        double afterToughness = total(event.getModifiers(), Attributes.ARMOR_TOUGHNESS);
        double afterKnockback = total(event.getModifiers(), Attributes.KNOCKBACK_RESISTANCE);
        test.assertTrue(afterToughness - beforeToughness >= 0.99D,
                "reinforced armor must gain toughness");
        test.assertTrue(afterKnockback - beforeKnockback >= 0.049D,
                "reinforced armor must gain knockback resistance");
        test.succeed();
    }

    private static double total(Multimap<Attribute, AttributeModifier> modifiers, Attribute attribute) {
        double total = 0.0D;
        for (AttributeModifier modifier : modifiers.get(attribute)) {
            if (modifier.getOperation() == AttributeModifier.Operation.ADDITION) {
                total += modifier.getAmount();
            }
        }
        return total;
    }
}

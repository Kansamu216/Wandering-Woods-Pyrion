package dev.kansamu.pyrion.forge.equipment;

import dev.kansamu.pyrion.forge1201.state.ForgeItemStateAdapter;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.*;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionDrivenRuntimeParityGameTests {
    @GameTest(template = "empty", batch = "pyrion_driven_runtime_parity")
    public static void runtimeWavePaysOnceAndRejectsDryCast(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockSurvivalPlayer();
        var sword = new ItemStack(DRIVEN_SWORD);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        player.setShiftKeyDown(true);
        ForgeEquipmentState.refill(level, sword, 45);
        sword.use(level, player, InteractionHand.MAIN_HAND);
        test.assertTrue(player.getCooldowns().isOnCooldown(DRIVEN_SWORD), "Wave failed to cool down");
        player.getCooldowns().removeCooldown(DRIVEN_SWORD);
        sword.use(level, player, InteractionHand.MAIN_HAND);
        test.assertTrue(ForgeEquipmentState.stored(sword) == 5 && sword.getDamageValue() == 1,
                "Dry wave spent charge or durability");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_driven_runtime_parity")
    public static void runtimeReinforcedWearAndMining(GameTestHelper test) {
        for (var item : java.util.List.of(DRIVEN_PICKAXE, DRIVEN_AXE, DRIVEN_SHOVEL, DRIVEN_HOE,
                DRIVEN_SWORD, DRIVEN_SPEAR, DRIVEN_BOW, DRIVEN_CROSSBOW, DRIVEN_SHIELD)) {
            var stack = new ItemStack(item);
            stack.setDamageValue(71);
            test.assertTrue(ForgeEquipmentState.reinforce(test.getLevel(), stack), "Cannot upgrade " + item);
            var copy = ItemStack.of(stack.save(new CompoundTag()));
            test.assertTrue(copy.getMaxDamage() == 2400 && copy.getDamageValue() == 71
                    && !ForgeEquipmentState.reinforce(test.getLevel(), copy), "Wear or duplicate upgrade " + item);
            if (item == DRIVEN_PICKAXE) {
                test.assertTrue(copy.getDestroySpeed(Blocks.STONE.defaultBlockState()) == 9.5f
                        && copy.getDestroySpeed(Blocks.DIRT.defaultBlockState()) == 1f, "Mining rule mismatch");
            }
        }
        test.assertFalse(ForgeEquipmentState.reinforce(test.getLevel(), new ItemStack(PYRION_STEEL_PICKAXE)),
                "Plain steel accepted driven reinforcement");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_driven_runtime_parity")
    public static void runtimeLegacyArmorRespectsSlot(GameTestHelper test) {
        var stack = new ItemStack(DRIVEN_CHESTPLATE);
        var tag = stack.getOrCreateTag();
        tag.putBoolean(ForgeItemStateAdapter.REINFORCED_KEY, true);
        tag.putInt(ForgeItemStateAdapter.RESERVOIR_KEY, 1300);
        tag.putString("other_mod", "keep");
        var before = tag.copy();
        var attrs = stack.getAttributeModifiers(EquipmentSlot.CHEST);
        double toughness = attrs.get(Attributes.ARMOR_TOUGHNESS).stream().mapToDouble(a -> a.getAmount()).sum();
        test.assertTrue(toughness == 4 && stack.getAttributeModifiers(EquipmentSlot.MAINHAND)
                .get(Attributes.ARMOR_TOUGHNESS).isEmpty() && tag.equals(before), "Legacy modifiers or NBT changed");
        test.assertTrue(GearRepair.hasGearData(stack) && ForgeEquipmentState.spend(test.getLevel(), stack, 10, 42)
                && ForgeEquipmentState.stored(stack) == 1290 && tag.getString("other_mod").equals("keep"),
                "Legacy spend destroyed data");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_driven_runtime_parity")
    public static void runtimeBowDrawAndWear(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockSurvivalPlayer();
        player.setPos(test.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1)).getCenter());
        var bow = new ItemStack(DRIVEN_BOW);
        player.setItemInHand(InteractionHand.MAIN_HAND, bow);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW, 2));
        ForgeEquipmentState.refill(level, bow, 25);
        for (int ticks : new int[]{17, 18}) {
            bow.use(level, player, InteractionHand.MAIN_HAND);
            bow.releaseUsing(level, player, bow.getUseDuration() - ticks);
            player.stopUsingItem();
            test.assertTrue(ForgeEquipmentState.stored(bow) == (ticks == 17 ? 25 : 0), "Wrong draw cost");
        }
        test.assertTrue(bow.getDamageValue() == 2 && player.getOffhandItem().isEmpty(), "Wrong arrow or wear cost");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_driven_runtime_parity")
    public static void runtimeTankConservesFluidAcrossUpgrade(GameTestHelper test) {
        var level = test.getLevel();
        var shield = new ItemStack(DRIVEN_SHIELD);
        var tank = dev.kansamu.pyrion.forge.PyrionForgeCapabilities.createTankHandler(() -> {});
        tank.setStoredFluid(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 900));
        DrivenTankRefill.transfer(level, shield, tank);
        test.assertTrue(tank.getFluidAmount() == 900 && ForgeEquipmentState.stored(shield) == 0, "Water used as fuel");
        tank.setStoredFluid(new net.minecraftforge.fluids.FluidStack(
                dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries.PYRION.get(), 1700));
        DrivenTankRefill.transfer(level, shield, tank);
        DrivenTankRefill.transfer(level, shield, tank);
        test.assertTrue(tank.getFluidAmount() == 700 && ForgeEquipmentState.stored(shield) == 1000, "Overdraw");
        ForgeEquipmentState.reinforce(level, shield);
        DrivenTankRefill.transfer(level, shield, tank);
        test.assertTrue(tank.getFluidAmount() == 200 && ForgeEquipmentState.stored(shield) == 1500, "Upgrade refill");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_driven_runtime_parity")
    public static void runtimeBootsChargeOnlyOnDamagingFall(GameTestHelper test) {
        var player = new net.minecraftforge.common.util.FakePlayer(test.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "DrivenBoots")) {
            // Forge's FakePlayer is normally immune to all damage.
            @Override public boolean isInvulnerableTo(DamageSource source) {
                return !source.is(DamageTypes.FALL) && super.isInvulnerableTo(source);
            }
        };
        var boots = new ItemStack(DRIVEN_BOOTS);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        ForgeEquipmentState.refill(test.getLevel(), boots, 20);
        var safe = new LivingFallEvent(player, 3, 1);
        PyrionArmor.onFall(safe);
        test.assertTrue(safe.getDistance() == 3 && ForgeEquipmentState.stored(boots) == 20, "Safe landing consumed charge");
        var harmless = new LivingFallEvent(player, 14, 0);
        PyrionArmor.onFall(harmless);
        test.assertTrue(harmless.getDistance() == 14 && ForgeEquipmentState.stored(boots) == 20,
                "Zero damage multiplier activated boots");
        var fall = new LivingFallEvent(player, 14, 1);
        PyrionArmor.onFall(fall);
        test.assertTrue(fall.getDistance() == 4 && ForgeEquipmentState.stored(boots) == 0, "Missing landing pulse");
        test.succeed();
    }
}

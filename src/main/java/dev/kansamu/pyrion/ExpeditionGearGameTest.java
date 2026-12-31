package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ExpeditionGearGameTest {
    private static final class Diver extends FakePlayer {
        boolean submerged;
        boolean rejectBreath;
        boolean rejectHeat;

        Diver(GameTestHelper test) {
            super(test.getLevel(), new GameProfile(UUID.randomUUID(), "Expedition"));
            setPos(test.absolutePos(new BlockPos(2, 2, 1)).getBottomCenter());
        }

        @Override public boolean isUnderWater() { return submerged; }
        @Override public boolean canDrownInFluidType(FluidType type) { return submerged; }
        @Override public boolean canBeAffected(MobEffectInstance effect) {
            return !(rejectBreath && effect.is(MobEffects.WATER_BREATHING))
                    && !(rejectHeat && effect.is(MobEffects.FIRE_RESISTANCE)) && super.canBeAffected(effect);
        }

        void step() {
            tickCount++;
            PyrionArmor.onPlayerTick(new PlayerTickEvent.Post(this));
        }

        ItemStack wear(InlayCore core, int fuel) {
            var armor = (PyrionArmor) core.host.get();
            var stack = GearModule.with(new ItemStack(armor), new ItemStack(core.get()));
            fill(stack, fuel);
            setItemSlot(armor.getEquipmentSlot(), stack);
            return stack;
        }
    }

    private static int fill(ItemStack gear, int amount) {
        var tank = new FluidTank(amount);
        tank.fill(new FluidStack(Pyrion.SOURCE.get(), amount), FluidAction.EXECUTE);
        GearCharge.refill(gear, tank);
        return tank.getFluidAmount();
    }

    @GameTest(template = "kiln_test")
    public static void mixedRouteLastDoses(GameTestHelper test) {
        var player = new Diver(test);
        var head = player.wear(InlayCore.TIDE, 49);
        var legs = player.wear(InlayCore.WARMTH, 19);
        var feet = player.wear(InlayCore.FIRE, 99);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
        player.setTicksFrozen(41);
        player.submerged = true;
        player.setAirSupply(299);
        player.rejectBreath = true;
        player.step();
        test.assertTrue(GearCharge.stored(legs) == 19 && GearCharge.stored(head) == 49,
                "Leather protection or rejected breathing consumed a dose");

        player.rejectBreath = false;
        player.step();
        test.assertTrue(player.hasEffect(MobEffects.WATER_BREATHING) && GearCharge.stored(head) == 24,
                "First accepted dive failed");
        player.submerged = false;
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        player.setRemainingFireTicks(80);
        player.step();
        test.assertTrue(player.getTicksFrozen() == 0 && GearCharge.stored(legs) == 9
                && player.hasEffect(MobEffects.FIRE_RESISTANCE) && GearCharge.stored(feet) == 49,
                "Cold and heat did not draw exactly one dose from their own pieces");

        player.submerged = true;
        player.setAirSupply(45);
        player.setTicksFrozen(42);
        player.setRemainingFireTicks(80);
        player.removeEffect(MobEffects.WATER_BREATHING);
        player.removeEffect(MobEffects.FIRE_RESISTANCE);
        player.step();
        test.assertTrue(player.getAirSupply() == 45 && player.getTicksFrozen() == 42
                && !player.hasEffect(MobEffects.FIRE_RESISTANCE) && !player.hasEffect(MobEffects.WATER_BREATHING)
                && GearCharge.stored(head) == 24 && GearCharge.stored(legs) == 9 && GearCharge.stored(feet) == 49,
                "Partial doses gave protection or drained a different slot");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void tideRenewsAndKeepsEmergencyRefill(GameTestHelper test) {
        var player = new Diver(test);
        var head = player.wear(InlayCore.TIDE, 75);
        player.submerged = true;
        player.setAirSupply(player.getMaxAirSupply());
        player.step();
        test.assertTrue(GearCharge.stored(head) == 75, "Full air triggered a dose");
        for (int remaining : new int[]{50, 25}) {
            player.setAirSupply(player.getMaxAirSupply() - 1);
            player.step();
            var breath = player.getEffect(MobEffects.WATER_BREATHING);
            test.assertTrue(breath != null && breath.getDuration() == 720
                    && player.getAirSupply() == player.getMaxAirSupply() && GearCharge.stored(head) == remaining,
                    "Tide failed to renew at the first missing air point");
            player.setAirSupply(59);
            player.step();
            test.assertTrue(GearCharge.stored(head) == remaining, "Active breathing charged twice");
            player.removeEffect(MobEffects.WATER_BREATHING);
        }
        player.rejectBreath = true;
        player.setAirSupply(61);
        player.step();
        test.assertTrue(GearCharge.stored(head) == 25, "Rejected effect wasted emergency fuel");
        player.setAirSupply(60);
        player.step();
        test.assertTrue(GearCharge.stored(head) == 0 && player.getAirSupply() == player.getMaxAirSupply()
                && !player.hasEffect(MobEffects.WATER_BREATHING), "Emergency refill was suppressed");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void flightSwapWhileDescending(GameTestHelper test) {
        var player = new Diver(test);
        var chest = player.wear(InlayCore.FLIGHT, 3);
        player.step();
        player.getAbilities().flying = true;
        player.step();
        player.step();
        var spare = new ItemStack(SteelGear.DRIVEN_CHEST.get());
        fill(spare, 10);
        player.setItemSlot(EquipmentSlot.CHEST, spare);
        player.setShiftKeyDown(true);
        player.setOnGround(false);
        player.step();
        test.assertTrue(!player.mayFly() && !player.getAbilities().flying && GearCharge.stored(chest) == 1
                && GearCharge.stored(spare) == 10 && !player.hasEffect(MobEffects.LEVITATION),
                "Flight shutdown fired the replacement chest's thrust");
        for (int i = 0; i < 4; i++) player.step();
        test.assertTrue(GearCharge.stored(spare) == 0 && player.hasEffect(MobEffects.LEVITATION)
                && player.getDeltaMovement().y == .52, "Next normal thrust was suppressed");
        player.removeEffect(MobEffects.LEVITATION);
        player.setShiftKeyDown(false);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.step();
        player.getAbilities().flying = true;
        player.step();
        test.assertTrue(!player.mayFly() && !player.getAbilities().flying && GearCharge.stored(chest) == 0,
                "Final flight tick did not revoke the grant");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void reinforcedExpeditionEndurance(GameTestHelper test) {
        for (boolean steel : new boolean[]{false, true}) {
            var player = new Diver(test);
            var chest = player.wear(InlayCore.FLIGHT, 1000);
            if (steel) {
                chest = GearCharge.reinforce(chest);
                player.setItemSlot(EquipmentSlot.CHEST, chest);
            }
            int capacity = steel ? 1500 : 1000;
            test.assertTrue(GearCharge.stored(chest) == 1000 && fill(chest, 500) == 1500 - capacity,
                    "Reinforcement created fuel or lost the top-up");
            player.step();
            test.assertTrue(player.mayFly() && GearCharge.stored(chest) == capacity, "Idle flight charged");
            player.getAbilities().flying = true;
            for (int i = 1; i <= capacity; i++) {
                player.step();
                test.assertTrue(GearCharge.stored(chest) == capacity - i && player.mayFly() == (i < capacity),
                        "Flight endurance diverged at tick " + i);
            }

            var pick = new ItemStack(DrivenTools.PICKAXE.get());
            if (steel) pick = GearCharge.reinforce(pick);
            test.assertTrue(fill(pick, 1500) == 1500 - capacity, "Wrong tank debit for pick");
            player.setItemInHand(InteractionHand.MAIN_HAND, pick);
            var pos = test.absolutePos(new BlockPos(2, 2, 3));
            var stone = Blocks.STONE.defaultBlockState();
            for (int i = 0; i <= capacity / 5; i++) {
                test.getLevel().setBlockAndUpdate(pos, stone);
                boolean powered = i < capacity / 5;
                test.assertTrue(DrivenTools.ready(pick) == powered && player.gameMode.destroyBlock(pos)
                        && GearCharge.stored(pick) == Math.max(0, capacity - 5 * (i + 1)),
                        "Unexpected fuel debit at stone " + (i + 1));
            }
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void lavaRequiresAcceptedDose(GameTestHelper test) {
        var player = new Diver(test);
        var boots = player.wear(InlayCore.FIRE, 50);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        test.getLevel().setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState());
        player.setPos(pos.above().getBottomCenter());
        player.setOnGround(false);
        player.rejectHeat = true;
        player.step();
        test.assertTrue(!player.onGround() && GearCharge.stored(boots) == 50, "Rejected insulation granted footing");
        player.rejectHeat = false;
        player.step();
        test.assertTrue(player.onGround() && GearCharge.stored(boots) == 0
                && player.hasEffect(MobEffects.FIRE_RESISTANCE), "Last insulation dose failed");
        player.setOnGround(false);
        player.step();
        test.assertTrue(player.onGround(), "Paid insulation lost on empty boots");
        player.removeEffect(MobEffects.FIRE_RESISTANCE);
        player.setOnGround(false);
        player.step();
        test.assertTrue(!player.onGround(), "Expired insulation left free footing");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void oldBalanceAndWrongSlot(GameTestHelper test) {
        var player = new Diver(test);
        var head = new ItemStack(SteelGear.DRIVEN_HELMET.get());
        CustomData.update(DataComponents.CUSTOM_DATA, head, tag -> tag.putInt("pyrion_reservoir_mb", 1499));
        test.assertTrue(GearCharge.stored(GearCharge.reinforce(head)) == 1000, "Upgrade unlocked excess fuel");
        var misplaced = new ItemStack(SteelGear.DRIVEN_CHEST.get());
        player.setItemSlot(EquipmentSlot.HEAD, misplaced);
        var boots = player.wear(InlayCore.FIRE, 49);
        var flask = new ItemStack(Pyrion.FIELD_FLASK.get());
        new FieldFlask.Reservoir(flask).fill(new FluidStack(Pyrion.SOURCE.get(), 1), FluidAction.EXECUTE);
        player.setItemInHand(InteractionHand.MAIN_HAND, flask);
        flask.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
        test.assertTrue(FieldFlask.amount(flask) == 0 && GearCharge.stored(misplaced) == 0
                && GearCharge.stored(boots) == 50, "Wrong-slot armor diverted the final mB");
        test.succeed();
    }
}

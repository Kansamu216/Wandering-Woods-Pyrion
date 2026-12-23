package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class PyrionArmorGameTest {
    private static final class Wearer extends FakePlayer {
        boolean submerged;
        boolean creative;
        boolean spectator;
        int warnings;

        Wearer(GameTestHelper test) {
            super(test.getLevel(), new GameProfile(UUID.randomUUID(), "ArmourTest"));
            setPos(test.absolutePos(new BlockPos(2, 2, 2)).getCenter());
        }

        @Override public boolean isUnderWater() { return submerged; }
        @Override public boolean canDrownInFluidType(FluidType type) { return submerged; }
        @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
        @Override public boolean isCreative() { return creative; }
        @Override public boolean isSpectator() { return spectator; }
        @Override public void displayClientMessage(Component message, boolean overlay) {
            if (overlay) warnings++;
        }

        ItemStack equip(PyrionArmor armor, int amount) {
            var supply = new FluidTank(1000);
            supply.fill(new FluidStack(Pyrion.SOURCE.get(), amount), FluidAction.EXECUTE);
            var piece = new ItemStack(armor);
            GearCharge.refill(piece, supply);
            setItemSlot(armor.getEquipmentSlot(), piece);
            return piece;
        }

        void advance(int ticks) {
            for (int i = 0; i < ticks; i++) {
                tickCount++;
                PyrionArmor.onPlayerTick(new PlayerTickEvent.Post(this));
            }
        }

        float land(float distance, float multiplier) {
            var fall = new LivingFallEvent(this, distance, multiplier);
            PyrionArmor.onFall(fall);
            return fall.getDistance();
        }
    }

    private static ItemStack fill(ItemStack gear, int amount) {
        var supply = new FluidTank(amount);
        supply.fill(new FluidStack(Pyrion.SOURCE.get(), amount), FluidAction.EXECUTE);
        GearCharge.refill(gear, supply);
        return gear;
    }

    @GameTest(template = "kiln_test")
    public static void flaskSkipsFullGearOfEitherCapacity(GameTestHelper test) {
        for (var hand : InteractionHand.values()) {
            var player = new Wearer(test);
            var other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            var flask = new ItemStack(Pyrion.FIELD_FLASK.get());
            new FieldFlask.Reservoir(flask).fill(new FluidStack(Pyrion.SOURCE.get(), 1000), FluidAction.EXECUTE);
            var shield = new ItemStack(PyrionShield.DRIVEN.get());
            if (hand == InteractionHand.OFF_HAND) shield = GearCharge.reinforce(shield);
            fill(shield, GearCharge.capacity(shield));
            player.setItemInHand(other, shield);
            player.setItemInHand(hand, flask);
            var chest = player.equip(SteelGear.DRIVEN_CHEST.get(), 1000);
            var head = fill(GearCharge.reinforce(new ItemStack(SteelGear.DRIVEN_HELMET.get())), 1200);
            var feet = fill(GearCharge.reinforce(new ItemStack(SteelGear.DRIVEN_BOOTS.get())), 1100);
            player.setItemSlot(EquipmentSlot.HEAD, head);
            player.setItemSlot(EquipmentSlot.FEET, feet);
            flask.use(test.getLevel(), player, hand);
            test.assertTrue(GearCharge.stored(shield) == GearCharge.capacity(shield)
                    && GearCharge.stored(chest) == 1000 && GearCharge.stored(head) == 1200
                    && GearCharge.stored(feet) == 1500 && FieldFlask.amount(flask) == 600,
                    "Full held gear or full normal armour blocked the lowest refillable piece");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void reinforcedHandKeepsRefillPriorityAboveOneBucket(GameTestHelper test) {
        var player = new Wearer(test);
        var chest = player.equip(SteelGear.DRIVEN_CHEST.get(), 0);
        var shield = fill(GearCharge.reinforce(new ItemStack(PyrionShield.DRIVEN.get())), 1100);
        var flask = new ItemStack(Pyrion.FIELD_FLASK.get());
        new FieldFlask.Reservoir(flask).fill(new FluidStack(Pyrion.SOURCE.get(), 500), FluidAction.EXECUTE);
        player.setItemInHand(InteractionHand.OFF_HAND, shield);
        player.setItemInHand(InteractionHand.MAIN_HAND, flask);
        flask.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
        test.assertTrue(GearCharge.stored(shield) == 1500 && GearCharge.stored(chest) == 0
                && FieldFlask.amount(flask) == 100, "A partially charged held shield lost priority");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void lightStepRequiresFourMatchingSlots(GameTestHelper test) {
        var player = new Wearer(test);
        var speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        var fall = player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(SteelGear.HELMET.get()));
        player.equip(SteelGear.DRIVEN_CHEST.get(), 0);
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(SteelGear.LEGS.get()));
        player.equip(SteelGear.DRIVEN_BOOTS.get(), 0);
        player.advance(4);
        test.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * 1.05) < 1e-6
                && Math.abs(player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER) - fall * .85) < 1e-6,
                "Mixed steel set did not apply exactly one light step bonus");
        player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        player.advance(1);
        test.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed
                && player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER) == fall, "Unequipped set bonus lingered");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void regionalSafeguards(GameTestHelper test) {
        var wearer = new Wearer(test);
        for (var type : java.util.List.of(Infusion.TIDE, Infusion.DRIFT, Infusion.RIME, Infusion.CINDER)) {
            var armor = (PyrionArmor) type.host.get();
            wearer.setItemSlot(armor.getEquipmentSlot(), GearModule.with(wearer.equip(armor, 100), new ItemStack(type.module.get())));
        }
        wearer.submerged = true;
        wearer.setAirSupply(10);
        wearer.advance(1);
        var breath = wearer.getEffect(MobEffects.WATER_BREATHING);
        test.assertTrue(breath != null && breath.getDuration() == 720
                && GearCharge.stored(wearer.getItemBySlot(EquipmentSlot.HEAD)) == 75, "Tide core dose or duration");
        wearer.submerged = false;
        wearer.setOnGround(false);
        wearer.fallDistance = 5;
        wearer.setTicksFrozen(41);
        wearer.setRemainingFireTicks(80);
        test.assertTrue(wearer.mayFly(), "Charged flight core did not grant flight");
        wearer.getAbilities().flying = true;
        wearer.advance(2);
        test.assertTrue(wearer.getTicksFrozen() == 0 && wearer.hasEffect(MobEffects.FIRE_RESISTANCE)
                && !wearer.isOnFire(), "Regional safeguards");
        test.assertTrue(GearCharge.stored(wearer.getItemBySlot(EquipmentSlot.FEET)) == 50
                && GearCharge.stored(wearer.getItemBySlot(EquipmentSlot.CHEST)) == 98
                && GearCharge.stored(wearer.getItemBySlot(EquipmentSlot.LEGS)) == 90,
                "Repeated or missing charge");
        wearer.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        wearer.advance(1);
        test.assertTrue(!wearer.mayFly() && !wearer.getAbilities().flying, "Flight survived removing the chestplate");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void boostStopsAtEmpty(GameTestHelper test) {
        var player = new Wearer(test);
        var chest = player.equip(SteelGear.DRIVEN_CHEST.get(), 110);
        player.setOnGround(false);
        player.setShiftKeyDown(true);
        player.fallDistance = 8;
        player.advance(20);
        var lift = player.getEffect(MobEffects.LEVITATION);
        test.assertTrue(lift != null && lift.getDuration() == 5 && !player.getAbilities().mayfly,
                "Thrust must grant only short-lived lift");
        test.assertTrue(GearCharge.stored(chest) == 60 && player.fallDistance == 0
                && player.getDeltaMovement().y == .52 && player.warnings == 0, "Five thrusts without a low fuel overlay");
        player.advance(24);
        player.removeEffect(MobEffects.LEVITATION);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 6;
        player.advance(40);
        test.assertTrue(GearCharge.stored(chest) == 0 && !player.hasEffect(MobEffects.LEVITATION) && player.getDeltaMovement().y == 0
                && player.fallDistance == 6 && player.warnings == 0, "Empty thrust must stop without an overlay");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void sprintAndAirRequireNeed(GameTestHelper test) {
        var player = new Wearer(test);
        var legs = player.equip(SteelGear.DRIVEN_LEGS.get(), 1000);
        var helmet = player.equip(SteelGear.DRIVEN_HELMET.get(), 1000);
        player.setOnGround(true);
        player.setSprinting(true);
        player.advance(3);
        test.assertTrue(GearCharge.stored(legs) == 1000, "Stationary sprint charged");
        player.setPos(player.position().add(.25, 0, 0));
        player.advance(1);
        player.setPos(player.position().add(.25, 0, 0));
        player.advance(1);
        test.assertTrue(GearCharge.stored(legs) == 990 && player.hasEffect(MobEffects.MOVEMENT_SPEED),
                "Moving sprint must pay once while Speed is active");
        player.submerged = true;
        player.setAirSupply(60);
        player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 40));
        player.advance(1);
        test.assertTrue(GearCharge.stored(helmet) == 1000, "Water breathing must conserve air");
        player.removeEffect(MobEffects.WATER_BREATHING);
        player.advance(2);
        test.assertTrue(GearCharge.stored(helmet) == 975 && player.getAirSupply() == player.getMaxAirSupply(),
                "One air refill must restore breath");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void cushionOnlyDamagingFalls(GameTestHelper test) {
        var player = new Wearer(test);
        var boots = player.equip(SteelGear.DRIVEN_BOOTS.get(), 39);
        player.creative = true;
        player.land(14, 1);
        player.creative = false;
        player.spectator = true;
        player.land(14, 1);
        player.spectator = false;
        player.getAttribute(Attributes.SAFE_FALL_DISTANCE).setBaseValue(6);
        player.land(6, 1);
        player.land(14, 0);
        test.assertTrue(GearCharge.stored(boots) == 39 && player.warnings == 0, "Harmless fall activated boots");
        test.assertTrue(player.land(14, 1) == 4 && player.land(14, 1) == 14 && GearCharge.stored(boots) == 19
                && player.warnings == 0, "Only one landing can be cushioned with 39 mB, without an overlay");
        test.succeed();
    }
}

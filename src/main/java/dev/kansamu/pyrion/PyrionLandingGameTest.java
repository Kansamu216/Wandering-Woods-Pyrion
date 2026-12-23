package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class PyrionLandingGameTest {
    private static ItemStack fill(ItemStack gear, int amount) {
        var supply = new FluidTank(1500);
        if (amount > 0) supply.fill(new FluidStack(Pyrion.SOURCE.get(), amount), FluidAction.EXECUTE);
        GearCharge.refill(gear, supply);
        return gear;
    }

    private static ServerPlayer wearer(GameTestHelper test, int fuel) {
        var level = test.getLevel();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "LandingCheck"), false);
        var player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND),
                player, cookie) {
            @Override public void send(Packet<?> packet, PacketSendListener listener) {}
        };
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(test.absolutePos(new BlockPos(2, 2, 1)).getBottomCenter());
        // Let the real ServerPlayer spawn protection expire before testing damage.
        for (int i = 0; i < 70; i++) player.tick();
        var chest = new ItemStack(SteelGear.DRIVEN_CHEST.get());
        if (fuel > 1000) chest = GearCharge.reinforce(chest);
        chest = GearModule.with(chest, new ItemStack(InlayCore.FLIGHT.get()));
        player.setItemSlot(EquipmentSlot.CHEST, fill(chest, fuel));
        advance(player);
        return player;
    }

    private static void advance(ServerPlayer player) {
        player.tickCount++;
        PyrionArmor.onPlayerTick(new PlayerTickEvent.Post(player));
    }

    private static float land(ServerPlayer player) {
        float before = player.getHealth();
        player.causeFallDamage(12, 1, player.damageSources().fall());
        return before - player.getHealth();
    }

    @GameTest(template = "kiln_test")
    public static void chargedChestDoesNotReplaceBoots(GameTestHelper test) {
        float control = land(wearer(test, 0));
        test.assertTrue(control > 0, "No survival fall damage");
        for (int fuel : new int[]{1, 500, 1000, 1500}) {
            var player = wearer(test, fuel);
            test.assertTrue(player.mayFly() && !player.getAbilities().flying && land(player) == control
                    && GearCharge.stored(player.getItemBySlot(EquipmentSlot.CHEST)) == fuel,
                    "Idle flight core altered a fall at " + fuel);
        }
        var player = wearer(test, 500);
        var boots = fill(new ItemStack(SteelGear.DRIVEN_BOOTS.get()), 40);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        test.assertTrue(land(player) == 0 && GearCharge.stored(boots) == 20, "Boot cushioning was bypassed");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void shutdownProtectsOnlyTheTransition(GameTestHelper test) {
        for (int fuel : new int[]{1, 2, 3}) {
            var player = wearer(test, fuel);
            var chest = player.getItemBySlot(EquipmentSlot.CHEST);
            player.getAbilities().flying = true;
            player.fallDistance = 12;
            advance(player);
            test.assertTrue(GearCharge.stored(chest) == fuel - 1 && player.fallDistance == 0 && land(player) == 0,
                    "Powered descent or last fuel tick failed");
            if (fuel > 1) {
                if (fuel == 2) player.getAbilities().flying = false;
                else player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                player.fallDistance = 12;
                advance(player);
            }
            test.assertTrue(!player.getAbilities().flying && player.mayFly() == (fuel == 2)
                    && player.fallDistance == 0 && land(player) == 0, "Unsafe flight shutdown");
            advance(player);
            test.assertTrue(land(player) > 0, "Grace persisted into a fresh fall");
        }
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void onlyIndependentGrantsProtectIdleFlight(GameTestHelper test) {
        var player = wearer(test, 10);
        var flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        var boost = new AttributeModifier(Pyrion.id("test_multiplier"), .5,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        flight.addTransientModifier(boost);
        test.assertTrue(land(player) > 0 && flight.hasModifier(boost.id()),
                "An unrelated multiplier granted free immunity or was removed");
        var nativeFlyer = wearer(test, 10);
        nativeFlyer.getAbilities().mayfly = true;
        nativeFlyer.getAbilities().flying = true;
        advance(nativeFlyer);
        test.assertTrue(nativeFlyer.getAbilities().flying && nativeFlyer.mayFly() && land(nativeFlyer) == 0
                && GearCharge.stored(nativeFlyer.getItemBySlot(EquipmentSlot.CHEST)) == 10,
                "Chest interfered with an abilities-based grant");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void otherFlightGrantsSurviveChestRemoval(GameTestHelper test) {
        var player = wearer(test, 10);
        var flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        var other = new AttributeModifier(Pyrion.id("test_other_flight"), 1, AttributeModifier.Operation.ADD_VALUE);
        flight.addTransientModifier(other);
        test.assertTrue(land(player) == 0, "Another flight source lost its immunity");
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        player.getAbilities().flying = true;
        advance(player);
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        advance(player);
        test.assertTrue(flight.hasModifier(other.id()) && player.mayFly() && player.getAbilities().flying
                && GearCharge.stored(chest) == 10, "Interfered with external flight");
        test.succeed();
    }
}

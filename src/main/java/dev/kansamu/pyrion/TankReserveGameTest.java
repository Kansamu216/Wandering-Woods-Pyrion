package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class TankReserveGameTest {
    private static final BlockPos BASE = new BlockPos(2, 2, 2);

    private static Tank place(GameTestHelper test, BlockPos pos) {
        test.setBlock(pos, Pyrion.TANK.get());
        return (Tank) test.getBlockEntity(pos);
    }

    private static FluidStack fuel(int amount) {
        return new FluidStack(Pyrion.SOURCE.get(), amount);
    }

    private static BlockHitResult hit(Tank tank) {
        var pos = tank.getBlockPos();
        return new BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false);
    }

    private static void toggle(Tank tank, Player player) {
        player.setShiftKeyDown(true);
        tank.getBlockState().useWithoutItem(player.level(), player, hit(tank));
        player.setShiftKeyDown(false);
    }

    private static void use(Tank tank, Player player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        TankBlock.useContainerOnTank(new PlayerInteractEvent.RightClickBlock(
                player, InteractionHand.MAIN_HAND, tank.getBlockPos(), hit(tank)));
    }

    @GameTest(template = "kiln_test")
    public static void tankReserveAcrossPorts(GameTestHelper test) {
        var level = test.getLevel();
        var top = place(test, BASE.above());
        var cached = top.port();
        cached.fill(fuel(1125), FluidAction.EXECUTE);
        var menu = new TankMenu(1, top);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        toggle(top, player);
        var base = place(test, BASE);
        test.setBlock(BASE.north(), Pyrion.PIPE.get());
        var pipe = level.getCapability(Capabilities.FluidHandler.BLOCK, base.getBlockPos().north(), Direction.NORTH);
        var side = level.getCapability(Capabilities.FluidHandler.BLOCK, base.getBlockPos(), Direction.DOWN);
        menu.broadcastChanges();
        test.assertTrue(menu.amount() == 1125 && menu.reserve() == 1000 && menu.capacity() == 2 * Tank.UNIT,
                "Open menu lost the shared reserve or hid actual stock");
        test.assertTrue(pipe != null && side != null && pipe.drain(500, FluidAction.SIMULATE).getAmount() == 125
                && side.drain(fuel(500), FluidAction.SIMULATE).getAmount() == 125
                && cached.drain(Integer.MAX_VALUE, FluidAction.SIMULATE).getAmount() == 125
                && top.stored().getAmount() == 1125 && base.stored().isEmpty(), "Preview bypassed reserve or moved fuel");
        test.assertTrue(pipe.drain(500, FluidAction.EXECUTE).getAmount() == 125
                && cached.drain(1, FluidAction.EXECUTE).isEmpty()
                && side.drain(fuel(1), FluidAction.EXECUTE).isEmpty(), "Another face spent the same surplus");
        test.assertTrue(side.fill(fuel(1), FluidAction.EXECUTE) == 1
                && cached.drain(2, FluidAction.EXECUTE).getAmount() == 1, "Surplus did not reopen after refill");
        test.setBlock(BASE.above(), Blocks.AIR);
        test.assertTrue(base.port().drain(1, FluidAction.EXECUTE).isEmpty(), "Removing the upper tank lost protection");
        toggle(base, player);
        test.assertTrue(side.drain(1000, FluidAction.EXECUTE).getAmount() == 1000, "Cannot release reserve");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void refillWornSetKeepsTheFlaskReserve(GameTestHelper test) {
        var tank = place(test, BASE);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        toggle(tank, player);
        tank.port().fill(fuel(3250), FluidAction.EXECUTE);
        var pick = new ItemStack(DrivenTools.PICKAXE.get());
        var helmet = new ItemStack(SteelGear.DRIVEN_HELMET.get());
        var chest = new ItemStack(SteelGear.DRIVEN_CHEST.get());
        var boots = new ItemStack(SteelGear.DRIVEN_BOOTS.get());
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.setItemSlot(EquipmentSlot.FEET, boots);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(DrivenTools.PICKAXE.get()));
        player.setShiftKeyDown(false);
        use(tank, player, pick);
        test.assertTrue(GearCharge.stored(pick) == 1000 && tank.stored().getAmount() == 2250
                && GearCharge.stored(chest) == 0, "Ordinary use serviced extra armour");
        player.setShiftKeyDown(true);
        use(tank, player, pick);
        test.assertTrue(GearCharge.stored(chest) == 1000 && GearCharge.stored(helmet) == 250
                && GearCharge.stored(boots) == 0 && GearCharge.stored(player.getOffhandItem()) == 0
                && tank.stored().getAmount() == 1000, "Worn set leaked fuel or consumed a manual reserve");
        tank.port().fill(fuel(1000), FluidAction.EXECUTE);
        use(tank, player, pick);
        test.assertTrue(GearCharge.stored(helmet) == 250 && GearCharge.stored(boots) == 1000,
                "Emptiest piece did not take priority");
        tank.port().fill(fuel(1000), FluidAction.EXECUTE);
        use(tank, player, pick);
        use(tank, player, pick);
        test.assertTrue(GearCharge.stored(helmet) == 1000 && tank.stored().getAmount() == 1250,
                "Refilling twice lost fuel");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void tankReserveManualPriority(GameTestHelper test) {
        var tank = place(test, BASE);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        toggle(tank, player);
        tank.port().fill(fuel(1000), FluidAction.EXECUTE);
        var machine = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "TankTest"));
        toggle(tank, machine);
        use(tank, machine, new ItemStack(Pyrion.FIELD_FLASK.get()));
        test.assertTrue(tank.stored().getAmount() == 1000 && tank.port().drain(1, FluidAction.SIMULATE).isEmpty(),
                "Fake player bypassed the reserve");
        var flask = new ItemStack(Pyrion.FIELD_FLASK.get());
        use(tank, player, flask);
        test.assertTrue(FieldFlask.amount(flask) == 1000 && tank.stored().isEmpty(), "Reserved flask inaccessible");
        player.setShiftKeyDown(true);
        use(tank, player, flask);
        player.setShiftKeyDown(false);
        test.assertTrue(FieldFlask.amount(flask) == 0 && tank.port().drain(1, FluidAction.EXECUTE).isEmpty(),
                "Returning fuel disabled the reserve");
        use(tank, player, new ItemStack(Items.BUCKET));
        test.assertTrue(player.getMainHandItem().is(Pyrion.BUCKET.get()) && tank.stored().isEmpty(), "Bucket blocked");
        tank.port().fill(fuel(350), FluidAction.EXECUTE);
        test.assertTrue(tank.port().drain(1, FluidAction.EXECUTE).isEmpty(), "Stock below threshold leaked");
        var boots = new ItemStack(SteelGear.DRIVEN_BOOTS.get());
        use(tank, player, boots);
        test.assertTrue(GearCharge.stored(boots) == 350 && tank.stored().isEmpty(), "Gear refill blocked");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void tankReservePersistence(GameTestHelper test) {
        var registries = test.getLevel().registryAccess();
        var tank = place(test, BASE);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        tank.port().fill(fuel(625), FluidAction.EXECUTE);
        var legacy = tank.saveWithoutMetadata(registries);
        toggle(tank, player);
        var saved = tank.saveWithoutMetadata(registries);
        var sync = tank.getUpdateTag(registries);
        tank.loadWithComponents(legacy, registries);
        test.assertTrue(tank.port().drain(1000, FluidAction.SIMULATE).getAmount() == 625, "Legacy tank was locked");
        for (var tag : java.util.List.of(saved, sync)) {
            tank.loadWithComponents(tag, registries);
            test.assertTrue(tank.stored().getAmount() == 625 && tank.port().drain(1, FluidAction.EXECUTE).isEmpty(),
                    "Reserve lost on save or sync");
            toggle(tank, player);
        }
        test.succeed();
    }
}

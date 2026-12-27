package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.BrewPotBlockEntity;
import dev.kansamu.pyrion.forge.machine.WorkshopMachine;
import dev.kansamu.pyrion.forge.machine.WorkshopMachineMenu;
import dev.kansamu.pyrion.shared.PyrionIds;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionWorkshopMachineMenuGameTests {
    private PyrionWorkshopMachineMenuGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machine_menus")
    public static void rightClickOpensAllFiveWorkshopMenus(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        Player player = test.makeMockPlayer();
        BlockPos origin = BlockPos.ZERO;
        net.minecraft.world.level.block.Block[] blocks = new net.minecraft.world.level.block.Block[]{
                PyrionForgeMachineRegistries.KILN,
                PyrionForgeMachineRegistries.STEEL_FURNACE,
                PyrionForgeMachineRegistries.FORGING_TABLE,
                PyrionForgeMachineRegistries.ASSEMBLY_TABLE,
                PyrionForgeMachineRegistries.BREW_POT
        };

        for (int index = 0; index < blocks.length; index++) {
            BlockPos position = origin.offset(index * 2, 0, 0);
            test.setBlock(position, blocks[index]);
            BlockPos absolute = test.absolutePos(position);
            player.setPos(absolute.getX() + 0.5D, absolute.getY() + 0.5D, absolute.getZ() + 1.5D);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            BlockHitResult hit = new BlockHitResult(
                    Vec3.atCenterOf(absolute), Direction.NORTH, absolute, false);
            InteractionResult result = blocks[index].use(
                    level.getBlockState(absolute), level, absolute, player, InteractionHand.MAIN_HAND, hit);
            test.assertTrue(result.consumesAction(), "right click did not consume for machine " + index);
            WorkshopMachineMenu menu = new WorkshopMachineMenu(
                    0,
                    player.getInventory(),
                    level.getBlockEntity(absolute));
            test.assertTrue(menu.stillValid(player),
                    "menu created for right-clicked machine was not valid " + index);
            menu.removed(player);
            player.closeContainer();
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machine_menus")
    public static void workshopMachineMenuProtocolCoversAllFiveMachines(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        Player player = test.makeMockPlayer();
        BlockPos origin = BlockPos.ZERO;
        BlockPos absoluteOrigin = test.absolutePos(origin);
        player.setPos(absoluteOrigin.getX() + 0.5D, absoluteOrigin.getY() + 0.5D, absoluteOrigin.getZ() + 0.5D);

        BlockPos[] positions = new BlockPos[]{
                origin,
                origin.offset(2, 0, 0),
                origin.offset(4, 0, 0),
                origin.offset(6, 0, 0),
                origin.offset(8, 0, 0)
        };
        net.minecraft.world.level.block.Block[] blocks = new net.minecraft.world.level.block.Block[]{
                PyrionForgeMachineRegistries.KILN,
                PyrionForgeMachineRegistries.STEEL_FURNACE,
                PyrionForgeMachineRegistries.FORGING_TABLE,
                PyrionForgeMachineRegistries.ASSEMBLY_TABLE,
                PyrionForgeMachineRegistries.BREW_POT
        };

        for (int index = 0; index < positions.length; index++) {
            test.setBlock(positions[index], blocks[index]);
            BlockPos absolute = test.absolutePos(positions[index]);
            BlockEntity entity = level.getBlockEntity(absolute);
            test.assertTrue(
                    entity instanceof WorkshopMachine || entity instanceof BrewPotBlockEntity,
                    "machine did not create a menu-compatible block entity");

            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                buffer.writeBlockPos(absolute);
                WorkshopMachineMenu menu = new WorkshopMachineMenu(0, player.getInventory(), buffer);
                test.assertTrue(menu.getMachinePos().equals(absolute), "menu lost its block position");
                test.assertTrue(menu.getSlot(0).getSlotIndex() == WorkshopMachine.INPUT,
                        "menu input slot is not slot zero");
                test.assertTrue(menu.getSlot(1).getSlotIndex() == WorkshopMachine.AUXILIARY,
                        "menu auxiliary slot is not slot one");
                test.assertTrue(menu.getSlot(2).getSlotIndex() == WorkshopMachine.OUTPUT,
                        "menu output slot is not slot two");
                test.assertTrue(menu.stillValid(player), "menu rejected a nearby player");
                test.assertTrue(menu.isBrewPot() == (entity instanceof BrewPotBlockEntity),
                        "menu did not identify Brew Pot correctly");
                menu.removed(player);
            } finally {
                buffer.release();
            }
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machine_menus")
    public static void workshopMachineMenuTransfersItemsAndReflectsProgress(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.KILN);
        BlockPos absolute = test.absolutePos(position);
        WorkshopMachine machine = (WorkshopMachine) level.getBlockEntity(absolute);
        Player player = test.makeMockPlayer();
        player.setPos(absolute.getX() + 0.5D, absolute.getY() + 0.5D, absolute.getZ() + 0.5D);

        WorkshopMachineMenu menu = new WorkshopMachineMenu(0, player.getInventory(), machine);
        player.getInventory().setItem(9, new ItemStack(PyrionForgeRegistries.UNFIRED_BRICK.get()));
        player.getInventory().setItem(10, new ItemStack(Items.COAL));
        ItemStack movedInput = menu.quickMoveStack(player, 3);
        ItemStack movedAuxiliary = menu.quickMoveStack(player, 4);

        test.assertTrue(!movedInput.isEmpty(), "quick move did not move the machine input");
        test.assertTrue(!movedAuxiliary.isEmpty(), "quick move did not move the machine auxiliary");
        test.assertTrue(machine.getItem(WorkshopMachine.INPUT).is(PyrionForgeRegistries.UNFIRED_BRICK.get()),
                "menu did not transfer the input into slot zero");
        test.assertTrue(machine.getItem(WorkshopMachine.AUXILIARY).is(Items.COAL),
                "menu did not transfer the auxiliary item into slot one");

        for (int tick = 0; tick < 10; tick++) {
            WorkshopMachine.serverTick(level, absolute, level.getBlockState(absolute), machine);
        }
        test.assertTrue(menu.getProgress() == machine.progress(), "menu progress did not reflect the server value");
        test.assertTrue(menu.getDuration() == machine.duration(), "menu duration did not reflect the machine");

        for (int tick = 10; tick < machine.duration(); tick++) {
            WorkshopMachine.serverTick(level, absolute, level.getBlockState(absolute), machine);
        }
        test.assertTrue(!machine.getItem(WorkshopMachine.OUTPUT).isEmpty(),
                "machine did not produce an output for menu extraction");
        ItemStack extracted = menu.getSlot(2).remove(1);
        test.assertTrue(!extracted.isEmpty(), "menu did not extract the output slot");
        test.assertTrue(machine.getItem(WorkshopMachine.OUTPUT).isEmpty(),
                "menu output extraction left the output behind");
        menu.removed(player);
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machine_menus")
    public static void emptyHandRightClickOpensWorkshopMachineMenus(GameTestHelper test) {
        Player player = test.makeMockPlayer();
        BlockPos[] positions = new BlockPos[]{BlockPos.ZERO, BlockPos.ZERO.offset(2, 0, 0)};
        net.minecraft.world.level.block.Block[] blocks = new net.minecraft.world.level.block.Block[]{
                PyrionForgeMachineRegistries.KILN,
                PyrionForgeMachineRegistries.BREW_POT
        };
        for (int index = 0; index < positions.length; index++) {
            test.setBlock(positions[index], blocks[index]);
            BlockPos absolute = test.absolutePos(positions[index]);
            player.setPos(absolute.getX() + 0.5D, absolute.getY() + 0.5D, absolute.getZ() + 1.5D);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            BlockHitResult hit = new BlockHitResult(
                    Vec3.atCenterOf(absolute), Direction.NORTH, absolute, false);
            InteractionResult result = blocks[index].use(
                    test.getLevel().getBlockState(absolute),
                    test.getLevel(),
                    absolute,
                    player,
                    InteractionHand.MAIN_HAND,
                    hit);
            test.assertTrue(result.consumesAction(), "right-click did not consume the machine interaction");
            WorkshopMachineMenu menu = new WorkshopMachineMenu(
                    0,
                    player.getInventory(),
                    test.getLevel().getBlockEntity(absolute));
            test.assertTrue(menu.stillValid(player), "right-clicked machine did not produce a valid menu");
            menu.removed(player);
            player.closeContainer();
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machine_menus")
    public static void brewPotMenuCarriesWaterAndProgressData(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.BREW_POT);
        BlockPos absolute = test.absolutePos(position);
        BrewPotBlockEntity pot = (BrewPotBlockEntity) test.getLevel().getBlockEntity(absolute);
        Player player = test.makeMockPlayer();
        player.setPos(absolute.getX() + 0.5D, absolute.getY() + 0.5D, absolute.getZ() + 0.5D);
        pot.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER, null)
                .ifPresent(handler -> handler.fill(
                        new net.minecraftforge.fluids.FluidStack(
                                net.minecraft.world.level.material.Fluids.WATER,
                                BrewPotBlockEntity.WATER_PER_BATCH),
                        net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE));

        WorkshopMachineMenu menu = new WorkshopMachineMenu(0, player.getInventory(), pot);
        test.assertTrue(menu.isBrewPot(), "Brew Pot menu did not expose its fluid mode");
        test.assertTrue(menu.getWaterAmount() == BrewPotBlockEntity.WATER_PER_BATCH,
                "Brew Pot menu did not reflect its water amount");
        test.assertTrue(menu.getDuration() == BrewPotBlockEntity.BREW_TIME,
                "Brew Pot menu did not expose its brew duration");
        menu.removed(player);
        test.succeed();
    }
}

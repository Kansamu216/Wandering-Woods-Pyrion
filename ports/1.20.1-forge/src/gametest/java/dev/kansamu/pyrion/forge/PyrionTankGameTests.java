package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

import java.util.List;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionTankGameTests {
    private PyrionTankGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_tank")
    public static void tankIsRegisteredWithBlockItemAndBlockEntity(GameTestHelper test) {
        test.assertTrue(PyrionForgeRegistries.TANK.isPresent(), "tank block was not registered");
        test.assertTrue(
                BuiltInRegistries.BLOCK.get(PyrionForgeRegistries.TANK.getId()) == PyrionForgeRegistries.TANK.get(),
                "tank is missing from the runtime block registry");
        test.assertTrue(
                BuiltInRegistries.ITEM.get(PyrionForgeRegistries.TANK.getId())
                        == PyrionForgeRegistries.TANK.get().asItem(),
                "tank is missing its BlockItem");
        test.assertTrue(
                PyrionForgeRegistries.TANK_BLOCK_ENTITY.isPresent(),
                "tank BlockEntityType was not registered");
        test.assertTrue(
                BuiltInRegistries.BLOCK_ENTITY_TYPE.get(PyrionForgeRegistries.TANK_BLOCK_ENTITY.getId())
                        == PyrionForgeRegistries.TANK_BLOCK_ENTITY.get(),
                "tank BlockEntityType is missing from the runtime registry");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_tank")
    public static void tankPlacementCreatesBlockEntityAndSavesNbt(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeRegistries.TANK.get());

        BlockEntity blockEntity = test.getBlockEntity(position);
        test.assertTrue(blockEntity instanceof TankBlockEntity, "placed tank has no TankBlockEntity");
        TankBlockEntity tank = (TankBlockEntity) blockEntity;
        tank.setFluid("minecraft:water", 1000);
        tank.setStoredItem(new ItemStack(Items.IRON_INGOT, 3));

        CompoundTag saved = tank.saveWithoutMetadata();
        test.assertTrue(saved.getString("FluidId").equals("minecraft:water"),
                "tank NBT did not save its fluid id");
        test.assertTrue(saved.getInt("FluidAmount") == 1000,
                "tank NBT did not save its fluid amount");
        test.assertTrue(saved.contains("StoredItem"),
                "tank NBT did not save its stored item");

        TankBlockEntity loaded = new TankBlockEntity(position, PyrionForgeRegistries.TANK.get().defaultBlockState());
        loaded.load(saved);
        test.assertTrue(loaded.fluidId().equals("minecraft:water"),
                "tank NBT load lost its fluid id");
        test.assertTrue(loaded.fluidAmount() == 1000,
                "tank NBT load lost its fluid amount");
        test.assertTrue(loaded.storedItem().is(Items.IRON_INGOT)
                        && loaded.storedItem().getCount() == 3,
                "tank NBT load lost its stored item");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_tank")
    public static void tankMenuProtocolRetainsPositionAndValidity(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeRegistries.TANK.get());

        var player = test.makeMockPlayer();
        BlockPos absolutePosition = test.absolutePos(position);
        player.setPos(
                absolutePosition.getX() + 0.5D,
                absolutePosition.getY() + 0.5D,
                absolutePosition.getZ() + 0.5D);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeBlockPos(absolutePosition);
            TankMenu menu = new TankMenu(0, player.getInventory(), buffer);
            test.assertTrue(
                    menu.getTankPos().equals(absolutePosition),
                    "TankMenu did not retain the protocol block position");
            test.assertTrue(menu.stillValid(player),
                    "TankMenu rejected the player while the Tank still existed");
            test.setBlock(position, Blocks.AIR);
            test.assertFalse(menu.stillValid(player),
                    "TankMenu remained valid after its Tank block was removed");
            menu.removed(player);
        } finally {
            buffer.release();
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_tank")
    public static void tankFluidCapabilityHonorsSimulationExecutionAndCapacity(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeRegistries.TANK.get());

        TankBlockEntity tank = (TankBlockEntity) test.getBlockEntity(position);
        LazyOptional<IFluidHandler> optional =
                tank.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP);
        test.assertTrue(optional.isPresent(), "tank did not expose ForgeCapabilities.FLUID_HANDLER");

        IFluidHandler handler = optional.orElse(null);
        test.assertTrue(handler != null, "tank fluid capability returned no handler");
        test.assertTrue(handler.getTanks() == 1, "tank must expose one fluid tank");
        test.assertTrue(
                handler.getTankCapacity(0) == PyrionForgeCapabilities.TANK_CAPACITY,
                "tank exposed the wrong fluid capacity");

        FluidStack requested = new FluidStack(Fluids.WATER, PyrionForgeCapabilities.TANK_CAPACITY + 500);
        int simulated = handler.fill(requested, IFluidHandler.FluidAction.SIMULATE);
        test.assertTrue(
                simulated == PyrionForgeCapabilities.TANK_CAPACITY,
                "SIMULATE did not clamp to the tank capacity");
        test.assertTrue(tank.fluidAmount() == 0, "SIMULATE changed the tank contents");

        int filled = handler.fill(requested, IFluidHandler.FluidAction.EXECUTE);
        test.assertTrue(
                filled == PyrionForgeCapabilities.TANK_CAPACITY,
                "EXECUTE did not fill only the available capacity");
        test.assertTrue(
                tank.fluidAmount() == PyrionForgeCapabilities.TANK_CAPACITY,
                "EXECUTE did not persist the filled amount");
        test.assertTrue(
                handler.fill(new FluidStack(Fluids.WATER, 1), IFluidHandler.FluidAction.EXECUTE) == 0,
                "full tank accepted fluid beyond its capacity");
        test.assertTrue(
                handler.fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE) == 0,
                "water-only tank accepted lava");

        FluidStack simulatedDrain = handler.drain(750, IFluidHandler.FluidAction.SIMULATE);
        test.assertTrue(simulatedDrain.getAmount() == 750, "SIMULATE drain returned the wrong amount");
        test.assertTrue(
                tank.fluidAmount() == PyrionForgeCapabilities.TANK_CAPACITY,
                "SIMULATE drain changed the tank contents");

        FluidStack executedDrain = handler.drain(750, IFluidHandler.FluidAction.EXECUTE);
        test.assertTrue(executedDrain.getAmount() == 750, "EXECUTE drain returned the wrong amount");
        test.assertTrue(
                tank.fluidAmount() == PyrionForgeCapabilities.TANK_CAPACITY - 750,
                "EXECUTE drain did not remove the requested amount");

        CompoundTag saved = tank.saveWithoutMetadata();
        TankBlockEntity loaded =
                new TankBlockEntity(position, PyrionForgeRegistries.TANK.get().defaultBlockState());
        loaded.load(saved);
        test.assertTrue(
                loaded.fluidAmount() == PyrionForgeCapabilities.TANK_CAPACITY - 750,
                "fluid capability state was not restored from NBT");
        test.assertTrue(
                loaded.fluidId().equals("minecraft:water"),
                "restored fluid capability lost its fluid id");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_tank")
    public static void tankDropsItself(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        Block block = PyrionForgeRegistries.TANK.get();
        List<ItemStack> drops = Block.getDrops(
                block.defaultBlockState(), level, BlockPos.ZERO, null, null, ItemStack.EMPTY);
        test.assertTrue(
                drops.stream().anyMatch(stack -> stack.is(PyrionForgeRegistries.TANK_ITEM.get())),
                "tank must drop its BlockItem");
        test.succeed();
    }
}

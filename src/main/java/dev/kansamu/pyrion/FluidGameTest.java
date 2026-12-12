package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class FluidGameTest {
    @GameTest(template = "kiln_test")
    public static void largeTankMenu(GameTestHelper test) {
        var base = new BlockPos(2, 2, 2);
        for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
            test.setBlock(base.offset(x, y, z), Pyrion.TANK.get());
        }
        var top = (Tank) test.getBlockEntity(base.above(2));
        var bottom = (Tank) test.getBlockEntity(base);
        var menu = new TankMenu(1, bottom);
        test.assertTrue(menu.capacity() == 216000 && menu.amount() == 0, "Empty group capacity");
        top.port().fill(new FluidStack(Pyrion.SOURCE.get(), 216000), FluidAction.EXECUTE);
        menu.broadcastChanges();
        test.assertTrue(menu.amount() == 216000, "Full tank reading");
        top.port().drain(1, FluidAction.EXECUTE);
        menu.broadcastChanges();
        test.assertTrue(menu.amount() == 215999, "Preserve sub-bucket amounts");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void splitTankPreservesDroppedShare(GameTestHelper test) {
        var base = new BlockPos(2, 2, 2);
        var corner = base.offset(1, 0, 1);
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            test.setBlock(base.offset(x, 0, z), Pyrion.TANK.get());
        }
        var level = test.getLevel();
        var origin = (Tank) test.getBlockEntity(base);
        origin.port().fill(new FluidStack(Pyrion.SOURCE.get(), 4001), FluidAction.EXECUTE);
        var part = (Tank) test.getBlockEntity(corner);
        var drops = net.minecraft.world.level.block.Block.getDrops(part.getBlockState(), level, part.getBlockPos(), part);
        test.assertTrue(drops.size() == 1, "Expected one tank item");
        test.setBlock(corner, Blocks.AIR);
        test.assertTrue(origin.port().getTankCapacity(0) == Tank.UNIT && origin.stored().getAmount() == 1001,
                "Split must invalidate the old group within the same tick");
        test.setBlock(corner, Pyrion.TANK.get());
        test.assertTrue(net.minecraft.world.item.BlockItem.updateCustomBlockEntityTag(level, null, test.absolutePos(corner), drops.getFirst()),
                "Dropped item must restore the removed cell");
        test.assertTrue(origin.port().getFluidInTank(0).getAmount() == 4001, "Reassembly must conserve the odd millibucket");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void upperInletFillsLowerLayer(GameTestHelper test) {
        BlockPos base = new BlockPos(2, 2, 2);
        for (int y = 0; y < 2; y++) {
            for (int x = 0; x < 2; x++) {
                for (int z = 0; z < 2; z++) test.setBlock(base.offset(x, y, z), Pyrion.TANK.get());
            }
        }
        test.runAfterDelay(10, () -> {
            Tank lower = (Tank) test.getBlockEntity(base);
            Tank upper = (Tank) test.getBlockEntity(base.offset(1, 1, 1));
            test.assertTrue(test.getBlockState(base).getValue(TankBlock.ABOVE)
                    && test.getBlockState(base.offset(1, 1, 1)).getValue(TankBlock.BELOW), "Internal caps must be hidden");
            test.assertTrue(upper.port().getTankCapacity(0) == 8 * Tank.UNIT, "Both layers must share capacity");
            upper.port().fill(new FluidStack(Pyrion.SOURCE.get(), 16000), FluidAction.EXECUTE);
            test.assertTrue(lower.fillRatio() == .5F && upper.fillRatio() == 0, "A top inlet must fill the lowest layer first");
            test.assertTrue(lower.port().getFluidInTank(0).getAmount() == 16000, "Top and bottom must share inventory");
            upper.port().fill(new FluidStack(Pyrion.SOURCE.get(), 20000), FluidAction.EXECUTE);
            test.assertTrue(lower.fillRatio() == 1 && upper.fillRatio() == .125F, "Liquid must rise above a full bottom layer");
            test.assertTrue(lower.port().drain(20000, FluidAction.EXECUTE).getAmount() == 20000 && upper.fillRatio() == 0,
                    "Draining at the bottom must lower the same liquid surface");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 340)
    public static void kilnFeedsSteelThroughPipe(GameTestHelper test) {
        BlockPos kilnPos = new BlockPos(2, 2, 2);
        BlockPos port = kilnPos.south();
        BlockPos elbow = port.south();
        BlockPos steelPos = elbow.east();
        BlockPos storage = elbow.west();
        test.setBlock(kilnPos, Pyrion.CORE.get().defaultBlockState().setValue(KilnBlock.FACING, Direction.SOUTH).setValue(KilnBlock.WIDE, true));
        test.setBlock(kilnPos.east(), Pyrion.HOOD.get().defaultBlockState().setValue(OutletBlock.FACING, Direction.SOUTH).setValue(KilnBlock.WIDE, true));
        test.setBlock(port, Pyrion.PIPE.get());
        test.setBlock(elbow, Pyrion.PIPE.get());
        test.setBlock(steelPos, Pyrion.STEEL_FURNACE.get());
        test.setBlock(storage.west(), Pyrion.TANK.get());
        test.setBlock(storage, Pyrion.PIPE.get());
        Kiln kiln = (Kiln) test.getBlockEntity(kilnPos);
        SteelFurnace steel = (SteelFurnace) test.getBlockEntity(steelPos);
        Tank tank = (Tank) test.getBlockEntity(storage.west());
        kiln.setItem(0, new ItemStack(Pyrion.CRYSTAL.get()));
        kiln.setItem(1, new ItemStack(Items.COAL));
        steel.inventory.setItem(SteelFurnace.IRON, new ItemStack(Items.IRON_INGOT, 2));
        steel.inventory.setItem(SteelFurnace.COAL, new ItemStack(Items.COAL, 2));
        test.runAfterDelay(5, () -> {
            var state = test.getBlockState(elbow);
            test.assertTrue(state.getValue(BlockStateProperties.NORTH) && state.getValue(BlockStateProperties.EAST)
                    && state.getValue(BlockStateProperties.WEST), "Pipe model must show its three connections: " + state);
        });
        test.runAfterDelay(50, () -> test.setBlock(elbow, Blocks.AIR));
        test.runAfterDelay(80, () -> {
            test.assertTrue(kiln.menuValue(0) > 0 && kiln.menuValue(0) < 60 && steel.data.get(1) == 0,
                    "A disconnected route must preserve progress and deliver no fluid");
            test.setBlock(elbow, Pyrion.PIPE.get());
        });
        test.runAfterDelay(265, () -> {
            test.assertTrue(steel.inventory.getItem(SteelFurnace.OUTPUT).getCount() == 1, "Kiln must drive steel production through pipe bend");
            tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), 255), FluidAction.EXECUTE);
        });
        test.runAfterDelay(290, () -> {
            test.assertTrue(tank.port().getFluidInTank(0).getAmount() == 5 && steel.data.get(1) == 250, "Steel furnace must also pull from a tank through pipes");
            var handler = test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(elbow), Direction.UP);
            test.assertTrue(handler != null && handler.getFluidInTank(0).isEmpty(), "Pipe must not store fluid");
            test.succeed();
        });
    }
}

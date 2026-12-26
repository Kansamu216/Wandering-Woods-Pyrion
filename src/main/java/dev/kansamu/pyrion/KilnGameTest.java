package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class KilnGameTest {
    @GameTest(template = "root_walk_test")
    public static void blockedSightGlass(GameTestHelper test) {
        var level = test.getLevel();
        var core = test.absolutePos(new BlockPos(5, 2, 5));
        var block = Pyrion.CORE.get();
        var state = block.defaultBlockState().setValue(KilnBlock.CELL, KilnBlock.CORE)
                .setValue(KilnBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(core, state);
        block.setPlacedBy(level, core, state, null, ItemStack.EMPTY);
        var kiln = (Kiln) level.getBlockEntity(core);
        var client = new Kiln(core, state);
        level.setBlockAndUpdate(core.east(2), Pyrion.TANK.get().defaultBlockState());
        var port = ((Tank) level.getBlockEntity(core.east(2))).port();
        var execute = net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        var simulate = net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;
        port.fill(new net.neoforged.neoforge.fluids.FluidStack(Pyrion.SOURCE.get(), Tank.UNIT - 100), execute);
        kiln.setItem(0, new ItemStack(Pyrion.CRYSTAL.get(), 2));
        kiln.setItem(1, new ItemStack(Items.COAL));
        var registry = level.registryAccess();
        for (int i = 0; i <= Kiln.DURATION; i++) Kiln.tick(level, core, kiln.getBlockState(), kiln);
        kiln.output.drain(50, simulate);
        client.handleUpdateTag(kiln.getUpdateTag(registry), registry);
        test.assertTrue(client.retainedFraction() == .6f && kiln.menuValue(1) == 4, "Missing 150 mB after blocked pour");
        var save = kiln.saveWithoutMetadata(registry);
        kiln.loadWithComponents(save, registry);
        test.assertTrue(kiln.output.drain(50, execute).getAmount() == 50, "Pump failed after reload");
        client.handleUpdateTag(kiln.getUpdateTag(registry), registry);
        test.assertTrue(client.retainedFraction() == .4f, "Pump left stale glass");
        port.drain(500, execute);
        Kiln.tick(level, core, kiln.getBlockState(), kiln);
        client.handleUpdateTag(kiln.getUpdateTag(registry), registry);
        test.assertTrue(client.retainedFraction() == 0 && port.getFluidInTank(0).getAmount() == Tank.UNIT - 400
                && kiln.menuValue(0) == 1 && kiln.getItem(0).getCount() == 1, "Pour did not settle before restart");
        test.assertTrue(client.hasCrystal(), "Loaded retort missing crystal");
        kiln.removeItem(0, 1);
        Kiln.tick(level, core, kiln.getBlockState(), kiln);
        client.handleUpdateTag(kiln.getUpdateTag(registry), registry);
        test.assertTrue(!client.hasCrystal(), "Removed crystal still visible in paused retort");
        test.succeed();
    }

    @GameTest(template = "kiln_test")
    public static void raisedRims(GameTestHelper test) {
        var level = test.getLevel();
        var core = test.absolutePos(new BlockPos(3, 2, 3));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var block = Pyrion.CORE.get();
            var state = block.defaultBlockState().setValue(KilnBlock.FACING, facing);
            level.setBlockAndUpdate(core, state);
            block.setPlacedBy(level, core, state, null, ItemStack.EMPTY);
            for (int cell = 0; cell < SteelFurnaceBlock.CELLS; cell++) {
                var pos = SteelFurnaceBlock.location(core, facing, cell);
                var part = level.getBlockState(pos);
                test.assertTrue(part.is(block) && part.getValue(KilnBlock.CELL) == cell
                        && KilnBlock.root(pos, part).equals(core) && !part.getShape(level, pos).isEmpty(),
                        "Missing selection volume for " + facing + " cell " + cell);
            }
            checkFrontHit(test, core, state, facing.getOpposite(), 11.75);
            checkFrontHit(test, core, state, facing.getOpposite(), 14.5);
            level.removeBlock(core, false);
        }
        test.succeed();
    }

    private static void checkFrontHit(GameTestHelper test, BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state, Direction facing, double height) {
        var shape = state.getShape(test.getLevel(), pos);
        var target = Vec3.atBottomCenterOf(pos).add(0, height / 16, 0);
        var eye = target.relative(facing.getOpposite(), 2);
        var hit = shape.clip(eye, target, pos);
        test.assertTrue(hit != null && hit.getDirection() == facing.getOpposite(),
                "Raised kiln target must be clickable at " + height + " toward " + facing);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 160)
    public static void placeAndOutput(GameTestHelper test) {
        var level = test.getLevel();
        var base = new BlockPos(3, 1, 4);
        var floor = test.absolutePos(base);
        var core = floor.above();
        test.setBlock(base, Blocks.STONE);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        player.setYRot(0);
        var item = (BlockItem) Pyrion.CORE.get().asItem();
        var stack = new ItemStack(item);
        var hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, .5, 0), Direction.UP, floor, false);
        var placement = new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, hit);
        var hood = core.east();
        level.setBlockAndUpdate(hood, Blocks.STONE.defaultBlockState());
        test.assertTrue(!item.place(placement).consumesAction(), "Blocked outlet must prevent placement");
        level.removeBlock(hood, false);
        test.assertTrue(item.place(placement).consumesAction(), "Kiln item should place");
        var kiln = (Kiln) level.getBlockEntity(core);
        for (int i = 0; i < 18; i++) {
            var pos = SteelFurnaceBlock.location(core, Direction.NORTH, i);
            test.assertTrue(KilnBlock.machine(level, pos, level.getBlockState(pos)) == kiln, "Wrong kiln cell " + i);
        }
        test.assertTrue(kiln.hasOutputFace(core.west(), Direction.WEST) && kiln.hasOutputFace(hood, Direction.EAST)
                && kiln.hasOutputFace(core.south(), Direction.SOUTH) && !kiln.hasOutputFace(core, Direction.NORTH)
                && !kiln.hasOutputFace(hood, Direction.WEST), "Kiln external ports");
        test.assertTrue(stack.isEmpty(), "One machine must consume one item");
        test.assertTrue(!kiln.canPlaceItem(0, new ItemStack(Items.DIRT)) && kiln.canPlaceItem(1, new ItemStack(Items.COAL)), "Automation must obey input filters");
        kiln.setItem(0, new ItemStack(Items.DIRT));
        kiln.setItem(1, new ItemStack(Items.COAL));
        test.runAfterDelay(10, () -> {
            test.assertTrue(kiln.menuValue(0) == 0, "Disconnected kiln must not progress");
            level.setBlockAndUpdate(core.south(2), Pyrion.TANK.get().defaultBlockState());
        });
        test.runAfterDelay(15, () -> {
            test.assertTrue(kiln.menuValue(0) == 0 && kiln.getItem(1).getCount() == 1, "Invalid saved input must not burn fuel or advance");
            var feed = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, core.above(2), Direction.UP);
            kiln.setItem(0, ItemStack.EMPTY);
            var crystal = new ItemStack(Pyrion.CRYSTAL.get());
            test.assertTrue(feed != null && feed.insertItem(0, crystal, true).isEmpty() && kiln.getItem(0).isEmpty(), "Simulated feed changed the kiln");
            test.assertTrue(feed.insertItem(0, crystal, false).isEmpty() && feed.extractItem(0, 1, false).isEmpty(), "Kiln hatch routing");
        });
        test.runAfterDelay(125, () -> {
            var tank = (Tank) level.getBlockEntity(core.south(2));
            test.assertTrue(tank.port().getFluidInTank(0).getAmount() == Kiln.BATCH, "Connected tank must receive one batch");
            level.destroyBlock(hood, false);
            test.assertTrue(level.isEmptyBlock(core) && level.isEmptyBlock(hood), "Breaking outlet must remove the entire kiln");
            test.succeed();
        });
    }

    @GameTest(template = "kiln_test", timeoutTicks = 80)
    public static void tankFormsOneShell(GameTestHelper test) {
        var start = new BlockPos(2, 2, 2);
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) test.setBlock(start.offset(x, 0, z), Pyrion.TANK.get());
        }
        test.runAfterDelay(8, () -> {
            var corner = test.getBlockState(start);
            test.assertTrue(corner.getValue(TankBlock.EAST) && corner.getValue(TankBlock.SOUTH), "2x2 interior faces must be omitted");
            test.assertTrue(!corner.getValue(TankBlock.NORTH) && !corner.getValue(TankBlock.WEST), "2x2 exterior stays closed");
            var tank = (Tank) test.getBlockEntity(start);
            test.assertTrue(tank.port().getTankCapacity(0) == 4 * Tank.UNIT, "2x2 tanks share capacity");
            tank.port().fill(new net.neoforged.neoforge.fluids.FluidStack(Pyrion.SOURCE.get(), 4000),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            for (int i = 0; i < 3; i++) {
                test.setBlock(start.offset(2, 0, i), Pyrion.TANK.get());
                if (i < 2) test.setBlock(start.offset(i, 0, 2), Pyrion.TANK.get());
            }
        });
        test.runAfterDelay(19, () -> {
            var center = test.getBlockState(start.offset(1, 0, 1));
            test.assertTrue(center.getValue(TankBlock.NORTH) && center.getValue(TankBlock.SOUTH)
                    && center.getValue(TankBlock.EAST) && center.getValue(TankBlock.WEST), "3x3 center must have no side walls");
            test.assertTrue(test.getBlockState(start.east()).getValue(TankBlock.GAUGE_X)
                    && !test.getBlockState(start).getValue(TankBlock.GAUGE_X), "3x3 gauge must be centered on the outer face");
            var tank = (Tank) test.getBlockEntity(start.offset(2, 0, 2));
            test.assertTrue(tank.port().getTankCapacity(0) == 9 * Tank.UNIT, "3x3 tanks share capacity");
            test.assertTrue(tank.port().getFluidInTank(0).getAmount() == 4000, "Expanding the shell preserves the shared inventory");
            test.succeed();
        });
    }

}
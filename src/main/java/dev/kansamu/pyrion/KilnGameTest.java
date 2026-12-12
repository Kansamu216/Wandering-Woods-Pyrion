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
    @GameTest(template = "kiln_test")
    public static void raisedRims(GameTestHelper test) {
        var level = test.getLevel();
        var core = test.absolutePos(new BlockPos(3, 2, 3));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var state = Pyrion.CORE.get().defaultBlockState().setValue(KilnBlock.WIDE, true)
                    .setValue(KilnBlock.FACING, facing);
            var hood = core.relative(KilnBlock.partnerDirection(state));
            var other = Pyrion.HOOD.get().defaultBlockState().setValue(KilnBlock.WIDE, true)
                    .setValue(KilnBlock.FACING, facing);
            checkFrontHit(test, core, state, facing, 11.75);
            checkFrontHit(test, hood, other, facing, 14.5);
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

    @GameTest(template = "kiln_test", timeoutTicks = 160)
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
        test.assertTrue(level.getBlockState(hood).is(Pyrion.HOOD.get()), "Kiln must place both halves");
        test.assertTrue(level.getBlockState(core).getValue(KilnBlock.WIDE), "New kiln must form a wide front");
        var kiln = (Kiln) level.getBlockEntity(core);
        test.assertTrue(kiln.hasOutputFace(core, Direction.WEST) && kiln.hasOutputFace(hood, Direction.EAST)
                && kiln.hasOutputFace(core, Direction.SOUTH) && kiln.hasOutputFace(hood, Direction.SOUTH)
                && !kiln.hasOutputFace(core, Direction.NORTH) && !kiln.hasOutputFace(hood, Direction.NORTH)
                && !kiln.hasOutputFace(core, Direction.EAST) && !kiln.hasOutputFace(hood, Direction.WEST),
                "Only the rear and exterior ends of the wide kiln should expose fluid output");
        test.assertTrue(stack.isEmpty(), "One machine must consume one item");
        test.assertTrue(!kiln.canPlaceItem(0, new ItemStack(Items.DIRT)) && kiln.canPlaceItem(1, new ItemStack(Items.COAL)), "Automation must obey input filters");
        kiln.setItem(0, new ItemStack(Items.DIRT));
        kiln.setItem(1, new ItemStack(Items.COAL));
        test.runAfterDelay(10, () -> {
            test.assertTrue(kiln.menuValue(0) == 0, "Disconnected kiln must not progress");
            level.setBlockAndUpdate(core.south(), Pyrion.TANK.get().defaultBlockState());
        });
        test.runAfterDelay(15, () -> {
            test.assertTrue(kiln.menuValue(0) == 0 && kiln.getItem(1).getCount() == 1, "Invalid saved input must not burn fuel or advance");
            kiln.setItem(0, new ItemStack(Pyrion.CRYSTAL.get()));
        });
        test.runAfterDelay(125, () -> {
            var tank = (Tank) level.getBlockEntity(core.south());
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
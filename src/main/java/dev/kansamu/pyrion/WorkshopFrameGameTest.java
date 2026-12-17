package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopFrameGameTest {
    private static final BlockPos BASE = new BlockPos(5, 2, 5);

    @GameTest(template = "root_walk_test")
    public static void framesInFourDirections(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(BASE);
        for (WorkshopFrame frame : List.of(Pyrion.FORGING_TABLE.get(), Pyrion.ASSEMBLY_TABLE.get())) {
            int expected = frame instanceof AssemblyBlock ? 24 : 18;
            test.assertTrue(frame.count() == expected, "Wrong frame size");
            for (Direction front : Direction.Plane.HORIZONTAL) {
                var state = frame.defaultBlockState().setValue(WorkshopFrame.FACING, front);
                level.setBlock(root, state, Block.UPDATE_ALL);
                frame.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
                var controller = level.getBlockEntity(root);
                test.assertTrue(controller != null, "No controller");
                var rear = root.relative(front.getOpposite(), frame.depth - 1);
                var fluid = level.getCapability(Capabilities.FluidHandler.BLOCK, rear, front.getOpposite());
                test.assertTrue(fluid != null && level.getCapability(Capabilities.FluidHandler.BLOCK, rear, front) == null, "Wrong rear port");
                var axle = frame.location(root, front, 0);
                test.assertTrue(WorkshopFace.at(level.getBlockState(axle), front.getCounterClockWise()) == WorkshopFace.POWER,
                        "Drive hint missing after rotation");
                var flow = WorkshopFace.FLUID_IN;
                test.assertTrue(WorkshopFace.at(level.getBlockState(rear), front.getOpposite()) == flow, "Reversed fluid hint");
                WorkshopFrame.light(level, root, state, true);
                for (int i = 0; i < frame.count(); i++) {
                    var pos = frame.location(root, front, i);
                    var part = level.getBlockState(pos);
                    test.assertTrue(part.is(frame) && part.getValue(frame.cellProperty()) == i && part.getValue(WorkshopFrame.LIT), "Missing cell " + i);
                    test.assertTrue(!part.getShape(level, pos).isEmpty(), "Empty hitbox");
                    test.assertTrue(WorkshopFrame.machine(level, pos) == controller, "Wrong interaction target");
                    var entity = level.getBlockEntity(pos);
                    test.assertTrue((entity instanceof WorkshopMachine) == pos.equals(root), "Extra controller");
                    boolean hasPort = Pyrion.withCreate() && i == 0;
                    test.assertTrue((entity instanceof WorkshopPort) == (i == frame.backPort()), "Wrong fluid endpoint " + i);
                    test.assertTrue((entity != null) == (pos.equals(root) || hasPort || i == frame.backPort()), "Unexpected shell entity " + i);
                }
                var corner = frame.location(root, front, frame.count()-1);
                fluid.fill(new FluidStack(Pyrion.SOURCE.get(), 733), FluidAction.EXECUTE);
                var drops = Block.getDrops(level.getBlockState(corner), level, corner, null);
                test.assertTrue(drops.size() == 1 && drops.getFirst().is(frame.asItem()), "Upper corner loot");
                var tag = drops.getFirst().get(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA);
                test.assertTrue(tag != null && tag.copyTag().getInt("Stored") == 733, "Upper cell lost liquid");
                level.removeBlock(corner, false);
                for (int i = 0; i < frame.count(); i++) {
                    test.assertTrue(level.isEmptyBlock(frame.location(root, front, i)), "Orphan after removing upper corner");
                }
            }
        }
        test.succeed();
    }


    @GameTest(template = "root_walk_test")
    public static void placeWorkshopFromHand(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(BASE);
        var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        player.moveTo(root.getX() + .5, root.getY(), root.getZ() - 2, 0, 0);
        test.setBlock(BASE.below(), Blocks.STONE);
        var hit = new net.minecraft.world.phys.BlockHitResult(root.getBottomCenter(), Direction.UP, root.below(), false);
        for (WorkshopFrame frame : List.of(Pyrion.FORGING_TABLE.get(), Pyrion.ASSEMBLY_TABLE.get())) {
            var stack = new ItemStack(frame, 2);
            player.setItemInHand(hand, stack);
            var corner = frame.location(root, Direction.NORTH, frame.count() - 1);
            level.setBlock(corner, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, hand, hit));
            test.assertTrue(stack.getCount() == 2 && level.isEmptyBlock(root)
                    && level.getBlockState(corner).is(Blocks.STONE), "Blocked placement spent item or overwrote stone");
            level.removeBlock(corner, false);
            var result = stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, hand, hit));
            test.assertTrue(result.consumesAction() && stack.getCount() == 1, "Placement should use exactly one machine");
            test.assertTrue(level.getBlockState(root).is(frame)
                    && level.getBlockState(root).getValue(WorkshopFrame.FACING) == Direction.NORTH,
                    "Machine did not face player");
            for (int cell = 0; cell < frame.count(); cell++) {
                var part = frame.location(root, Direction.NORTH, cell);
                test.assertTrue(level.getBlockState(part).is(frame)
                        && WorkshopFrame.machine(level, part) == level.getBlockEntity(root), "Incomplete frame from item");
            }
            level.removeBlock(root, false);
            test.assertTrue(level.isEmptyBlock(corner), "Corner survived removal");
        }
        test.succeed();
    }
}

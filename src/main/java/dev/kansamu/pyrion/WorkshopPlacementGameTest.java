package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopPlacementGameTest {
    @GameTest(template = "root_walk_test")
    public static void allWorkshopFramesShowOnlyOccupiedCells(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var base = test.absolutePos(new BlockPos(6, 2, 5));
        level.setBlockAndUpdate(base.below(), Blocks.STONE.defaultBlockState());
        var hit = new BlockHitResult(base.getCenter().add(0, -.5, 0), Direction.UP, base.below(), false);
        for (Block block : new Block[] {Pyrion.CORE.get(), Pyrion.STEEL_FURNACE.get(),
                Pyrion.MECHANICAL_POT.get(), Pyrion.STILL.get(), Pyrion.ASSEMBLY_TABLE.get(), Pyrion.FORGING_TABLE.get()}) {
            for (Direction front : Direction.Plane.HORIZONTAL) {
                player.setPos(base.relative(front, 3).getCenter());
                player.setYRot(front.getOpposite().toYRot());
                var ctx = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, new ItemStack(block), hit);
                var state = block.getStateForPlacement(ctx);
                test.assertTrue(state != null && state.getValue(block instanceof CondenserBlock ? SailHub.FRONT : SteelFurnaceBlock.FACING) == front,
                        "Clear footprint rejected " + front);
                var layout = WorkshopPlacement.of(block, front);
                int last = layout.size() - 1;
                var low = layout.location(base, 0);
                var high = layout.location(base, last);
                level.setBlockAndUpdate(low, Blocks.DIRT.defaultBlockState());
                level.setBlockAndUpdate(high, Blocks.STONE.defaultBlockState());
                int mask = layout.obstructions(ctx);
                test.assertTrue(mask == (1 | (1 << last)) && block.getStateForPlacement(ctx) == null,
                        "Uneven corner and low ceiling mismatch " + mask);
                level.setBlockAndUpdate(low, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(high, Blocks.AIR.defaultBlockState());
                test.assertTrue(block.getStateForPlacement(ctx) == state, "Stale blocked cells after clearing");
            }
        }
        test.succeed();
    }
}

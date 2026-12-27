package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.PyrionPipeBlockEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionPipeResearchMultipartGameTests {
    private static final String BATCH = "pyrion_pipe_research_multipart";

    private PyrionPipeResearchMultipartGameTests() {}

    @GameTest(template = "empty", batch = BATCH)
    public static void multipartPipeRefreshesAllSixFaces(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos pos = test.absolutePos(new BlockPos(2, 2, 2));
        Block pipe = PyrionForgeExtendedRegistries.PYRION_PIPE.get();
        test.assertTrue(pipe.getStateDefinition().getPossibleStates().size() == 64, "Expected 64 pipe states");
        checkFaces(test, pipe.defaultBlockState(), true);
        level.setBlockAndUpdate(pos.below(), PyrionForgeRegistries.TANK.get().defaultBlockState());
        level.setBlockAndUpdate(pos.east(), pipe.defaultBlockState());
        level.setBlockAndUpdate(pos.west(), Blocks.STONE.defaultBlockState());
        BlockState placed = placement(level, pos, pipe);
        checkFaces(test, placed, true, Direction.DOWN, Direction.EAST);
        level.setBlockAndUpdate(pos, placed);
        var entity = level.getBlockEntity(pos);
        test.assertTrue(entity instanceof PyrionPipeBlockEntity, "Pipe entity missing");
        test.runAfterDelay(3, () -> {
            checkFaces(test, level.getBlockState(pos.east()), true, Direction.WEST);
            level.removeBlock(pos.below(), false);
            level.removeBlock(pos.east(), false);
            level.setBlockAndUpdate(pos.above(), pipe.defaultBlockState());
            level.setBlockAndUpdate(pos.north(), pipe.defaultBlockState());
            level.setBlockAndUpdate(pos.south(), pipe.defaultBlockState());
            test.runAfterDelay(3, () -> {
                BlockState state = level.getBlockState(pos);
                checkFaces(test, state, true, Direction.UP, Direction.NORTH, Direction.SOUTH);
                test.assertTrue(level.getBlockEntity(pos) == entity, "Refreshing arms replaced the pipe entity");
                test.assertTrue(state.getShape(level, pos).max(Direction.Axis.Y) == 1.0
                        && state.getShape(level, pos).min(Direction.Axis.Y) == 5.0 / 16, "Wrong vertical arms");
                test.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void multipartResearchTableJoinsOnlyHorizontalTables(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos pos = test.absolutePos(new BlockPos(2, 2, 2));
        Block table = PyrionForgeContentCoverageRegistries.RESEARCH_TABLE.get();
        test.assertTrue(table.getStateDefinition().getPossibleStates().size() == 16, "Expected 16 table states");
        checkFaces(test, table.defaultBlockState(), false);
        level.setBlockAndUpdate(pos.north(), table.defaultBlockState());
        level.setBlockAndUpdate(pos.above(), table.defaultBlockState());
        level.setBlockAndUpdate(pos.west(), Blocks.CRAFTING_TABLE.defaultBlockState());
        BlockState placed = placement(level, pos, table);
        checkFaces(test, placed, false, Direction.NORTH);
        level.setBlockAndUpdate(pos, placed);
        checkFaces(test, level.getBlockState(pos.north()), false, Direction.SOUTH);
        level.setBlockAndUpdate(pos.east(), placement(level, pos.east(), table));
        BlockState corner = level.getBlockState(pos);
        checkFaces(test, corner, false, Direction.NORTH, Direction.EAST);
        checkFaces(test, corner.rotate(Rotation.CLOCKWISE_90), false, Direction.EAST, Direction.SOUTH);
        checkFaces(test, corner.mirror(Mirror.FRONT_BACK), false, Direction.NORTH, Direction.WEST);
        checkFaces(test, corner.mirror(Mirror.LEFT_RIGHT), false, Direction.SOUTH, Direction.EAST);
        level.removeBlock(pos.north(), false);
        checkFaces(test, level.getBlockState(pos), false, Direction.EAST);
        level.setBlockAndUpdate(pos.west(), table.defaultBlockState());
        test.assertTrue(level.getBlockState(pos).getShape(level, pos).min(Direction.Axis.Y) == 10.0 / 16,
                "Interior table retained a leg");
        test.succeed();
    }

    private static BlockState placement(ServerLevel level, BlockPos pos, Block block) {
        return block.getStateForPlacement(new DirectionalPlaceContext(
                level, pos, Direction.DOWN, new ItemStack(block), Direction.UP));
    }

    private static void checkFaces(GameTestHelper test, BlockState state, boolean vertical, Direction... connected) {
        Set<Direction> expected = Set.of(connected);
        for (Direction side : Direction.values()) {
            var property = PipeBlock.PROPERTY_BY_DIRECTION.get(side);
            boolean defined = vertical || side.getAxis().isHorizontal();
            test.assertTrue(state.hasProperty(property) == defined, "Unexpected property set for " + side + " on " + state);
            if (defined) {
                test.assertTrue(state.getValue(property) == expected.contains(side), "Wrong " + side + " on " + state);
            }
        }
    }
}

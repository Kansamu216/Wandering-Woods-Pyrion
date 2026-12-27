package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeGuideItemGameTests {
    private PyrionForgeGuideItemGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_guide_items")
    public static void workshopGuideIsUsable(GameTestHelper test) {
        ItemStack guide = new ItemStack(PyrionForgeExtendedRegistries.WORKSHOP_GUIDE.get());
        var player = test.makeMockPlayer();
        player.setItemInHand(InteractionHand.MAIN_HAND, guide);
        var result = guide.getItem().use(test.getLevel(), player, InteractionHand.MAIN_HAND);
        test.assertTrue(result.getResult().consumesAction(), "workshop guide did not consume use");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_guide_items")
    public static void wrenchRotatesWorkshopMachine(GameTestHelper test) {
        BlockPos pos = test.absolutePos(new BlockPos(1, 1, 1));
        BlockState initial = PyrionForgeMachineRegistries.FORGING_TABLE.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        test.getLevel().setBlockAndUpdate(pos, initial);
        ItemStack wrench = new ItemStack(PyrionForgeExtendedRegistries.WRENCH.get());
        var player = test.makeMockPlayer();
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        UseOnContext context = new UseOnContext(
                player,
                InteractionHand.MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        test.assertTrue(wrench.getItem().useOn(context).consumesAction(), "wrench did not consume use");
        test.assertTrue(
                test.getLevel().getBlockState(pos).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST,
                "wrench did not rotate the machine clockwise, actual="
                        + test.getLevel().getBlockState(pos).getValue(BlockStateProperties.HORIZONTAL_FACING));
        test.succeed();
    }
}

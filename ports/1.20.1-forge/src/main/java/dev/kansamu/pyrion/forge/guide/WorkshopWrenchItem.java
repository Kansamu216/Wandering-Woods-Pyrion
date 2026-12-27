package dev.kansamu.pyrion.forge.guide;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;

/** Loader-local wrench behavior for horizontal workshop blocks. */
public final class WorkshopWrenchItem extends Item {
    public WorkshopWrenchItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.pyrion.wrench.use"));
        lines.add(Component.translatable("item.pyrion.wrench.reverse"));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockPos pos = context.getClickedPos();
        BlockState state = context.getLevel().getBlockState(pos);
        if (!state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return InteractionResult.PASS;
        }
        if (context.getPlayer() != null && context.getPlayer().isSpectator()) {
            return InteractionResult.FAIL;
        }

        if (!context.getLevel().isClientSide) {
            Rotation rotation = context.getPlayer() != null && context.getPlayer().isShiftKeyDown()
                    ? Rotation.COUNTERCLOCKWISE_90
                    : Rotation.CLOCKWISE_90;
            context.getLevel().setBlockAndUpdate(
                    pos,
                    state.setValue(
                            BlockStateProperties.HORIZONTAL_FACING,
                            rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING))));
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }
}

package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Rotation;

final class WorkshopWrench extends Item {
    WorkshopWrench() {
        super(new Properties().stacksTo(1));
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.pyrion.wrench.use").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.pyrion.wrench.reverse").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("pyrion.sail.example").withStyle(ChatFormatting.GRAY));
    }

    // Intercept the interaction before a machine opens its menu.
    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var player = context.getPlayer();
        var block = level.getBlockState(pos).getBlock();
        if (player == null) return InteractionResult.PASS;
        if (level.getBlockEntity(pos) instanceof SailRotor rotor) {
            if (player.isSpectator() || !player.mayBuild()) return InteractionResult.FAIL;
            if (!level.isClientSide) {
                var before = rotor.assembly;
                var response = rotor.toggle(player);
                if (before == rotor.assembly) {
                    WorkshopReading.note(player, Pyrion.WRENCH.get(), pos, response);
                } else {
                    var sound = before == null ? PyrionSounds.WORKSHOP_FIT : PyrionSounds.WORKSHOP_RELEASE;
                    level.playSound(null, pos, sound.get(), SoundSource.BLOCKS, .73f, 1);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (block instanceof DriveBlock) {
            if (!level.isClientSide) DriveBlock.inspect(level, pos, player);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!MachineTurn.supports(block)) return InteractionResult.PASS;
        if (player.isSpectator() || !player.mayBuild()) return InteractionResult.FAIL;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        var rotation = player.isShiftKeyDown() ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90;
        var result = MachineTurn.apply(level, pos, player, rotation);
        if (result != MachineTurn.Result.OK) {
            WorkshopReading.note(player, Pyrion.WRENCH.get(), pos, Component.translatable(result.message));
            return InteractionResult.FAIL;
        }
        level.playSound(null, pos, PyrionSounds.WORKSHOP_WRENCH.get(), SoundSource.BLOCKS, .55f, 1.35f);
        return InteractionResult.CONSUME;
    }
}

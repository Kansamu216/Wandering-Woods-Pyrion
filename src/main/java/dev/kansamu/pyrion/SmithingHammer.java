package dev.kansamu.pyrion;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

final class SmithingHammer extends Item {
    static final int CYCLE = 12;
    static final int IMPACT = 7;
    private static final String TARGET = "pyrion:hammer_target";

    SmithingHammer() { super(new Properties().durability(256)); }

    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return 72000; }

    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (player == null || !player.mayBuild() || !level.mayInteract(player, pos)
                || !(level.getBlockEntity(pos) instanceof BenchAnvil.Work work) || !work.workable()) {
            return InteractionResult.PASS;
        }
        player.getPersistentData().putLong(TARGET, pos.asLong());
        player.startUsingItem(context.getHand());
        return InteractionResult.CONSUME;
    }

    @Override public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (level.isClientSide || !(entity instanceof Player player)) return;
        int phase = (getUseDuration(stack, player) - remaining) % CYCLE;
        if (!(player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || !player.getPersistentData().contains(TARGET)
                || hit.getBlockPos().asLong() != player.getPersistentData().getLong(TARGET)
                || !player.mayBuild() || !level.mayInteract(player, hit.getBlockPos())
                || !(level.getBlockEntity(hit.getBlockPos()) instanceof BenchAnvil.Work work)
                || !work.workable() && phase <= IMPACT) {
            player.stopUsingItem();
            return;
        }
        if (phase == IMPACT - 3) player.swing(player.getUsedItemHand(), true);
        if (phase == IMPACT && work.strike()) {
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
        }
        if (!work.workable() && phase == CYCLE - 1) player.stopUsingItem();
    }
}

package dev.kansamu.pyrion.forge.anvil;

import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Supply the use duration and tick behavior for the existing Forge hammer item. */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID)
public final class SmithingHammer {
    static final int CYCLE = 12;
    static final int IMPACT = 7;
    static final int DURATION = 72000;
    private static final String TARGET = "pyrion:hammer_target";

    private SmithingHammer() {}

    static InteractionResult start(Player player, InteractionHand hand, BenchAnvil.Work work) {
        var pos = work.getBlockPos();
        if (!work.workable() || !player.level().mayInteract(player, pos) || player.isUsingItem()) {
            return InteractionResult.PASS;
        }
        player.getPersistentData().putLong(TARGET, pos.asLong());
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @SubscribeEvent
    public static void onStart(LivingEntityUseItemEvent.Start event) {
        if (event.getItem().is(PyrionForgeRegistries.SMITHING_HAMMER.get())
                && event.getEntity().getPersistentData().contains(TARGET)) {
            event.setDuration(DURATION);
        }
    }

    @SubscribeEvent
    public static void onUseTick(LivingEntityUseItemEvent.Tick event) {
        var stack = event.getItem();
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide
                || !stack.is(PyrionForgeRegistries.SMITHING_HAMMER.get())) return;
        var level = player.level();
        int phase = (DURATION - event.getDuration()) % CYCLE;
        if (!(player.pick(player.getBlockReach(), 1, false) instanceof BlockHitResult hit)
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
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(p.getUsedItemHand()));
        }
        if (!work.workable() && phase == CYCLE - 1) player.stopUsingItem();
    }
}

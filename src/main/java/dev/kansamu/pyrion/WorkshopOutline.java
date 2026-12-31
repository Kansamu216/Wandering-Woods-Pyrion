package dev.kansamu.pyrion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/** Draw the outer hull once, with individual lines only at obstructed cells. */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class WorkshopOutline {
    private WorkshopOutline() {}

    @SubscribeEvent
    public static void highlight(RenderHighlightEvent.Block event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.options.hideGui || player.isSpectator() || !player.mayBuild()
                || event.getCamera().getEntity() != player || event.getTarget().getType() != HitResult.Type.BLOCK) return;
        var hand = player.getMainHandItem().isEmpty() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        var stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof BlockItem item)) return;
        var block = item.getBlock();
        var layout = WorkshopPlacement.of(block, player.getDirection().getOpposite());
        if (layout == null) return;

        var context = new BlockPlaceContext(player, hand, stack, event.getTarget());
        var origin = context.getClickedPos();
        int blocked = layout.obstructions(context);
        var min = layout.location(origin, 0);
        var max = layout.location(origin, layout.size() - 1);
        var offset = event.getCamera().getPosition().scale(-1);
        var pose = event.getPoseStack();
        var lines = event.getMultiBufferSource().getBuffer(RenderType.lines());
        var hull = new AABB(min).minmax(new AABB(max)).inflate(.004).move(offset);
        LevelRenderer.renderLineBox(pose, lines, hull, .99f, .81f, .49f, blocked == 0 ? .82f : .48f);
        while (blocked != 0) {
            int cell = Integer.numberOfTrailingZeros(blocked);
            blocked &= blocked - 1;
            var pos = layout.location(origin, cell);
            LevelRenderer.renderLineBox(pose, lines, new AABB(pos).inflate(.012).move(offset), 1f, .23f, .08f, .98f);
        }
    }
}

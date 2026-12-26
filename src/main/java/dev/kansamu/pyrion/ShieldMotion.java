package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.WeakHashMap;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static dev.kansamu.pyrion.WeaponMotion.ease;

/** One guard motion per player, sampled by both cameras and driven by the synced use hand. */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class ShieldMotion implements IClientItemExtensions {
    private static final WeakHashMap<AbstractClientPlayer, Guard> guards = new WeakHashMap<>();

    static final class Guard {
        final InteractionHand hand;
        final Item shield;
        float previous, current;
        int hitTick = -10;

        Guard(AbstractClientPlayer player) {
            hand = player.getUsedItemHand();
            shield = player.getUseItem().getItem();
        }

        float lift(float partial) {
            return ease(Mth.lerp(partial, previous, current));
        }

        float recoil(float age) {
            float t = age - hitTick;
            return ease(t / 1.1f) - ease((t - 1.1f) / 3.4f);
        }
    }

    static Guard active(AbstractClientPlayer player) {
        Guard guard = guards.get(player);
        if (guard == null || !player.getItemInHand(guard.hand).is(guard.shield)) return null;
        if (player.isUsingItem() && player.getUsedItemHand() != guard.hand) return null;
        return guard;
    }

    private static Guard start(AbstractClientPlayer player) {
        Guard guard = active(player);
        if (guard == null) {
            guard = new Guard(player);
            guards.put(player, guard);
        }
        return guard;
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
        boolean blocking = player.isUsingItem() && player.getUseItem().getItem() instanceof PyrionShield;
        Guard guard = blocking ? start(player) : active(player);
        if (guard == null || (!blocking && guard.current == 0)) {
            guards.remove(player);
            return;
        }
        guard.previous = guard.current;
        guard.current = Mth.clamp(guard.current + (blocking ? .5f : -.25f), 0, 1);
    }

    public static void blocked(AbstractClientPlayer player) {
        if (player.getUseItem().getItem() instanceof PyrionShield) {
            start(player).hitTick = player.tickCount;
        }
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                                           ItemStack stack, float partial, float equip, float swing) {
        Guard guard = active(player);
        if (guard == null || !stack.is(guard.shield)
                || (arm == player.getMainArm()) != (guard.hand == InteractionHand.MAIN_HAND)) return false;

        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        float lift = guard.lift(partial);
        float kick = guard.recoil(player.tickCount + partial) * lift;
        pose.translate(side * .56f, -.52f - .6f * equip, -.72f);
        // Pivot at the grip in the resting shield model.
        pose.translate(side * (-1.4f - 3.8f * lift) / 16, (-.7f + 3 * lift) / 16, -3 / 16f + .070f * kick);
        pose.mulPose(Axis.XP.rotationDegrees(-8 * lift + 8 * kick));
        pose.mulPose(Axis.YP.rotationDegrees(side * (21 * lift - 5 * kick)));
        pose.mulPose(Axis.ZP.rotationDegrees(side * 6 * lift));
        float scale = 1 + .05f * lift;
        pose.scale(scale, scale, scale);
        pose.translate(side * 1.4f / 16, .7f / 16, 3 / 16f);
        return true;
    }
}

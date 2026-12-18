package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** Weapon timing and first-person poses driven by the player's actual swing and use timers. */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
enum WeaponMotion implements IClientItemExtensions {
    SWORD(.35f), AXE(.46f), SPEAR(.29f), BOW(0);

    final float contact;

    WeaponMotion(float contact) {
        this.contact = contact;
    }

    @SubscribeEvent
    public static void aim(ComputeFovModifierEvent event) {
        var player = event.getPlayer();
        if (!(player.getUseItem().getItem() instanceof HuntingGear.Bow)) return;
        float draw = Math.min(1f, player.getTicksUsingItem() / (float) HuntingGear.DRAW_TICKS);
        float scale = Minecraft.getInstance().options.fovEffectScale().get().floatValue();
        event.setNewFovModifier(event.getNewFovModifier() - event.getFovModifier() * scale * .15f * draw * draw);
    }

    @SubscribeEvent
    public static void clearSight(RenderHandEvent event) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        if (player.isUsingItem()) {
            var active = player.getUseItem().getItem();
            if (event.getHand() != player.getUsedItemHand()
                    && (active instanceof HuntingGear.Bow || active instanceof HuntingGear.Crossbow)) {
                event.setCanceled(true);
            } else if (event.getHand() == InteractionHand.OFF_HAND
                    && player.getUsedItemHand() == InteractionHand.MAIN_HAND && loaded(player.getOffhandItem())) {
                event.setCanceled(true);
            }
        } else if (event.getHand() == InteractionHand.OFF_HAND && loaded(player.getMainHandItem())) {
            event.setCanceled(true);
        } else if (event.getHand() == InteractionHand.MAIN_HAND && player.getMainHandItem().isEmpty()
                && loaded(player.getOffhandItem())) {
            event.setCanceled(true);
        }
    }

    static boolean loaded(ItemStack stack) {
        return stack.getItem() instanceof HuntingGear.Crossbow && CrossbowItem.isCharged(stack);
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                                           ItemStack stack, float partialTick, float equip, float swing) {
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        if (this == BOW) {
            if (player.getUseItem() != stack) return false;
            float ticks = Math.max(0, player.getTicksUsingItem() - 1 + partialTick);
            float draw = Math.min(ticks / HuntingGear.DRAW_TICKS, 1);
            float lift = ease(ticks / 4);
            pose.translate(side * (.56f - .38f * lift), -.52f - .6f * equip + .25f * lift, -.72f + .09f * draw);
            pose.mulPose(Axis.ZP.rotationDegrees(-side * 9 * lift));
            pose.mulPose(Axis.YP.rotationDegrees(side * 13 * lift));
            pose.mulPose(Axis.XP.rotationDegrees((-16 - 4 * draw) * lift));
            float scale = 1 - .14f * lift;
            pose.scale(scale, scale, scale);
            return true;
        }

        var game = Minecraft.getInstance().gameMode;
        if (swing <= 0 || player.isAutoSpinAttack() || (game != null && game.isDestroying())) return false;
        // Keep the weapon visible through contact as the attack cooldown lowers the hand.
        float strike = ease(swing / contact) * ease((1 - swing) / (1 - contact));
        float follow = ease((swing - contact) / .22f) * ease((1 - swing) / (1 - contact - .22f));
        float lower = equip * ease((swing - contact) / (1 - contact));
        pose.translate(side * .56f, -.52f - .6f * lower, -.72f);
        switch (this) {
            case SPEAR -> {
                pose.translate(-side * .32f * strike, .17f * strike, -.36f * strike + .06f * follow);
                pose.mulPose(Axis.YP.rotationDegrees(side * 16 * strike));
                pose.mulPose(Axis.XP.rotationDegrees(-103 * strike));
            }
            case AXE -> {
                float lift = ease(swing / .16f) * ease((contact - swing) / (contact - .16f));
                pose.translate(-side * (.40f * strike + .16f * lift), .23f * lift + .16f * strike, -.21f * strike);
                pose.mulPose(Axis.YP.rotationDegrees(side * (31 * strike + 9 * lift)));
                pose.mulPose(Axis.ZP.rotationDegrees(side * (12 * strike - 18 * lift)));
                pose.mulPose(Axis.XP.rotationDegrees(12 * lift - 85 * strike - 12 * follow));
            }
            case SWORD -> {
                pose.translate(-side * (.49f * strike + .17f * follow), .19f * strike, -.17f * strike);
                pose.mulPose(Axis.YP.rotationDegrees(side * (33 * strike + 17 * follow)));
                pose.mulPose(Axis.ZP.rotationDegrees(side * (54 * strike + 22 * follow)));
                pose.mulPose(Axis.XP.rotationDegrees(-44 * strike - 24 * follow));
            }
        }
        return true;
    }

    static float ease(float t) {
        float x = Mth.clamp(t, 0, 1);
        return x * x * (3 - 2 * x);
    }
}

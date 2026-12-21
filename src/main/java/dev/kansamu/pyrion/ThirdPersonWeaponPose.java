package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.common.NeoForge;

import static dev.kansamu.pyrion.WeaponMotion.ease;
import static dev.kansamu.pyrion.WeaponMotion.loaded;

/** One renderer can draw many players. Keep the short follow-throughs keyed by their owner. */
public final class ThirdPersonWeaponPose {
    private static final float RAD = Mth.DEG_TO_RAD;
    private final WeakHashMap<AbstractClientPlayer, Draw> draws = new WeakHashMap<>();
    private HumanoidArm weaponArm;
    private float wristPitch;
    private float wristYaw;
    private float sling;
    private HumanoidArm shieldArm;
    private float lift, recoil;

    public void animate(PlayerModel<?> model, LivingEntity entity, float walk, float speed, float age) {
        equipment(model, entity, walk, speed, age);
        if (age > 0 && entity instanceof AbstractClientPlayer player && player == Minecraft.getInstance().player)
            NeoForge.EVENT_BUS.post(new PlayerPoseEvent(player, model, age));
    }

    private void equipment(PlayerModel<?> model, LivingEntity entity, float walk, float speed, float age) {
        weaponArm = null;
        shieldArm = null;
        sling = 0;
        wristPitch = wristYaw = 0;
        if (!(entity instanceof AbstractClientPlayer player) || age <= 0) return;
        if (player.isSpectator() || player.isSleeping() || player.isPassenger()
                || player.isFallFlying() || player.isAutoSpinAttack() || model.swimAmount > 0) {
            draws.remove(player);
            return;
        }

        var guard = ShieldMotion.active(player);
        if (player.isUsingItem()) {
            ItemStack stack = player.getUseItem();
            float ticks = Math.max(0, player.getTicksUsingItem() - 1 + age - player.tickCount);
            boolean crossbow = stack.getItem() instanceof HuntingGear.Crossbow;
            if (crossbow || stack.getItem() instanceof HuntingGear.Bow) {
                int duration = crossbow ? CrossbowItem.getChargeDuration(stack, player) : HuntingGear.DRAW_TICKS;
                Draw draw = draws.computeIfAbsent(player, p -> new Draw());
                float progress = Math.min(1, ticks / Math.max(1, duration));
                draw.sample(stack, player.getUsedItemHand(), player.tickCount, ease(ticks / 4), progress, false);
                aim(model, player, draw, age, walk, speed);
            } else {
                draws.remove(player);
                if (stack.getItem() instanceof PyrionShield) {
                    rest(model, player, walk, speed, age);
                    if (guard != null) brace(model, player, guard, age, speed);
                } else if (stack.getItem() instanceof SmithingHammer) {
                    rest(model, player, walk, speed, age);
                    weaponArm = armFor(player, player.getUsedItemHand());
                    hammer(model, player.getTicksUsingItem() + (age - player.tickCount));
                }
            }
            return;
        }

        if (model.attackTime > 0) {
            InteractionHand hand = player.swingingArm == InteractionHand.OFF_HAND
                    ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            var motion = IClientItemExtensions.of(player.getItemInHand(hand));
            if (motion instanceof WeaponMotion melee && melee != WeaponMotion.BOW) {
                draws.remove(player);
                var mc = Minecraft.getInstance();
                if (player == mc.player && mc.gameMode != null && mc.gameMode.isDestroying()) return;
                weaponArm = armFor(player, hand);
                strike(model, player, melee, walk, speed, age);
                if (guard != null && guard.hand != hand) brace(model, player, guard, age, speed);
                return;
            }
        }

        var main = player.getMainHandItem();
        var off = player.getOffhandItem();
        if (guard != null) {
            rest(model, player, walk, speed, age);
            brace(model, player, guard, age, speed);
            return;
        }
        if (!player.swinging && (loaded(main) || loaded(off))) {
            var hand = loaded(main) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            Draw draw = draws.computeIfAbsent(player, p -> new Draw());
            draw.sample(player.getItemInHand(hand), hand, player.tickCount, 1, 1, true);
            aim(model, player, draw, age, walk, speed);
            return;
        }

        Draw draw = draws.get(player);
        if (draw == null) return;
        if (player.tickCount < draw.lastTick || player.tickCount - draw.lastTick > 6
                || !player.getItemInHand(draw.hand).is(draw.item) || (draw.loaded && loaded(player.getItemInHand(draw.hand)))) {
            draws.remove(player);
            return;
        }
        aim(model, player, draw, age, walk, speed);
    }

    private static HumanoidArm armFor(AbstractClientPlayer player, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
    }

    private static int side(HumanoidArm arm) {
        return arm == HumanoidArm.RIGHT ? 1 : -1;
    }

    // Rebuild the two resting arms without the vanilla punch, including gait and idle breathing.
    private static void rest(PlayerModel<?> model, AbstractClientPlayer player, float walk, float speed, float age) {
        float stride = Mth.cos(walk * .6662f) * speed - Mth.sin(age * .067f) * .05f;
        float roll = Mth.cos(age * .09f) * .05f + .05f;
        float crouch = model.crouching ? .4f : 0;
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        var main = player.getMainHandItem();
        var off = player.getOffhandItem();
        restArm(model.rightArm, right ? main : off, -stride, roll, crouch);
        restArm(model.leftArm, right ? off : main, stride, -roll, crouch);
    }

    private static void restArm(ModelPart arm, ItemStack stack, float stride, float roll, float crouch) {
        arm.xRot = crouch + (stack.isEmpty() ? stride : .5f * stride - 18 * RAD);
        arm.yRot = 0;
        arm.zRot = roll;
    }

    private static void shoulders(PlayerModel<?> model, float twist, float lean) {
        model.body.yRot = twist;
        model.body.xRot += model.crouching ? .45f * lean : lean;
        model.rightArm.x = -5 * Mth.cos(twist);
        model.rightArm.z = 5 * Mth.sin(twist);
        model.leftArm.x = -model.rightArm.x;
        model.leftArm.z = -model.rightArm.z;
    }

    private void brace(PlayerModel<?> model, AbstractClientPlayer player, ShieldMotion.Guard guard,
                       float age, float speed) {
        shieldArm = armFor(player, guard.hand);
        int side = side(shieldArm);
        lift = guard.lift(age - player.tickCount);
        recoil = guard.recoil(age) * lift;
        float lean = 4 * lift - 8 * recoil;
        shoulders(model, model.body.yRot - side * (16 * lift - 9 * recoil) * RAD, lean * RAD);
        ModelPart block = side > 0 ? model.rightArm : model.leftArm;
        ModelPart other = side > 0 ? model.leftArm : model.rightArm;
        block.xRot += lift * (Mth.clamp(model.head.xRot, -80 * RAD, 25 * RAD) - 30 * RAD) - 4 * recoil * RAD;
        block.yRot += lift * (Mth.clamp(model.head.yRot, -30 * RAD, 30 * RAD) - side * 27 * RAD);
        other.zRot -= side * 9 * lift * RAD;
        float step = side * 8 * lift * RAD * (1 - Mth.clamp(speed, 0, 1));
        model.rightLeg.xRot -= step;
        model.leftLeg.xRot += step;
    }

    private void hammer(PlayerModel<?> model, float ticks) {
        var stroke = AnvilRenderer.HammerStroke.sample(ticks);
        int side = side(weaponArm);
        float up = stroke.lift();
        float hit = stroke.impact();
        float bounce = stroke.rebound();
        shoulders(model, side * (12 * up - 17 * hit) * RAD, (-4 * up + 14 * hit - 4 * bounce) * RAD);
        ModelPart arm = side > 0 ? model.rightArm : model.leftArm;
        arm.xRot = arm.xRot * (1 - up - hit) - (143 * up + 56 * hit + 10 * bounce) * RAD;
        arm.yRot = side * (10 * up - 26 * hit) * RAD;
        arm.zRot += side * 8 * up * RAD;
        wristPitch = 38 * up + 76 * hit - 9 * bounce;
        wristYaw = -side * 4 * hit;
    }

    private void strike(PlayerModel<?> model, AbstractClientPlayer player, WeaponMotion motion,
                        float walk, float speed, float age) {
        rest(model, player, walk, speed, age);
        int side = side(weaponArm);
        ModelPart arm = side > 0 ? model.rightArm : model.leftArm;
        ModelPart guard = side > 0 ? model.leftArm : model.rightArm;
        float t = model.attackTime;
        float lift = motion == WeaponMotion.AXE ? .19f : .13f;
        float contact = motion.contact;
        // Let a slash travel through the contact pose. A thrust holds the point before retracting.
        boolean thrust = motion == WeaponMotion.SPEAR;
        float exit = contact + (thrust ? .32f : .21f);
        float raised = ease(t / lift);
        float hitEnd = thrust ? contact : contact + .035f;
        float followStart = thrust ? contact + .10f : contact - .045f;
        float hit = ease((t - lift) / (hitEnd - lift));
        float follow = ease((t - followStart) / (exit - followStart));
        float settle = ease((t - exit) / (1 - exit));
        float weight = raised - settle;
        float wind = raised - hit;
        float cut = hit - follow;
        float trail = follow - settle;

        float twist, pitch, yaw, roll, lean;
        switch (motion) {
            case SWORD -> {
                twist = 24 * wind - 22 * cut - 36 * trail;
                pitch = -112 * wind - 85 * cut - 48 * trail;
                yaw = 49 * wind - 14 * cut - 51 * trail;
                roll = 12 * wind + 6 * cut - 9 * trail;
                wristPitch = 22 * wind + 65 * cut + 58 * trail;
                wristYaw = side * (18 * wind - 18 * cut - 29 * trail);
                lean = 6 * cut + 8 * trail;
            }
            case AXE -> {
                twist = 15 * wind - 15 * cut - 24 * trail;
                pitch = -154 * wind - 73 * cut - 32 * trail;
                yaw = 13 * wind - 12 * cut - 17 * trail;
                roll = 12 * wind + 5 * cut;
                wristPitch = 49 * wind + 62 * cut + 52 * trail;
                wristYaw = -side * (8 * cut + 10 * trail);
                lean = -6 * wind + 11 * cut + 16 * trail;
            }
            case SPEAR -> {
                twist = 19 * wind - 38 * cut - 24 * trail;
                pitch = -37 * wind - 94 * cut - 69 * trail;
                yaw = 16 * wind - 9 * cut - 4 * trail;
                roll = 16 * wind + 3 * cut + 7 * trail;
                wristPitch = 31 * wind + 93 * cut + 68 * trail;
                wristYaw = side * (-15 * wind + 5 * cut + 2 * trail);
                lean = -3 * wind + 12 * cut + 6 * trail;
            }
            default -> throw new IllegalArgumentException("Not a melee weapon");
        }
        shoulders(model, side * twist * RAD, lean * RAD);
        arm.xRot = arm.xRot * (1 - weight) + pitch * RAD + model.head.xRot * (.85f * cut + .43f * trail);
        arm.yRot = side * yaw * RAD;
        arm.zRot = arm.zRot * (1 - weight) + side * roll * RAD;
        guard.xRot = guard.xRot * (1 - weight) - (48 * wind + 21 * cut + 12 * trail) * RAD;
        guard.yRot = -side * (9 * wind + 24 * cut + 28 * trail) * RAD;
        guard.zRot -= side * (7 * wind + 16 * cut + 9 * trail) * RAD;
        float step = side * (10 * cut + 6 * trail - 4 * wind) * RAD * (1 - Mth.clamp(speed, 0, 1));
        model.rightLeg.xRot += step;
        model.leftLeg.xRot -= step;
    }

    private static final class Draw {
        Item item;
        InteractionHand hand;
        int lastTick;
        float raised, tension;
        boolean loaded;

        void sample(ItemStack stack, InteractionHand hand, int tick, float raised, float tension, boolean loaded) {
            item = stack.getItem();
            this.hand = hand;
            lastTick = tick;
            this.raised = raised;
            this.tension = tension;
            this.loaded = loaded;
        }
    }

    private void aim(PlayerModel<?> model, AbstractClientPlayer player, Draw draw, float age, float walk, float speed) {
        rest(model, player, walk, speed, age);
        weaponArm = armFor(player, draw.hand);
        int side = side(weaponArm);
        boolean crossbow = draw.item instanceof HuntingGear.Crossbow;
        // Anchor recoil to the first unused tick, independent of the last rendered frame.
        float release = Math.max(0, age - draw.lastTick - 1);
        float weight = draw.raised * (1 - ease((release - 1) / 5));
        float kick = crossbow && !draw.loaded ? 0 : ease(release / 1.25f) * (1 - ease((release - 1.25f) / 3)) * draw.tension;
        float pull = ease(draw.tension);
        float aim = crossbow && !draw.loaded ? ease((draw.tension - .7f) / .3f) : 1;
        float yaw = Mth.clamp(model.head.yRot, -.9f, .9f);
        float pitch = model.head.xRot * aim;
        float twist = crossbow ? 14 * aim : 18 + 20 * pull;
        shoulders(model, weight * (yaw * .6f - side * twist * RAD), weight * (3 - 6 * kick) * RAD);
        ModelPart lead = side > 0 ? model.rightArm : model.leftArm;
        ModelPart support = side > 0 ? model.leftArm : model.rightArm;
        var other = player.getItemInHand(draw.hand == InteractionHand.MAIN_HAND
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        boolean shield = other.getItem() instanceof PyrionShield;
        float leadPitch = crossbow ? -55 - 30 * aim : -88 - 3 * pull;
        float leadYaw = crossbow ? -41 + 24 * aim : -9;
        float supportPitch = crossbow ? -55 - 31 * pull : -84 - 11 * pull;
        float supportYaw = crossbow ? 22 + 24 * pull - 15 * aim : 43 - 17 * pull;
        lead.xRot = Mth.lerp(weight, lead.xRot, pitch + (leadPitch - 8 * kick) * RAD);
        lead.yRot = weight * (yaw + side * leadYaw * RAD);
        lead.zRot *= 1 - weight;
        if (!other.isEmpty() && !shield && !other.is(ItemTags.ARROWS)) {
            // Carry another weapon low and clear of the string.
            support.zRot -= side * weight * 12 * RAD;
            return;
        }
        support.xRot = Mth.lerp(weight, support.xRot, pitch + (supportPitch - 4 * kick) * RAD);
        support.yRot = weight * (yaw + side * (supportYaw - 16 * kick) * RAD);
        support.zRot *= 1 - weight;
        if (shield) sling = weight;
    }

    public boolean slingShield(PlayerModel<?> model, HumanoidArm arm, PoseStack pose) {
        if (sling <= 0 || arm == weaponArm) return false;
        int side = side(arm);
        model.body.translateAndRotate(pose);
        float arc = sling * Mth.HALF_PI;
        pose.translate(-side * 9 * Mth.cos(arc) / 16, (12 - 6 * sling) / 16, (-5 + 10 * Mth.sin(arc)) / 16);
        pose.mulPose(Axis.YP.rotationDegrees(side * 84 * sling));
        pose.mulPose(Axis.XP.rotationDegrees(-18 * (1 - sling)));
        pose.translate(side * 4 / 16f, -10 / 16f, 2 / 16f);
        return true;
    }

    public void grip(HumanoidArm arm, PoseStack pose) {
        if (arm == shieldArm) {
            // Rotate about the centre of the resting shield, in arm-local pixels.
            int side = side(arm);
            pose.translate(side * (-4 + 1.8f * lift) / 16, (10 - 1.35f * recoil) / 16, (-2 - 3.3f * lift) / 16);
            pose.mulPose(Axis.XP.rotationDegrees(39 * lift + 5 * recoil));
            pose.mulPose(Axis.YP.rotationDegrees(-side * (63 * lift - 6 * recoil)));
            pose.translate(side * 4 / 16f, -10 / 16f, 2 / 16f);
            return;
        }
        if (arm != weaponArm || (wristPitch == 0 && wristYaw == 0)) return;
        // Pivot at the grip after ItemInHandLayer's standard hand offset.
        float x = -side(arm) / 16f;
        pose.translate(x, 10 / 16f, -2 / 16f);
        pose.mulPose(Axis.YP.rotationDegrees(wristYaw));
        pose.mulPose(Axis.XP.rotationDegrees(wristPitch));
        pose.translate(-x, -10 / 16f, 2 / 16f);
    }
}

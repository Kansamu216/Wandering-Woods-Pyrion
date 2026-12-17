package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import org.joml.Matrix4f;

/** Short sheets of incandescent vapour in the same joint space as the armour. */
final class DrivenExhaust extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    DrivenExhaust(PlayerRenderer player) {
        super(player);
    }

    @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
            float walk, float speed, float partial, float clock, float yaw, float pitch) {
        if (player.isInvisible()) return;
        float thrust = pulse(player, EquipmentSlot.CHEST, partial);
        float sprint = pulse(player, EquipmentSlot.LEGS, partial) * Math.clamp(speed * 2, 0, 1);
        if (thrust <= 0 && sprint <= 0) return;
        var vertices = buffers.getBuffer(RenderType.debugQuads());
        var model = getParentModel();
        if (thrust > 0) {
            pose.pushPose();
            model.body.translateAndRotate(pose);
            pose.scale(1/16f, 1/16f, 1/16f);
            pose.translate(0, 9.29f, 4.48f);
            for (int side = -1; side <= 1; side += 2) {
                float span = thrust * (4.9f + .45f * Mth.sin(clock * 1.8f + side));
                plume(vertices, pose.last().pose(), side * 2, span, thrust);
            }
            pose.popPose();
        }
        if (sprint > 0) {
            for (int side = -1; side <= 1; side += 2) {
                pose.pushPose();
                (side < 0 ? model.rightLeg : model.leftLeg).translateAndRotate(pose);
                pose.scale(1/16f, 1/16f, 1/16f);
                pose.translate(side * 2.93f, 3.25f, 0);
                var matrix = pose.last().pose();
                float length = sprint * (5.2f + 1.2f * side * Mth.cos(walk * .67f));
                int warm = color(0xffba5e, sprint * .73f);
                vertices.addVertex(matrix, 0, -.68f, 0).setColor(warm);
                vertices.addVertex(matrix, 0, .46f, 0).setColor(warm);
                vertices.addVertex(matrix, 0, .05f, length).setColor(0x00f33f14);
                vertices.addVertex(matrix, 0, -.12f, length).setColor(0x00f33f14);
                pose.popPose();
            }
        }
    }

    private static float pulse(AbstractClientPlayer player, EquipmentSlot slot, float partial) {
        var stack = player.getItemBySlot(slot);
        if (!(stack.getItem() instanceof PyrionArmor)) return 0;
        var state = GearCharge.state(stack, player.level().getGameTime(), partial);
        return DrivenArmorModels.pulse(slot, state.age());
    }

    private static int color(int rgb, float alpha) {
        return rgb | Math.round(255 * alpha) << 24;
    }

    static void plume(VertexConsumer vertices, Matrix4f matrix, float x, float span, float power) {
        // The slot stays rectangular at the lip. Its four faces taper into a transparent trailing edge.
        for (int layer = 0; layer < 2; layer++) {
            float width = layer == 0 ? 1.57f : 1.25f;
            float depth = layer == 0 ? .63f : .49f;
            float length = layer == 0 ? span : span * .57f;
            int start = layer == 0 ? color(0xff9a28, .75f * power) : color(0xfffbd4, power);
            int end = layer == 0 ? 0x00f04418 : 0x00ffcf52;
            for (int edge = 0; edge < 4; edge++) {
                for (int corner = 0; corner < 4; corner++) {
                    boolean tip = corner >= 2;
                    int id = (edge + (corner == 1 || corner == 2 ? 1 : 0)) % 4;
                    float dx = id < 2 ? -width : width;
                    float dz = id == 1 || id == 2 ? depth : -depth;
                    vertices.addVertex(matrix, x + dx * (tip ? .42f : 1), tip ? length : 0,
                            tip ? dz * .24f + length * .18f : dz).setColor(tip ? end : start);
                }
            }
        }
    }
}

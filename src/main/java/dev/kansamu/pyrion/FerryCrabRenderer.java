package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * Generic renderer for the ferry crab. It only consumes the model description
 * supplied in {@code assets/pyrion/ferry/model.json}; no geometry is defined
 * here.
 *
 * <p>The body, legs, claws and eyes animate around their own pivots. The four
 * shell parts (hull, mast, flag and bell) are drawn inside one parent transform
 * anchored on the hull pivot, so the dormant list, the battle sway and the shed
 * slide move them as a single rigid rig. Each shell part only adds its authored
 * angles and its own bell/flag sway within that pivot.</p>
 */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class FerryCrabRenderer extends EntityRenderer<FerryCrab> {
    private static final float MODEL_SCALE = 1.0F / 16.0F;
    /** Model units the shed shell travels backwards along its own +Z before it drops. */
    private static final float SHELL_SLIDE = 26.0F;
    private static final float SHELL_DROP = 18.0F;
    private static final String[] BODY_PARTS = {
            "leg_l0", "leg_l1", "leg_l2", "leg_r0", "leg_r1", "leg_r2",
            "body", "eye_l", "eye_r", "claw_l", "claw_r"
    };
    private static final String[] SHELL_PARTS = {"hull", "mast", "flag", "bell"};

    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(
            Pyrion.ID, "textures/entity/ferry_crab.png");

    public FerryCrabRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.45F;
        this.shadowStrength = 0.7F;
    }

    @SubscribeEvent
    public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new FerryCrabModel.ReloadListener());
    }

    @Override
    public ResourceLocation getTextureLocation(FerryCrab entity) {
        return SKIN;
    }

    @Override
    public void render(FerryCrab entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        Map<String, FerryCrabModel.Part> parts = FerryCrabModel.parts();
        if (!parts.isEmpty()) {
            int state = entity.stateId();
            int action = entity.actionId();
            float age = entity.tickCount + partialTick;
            float actionAge = entity.actionAge() + partialTick;
            float wake = switch (state) {
                case FerryCrab.STATE_DORMANT -> 0.0F;
                case FerryCrab.STATE_WAKING -> smooth(clamp(actionAge / FerryCrab.WAKE_TICKS, 0.0F, 1.0F));
                default -> 1.0F;
            };
            float walk = entity.walkAnimation.position(partialTick);
            float speed = Mth.clamp(entity.walkAnimation.speed(partialTick), 0.0F, 1.0F);
            if (action == FerryCrab.ACTION_DASH) speed = Math.max(speed, 0.65F);
            boolean phaseTwo = entity.phaseId() >= 2;
            boolean shedding = action == FerryCrab.ACTION_SHED;

            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - entityYaw));
            pose.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
            VertexConsumer skin = buffers.getBuffer(RenderType.entitySolid(SKIN));
            Motion body = motion("body", state, action, age, actionAge, wake, walk, speed, phaseTwo);
            for (String name : BODY_PARTS) {
                FerryCrabModel.Part part = parts.get(name);
                if (part == null || part.boxes().isEmpty()) continue;
                Motion motion = name.equals("body") ? body
                        : motion(name, state, action, age, actionAge, wake, walk, speed, phaseTwo);
                if (!motion.visible) continue;
                boolean eye = name.startsWith("eye_");
                if (eye) {
                    pose.pushPose();
                    transform(pose, parts.get("body"), body);
                }
                int light = eye && state == FerryCrab.STATE_FIGHTING && action != FerryCrab.ACTION_STUN
                        ? net.minecraft.client.renderer.LightTexture.FULL_BRIGHT : packedLight;
                renderPart(pose, skin, light, part, motion);
                if (eye) pose.popPose();
            }
            renderShell(pose, skin, packedLight, parts, entity, state, action, age, actionAge, wake, shedding);
            pose.popPose();
        }
        super.render(entity, entityYaw, partialTick, pose, buffers, packedLight);
    }

    private static void transform(PoseStack pose, FerryCrabModel.Part part, Motion motion) {
        if (part == null) return;
        pose.translate(part.pivotX() + motion.dx, part.pivotY() + motion.dy, part.pivotZ() + motion.dz);
        pose.mulPose(Axis.ZP.rotationDegrees(part.rotationZ() + motion.rz));
        pose.mulPose(Axis.YP.rotationDegrees(part.rotationY() + motion.ry));
        pose.mulPose(Axis.XP.rotationDegrees(part.rotationX() + motion.rx));
        pose.scale(motion.sx, motion.sy, motion.sz);
        pose.translate(-part.pivotX(), -part.pivotY(), -part.pivotZ());
    }

    private static void renderPart(PoseStack pose, VertexConsumer skin, int light,
                                   FerryCrabModel.Part part, Motion motion) {
        pose.pushPose();
        transform(pose, part, motion);
        for (FerryCrabModel.Box box : part.boxes()) drawBox(pose.last(), skin, light, box);
        pose.popPose();
    }

    // Faces are wound outwards. Tile coordinates are inset to avoid atlas bleed.
    private static void drawBox(PoseStack.Pose pose, VertexConsumer skin, int light, FerryCrabModel.Box box) {
        float x = box.x(), y = box.y(), z = box.z();
        float X = x + box.width(), Y = y + box.height(), Z = z + box.depth();
        float u = (box.tile() % 8) / 8.0F, v = (box.tile() / 8) / 8.0F;
        face(pose, skin, light, u, v, x, Y, z, X, y, z, 0, 0, -1);
        face(pose, skin, light, u, v, X, Y, Z, x, y, Z, 0, 0, 1);
        face(pose, skin, light, u, v, x, Y, Z, x, y, z, -1, 0, 0);
        face(pose, skin, light, u, v, X, Y, z, X, y, Z, 1, 0, 0);
        face(pose, skin, light, u, v, x, Y, Z, X, Y, z, 0, 1, 0);
        face(pose, skin, light, u, v, x, y, z, X, y, Z, 0, -1, 0);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer skin, int light, float u, float v,
                             float x, float y, float z, float endX, float endY, float endZ,
                             int nx, int ny, int nz) {
        float rightZ = ny == 0 ? endZ : z;
        float leftZ = ny == 0 ? z : endZ;
        float inset = 0.0001F;
        float u1 = u + 0.125F - inset, v1 = v + 0.125F - inset;
        vertex(pose, skin, light, x, y, z, u + inset, v + inset, nx, ny, nz);
        vertex(pose, skin, light, endX, y, rightZ, u1, v + inset, nx, ny, nz);
        vertex(pose, skin, light, endX, endY, endZ, u1, v1, nx, ny, nz);
        vertex(pose, skin, light, x, endY, leftZ, u + inset, v1, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer skin, int light, float x, float y, float z,
                               float u, float v, int nx, int ny, int nz) {
        skin.addVertex(pose, x, y, z).setColor(0xFFFFFFFF).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    /**
     * Draws hull, mast, flag and bell around the hull pivot. The parent offset
     * translates in model space: +Z sends the whole rig off the crab's back and
     * the late Y drop lowers it to the dock floor before the parts disappear.
     */
    private void renderShell(PoseStack pose, VertexConsumer skin, int light,
                             Map<String, FerryCrabModel.Part> parts, FerryCrab crab,
                             int state, int action, float age, float actionAge, float wake,
                             boolean shedding) {
        ShellPose shell = shellPose(crab, state, action, age, actionAge, wake, shedding);
        if (!shell.visible) return;
        FerryCrabModel.Part hull = parts.get("hull");
        float pivotX = hull == null ? 0.0F : hull.pivotX();
        float pivotY = hull == null ? 26.0F : hull.pivotY();
        float pivotZ = hull == null ? 0.0F : hull.pivotZ();
        pose.pushPose();
        pose.translate(pivotX, pivotY, pivotZ);
        pose.translate(shell.dx, shell.dy, shell.dz);
        pose.mulPose(Axis.ZP.rotationDegrees(shell.rz));
        pose.mulPose(Axis.XP.rotationDegrees(shell.rx));
        pose.translate(-pivotX, -pivotY, -pivotZ);
        for (String name : SHELL_PARTS) {
            FerryCrabModel.Part part = parts.get(name);
            if (part == null || part.boxes().isEmpty()) continue;
            ShellSway sway = shellSway(name, age);
            renderPart(pose, skin, light, part, new Motion(0, 0, 0, sway.rx, sway.ry, sway.rz, 1, 1, 1, true));
        }
        pose.popPose();
    }

    /**
     * Shared pose for the four shell parts. The shed runs in two phases: the rig
     * first slides backwards along model +Z, then drops and is hidden. Nothing
     * here scales a part, so the rig cannot split apart or shrink into the eyes.
     */
    private static ShellPose shellPose(FerryCrab crab, int state, int action, float age,
                                       float actionAge, float wake, boolean shedding) {
        boolean shellGone = crab.shellGone();
        float shed = shedding ? smooth(clamp(actionAge / FerryCrab.SHED_TICKS, 0.0F, 1.0F))
                : shellGone ? 1.0F : 0.0F;
        boolean visible = !(shellGone && !shedding) && shed < 0.999F;
        float slide = smooth(clamp(shed / 0.55F, 0.0F, 1.0F));
        float fall = clamp((shed - 0.55F) / 0.45F, 0.0F, 1.0F);
        float dz = SHELL_SLIDE * slide;
        float dy = -SHELL_DROP * fall * fall;
        float pitch = -7.0F * shed;
        float roll = (1.0F - wake) * 6.0F;
        if (state != FerryCrab.STATE_DORMANT && state != FerryCrab.STATE_RESTING) {
            roll += Mth.sin(age * 0.04F) * 0.7F;
        }
        if (action == FerryCrab.ACTION_STUN) {
            roll += Mth.sin(age * 1.5F) * 2.0F;
        }
        return new ShellPose(0.0F, dy, dz, pitch, roll, visible);
    }

    /** Authored part angles are applied outside this sway; the swing stays in the part's pivot. */
    private static ShellSway shellSway(String name, float age) {
        float rx = 0.0F;
        float ry = 0.0F;
        float rz = 0.0F;
        if (name.equals("mast")) {
            rz = Mth.sin(age * 0.035F) * 1.2F;
        } else if (name.equals("flag")) {
            ry = Mth.sin(age * 0.13F) * 6.0F;
            rz = Mth.sin(age * 0.09F) * 2.5F;
        } else if (name.equals("bell")) {
            rz = Mth.sin(age * 0.11F) * 5.0F;
            rx = Mth.sin(age * 0.07F) * 1.5F;
        }
        return new ShellSway(rx, ry, rz);
    }

    private static Motion motion(String name, int state, int action, float age,
                                 float actionAge, float wake, float walk, float speed,
                                 boolean phaseTwo) {
        boolean dormant = state == FerryCrab.STATE_DORMANT;
        boolean resting = state == FerryCrab.STATE_RESTING;

        float breathe = Mth.sin(age * 0.055F);
        if (name.equals("body")) {
            float dy = dormant ? -2.6F + breathe : state == FerryCrab.STATE_WAKING
                    ? Mth.lerp(wake, -2.6F, 0.0F) + breathe * 0.5F
                    : resting ? -1.7F + breathe * 0.5F : breathe * 0.3F;
            float pitch = dormant ? 3.0F : state == FerryCrab.STATE_WAKING
                    ? 3.0F * (1.0F - wake) : resting ? 2.0F : 0.0F;
            float roll = 0.0F;
            if (action == FerryCrab.ACTION_DASH) pitch += 6.0F;
            if (action == FerryCrab.ACTION_STUN) roll += Mth.sin(age * 0.9F) * 2.5F;
            if (action == FerryCrab.ACTION_SLAM) {
                pitch += actionAge < FerryCrab.SLAM_HIT_TICK
                        ? -5.0F * smooth(clamp(actionAge / FerryCrab.SLAM_HIT_TICK, 0.0F, 1.0F))
                        : 5.0F * (1.0F - clamp((actionAge - FerryCrab.SLAM_HIT_TICK) / 8.0F, 0.0F, 1.0F));
            }
            if (phaseTwo && action == FerryCrab.ACTION_SLAM) {
                float lift = echoLift(actionAge);
                float recoil = smooth(clamp((actionAge - FerryCrab.ECHO_TICK + 2) / 2, 0, 1))
                        - smooth(clamp((actionAge - FerryCrab.ECHO_TICK) / 9, 0, 1));
                roll += 6 * lift - 3 * recoil;
                dy += 1.3F * lift - 1.6F * recoil;
            }
            if (action == FerryCrab.ACTION_SHED) roll += Mth.sin(age * 1.1F) * 2.0F;
            if (action == FerryCrab.ACTION_TELEGRAPH) {
                float crouch = smooth(clamp(actionAge / (phaseTwo ? 18.0F : 28.0F), 0.0F, 1.0F));
                dy -= crouch * 0.9F;
                roll -= crouch * 2.5F;
            }
            if (phaseTwo) dy -= 0.5F;
            return new Motion(0.0F, dy, 0.0F, pitch, 0.0F, roll, 1.0F, 1.0F, 1.0F, true);
        }

        if (name.startsWith("leg_l") || name.startsWith("leg_r")) {
            int index = name.charAt(5) - '0';
            float side = name.startsWith("leg_l") ? 1.0F : -1.0F;
            float phase = walk * (phaseTwo ? 2.1F : 1.6F) + index * 1.5F + (side > 0.0F ? 0.0F : Mth.PI);
            float swing = Mth.cos(phase) * 5.0F * speed;
            float lift = Math.max(0.0F, Mth.sin(phase)) * 2.6F * speed;
            float fold = dormant ? 20.0F : state == FerryCrab.STATE_WAKING
                    ? 20.0F * (1.0F - smooth(clamp((wake - index * 0.11F) / 0.55F, 0.0F, 1.0F)))
                    : 0.0F;
            float dy = lift + (dormant ? -0.8F : 0.0F);
            float roll = side * fold;
            float pitch = swing;
            if (action == FerryCrab.ACTION_DASH) {
                pitch -= 8.0F;
                roll += side * 6.0F;
            }
            if (action == FerryCrab.ACTION_TELEGRAPH && side > 0.0F) {
                float crouch = smooth(clamp(actionAge / (phaseTwo ? 18.0F : 28.0F), 0.0F, 1.0F));
                roll += crouch * 15.0F;
                dy -= crouch * 0.8F;
            }
            if (resting) {
                roll = side * 10.0F;
                pitch = -side * 4.0F;
                dy -= 0.7F;
            }
            return new Motion(0.0F, dy, 0.0F, pitch, 0.0F, roll, 1.0F, 1.0F, 1.0F, true);
        }

        if (name.equals("eye_l") || name.equals("eye_r")) {
            float open = resting ? 0.25F : wake;
            if (action == FerryCrab.ACTION_STUN) open = 0.28F;
            if (action == FerryCrab.ACTION_TELEGRAPH) open = 0.6F;
            return new Motion(0, 0, 0, 0, 0, 0, 1, Math.max(0.05F, open), 1, open > 0.02F);
        }

        if (name.equals("claw_l") || name.equals("claw_r")) {
            float side = name.equals("claw_l") ? 1.0F : -1.0F;
            float pitch = dormant ? 9.0F - wake * 9.0F : Mth.sin(age * 0.055F + side) * 2.5F;
            float dy = 0.0F;
            if (action == FerryCrab.ACTION_SLAM && side > 0.0F) {
                // Cock the heavy claw early and land on the same tick as the server impact.
                float hit = FerryCrab.SLAM_HIT_TICK;
                float raise = smooth(clamp(actionAge / (hit - 4.0F), 0, 1));
                float drop = smooth(clamp((actionAge - hit + 4.0F) / 4.0F, 0, 1));
                float recover = smooth(clamp((actionAge - hit - 2.0F) / 9.0F, 0, 1));
                pitch = 44 * raise - 47 * drop + 3 * recover;
                dy = 4 * (raise - drop);
            } else if (action == FerryCrab.ACTION_SLAM) {
                float lift = phaseTwo ? echoLift(actionAge) : 0;
                pitch = -4.0F + 57 * lift;
                dy = 5 * lift;
            }
            if (action == FerryCrab.ACTION_DASH) pitch = -2.0F;
            if (resting) {
                pitch = side > 0.0F ? 12.0F : 4.0F;
                dy = -0.5F;
            }
            return new Motion(0.0F, dy, 0.0F, pitch, 0.0F, side * 2.0F, 1.0F, 1.0F, 1.0F, true);
        }

        return new Motion(0.0F, dormant ? -0.5F : 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F, true);
    }

    // Wind up the opposite claw on the first impact, hold briefly, then hit on the echo tick.
    private static float echoLift(float age) {
        float rise = smooth(clamp((age - FerryCrab.SLAM_HIT_TICK) / 9, 0, 1));
        float fall = smooth(clamp((age - FerryCrab.ECHO_TICK + 4) / 4, 0, 1));
        return rise - fall;
    }

    private static float clamp(float value, float min, float max) {
        return value < min ? min : Math.min(value, max);
    }

    private static float smooth(float value) {
        return value * value * (3.0F - 2.0F * value);
    }

    private record ShellPose(float dx, float dy, float dz, float rx, float rz, boolean visible) {
    }

    private record ShellSway(float rx, float ry, float rz) {
    }

    private record Motion(float dx, float dy, float dz, float rx, float ry, float rz,
                          float sx, float sy, float sz, boolean visible) {
    }
}

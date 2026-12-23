package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kansamu.fx.minecraft.FxCanvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class ApothecaryRenderer implements BlockEntityRenderer<Apothecary.Contents> {
    private static final float RIM = 12.48f;
    private static final float SOCKET = 5.83f;
    // Front bevel, centre and rear bevel of the mechanical pot in tools/mechanical-brew-pot.cjs.
    private static final float[][] LIQUID_SURFACE = {
            {-.56f, -1}, {-1, -.56f}, {1, -.56f}, {.56f, -1},
            {-1, -.56f}, {-1, .56f}, {1, .56f}, {1, -.56f},
            {-1, .56f}, {-.56f, 1}, {.56f, 1}, {1, .56f}
    };
    private static final ResourceLocation BRASS = Pyrion.id("block/forge/old_brass");
    private static final ResourceLocation CORK = Pyrion.id("block/forge/walnut");
    private static final ResourceLocation GLASS = Pyrion.id("block/forge/pewter");
    private static final ResourceLocation LABEL = Pyrion.id("block/forge/ivory_slip");
    private static final ResourceLocation WATER = Pyrion.id("block/alchemy/tide");
    private static final ResourceLocation GLOW = Pyrion.id("block/alchemy/glow");
    private static final ResourceLocation IRON = Pyrion.id("block/forge/blued");
    private static final ResourceLocation[] ESSENCE_COLORS = Alchemy.ESSENCES.stream()
            .map(essence -> Pyrion.id("block/alchemy/essence_" + essence.key())).toArray(ResourceLocation[]::new);
    private static final Infusion[] INFUSIONS = Infusion.values();
    private static final ResourceLocation[] COLORS = {
            Pyrion.id("block/alchemy/echo"), WATER, Pyrion.id("block/alchemy/drift"),
            Pyrion.id("block/alchemy/rime"), Pyrion.id("block/alchemy/cinder")
    };

    static ResourceLocation color(SampleVial vial) {
        if (vial.essence != null) return ESSENCE_COLORS[vial.essence.ordinal()];
        if (vial == Pyrion.GLOW_VIAL.get()) return GLOW;
        for (var signature : INFUSIONS) if (signature.vial.get() == vial) return COLORS[signature.ordinal()];
        return GLASS;
    }

    private static WorkshopRenderer.Parts parts(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var buffer = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        return new WorkshopRenderer.Parts(pose.last(), buffer, light, overlay);
    }

    static void bottle(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var p = parts(pose, buffers, light, overlay);
        var liquid = stack.getItem() instanceof SampleVial vial ? color(vial) : GLASS;
        p.box(GLASS, -1.35f, 0, -1.35f, 1.35f, .56f, 1.35f);
        p.box(liquid, -1.54f, .56f, -1.54f, 1.54f, 3.18f, 1.54f);
        p.box(GLASS, -1.29f, 3.18f, -1.29f, 1.29f, 3.64f, 1.29f);
        p.box(GLASS, -.73f, 3.64f, -.73f, .73f, 4.65f, .73f);
        p.box(BRASS, -1, 4.65f, -1, 1, 5.09f, 1);
        p.box(CORK, -.7f, 5.09f, -.7f, .7f, 5.75f, .7f);
        p.box(LABEL, -1.36f, 2.37f, -1.58f, -1.17f, 2.96f, -1.54f);
        p.box(GLASS, 1.54f, .77f, -1.41f, 1.59f, 2.94f, -1.18f);
        p.box(LABEL, -.68f, .94f, -1.61f, .68f, 1.85f, -1.54f);
        if (Alchemy.Essence.of(stack) != null) {
            p.box(liquid, -.41f, 1.16f, -1.69f, .41f, 1.59f, -1.61f);
            p.box(BRASS, -.17f, 1.59f, -1.69f, .17f, 1.83f, -1.61f);
            p.box(liquid, -.83f, 4.18f, -.83f, .83f, 4.55f, .83f);
        } else {
            p.box(BRASS, -.24f, 1.15f, -1.69f, .24f, 1.64f, -1.61f);
        }
    }

    @Override public AABB getRenderBoundingBox(Apothecary.Contents contents) {
        var box = new AABB(contents.getBlockPos());
        if (!contents.mechanical()) return box;
        var front = contents.getBlockState().getValue(WorkshopFrame.FACING);
        var frame = Pyrion.MECHANICAL_POT.get();
        var root = contents.getBlockPos();
        return box.minmax(new AABB(frame.location(root, front, frame.count() - frame.width)))
                .minmax(new AABB(frame.location(root, front, frame.count() - 1)));
    }

    @Override public void render(Apothecary.Contents contents, float partial, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        var state = contents.getBlockState();
        float yaw = 180 - state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(.0625f, .0625f, .0625f);
        if (state.is(Pyrion.VIAL_RACK.get())) {
            for (int slot = 0; slot < 6; slot++) {
                var stack = contents.items.get(slot);
                if (stack.isEmpty()) continue;
                pose.pushPose();
                pose.translate((slot % 3 - 1) * 4.45, slot < 3 ? 1.15 : 8.5, 0);
                pose.mulPose(Axis.YP.rotationDegrees((slot % 3 - 1) * 9));
                bottle(stack, pose, buffers, light, overlay);
                pose.popPose();
            }
        } else {
            kettle(contents, partial, pose, buffers, light, overlay, yaw);
        }
        pose.popPose();
    }

    private static void kettle(Apothecary.Contents pot, float partial, PoseStack pose, MultiBufferSource buffers,
                               int light, int overlay, float yaw) {
        var level = pot.getLevel();
        var sample = pot.items.get(1);
        boolean mechanical = pot.mechanical();
        float time = mechanical ? pot.animationPhase(partial) : pot.progress / (float) Apothecary.BREW_TIME;
        if (pot.due > 0) {
            time += Mth.clamp(Apothecary.STEEP_TIME - (pot.due - level.getGameTime() - partial),
                    0, Apothecary.STEEP_TIME) / Apothecary.BREW_TIME;
        }
        boolean running = mechanical ? pot.working() : pot.due != 0;
        var mounted = pot.items.get(Apothecary.TOOL);
        var receiver = pot.items.getFirst();
        if (mechanical) {
            pose.translate(-24, 0, -8);
            drive(pose, buffers, light, overlay, time);
            var note = pot.items.get(Apothecary.NOTE);
            if (!note.isEmpty()) renderItem(pot, note, pose, buffers, light, overlay, 39, 16, 7, 8);
            var base = pot.items.get(Apothecary.BASE);
            if (!base.isEmpty()) renderItem(pot, base, pose, buffers, light, overlay, 32, 19, 8, 5);
            if (!mounted.isEmpty()) renderItem(pot, mounted, pose, buffers, light, overlay, 40, 23.44, 21, 6.65f);
            displayReceiver(pot, receiver, pose, buffers, light, overlay, 40, 6.96, 8, .82f);
            // Both pots animate in basin-local coordinates.
            pose.translate(24, 0, 15);
            pose.scale(1.58f, 1.5f, 1.58f);
        } else {
            displayReceiver(pot, receiver, pose, buffers, light, overlay, SOCKET, RIM, 0, .6f);
        }
        if (!mechanical && !mounted.isEmpty()) {
            renderItem(pot, mounted, pose, buffers, light, overlay, -SOCKET, RIM + 1.8, 0, 4.12f);
        }
        float surface = 9.85f + 1.92f * pot.water / Apothecary.CAPACITY;
        float swell = Mth.sin(Mth.clamp(time, 0, 1) * Mth.PI);
        surface += .13f * swell * Mth.sin(time * 8 * Mth.PI);
        if (mechanical) {
            stir(pose, buffers, light, overlay, time);
        }
        if (pot.water > 0) {
            int liquidLight = running ? LightTexture.pack(12, LightTexture.sky(light)) : light;
            var signature = time == 0 ? null : liquidSignature(pot, sample);
            var liquid = signature == null ? WATER : color(signature);
            if (mechanical) {
                surface(pose, buffers, liquidLight, overlay, liquid, surface);
            } else {
                parts(pose, buffers, liquidLight, overlay).box(liquid, -3.81f, 4.38f, -3.81f, 3.81f, surface, 3.81f);
            }
            if (!pot.ready() && !sample.isEmpty() && time > 0) {
                var fx = new FxCanvas(pose, buffers, PyrionEffects.WORKSHOP, yaw,
                        PyrionEffects.distance(pot.getBlockPos().getCenter()));
                float clock = (level.getGameTime() % 24000 + partial) / 40f;
                if (time <= .5f) hints(fx, sample, clock, surface);
                if (running && time > .5f) {
                    int tint = signature == null ? 0xe7ca88 : signature.tint;
                    if (mechanical) {
                        float drop = Mth.clamp((time - .72f) / .28f, 0, 1);
                        fx.light(PyrionEffects.GLOW, 0, surface + .25, 0, 6, tint, .46f);
                        if (drop > 0) fx.ribbon(PyrionEffects.INK, u -> new Vec3(16 / 1.58, 8.91 - u * u * 1.36, -7 / 1.58),
                                Math.max(0, 2 * drop - 1), Math.min(1, 2 * drop), .27f, tint, .94f);
                    } else {
                        pour(fx, time, tint, !mounted.isEmpty(), surface);
                    }
                }
            }
        }
        float dissolve = (float) Mth.smoothstep(Mth.clamp((time - .55f) / .32f, 0, 1));
        if (dissolve >= 1) return;
        for (int i = 1; i <= 2; i++) {
            var stack = pot.items.get(i);
            if (stack.isEmpty()) continue;
            pose.pushPose();
            float bob = .26f * swell * Mth.sin(time * 12 + i);
            float height = pot.water == 0 ? 5.65f : surface + .95f + bob;
            if (mechanical) {
                double release = Mth.smoothstep(Mth.clamp(time / .18f, 0, 1));
                // Two ingredients share the chute. Release them on separate tracks around the spindle.
                int side = i == 1 ? -1 : 1;
                double turn = side * .56 + (time - .18) * 2 * Math.PI;
                double reach = 2.57 - dissolve * .68;
                pose.translate(Mth.lerp(release, -4.24, -reach * Math.cos(turn)),
                        Mth.lerp(release * release, 14.05 + side * .75, height - .58 * dissolve),
                        Mth.lerp(release, -1.69 + side * 1.22, -reach * Math.sin(turn)));
            } else {
                pose.translate(i == 1 ? -1.56 : 1.56, height, 0);
            }
            pose.mulPose(Axis.YP.rotationDegrees(time * 360 + 20));
            pose.mulPose(Axis.ZP.rotationDegrees(bob * 34));
            renderItem(pot, stack, pose, buffers, light, overlay, 0, 0, 0, 2.65f * (1 - dissolve));
            pose.popPose();
        }
    }

    private static SampleVial liquidSignature(Apothecary.Contents pot, ItemStack sample) {
        if (!pot.ready() && sample.getItem() instanceof SampleVial input) return input;
        var extracted = Alchemy.recipes().extract(sample, pot.tool());
        if (extracted != null) return extracted.vial.get();
        var result = pot.ready() ? pot.items.getFirst().getItem() : pot.product();
        return result instanceof SampleVial vial ? vial : SampleVial.from(sample);
    }

    private static void displayReceiver(Apothecary.Contents pot, ItemStack receiver, PoseStack pose,
                                        MultiBufferSource buffers, int light, int overlay,
                                        double x, double y, double z, float scale) {
        if (receiver.isEmpty()) return;
        if (receiver.is(Pyrion.VIAL.get()) || receiver.getItem() instanceof SampleVial) {
            pose.pushPose();
            pose.translate(x, y, z);
            pose.scale(scale, scale, scale);
            bottle(receiver, pose, buffers, light, overlay);
            pose.popPose();
        } else {
            renderItem(pot, receiver, pose, buffers, light, overlay, x, y + 2.6 * scale, z, 5.3f * scale);
        }
    }

    static void surface(PoseStack pose, MultiBufferSource buffers, int light, int overlay,
                                ResourceLocation liquid, float height) {
        var atlas = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS);
        var sprite = atlas.apply(liquid);
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        var transform = pose.last();
        for (var corner : LIQUID_SURFACE) {
            float x = corner[0], z = corner[1];
            out.addVertex(transform.pose(), x * 5.78f, height, z * 5.78f)
                    .setColor(-1).setUv(sprite.getU(.5f + .49f * x), sprite.getV(.5f + .49f * z))
                    .setOverlay(overlay).setLight(light).setNormal(transform, 0, 1, 0);
        }
    }

    static void stir(PoseStack pose, MultiBufferSource buffers, int light, int overlay, float time) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(time * 1080));
        var stirrer = parts(pose, buffers, light, overlay);
        stirrer.box(BRASS, -.35f, 7.25f, -.35f, .35f, 14.77f, .35f);
        stirrer.box(IRON, -.58f, 12.62f, -.58f, .58f, 13.41f, .58f);
        stirrer.box(CORK, -3.12f, 8.25f, -.34f, 3.12f, 9.18f, .34f);
        for (int side = -1; side <= 1; side += 2) {
            float tip = side * 2.72f;
            stirrer.box(BRASS, tip - .38f, 9.18f, -.36f, tip + .38f, 11.94f, .36f);
        }
        pose.popPose();
    }

    static void drive(PoseStack pose, MultiBufferSource buffers, int light, int overlay, float time) {
        pose.pushPose();
        pose.translate(8, 19.7, 16);
        pose.mulPose(Axis.ZP.rotationDegrees(-time * 720));
        var wheel = parts(pose, buffers, light, overlay);
        wheel.box(IRON, -1.21f, -1.21f, -1.1f, 1.21f, 1.21f, 1.3f);
        wheel.box(BRASS, -.79f, -.79f, -1.42f, .79f, .79f, -1.1f);
        for (int spoke = 0; spoke < 3; spoke++) {
            wheel.box(CORK, -.52f, .82f, -.5f, .52f, 3.69f, .5f);
            pose.mulPose(Axis.ZP.rotationDegrees(120));
        }
        pose.popPose();
    }
    private static void renderItem(Apothecary.Contents pot, ItemStack stack, PoseStack pose, MultiBufferSource buffers,
                                   int light, int overlay, double x, double y, double z, float size) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(size, size, size);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE, light, overlay,
                pose, buffers, pot.getLevel(), 0);
        pose.popPose();
    }

    private static void hints(FxCanvas fx, ItemStack sample, float clock, float surface) {
        var recipes = Alchemy.recipes();
        var reflection = recipes.extract(sample, Alchemy.Tool.PRISM);
        if (reflection != null) {
            double x = 1.8 * Math.sin(clock * 2);
            fx.light(PyrionEffects.GLOW, x, surface + .25, 2.4, 3, reflection.tint, .72f);
            fx.ribbon(PyrionEffects.INK, u -> new Vec3(x + 3 * u - 1.5, surface + .25, 2.4), 0, 1, .16f, reflection.tint, .78f);
        }
        var root = recipes.extract(sample, Alchemy.Tool.ROOT);
        if (root != null) {
            for (int side = -1; side <= 1; side += 2) {
                int direction = side;
                fx.ribbon(PyrionEffects.INK, u -> new Vec3(direction * (3.5 - 2 * u),
                        surface + .56 + .48 * Math.sin(4 * u + clock), 1.8 - 4 * u), 0, 1, .23f, root.tint, .8f);
            }
        }
        var steam = recipes.extract(sample, Alchemy.Tool.STILL);
        if (steam != null) {
            fx.ribbon(PyrionEffects.INK, u -> new Vec3(2.1 + .65 * Math.cos(clock + 7 * u),
                    surface + .14 + 3.8 * u, 1.3 + .65 * Math.sin(clock + 7 * u)), 0, 1, .25f, steam.tint, .62f);
        }
    }

    private static void pour(FxCanvas fx, float time, int tint, boolean mounted, float surface) {
        fx.light(PyrionEffects.GLOW, 0, surface + .45, 0, 7, tint, .52f);
        double angle = 6 * Math.PI * time;
        float pour = Mth.clamp((time - .70f) / .3f, 0, 1);
        if (pour < 1) fx.ribbon(PyrionEffects.INK, u -> new Vec3(3.3 * Math.cos(angle + 5 * u),
                surface + .2 + u * 2, 3.3 * Math.sin(angle + 5 * u)), 0, 1, .42f, tint, .9f * (1 - pour));
        if (pour > 0 && pour < 1) {
            double start = mounted ? -SOCKET : -2.4;
            double height = mounted ? RIM + 2.85 : surface + .55;
            fx.ribbon(PyrionEffects.INK, u -> new Vec3(Mth.lerp(u, start, SOCKET),
                    Mth.lerp(u, height, RIM + 3.38) + 7 * u * (1 - u), -1.6 * Math.sin(u * Math.PI)),
                    Math.max(0, pour * 2 - 1), Math.min(1, pour * 2), .42f, tint, .88f);
        }
    }
}

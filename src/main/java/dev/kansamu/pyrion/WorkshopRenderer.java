package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/** Moving parts in the same north-facing, 16 units/block coordinate system as the shell. */
final class WorkshopRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
    private static final ResourceLocation STEEL = material("steel_edge");
    private static final ResourceLocation DARK = material("indigo");
    private static final ResourceLocation COPPER = material("copper");
    private static final ResourceLocation GOLD = material("stud");
    private static final ResourceLocation GARNET = material("pyrion");
    private static final ResourceLocation IVORY = material("ivory_slip");

    private static ResourceLocation material(String name) {
        return Pyrion.id("block/forge/" + name);
    }

    @Override public AABB getRenderBoundingBox(T entity) {
        return new AABB(entity.getBlockPos()).inflate(1, 2, 1);
    }

    @Override public void render(T entity, float partialTick, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        var state = entity.getBlockState();
        boolean active = state.getValue(KilnBlock.LIT);
        Direction front = state.getValue(KilnBlock.FACING);
        boolean forge = entity instanceof SteelFurnace;
        if (forge) {
            if (state.getValue(SteelFurnaceBlock.CELL) != SteelFurnaceBlock.CORE) return;
        } else {
            if (!active || !state.getValue(KilnBlock.WIDE)) return;
            front = front.getOpposite();
        }
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - front.toYRot()));
        pose.scale(1f / 16, 1f / 16, 1f / 16);
        pose.translate(forge ? -24 : -8, 0, -8);
        var parts = new Parts(pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), light, overlay);
        if (entity instanceof SteelFurnace furnace) {
            parts.infuse(active, active ? furnace.animationPhase(partialTick) : 0);
        } else if (entity instanceof Kiln kiln) {
            var above = kiln.getBlockPos().relative(KilnBlock.partnerDirection(state)).above();
            boolean covered = !kiln.getLevel().getBlockState(above).isAir();
            parts.melt(kiln.animationPhase(partialTick), covered);
        }
        pose.popPose();
    }

    private record Parts(PoseStack.Pose transform, VertexConsumer out, int light, int overlay) {
        private static float smooth(float t) {
            float u = Math.clamp(t, 0f, 1f);
            return u * u * (3 - 2 * u);
        }

        void infuse(boolean active, float phase) {
            float stroke = -3f + 3.5f * smooth((phase - .08f) / .23f) * smooth((.97f - phase) / .22f);
            box(STEEL, 21, 27-stroke, 13, 27, 31, 19);
            box(DARK, 19, 24-stroke, 11, 29, 27-stroke, 21);
            box(COPPER, 18, 23-stroke, 10, 30, 24-stroke, 22);
            box(active ? GARNET : DARK, 20, 21-stroke, 12, 28, 23-stroke, 20);
            box(GOLD, 22, 19-stroke, 14, 26, 21-stroke, 18);
            if (!active) return;
            float slide = 3 * (1 - smooth(phase / .13f)) - 3 * smooth((phase - .87f) / .13f);
            box(phase < .72f ? STEEL : DARK, 19, 14.5f, 13+slide, 29, 16, 19+slide);
            box(phase < .72f ? IVORY : GARNET, 20, 16, 14+slide, 28, 16.5f, 18+slide);
            if (phase > .23f && phase < .81f) {
                float radius = .65f + .25f * (float)Math.sin(phase * 44);
                box(PyrionClient.FLOWING_TEXTURE, 24-radius, 16.5f, 16-radius, 24+radius, 19-stroke, 16+radius);
                float spread = 4 * smooth((phase - .23f) / .49f);
                if (spread > .01f) box(GARNET, 24-spread, 15, 12.875f, 24+spread, 15.75f, 13);
            }
        }

        void melt(float phase, boolean covered) {
            float radius = 1.75f * (1 - smooth(phase / .85f));
            if (radius > .05f) {
                float height = covered ? radius * .19f : radius;
                box(GARNET, 23.5f-radius, 15.5f, 8-radius, 23.5f+radius, 15.5f+height, 8+radius);
                box(IVORY, 23.5f-radius/2, 15.5f+height, 8-radius/2, 23.5f+radius/2, 15.5f+height*1.42f, 8+radius/2);
            }
            if (phase > .22f) {
                float amount = smooth((phase - .22f) / .7f);
                float surface = 11.25f + amount * .65f;
                for (int step = 0; step < 3; step++) {
                    float floor = 13.25f + step * .4f;
                    float x = 10 + step * 2.5f;
                    box(PyrionClient.FLOWING_TEXTURE, x, floor, 7, step == 2 ? 17 : x + 2.5f, floor + .24f, 9);
                }
                float drop = (phase - .22f) * 8 % 1;
                float y = 13.25f - (13.25f - surface) * drop * drop;
                box(PyrionClient.FLOWING_TEXTURE, 9.25f, y, 7.5f, 10, y + .55f, 8.5f);
                box(PyrionClient.STILL_TEXTURE, 4, 11.25f, 4, 12, surface, 12);
            }
        }

        void box(ResourceLocation texture, float x, float y, float z, float X, float Y, float Z) {
            var sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(texture);
            int brightness = texture == GARNET || texture == PyrionClient.FLOWING_TEXTURE || texture == PyrionClient.STILL_TEXTURE
                    ? LightTexture.pack(Math.max(7, LightTexture.block(light)), LightTexture.sky(light)) : light;
            face(sprite, brightness, Direction.NORTH, X,Y,z, x,Y,z, x,y,z, X,y,z);
            face(sprite, brightness, Direction.SOUTH, x,Y,Z, X,Y,Z, X,y,Z, x,y,Z);
            face(sprite, brightness, Direction.WEST, x,Y,z, x,Y,Z, x,y,Z, x,y,z);
            face(sprite, brightness, Direction.EAST, X,Y,Z, X,Y,z, X,y,z, X,y,Z);
            face(sprite, brightness, Direction.UP, x,Y,z, X,Y,z, X,Y,Z, x,Y,Z);
            face(sprite, brightness, Direction.DOWN, x,y,Z, X,y,Z, X,y,z, x,y,z);
        }

        private void face(TextureAtlasSprite sprite, int brightness, Direction normal,
                          float x, float y, float z, float X, float Y, float Z,
                          float a, float b, float c, float A, float B, float C) {
            float u = (Math.abs(X-x) + Math.abs(Z-z)) / 16;
            float v = (Math.abs(b-Y) + Math.abs(c-Z)) / 16;
            vertex(sprite, brightness, normal, x,y,z, 0,0);
            vertex(sprite, brightness, normal, A,B,C, 0,v);
            vertex(sprite, brightness, normal, a,b,c, u,v);
            vertex(sprite, brightness, normal, X,Y,Z, u,0);
        }

        private void vertex(TextureAtlasSprite sprite, int brightness, Direction normal,
                            float x, float y, float z, float u, float v) {
            out.addVertex(transform.pose(), x, y, z).setColor(-1).setUv(sprite.getU(u), sprite.getV(v))
                    .setOverlay(overlay).setLight(brightness)
                    .setNormal(transform, normal.getStepX(), normal.getStepY(), normal.getStepZ());
        }
    }
}

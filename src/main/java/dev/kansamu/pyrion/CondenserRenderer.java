package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** Model coordinates in sixteenths, centred between the four feet. */
final class CondenserRenderer {
    private static final int WOOD = 0x936342, END = 0x533a30, GOLD = 0xd0a569, BRONZE = 0x886043;
    private static final int MOSS = 0x76875e, SHADE = 0x42533f, LIME = 0xa3ae7d, CREAM = 0xefdbaf;
    private static final ResourceLocation GRAIN = Pyrion.id("block/forge/still_grain");
    private static final float IMPACT = 23;
    private static final int[] FEET = {1,2,2,4,4,3,3,1};
    private static final org.joml.Quaternionf SIDE_TURN = Axis.YP.rotationDegrees(-90);
    private static final int[] RUBY = {0xd41a3a,0x95122f,0xfd4252,0xa31839,0xdd2141,0xff5152,0x9d163e,0xff3048};
    private static final float[] X = {-0.414214f, .414214f, 1, 1, .414214f, -.414214f, -1, -1};
    private static final float[] Z = {-1, -1, -.414214f, .414214f, 1, 1, .414214f, -.414214f};
    private final PoseStack pose;
    private final MultiBufferSource buffers;
    private final float u0, u1, v0, v1;
    private final int light, overlay;
    private VertexConsumer out;
    private int brightness;

    static final class ItemView implements IClientItemExtensions {
        private BlockEntityWithoutLevelRenderer renderer;
        @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            var mc = Minecraft.getInstance();
            if (renderer == null) renderer = new BlockEntityWithoutLevelRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()) {
                @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                        MultiBufferSource buffers, int light, int overlay) {
                    pose.pushPose();
                    pose.translate(.5, 0, .5);
                    pose.scale(1f/46, 1f/46, 1f/46);
                    mechanism(pose, 0, new MachineAnimation.Direct(buffers, light, overlay));
                    new CondenserRenderer(pose, buffers, light, overlay).contents(0, -1, 0, 0);
                    pose.popPose();
                }
            };
            return renderer;
        }
    }

    static void render(SailRotor unit, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var state = unit.getBlockState();
        var front = state.getValue(SailHub.FRONT);
        boolean compact = state.getValue(CondenserBlock.CELL) == 0;
        pose.pushPose();
        mount(pose, front, compact);
        var model = new CondenserRenderer(pose, buffers, light, overlay);
        if (!compact) model.fittings(unit, front);
        float age = unit.dropTicks > 0 ? SailRotor.DROP_TIME - unit.dropTicks + partial : -1;
        if (!RenderBackend.active(unit.getLevel())) {
            mechanism(pose, filterAngle(unit, partial), new MachineAnimation.Direct(buffers, light, overlay));
        }
        float mist = 0;
        if ((unit.filterSpeed > .02f || age >= 0) && !RenderPolicy.skipDecorativePass()) {
            var camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            mist = WorkshopRenderer.previewTime(unit) >= 0 ? 1 : SailFlow.visibility(
                    SableBridge.worldPoint(unit.getLevel(), unit.getBlockPos().getCenter()).distanceToSqr(camera));
        }
        model.contents(unit.filterSpeed, age, mist, front.getAxis().isHorizontal() ? 180 - front.toYRot() : 0);
        pose.popPose();
    }

    private static final MachineAnimation.Part HOUSING = (pose, out, light, overlay) -> {
        var model = new CondenserRenderer(pose, type -> out, light, overlay);
        model.housing();
    };
    private static final MachineAnimation.Part FILTER = (pose, out, light, overlay) -> {
        var model = new CondenserRenderer(pose, type -> out, light, overlay);
        model.brightness = LightTexture.pack(Math.max(8, LightTexture.block(light)), LightTexture.sky(light));
        model.filter();
    };

    private static float filterAngle(SailRotor unit, float partial) {
        return unit.filterAngle + partial * unit.filterSpeed * 2.4f;
    }

    private static void mount(PoseStack pose, Direction front, boolean compact) {
        pose.translate(.5, 0, .5);
        if (front.getAxis().isHorizontal()) pose.mulPose(Axis.YP.rotationDegrees(180 - front.toYRot()));
        if (compact) pose.scale(1f/32, 1f/24, 1f/32);
        else {
            pose.translate(.5, 0, .5);
            pose.scale(1f/16, 1f/16, 1f/16);
        }
    }

    static void animate(SailRotor unit, float partial, PoseStack pose, MachineAnimation.Output output) {
        var state = unit.getBlockState();
        pose.pushPose();
        mount(pose, state.getValue(SailHub.FRONT), state.getValue(CondenserBlock.CELL) == 0);
        mechanism(pose, filterAngle(unit, partial), output);
        pose.popPose();
    }

    private CondenserRenderer(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        this.pose = pose;
        this.buffers = buffers;
        this.light = brightness = light;
        this.overlay = overlay;
        // Only the four sprite corners are used. Keep them local to this draw across atlas reloads.
        var texture = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(GRAIN);
        u0 = texture.getU(0);
        u1 = texture.getU(1);
        v0 = texture.getV(0);
        v1 = texture.getV(1);
        out = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
    }

    private void fittings(SailRotor unit, Direction front) {
        var level = unit.getLevel();
        for (int side = 0; side < 4; side++) {
            for (int column = 0; column < 2; column++) {
                int index = FEET[side*2+column];
                var foot = CondenserBlock.location(unit.getBlockPos(), front, index);
                var outside = foot.relative(front);
                float x = column == 0 ? -8 : 8;
                boolean low = level.getBlockState(outside.above()).is(Pyrion.MIST.get());
                boolean high = level.getBlockState(outside.above(2)).is(Pyrion.MIST.get());
                boolean top = side % 2 == 0 && level.getBlockState(foot.above(3)).is(Pyrion.MIST.get());
                if (low || high || top) {
                    if (low) socket(x,24);
                    if (high) socket(x,40);
                    float bottom = low ? 22.5f : 37;
                    float end = top ? 48 : high ? 41.5f : 40;
                    box(0x9b6346,x-1.45f,bottom,-9.45f,x+1.45f,end,-6.55f);
                    if (low) box(BRONZE,x-1.65f,27,-9.65f,x+1.65f,28.5f,-6.35f);
                    box(GOLD,x-1.65f,37.5f,-9.65f,x+1.65f,39,-6.35f);
                    box(BRONZE,x-1.25f,37.2f,-7, x+1.25f,39.65f,0);
                }
                var outlet = level.getBlockState(outside);
                if (outlet.is(Pyrion.PIPE.get()) || outlet.is(Pyrion.TANK.get())) {
                    box(BRONZE,x-2,6,-16,x+2,10,-4);
                    box(GOLD,x-2.5f,5.5f,-15,x+2.5f,10.5f,-13);
                }
            }
            pose.mulPose(SIDE_TURN);
            front = front.getClockWise();
        }
    }

    private void socket(float x, float y) {
        box(END,x-2,y-2,-16,x+2,y+2,-7.85f);
        box(BRONZE,x-2.5f,y-2.5f,-15,x+2.5f,y+2.5f,-13);
        box(GOLD,x-2.1f,y-2.1f,-12,x+2.1f,y+2.1f,-11.25f);
    }

    private static void mechanism(PoseStack pose, float angle, MachineAnimation.Output output) {
        pose.pushPose();
        output.part(HOUSING, pose);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        output.part(FILTER, pose);
        pose.popPose();
    }

    private void housing() {
        frame();
        jar();
        lid();
    }

    private void contents(float speed, float age, float visibility, float yaw) {
        float swelling = age >= 0 && age < 15 ? (float)Math.cbrt(age / 15) : 0;
        float impact = age >= IMPACT ? WorkshopGlow.decay(age - IMPACT, SailRotor.DROP_TIME - IMPACT) : 0;
        brightness = WorkshopGlow.light(light, 6 + speed * 4 + 2 * swelling);
        for (int i=0; i<8; i++) {
            int j = (i+1)%8;
            quad(RUBY[i],0,26,0,X[i]*3.6f,30,Z[i]*3.6f,X[j]*3.6f,30,Z[j]*3.6f,0,26,0);
        }
        band(0xffaa85,30,3.6f,30.3f,3.5f);
        band(0xd7374c,30.3f,3.5f,32,2.4f);
        band(0xa61f39, 32,2.4f,33,1.6f);
        brightness = WorkshopGlow.light(light, 5 + 3 * speed + 5 * impact);
        band(0xba2431, 16.15f,5.7f,16.15f,0);
        float dropY = age >= 0 && age < IMPACT ? droplet(age) : 0;
        if (age >= IMPACT) ripple(age);
        if (visibility > 0 && (speed > .02f || age >= 0)) {
            var mist = new SailFlow.Mist(pose, buffers, yaw, 0);
            mist.spark(0, 26, 0, .65f, speed * visibility * (.45f + .3f * swelling));
            if (dropY > 0) {
                mist.spark(0, dropY, 0, .92f, visibility * Math.min(.67f, age / 18));
            }
            if (age > IMPACT) {
                PyrionEffects.workshop(PyrionEffects.DROP, (age - IMPACT) / (SailRotor.DROP_TIME - IMPACT),
                        pose, buffers, yaw, visibility);
            }
        }
        brightness = light;
        out = buffers.getBuffer(Sheets.translucentCullBlockSheet());
        band(0x38e3f3ff,19,2,28,7);
        band(0x3de3f3ff,28,7,33,7);
        band(0x69ffefce,17.5f,2,19,2);
        band(0x87fff6da,27.7f,7.04f,28.1f,7.04f);
        for (int i=0;i<8;i++) {
            int j = (i+1)%8;
            float x = X[i]*.88f + X[j]*.12f;
            float z = Z[i]*.88f + Z[j]*.12f;
            quad(0x62fff7d9,X[i]*2.03f,19,Z[i]*2.03f,X[i]*7.04f,28,Z[i]*7.04f,
                    x*7.04f,28,z*7.04f,x*2.03f,19,z*2.03f);
            strip(0x94fff6d5,i,0,.12f,28,32.6f,7.04f);
        }
    }

    private void frame() {
        box(END,-10,1,-9,10,3,9);
        box(WOOD,-10,3,-9.4f,10,5,9.4f);
        box(BRONZE,-3,0,-11,3,5.25f,-9);
        box(GOLD,-2.5f,.5f,-11.3f,2.5f,4.75f,-11);
        box(0x411e22,-1.65f,1.2f,-11.5f,1.65f,4,-11.3f);
        box(0xbe2639,-1.6f,1.25f,-11.6f,1.6f,2,-11.5f);
        for (int side = 0; side < 2; side++) {
            box(WOOD,10,.1f,-11,15,6,11);
            for (int z = -10; z <= 10; z += 20) {
                box(BRONZE,9.8f,0,z-1.6f,15.2f,3,z+1.6f);
                box(GOLD,10.15f,.5f,z-1.75f,14.85f,2.65f,z+1.75f);
                box(END,10.2f,6,z-1,14.8f,8,z+1);
            }
            box(WOOD,11,6,-4,14.95f,13,4);
            strut(13,12,9,24);
            strut(9,24,13,35);
            box(END,7,23,-2.65f,11,25,2.65f);
            box(WOOD,11,34,-3,15,41,3);
            box(0xbd905b,11,41,-3,15,41.6f,3);
            box(BRONZE,8,35,-1.7f,15.45f,38.5f,1.7f);
            box(GOLD,15.45f,35.55f,-1.2f,15.9f,38,1.2f);
            pose.mulPose(Axis.YP.rotationDegrees(180));
        }
    }

    private void strut(float x, float y, float endX, float endY) {
        pose.pushPose();
        pose.translate(x,y,0);
        pose.mulPose(Axis.ZP.rotation((float)Math.atan2(x-endX,endY-y)));
        float length = (float)Math.hypot(endX-x,endY-y);
        box(WOOD,-1.85f,0,-2.5f,1.85f,length,2.5f);
        box(0xb48755,-1.7f,.7f,-2.55f,-1.1f,length-.7f,2.55f);
        pose.popPose();
    }

    private void jar() {
        band(SHADE,5,7,6,8);
        band(MOSS,6,8,8,9.6f);
        band(0x596e51,8,9.6f,12,9.6f);
        // One woven chevron per facet, inlaid into the glaze.
        for (int i=0;i<8;i++) {
            for (int j=0;j<8;j++) {
                float low = 8.25f + .65f*Math.min(j,7-j);
                strip(CREAM,i,j/8f,(j+1)/8f,low,low+1.35f,9.64f);
            }
        }
        band(MOSS,12,9.6f,14.7f,6.9f);
        band(SHADE,14.7f,6.9f,15.5f,6.9f);
        band(LIME,15.5f,6.9f,15.9f,7.4f);
        band(MOSS,15.9f,7.4f,17,7.4f);
        band(LIME,17,7.4f,17,5.7f);
        band(SHADE,17,5.7f,16,5.7f);
    }

    private void lid() {
        band(SHADE,37,0,37,9.7f);
        band(MOSS,37,9.7f,39.3f,9.7f);
        band(LIME,39.3f,9.7f,39.8f,9.3f);
        band(MOSS,39.8f,9.3f,41.2f,7.32f);
        band(BRONZE,41.2f,7.32f,41.2f,7.6f);
        band(GOLD,41.2f,7.6f,41.62f,7.02f);
        band(BRONZE,41.62f,7.02f,41.62f,6.72f);
        band(MOSS,41.62f,6.72f,42.7f,5.2f);
        band(SHADE,42.7f,5.2f,43.5f,5.2f);
        band(LIME,43.5f,5.2f,43.5f,3.2f);
        band(MOSS,43.5f,3.2f,45.6f,3.2f);
        band(LIME,45.6f,3.2f,46,2.9f);
        band(MOSS,46,2.9f,46,0);
    }

    private void filter() {
        band(BRONZE,32.5f,7,32.5f,0);
        band(GOLD,32.5f,7,32.5f,9.5f);
        band(GOLD,32.5f,9.5f,33.2f,9.5f);
        band(0xbb8953,33.2f,9.5f,36.3f,9.5f);
        band(GOLD,36.3f,9.5f,37,9.5f);
        for (int i=0;i<8;i++) {
            if ((i & 3) == 0) {
                strip(0x693b34,i,.38f,.62f,33.2f,36.3f,9.52f);
                strip(CREAM,i,.44f,.56f,33.6f,35.95f,9.54f);
            }
            for (float center = .25f; center <= .75f; center += .5f) {
                strip(0x3e2216,i,center-.15f,center+.15f,34.25f,35.25f,9.54f);
                strip(0x3e2216,i,center-.06f,center+.06f,33.65f,35.85f,9.55f);
            }
        }
    }

    private float droplet(float age) {
        // Constant incoming volume. Surface tension pulls the neck back after release.
        float growth = (float)Math.cbrt(Math.min(1, age/15));
        brightness = WorkshopGlow.light(light, 9 + growth * 5);
        float fall = Math.max(0,(age-15)/(IMPACT-15));
        float stretch = 1 + .34f * growth * (1 - fall) * (1 - fall);
        float radius = 1.05f * growth / (float)Math.sqrt(stretch);
        float height = 1.05f * growth * stretch;
        float releaseY = 26 - 1.05f * 1.34f * 1.23f;
        float y = age < 15 ? 26 - height * 1.23f : releaseY - (releaseY - 17.2f) * fall * fall;
        band(0xffe8c0,y-height,0,y-height*.55f,radius*.84f);
        band(0xffb35c,y-height*.55f,radius*.84f,y,radius);
        band(0xff8650,y,radius,y+height*.58f,radius*.73f);
        band(0xc04151,y+height*.58f,radius*.73f,y+height*1.23f,0);
        return y;
    }

    private void ripple(float age) {
        brightness = WorkshopGlow.light(light, 8 + 6 * WorkshopGlow.decay(age - IMPACT, SailRotor.DROP_TIME - IMPACT));
        float t = (age-IMPACT)/(SailRotor.DROP_TIME-IMPACT);
        float r = 1 + 4.3f*t*(2-t);
        float amplitude = (1-t)*(1-t);
        band(0xffb147,16.19f,r,16.19f+amplitude*.48f,r-.55f);
        band(0xf45134,16.19f,r-.55f,16.19f,r-1);
        if (t > 0 && t < .58f) {
            float rebound = (float)Math.sin(Math.PI*t/.58f);
            band(0xff8650,16.21f,.8f*rebound,16.21f+rebound*1.32f,.25f*rebound);
            band(0xffe8c0,16.21f+rebound*1.32f,.25f*rebound,16.21f+rebound*1.5f,0);
        }
    }

    private void strip(int color, int i, float u, float v, float bottom, float top, float radius) {
        int j = (i+1)%8;
        float dx = X[j]-X[i], dz = Z[j]-Z[i];
        float x = (X[i]+dx*u)*radius, z = (Z[i]+dz*u)*radius;
        float right = (X[i]+dx*v)*radius, back = (Z[i]+dz*v)*radius;
        quad(color,x,bottom,z,x,top,z,right,top,back,right,bottom,back);
    }

    private void band(int color, float y, float r, float top, float radius) {
        for (int i=0;i<8;i++) {
            int j = (i+1)%8;
            quad(color,X[i]*r,y,Z[i]*r,X[i]*radius,top,Z[i]*radius,
                    X[j]*radius,top,Z[j]*radius,X[j]*r,y,Z[j]*r);
        }
    }

    private void box(int color, float x, float y, float z, float a, float b, float c) {
        quad(color,x,y,z,x,b,z,a,b,z,a,y,z);
        quad(color,a,y,c,a,b,c,x,b,c,x,y,c);
        quad(color,a,y,z,a,b,z,a,b,c,a,y,c);
        quad(color,x,y,c,x,b,c,x,b,z,x,y,z);
        quad(color,x,b,z,x,b,c,a,b,c,a,b,z);
        quad(color,x,y,c,x,y,z,a,y,z,a,y,c);
    }

    private void quad(int color, float x,float y,float z, float a,float b,float c,
                      float d,float e,float f, float g,float h,float k) {
        float nx = (b-y)*(f-z)-(c-z)*(e-y);
        float ny = (c-z)*(d-x)-(a-x)*(f-z);
        float nz = (a-x)*(e-y)-(b-y)*(d-x);
        float length = (float)Math.sqrt(nx*nx+ny*ny+nz*nz);
        if (length == 0) {
            // A tapered end can collapse one triangle to a point.
            nx = (e-y)*(k-z)-(f-z)*(h-y);
            ny = (f-z)*(g-x)-(d-x)*(k-z);
            nz = (d-x)*(h-y)-(e-y)*(g-x);
            length = (float)Math.sqrt(nx*nx+ny*ny+nz*nz);
            if (length == 0) return;
        }
        nx /= length;
        ny /= length;
        nz /= length;
        float shade = .94f + ny*.13f - nx*.14f - nz*.06f;
        int alpha = color >>> 24;
        int tint = (alpha == 0 ? 255 : alpha) << 24 | Math.min(255,(int)((color>>16&255)*shade)) << 16
                | Math.min(255,(int)((color>>8&255)*shade)) << 8 | Math.min(255,(int)((color&255)*shade));
        if (brightness != light) {
            nx = nz = 0;
            ny = 1;
        }
        var transform = pose.last();
        vertex(transform,x,y,z,u0,v1,tint,nx,ny,nz);
        vertex(transform,a,b,c,u0,v0,tint,nx,ny,nz);
        vertex(transform,d,e,f,u1,v0,tint,nx,ny,nz);
        vertex(transform,g,h,k,u1,v1,tint,nx,ny,nz);
    }

    private void vertex(PoseStack.Pose transform,float x,float y,float z,float u,float v,int tint,float nx,float ny,float nz) {
        out.addVertex(transform.pose(),x,y,z).setColor(tint).setUv(u,v)
                .setOverlay(overlay).setLight(brightness).setNormal(transform,nx,ny,nz);
    }
}

package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kansamu.boss.Curve;
import dev.kansamu.fx.minecraft.FxFieldShader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid=Pyrion.ID, value=Dist.CLIENT)
class ForgeGolemRenderer extends EntityRenderer<ForgeGolem> {
    private static final int HEAT = 0xff6847;
    private static final int GOLD = 0xffc551;
    // Keep translucent fire and spectral edges in the same joint space as the instanced meshes.
    private static final MachineAnimation.Output TRANSFORMS_ONLY=new MachineAnimation.Output() {
        @Override public void part(MachineAnimation.Part part, PoseStack pose) {}
        @Override public void block(BlockState state, PoseStack pose) {}
    };

    ForgeGolemRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 1.5f;
    }

    @SubscribeEvent
    public static void impactShake(ViewportEvent.ComputeCameraAngles event) {
        var client=Minecraft.getInstance();
        if (client.level==null || client.level.dimension()!=GroveTravel.WOODS) return;
        var eye=event.getCamera().getPosition();
        var pos=BlockPos.containing(eye);
        if (!CrownStone.inForge(pos)) return;
        float scale=client.options.screenEffectScale().get().floatValue();
        if (scale<=0) return;
        float partial=(float)event.getPartialTick();
        for (var boss:client.level.getEntitiesOfClass(ForgeGolem.class,new AABB(pos).inflate(13))) {
            if (!boss.isAlive()) continue;
            var move=boss.move();
            float distance=(float)boss.getPosition(partial).distanceTo(eye);
            float strength=scale*(1-Curve.ease(distance,2,12));
            for (var beat:move.combo.beats()) {
                if (!move.slam(beat)) continue;
                float t=boss.elapsed(partial)-beat.cue().impact();
                if (t<=0 || t>=7) continue;
                float pulse=strength*Curve.hold(t,0,.55f,.6f,7)*(float)Math.exp(-.31*t);
                if (move!=WardenMove.VAULT) pulse*=.68f;
                event.setPitch(event.getPitch()+1.32f*pulse*Mth.sin(2.63f*t));
                event.setRoll(event.getRoll()+.47f*pulse*Mth.sin(3.44f*t));
            }
        }
    }
    @Override public ResourceLocation getTextureLocation(ForgeGolem mob) { return TextureAtlas.LOCATION_BLOCKS; }
    @Override public boolean shouldRender(ForgeGolem mob, Frustum frustum, double x,double y,double z) {
        return super.shouldRender(mob,frustum,x,y,z) || frustum.isVisible(mob.getBoundingBox().inflate(42,7,42));
    }
    private final java.util.WeakHashMap<ForgeGolem,ForgePose.Cache> poses=new java.util.WeakHashMap<>();
    ForgePose.Cache cache(ForgeGolem mob) {
        return poses.computeIfAbsent(mob,ignored -> new ForgePose.Cache());
    }
    void renderBody(ForgeGolem mob,float partial,PoseStack pose,MultiBufferSource buffers) {
        if (RenderPolicy.current().shaderPack() && RenderConfig.GOLEM.get()==RenderConfig.GolemRender.AUTO) {
            cache(mob).render(mob,partial,pose,buffers);
            return;
        }
        ForgeRig.pose(mob,partial,pose,new MachineAnimation.Direct(buffers,0x00b00090,OverlayTexture.NO_OVERLAY),buffers);
    }
    @Override public void render(ForgeGolem mob,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        if (mob.isRemoved() || mob.isInvisible()) return;
        if (!mob.isAlive()) {
            ForgeRig.pose(mob,partial,pose,new MachineAnimation.Direct(buffers,0x00b00090,OverlayTexture.NO_OVERLAY));
            return;
        }
        if (!RenderBackend.golemActive(mob.level())) {
            renderBody(mob,partial,pose,buffers);
        } else if (mob.move()==WardenMove.FLASH || mob.move().boost(mob.elapsed(partial))>0
                || mob.elapsed(partial)<10 && (mob.outgoing()==WardenMove.FLASH || mob.outgoing().ignition()>=0)) {
            ForgeRig.pose(mob,partial,pose,TRANSFORMS_ONLY,buffers);
        }
        super.render(mob,yaw,partial,pose,buffers,light);
        var move = mob.move();
        if (move==WardenMove.IDLE) return;
        float age = mob.elapsed(partial);
        ForgeCourtEffects.draw(mob,partial,pose,buffers,light);
        ForgeGolemMarks.draw(mob,partial,pose,buffers);
        pose.pushPose();
        if (!move.transforming()) pose.mulPose(Axis.YP.rotation(mob.aim()));
        boolean die=move==WardenMove.VAULT && FxFieldShader.available() && RenderPolicy.useFieldShader();
        if (move==WardenMove.VAULT) {
            var cue=move.combo.beats().getFirst().cue();
            var area=(dev.kansamu.boss.Pattern.Arc)cue.shape();
            // Subtract the interpolated trajectory to keep the target on the floor during the leap.
            float travel=move.advance(cue.impact(),mob.stride())-move.advance(age,mob.stride());
            pose.pushPose();
            pose.translate(0,-move.airborne(age),travel);
            if (die) FxFieldShader.submit(ForgeFields.vault(age,PyrionEffects.FIELDS.stride()),pose,buffers);
            else if (ForgeStamp.available()) ForgeStamp.draw(pose,buffers,cue.window(),age,(float)area.outer());
            else new BossInk(pose,buffers.getBuffer(RenderType.debugQuads())).impact(cue.window(),age,area,area.outer(),GOLD);
            pose.popPose();
        }
        if (die) {
            pose.popPose();
            return;
        }
        var vertices=buffers.getBuffer(RenderType.debugQuads());
        var ink=new BossInk(pose,vertices);
        switch (move) {
            case EXPOSED, VALVE_BREAK -> ink.burst(age,2.2f,3.3f,.79f,21,GOLD);
            case UNSEAL, OVERDRIVE -> {
                ink.burst(age-8,2.5f,2.7f,.96f,16,GOLD);
                var origin=mob.getPosition(partial);
                var center=CrownStone.FLOOR_CENTER;
                for (var beat:move.combo.beats()) {
                    float after=age-beat.cue().impact();
                    float landing=after+ForgeSalvo.FUSE;
                    ink.burst(landing+ForgeSalvo.FLIGHT,3.12f,1.95f,1.37f,12,GOLD);
                    if (landing<0 || after>=11) continue;
                    for (var site:mob.wave(beat.cue().pulse())) {
                        pose.pushPose();
                        pose.translate(center.getX()+.5+site.x()-origin.x,center.getY()-origin.y,center.getZ()+.5+site.z()-origin.z);
                        var hit=new BossInk(pose,vertices);
                        hit.burst(landing,.06f,.84f,.47f,7,GOLD);
                        hit.eruption(after,site.x()*.83f+site.z());
                        hit.burst(after,.12f,ForgeSalvo.RADIUS,1.32f,12,HEAT);
                        pose.popPose();
                    }
                }
            }
            default -> { }
        }
        // Only show the projectile or debris released by an actual impact.
        for (var beat : move.combo.beats()) {
            float after = age-beat.cue().impact();
            if (after<0 || ForgeFields.marked(move,beat)
                    || beat.kind()==WardenMove.Edge.BARRAGE || beat.kind()==WardenMove.Edge.BOLT) continue;
            if (after<11 && !move.swings(beat) && beat.kind()!=WardenMove.Edge.THRUST) {
                pose.pushPose();
                pose.mulPose(Axis.YP.rotation((float)beat.angle()));
                var impact = new BossInk(pose,vertices);
                if (beat.kind()==WardenMove.Edge.CRATER) impact.burst(after,.14f,3.75f,1.41f,27,GOLD);
                else {
                    pose.translate(0,.12,1.72);
                    impact.burst(after,.09f,3.9f,1.12f,21,GOLD);
                }
                pose.popPose();
            }
        }
        pose.popPose();
        PyrionEffects.golem(move.exposed() ? WardenMove.EXPOSED : move, age, mob.getPosition(partial), pose, buffers);
    }
}

package dev.kansamu.pyrion;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.kansamu.fx.minecraft.RigVertices;
import dev.kansamu.fx.minecraft.RigidQuads;
import java.util.HashMap;
import java.util.IdentityHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Atlas batches for the forge golem. Renderer-owned meshes are valid until reload. */
class ForgeBatch implements MachineAnimation.Output {
    private static final int LIGHT = 0x00b00090;
    private static final IdentityHashMap<MachineAnimation.Part, RigidQuads> MESHES = new IdentityHashMap<>();
    private static final HashMap<ResourceLocation,Boolean> OPAQUE = new HashMap<>();
    private final MultiBufferSource buffers;
    private final Vector3f eye;
    private final RigidQuads.Writer writer = new RigidQuads.Writer();

    ForgeBatch(MultiBufferSource buffers) { this(buffers, viewOrigin()); }
    ForgeBatch(MultiBufferSource buffers,Vector3f eye) { this.buffers=buffers; this.eye=eye; }

    private static Vector3f viewOrigin() {
        if (RenderPolicy.shadowPass()) return null;
        var p=RenderSystem.getProjectionMatrix();
        if (p.m33()!=0 || p.m23()>=0 || p.m30()!=0 || p.m31()!=0) return null;
        return new Matrix4f(RenderSystem.getModelViewMatrix()).invertAffine().getTranslation(new Vector3f());
    }

    static void invalidate() { MESHES.clear(); OPAQUE.clear(); }

    private static boolean opaque(ResourceLocation texture) {
        var sprite=Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(texture);
        var pixels=sprite.contents().getOriginalImage();
        if (!pixels.format().hasAlpha()) return true;
        if (pixels.format()!=com.mojang.blaze3d.platform.NativeImage.Format.RGBA) return false;
        for (int y=0;y<pixels.getHeight();y++) for (int x=0;x<pixels.getWidth();x++)
            if ((pixels.getPixelRGBA(x,y)>>>24)!=255) return false;
        return true;
    }

    private static final class Capture extends RigVertices implements WorkshopRenderer.BoxSink {
        final RigVertices mesh = new RigVertices();
        boolean solid=true;
        @Override public void box(PoseStack.Pose pose,ResourceLocation texture,int light,int mask,
                                  float x,float y,float z,float X,float Y,float Z) {
            solid &= mask==-1 && x<X && y<Y && z<Z && OPAQUE.computeIfAbsent(texture,ForgeBatch::opaque);
            new WorkshopRenderer.Parts(pose,mesh,light,OverlayTexture.NO_OVERLAY).box(texture,x,y,z,X,Y,Z,mask);
        }
    }

    private static RigidQuads bake(MachineAnimation.Part part) {
        var c=new Capture();
        part.draw(new PoseStack(),c,LIGHT,OverlayTexture.NO_OVERLAY);
        if (c.vertexCount()!=0) {
            // A custom vertex emitter may interleave boxes and arbitrary geometry.
            var raw=new RigVertices();
            part.draw(new PoseStack(),raw,LIGHT,OverlayTexture.NO_OVERLAY);
            return new RigidQuads(raw,false);
        }
        return new RigidQuads(c.mesh,c.solid);
    }

    @Override public void part(MachineAnimation.Part part,PoseStack pose) {
        draw(part,pose.last());
    }

    void draw(MachineAnimation.Part part,PoseStack.Pose pose) {
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        write(part,pose,out);
    }

    int write(MachineAnimation.Part part,PoseStack.Pose pose,VertexConsumer out) {
        return writer.draw(MESHES.computeIfAbsent(part,ForgeBatch::bake),pose,out,eye);
    }

    @Override public void block(BlockState state,PoseStack pose) {
        new MachineAnimation.Direct(buffers,LIGHT,OverlayTexture.NO_OVERLAY).block(state,pose);
    }
}

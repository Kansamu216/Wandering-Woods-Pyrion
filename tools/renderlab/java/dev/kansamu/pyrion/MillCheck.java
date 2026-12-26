package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kansamu.fx.minecraft.RigVertices;
import java.util.HashMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;

/** Compare complete quads as a multiset. Layer splitting may reorder them. */
final class MillCheck implements MachineAnimation.HeatedOutput {
    private final HashMap<String,Integer> quads=new HashMap<>();
    private int ambient,vertices;

    static int verify() {
        var test=new MillCheck();
        var pose=new PoseStack();
        for(int stage=0;stage<=4;stage++) for(float age:new float[]{1,1.5f,3,5,7.99f,8,19})
            for(int floor:new int[]{0,9,15}) {
                test.ambient=LightTexture.pack(floor,12);
                var form=new ForgeWorkpiece.Profile(stage,age,stage);
                var source=new RigVertices();
                new ForgeWorkpiece(new WorkshopRenderer.Parts(pose.last(),source,test.ambient,OverlayTexture.NO_OVERLAY),form).press();
                test.add(source,-1,1);
                ForgeWorkpiece.instance(form,pose,test);
                if(!test.quads.isEmpty()) throw new IllegalStateException("Changed plate "+stage+" age="+age+" "+floor);
            }
        return test.vertices;
    }
    @Override public void heated(MachineAnimation.Part part,PoseStack pose,int minimum) {
        var stream=new RigVertices();
        part.draw(pose,stream,0,OverlayTexture.NO_OVERLAY);
        add(stream,WorkshopGlow.light(ambient,minimum),-1);
    }
    private void add(RigVertices stream,int light,int sign) {
        if(sign==1) vertices+=stream.vertexCount();
        for(int i=0;i<stream.vertexCount();i+=4) {
            var key=new StringBuilder();
            for(int k=i;k<i+4;k++) {
                key.append(stream.x(k)).append(',').append(stream.y(k)).append(',').append(stream.z(k)).append(',')
                        .append(stream.u(k)).append(',').append(stream.v(k)).append(',').append(stream.normalX(k))
                        .append(',').append(stream.normalY(k)).append(',').append(stream.normalZ(k)).append(',')
                        .append(light<0?stream.light(k):light).append('|');
            }
            String quad=key.toString();
            if(quads.merge(quad,sign,Integer::sum)==0) quads.remove(quad);
        }
    }
    @Override public void part(MachineAnimation.Part part,PoseStack pose) { throw new AssertionError(); }
    @Override public void block(BlockState state,PoseStack pose) { throw new AssertionError(); }
}

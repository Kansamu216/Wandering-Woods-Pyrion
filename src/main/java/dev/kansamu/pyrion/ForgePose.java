package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kansamu.fx.minecraft.PosePalette;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.state.BlockState;

/** Record in whichever pass arrives first. Never cache a view, consumer, entity or material. */
final class ForgePose implements MachineAnimation.Output {
    private record Plume(float age,float boost) {}
    private record Blade(float age,float broken) {}
    private final PosePalette<Object> entries;

    ForgePose(PosePalette<Object> entries) {
        this.entries=entries;
    }

    @Override public void part(MachineAnimation.Part part,PoseStack pose) {
        entries.add(part,pose.last());
    }
    @Override public void block(BlockState state,PoseStack pose) {
        entries.add(state,pose.last());
    }
    void plume(PoseStack p,float age,float boost) { entries.add(new Plume(age,boost),p.last()); }
    void blade(PoseStack p,float age,float broken) { entries.add(new Blade(age,broken),p.last()); }

    static final class Cache {
        final PosePalette<Object> entries=new PosePalette<>();
        private final PoseStack local=new PoseStack();
        private final ForgePose recorder=new ForgePose(entries);

        boolean render(ForgeGolem mob,float partial,PoseStack p,MultiBufferSource buffers) {
            // RenderPolicy creates a new object at RenderFrameEvent.Pre, even while paused.
            var frame=RenderPolicy.current();
            // Iris shadow model-view includes a sun rotation and grid snap. Solve in model space.
            boolean hit=entries.matches(frame,mob.tickCount,partial,local.last());
            if (!hit) {
                entries.begin(frame,mob.tickCount,partial,local.last());
                ForgeRig.pose(mob,partial,local,recorder);
                entries.finish();
            }
            var batch=new ForgeBatch(buffers);
            for (int i=0;i<entries.size();i++) {
                var key=entries.key(i);
                var bone=transform(p.last(),entries.pose(i));
                if (key instanceof MachineAnimation.Part part) batch.draw(part,bone);
                else if (key instanceof Plume jet) ForgeRig.plume(bone,buffers,jet.age,jet.boost);
                else {
                    p.pushPose();
                    try {
                        p.last().pose().set(bone.pose());
                        p.last().normal().set(bone.normal());
                        if (key instanceof Blade edge) ForgeRig.flashBlade(p,buffers,edge.age,edge.broken);
                        else batch.block((BlockState)key,p);
                    } finally { p.popPose(); }
                }
            }
            return hit;
        }

        static PoseStack.Pose transform(PoseStack.Pose root,PoseStack.Pose local) {
            var result=local.copy();
            root.pose().mul(local.pose(),result.pose());
            root.normal().mul(local.normal(),result.normal());
            return result;
        }
    }
}

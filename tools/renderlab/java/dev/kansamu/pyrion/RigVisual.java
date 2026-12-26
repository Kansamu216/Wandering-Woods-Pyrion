package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.backend.engine.BaseInstancer;
import dev.engine_room.flywheel.backend.util.AtomicBitSet;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.model.part.InstanceTree;
import dev.engine_room.flywheel.lib.model.part.ModelTree;
import dev.engine_room.flywheel.lib.visualization.SimpleEntityVisualizer;
import dev.kansamu.fx.minecraft.RigVertices;
import java.lang.reflect.Field;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

import static dev.kansamu.pyrion.ForgeRig.*;

/** Experimental visual installed only in the isolated rig scene. */
final class RigVisual extends BossVisual<ForgeGolem> implements ForgeRig.LegOutput {
    private static final Field DIRTY;
    static {
        try {
            DIRTY = BaseInstancer.class.getDeclaredField("changed");
            DIRTY.setAccessible(true);
        } catch (ReflectiveOperationException e) { throw new ExceptionInInitializerError(e); }
    }
    static void install() {
        SimpleEntityVisualizer.builder(WoodlandFauna.GOLEM.get()).factory(RigVisual::new)
                .neverSkipVanillaRender().apply();
    }

    private final Limb[] legs = new Limb[2];
    private final Map<BaseInstancer<?>, AtomicBitSet> groups = new IdentityHashMap<>();
    private final FullBatch candidate = new FullBatch(null);
    private boolean check;
    private int sequence;
    static volatile long frames, validated, vertices, dirty, spans, samples, legChecks;
    static volatile float vertexError, normalError, matrixError;
    static volatile String matrixPart = "";
    static volatile String matrixSample = "";
    static final float[] slotErrors = new float[6];

    private RigVisual(VisualizationContext ctx, ForgeGolem entity, float partial) {
        super(ctx, entity, partial, (mob, tick, stack, out) -> {
            if (RenderPolicy.current().instanceGolem()) ForgeRig.pose(mob, tick, stack, out);
        });
    }

    @Override public void beginFrame(DynamicVisual.Context frame) {
        if (!RigTrial.tree || !entity.isAlive() || entity.isInvisible()) release();
        check = RigTrial.probe && (sequence++ % 11 == 0);
        if (check) groups.clear();
        super.beginFrame(frame);
        frames++;
        if (check && !groups.isEmpty()) {
            for (var bits : groups.values()) {
                int last = -2;
                for (int i = bits.nextSetBit(0); i >= 0; i = bits.nextSetBit(i+1)) {
                    if (i != last+1) spans++;
                    dirty++;
                    last = i;
                }
            }
            samples++;
        }
    }

    @Override public void part(MachineAnimation.Part part, PoseStack p) {
        super.part(part,p);
        if (check) inspect(part,p);
    }

    private void inspect(MachineAnimation.Part part, PoseStack p) {
        var group = (BaseInstancer<?>) instancerProvider().instancer(InstanceTypes.TRANSFORMED, MachineVisual.mesh(part));
        try {
            groups.put(group, (AtomicBitSet) DIRTY.get(group));
        } catch (IllegalAccessException e) { throw new IllegalStateException(e); }
        if (!RigTrial.tree) return;
        var a = new RigVertices();
        var b = new RigVertices();
        part.draw(p, a, 0x00b00090, OverlayTexture.NO_OVERLAY);
        candidate.write(part,p.last(),b);
        if (a.vertexCount()!=b.vertexCount() || a.vertexCount()==0) throw new IllegalStateException("Vertex count");
        for (int i=0; i<a.vertexCount(); i++) {
            if (a.u(i)!=b.u(i) || a.v(i)!=b.v(i) || a.light(i)!=b.light(i) || a.overlay(i)!=b.overlay(i)
                    || a.r(i)!=b.r(i) || a.g(i)!=b.g(i) || a.b(i)!=b.b(i) || a.a(i)!=b.a(i))
                throw new IllegalStateException("Vertex attributes differ");
            vertexError=Math.max(vertexError,delta(a.x(i)-b.x(i),a.y(i)-b.y(i),a.z(i)-b.z(i)));
            normalError=Math.max(normalError,delta(a.normalX(i)-b.normalX(i),a.normalY(i)-b.normalY(i),a.normalZ(i)-b.normalZ(i)));
        }
        vertices+=a.vertexCount();
        validated++;
    }

    private static float delta(float x,float y,float z) {
        return Math.max(Math.abs(x),Math.max(Math.abs(y),Math.abs(z)));
    }

    @Override public void leg(PoseStack p, int side, ForgeJoints.Leg joint, float yaw, float pitch) {
        if (!RigTrial.tree) {
            ForgeRig.leg(p,this,side,joint,yaw,pitch);
            return;
        }
        int index = side<0 ? 0 : 1;
        if (legs[index]==null) legs[index] = new Limb(side);
        var limb=legs[index];
        limb.update(p.last().pose(),joint,yaw,pitch);
        if (check) {
            limb.cursor=0;
            ForgeRig.leg(p,limb,side,joint,yaw,pitch);
            if (limb.cursor!=6) throw new IllegalStateException("Missing leg part");
            legChecks++;
        }
    }

    private void release() {
        for (int i=0;i<2;i++) if (legs[i]!=null) {
            legs[i].hip.delete();
            legs[i]=null;
        }
    }
    @Override protected void _delete() { release(); super._delete(); }

    private static ModelTree node(MachineAnimation.Part part, Map<String,ModelTree> children) {
        return new ModelTree(part==null ? null : MachineVisual.mesh(part), PartPose.ZERO, children);
    }

    private final class Limb implements MachineAnimation.Output {
        final int side;
        final InstanceTree hip, knee, ankle, bank, twist, yawNode, pitchNode, upper, lower, foot;
        final InstanceTree[] meshes;
        int cursor;
        Limb(int side) {
            this.side=side;
            var upperPin = node(PIN,Map.of());
            var lowerPin = node(PIN,Map.of());
            var boot = node(BOOT,Map.of());
            var pitch = node(null,Map.of("a_pin",lowerPin,"b_boot",boot));
            var yaw = node(null,Map.of("pitch",pitch));
            var twistNode = node(null,Map.of("yaw",yaw));
            var bankNode = node(null,Map.of("twist",twistNode));
            var heel = node(ANKLE,Map.of("bank",bankNode));
            var shin = node(SHIN,Map.of("ankle",heel));
            var kneeNode = node(null,Map.of("a_pin",upperPin,"b_shin",shin));
            hip=InstanceTree.create(instancerProvider(),node(THIGH,Map.of("knee",kneeNode)));
            knee=hip.childOrThrow("knee");
            upper=knee.childOrThrow("a_pin");
            var shinNode=knee.childOrThrow("b_shin");
            ankle=shinNode.childOrThrow("ankle");
            bank=ankle.childOrThrow("bank");
            twist=bank.childOrThrow("twist");
            yawNode=twist.childOrThrow("yaw");
            pitchNode=yawNode.childOrThrow("pitch");
            lower=pitchNode.childOrThrow("a_pin");
            foot=pitchNode.childOrThrow("b_boot");
            knee.yPos(units(-ForgeJoints.THIGH));
            upper.xPos(units(side*5)); lower.xPos(units(side*4.3f));
            upper.scale(.94f,.94f,.94f); lower.scale(.62f,.62f,.62f);
            if (side<0) { upper.yRot((float)Math.PI); lower.yRot((float)Math.PI); }
            hip.traverse(i -> i.light(0x00b00090));
            meshes=new InstanceTree[]{hip,upper,shinNode,ankle,lower,foot};
        }

        // The parent already contains ForgeRig's 1/16 scale. Cancel InstanceTree's
        // internal division for local translations only. Meshes and angles stay unchanged.
        private static float units(float pixels) { return 16 * pixels; }

        void update(Matrix4f root, ForgeJoints.Leg j, float yaw, float pitch) {
            hip.pos(units(j.x()),units(j.y()),units(j.z()));
            hip.rotation(j.hip(),0,j.spread());
            knee.xRot(j.knee());
            ankle.yPos(units(-ForgeJoints.SHIN-j.extension()));
            bank.xRot(-j.hip()-j.knee());
            twist.zRot(-j.spread());
            yawNode.yRot(yaw);
            pitchNode.xRot(pitch);
            hip.updateInstances(root);
        }

        @Override public void part(MachineAnimation.Part part, PoseStack p) {
            int slot=cursor++;
            if (meshes[slot].instance()==null || !meshes[slot].visible() || meshes[slot].skipDraw())
                throw new IllegalStateException("Missing "+name(part));
            var a=meshes[slot].instance().pose;
            var b=p.last().pose();
            for (int i=0;i<4;i++) for (int j=0;j<4;j++) {
                float error=Math.abs(a.get(i,j)-b.get(i,j));
                if (!Float.isFinite(error)) throw new IllegalStateException("Non-finite "+name(part));
                slotErrors[slot] = Math.max(slotErrors[slot],error);
                if (error>matrixError) {
                    matrixError=error;
                    matrixPart=name(part)+" side="+side+" slot="+slot;
                    matrixSample="actual="+a.get(i,j)+" expected="+b.get(i,j)+" at="+i+","+j;
                }
            }
            inspect(part,p);
        }
        @Override public void block(BlockState state, PoseStack p) { throw new IllegalStateException("Unexpected block"); }
    }
    private static String name(MachineAnimation.Part part) {
        if (part==THIGH) return "THIGH";
        if (part==SHIN) return "SHIN";
        if (part==ANKLE) return "ANKLE";
        if (part==PIN) return "PIN";
        if (part==BOOT) return "BOOT";
        return part.toString();
    }
}

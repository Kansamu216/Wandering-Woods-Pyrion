package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.EnumMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** Separate articulated shell and luminous inlays, both following the wearer's actual armour pose. */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
final class DrivenArmorModels implements IClientItemExtensions {
    private final EnumMap<EquipmentSlot, Rig> models = new EnumMap<>(EquipmentSlot.class);

    @SubscribeEvent public static void drawLanding(RenderPlayerEvent.Post event) {
        var player = event.getEntity();
        var boots = player.getItemBySlot(EquipmentSlot.FEET);
        if (!(boots.getItem() instanceof PyrionArmor) || player.isInvisible() || !player.onGround()) return;
        float age = GearCharge.state(boots,player.level().getGameTime(),event.getPartialTick()).age();
        if (age >= 9) return;
        var ink = new BossInk(event.getPoseStack(),event.getMultiBufferSource().getBuffer(RenderType.debugQuads()));
        double decay = 1-age/9;
        double radius = .35+1.03*(1-decay*decay);
        ink.band(radius-.18,radius,Math.PI,.04,0xff9044,0,.68*decay);
        ink.burst(age,.06f,1.48f,.26f,9,0xffcd76);
    }

    @Override public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack,
            EquipmentSlot slot, HumanoidModel<?> original) {
        return models.computeIfAbsent(slot, Rig::new);
    }

    @Override public void setupModelAnimations(LivingEntity wearer, ItemStack stack, EquipmentSlot slot,
            Model model, float walk, float speed, float partial, float clock, float yaw, float pitch) {
        if (model instanceof Rig rig) {
            rig.animate(GearCharge.state(stack,wearer.level().getGameTime(),partial),walk,speed);
        }
    }

    // Each finish occupies 40 x 16 pixels, including the full wrap around the helmet.
    private enum Finish { IRON, STEEL, BLACK, SILVER, BRASS, EDGE, HIDE, BIND, INDIGO, MADDER, RUBY, FIRE, SCARF, ASH, WEAVE, VENT }

    private static final class Shape {
        private final CubeListBuilder boxes = CubeListBuilder.create();

        Shape box(Finish finish, float x, float y, float z, float w, float h, float d) {
            int index = finish.ordinal();
            boxes.texOffs((index%4)*40,(index/4)*16).addBox(x,y,z,w,h,d);
            return this;
        }

        Shape side(int sign, Finish finish, float x, float y, float z, float w, float h, float d) {
            return box(finish,sign>0 ? x : -x-w,y,z,w,h,d);
        }

        PartDefinition attach(PartDefinition parent, String name, float x, float y, float z, float roll) {
            return parent.addOrReplaceChild(name,boxes,PartPose.offsetAndRotation(x,y,z,0,0,roll));
        }
    }

    private static ModelPart mesh(EquipmentSlot slot, boolean lit) {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var head = new Shape().attach(root,"head",0,0,0,0);
        new Shape().attach(root,"hat",0,0,0,0);
        var body = new Shape().attach(root,"body",0,0,0,0);
        if (slot==EquipmentSlot.HEAD) hood(head,lit);
        if (slot==EquipmentSlot.CHEST) cuirass(body,lit);
        if (slot==EquipmentSlot.LEGS) belt(body,lit);
        for (int sign : new int[]{-1,1}) {
            String side = sign>0 ? "left_" : "right_";
            var arm = new Shape().attach(root,side+"arm",5*sign,2,0,0);
            var leg = new Shape().attach(root,side+"leg",1.9f*sign,12,0,0);
            if (slot==EquipmentSlot.CHEST) arm(arm,sign,lit);
            if (slot==EquipmentSlot.LEGS) thigh(leg,sign,lit);
            if (slot==EquipmentSlot.FEET) boot(leg,sign,lit);
        }
        return LayerDefinition.create(mesh,160,64).bakeRoot();
    }

    // The hood wraps around the second skin layer and leaves the player's eyes visible.
    private static void hood(PartDefinition head, boolean lit) {
        if (lit) {
            for (int s : new int[]{-1,1}) {
                new Shape().side(s,Finish.FIRE,4.98f,-3.54f,-1.94f,.12f,.48f,1.68f)
                        .attach(head,"valve"+s,0,0,0,0);
            }
            return;
        }
        var shell = new Shape().box(Finish.INDIGO,-4.66f,-8.82f,-4.83f,9.32f,1.32f,9.61f)
                .box(Finish.STEEL,-3.59f,-9.12f,-4.56f,7.18f,.3f,8.42f)
                .box(Finish.IRON,-4.68f,-7.5f,4.22f,9.36f,7.78f,.62f)
                .box(Finish.INDIGO,-4.59f,-8.06f,-5.22f,9.18f,1.34f,.54f)
                .box(Finish.BLACK,-4.19f,-6.72f,-5.07f,8.38f,.43f,.73f)
                .box(Finish.MADDER,-4.69f,-1.59f,-4.68f,9.38f,1.53f,9.38f)
                .box(Finish.SCARF,-3.13f,-1.94f,-4.83f,6.26f,.74f,.33f);
        for (int s : new int[]{-1,1}) {
            shell.side(s,Finish.INDIGO,4.21f,-7.5f,-4.86f,.49f,6.02f,9.08f)
                    .side(s,Finish.IRON,3.48f,-6.73f,-5.06f,1.19f,1.22f,1.03f)
                    .side(s,Finish.IRON,3.87f,-5.51f,-4.97f,.83f,3.92f,.74f)
                    .side(s,Finish.STEEL,4.7f,-7.23f,-3.08f,.28f,2.41f,6.86f)
                    .side(s,Finish.BLACK,4.7f,-4.13f,-2.43f,.31f,2.06f,2.75f);
            new Shape().side(s,Finish.BRASS,0,0,0,.27f,.53f,2.68f)
                    .attach(head,"flap"+s,4.99f*s,-3.98f,-2.38f,0);
        }
        shell.attach(head,"hood",0,0,0,0);
        new Shape().box(Finish.BRASS,-.87f,-.87f,-.36f,1.74f,1.74f,.38f)
                .box(Finish.EDGE,-.47f,-.47f,-.54f,.94f,.94f,.18f)
                .attach(head,"clasp",3.49f,-6.72f,-5.16f,.67f);
    }

    private static void cuirass(PartDefinition body, boolean lit) {
        if (!lit) {
            var vest = new Shape().box(Finish.BLACK,-4.23f,.13f,-2.33f,8.46f,9.42f,4.66f)
                    .box(Finish.IRON,-4.29f,1.32f,-2.61f,8.58f,7.92f,.38f)
                    .box(Finish.IRON,-3.63f,1.61f,2.29f,7.26f,6.55f,1.52f)
                    .box(Finish.HIDE,-.62f,1.66f,3.8f,1.24f,6.15f,.41f);
            for (int i=0;i<3;i++) {
                float width=8.48f-.52f*i;
                float z=-3.06f+.13f*i;
                vest.box(i==0 ? Finish.STEEL : Finish.IRON,-width/2,1.78f+2.45f*i,z,width,2.07f,.54f)
                        .box(i==0 ? Finish.SILVER : Finish.STEEL,-width/2,3.85f+2.45f*i,z-.04f,width,.34f,.58f);
            }
            vest.attach(body,"coat",0,0,0,0);
            new Shape().box(Finish.HIDE,-.9f,-5.23f,0,1.8f,10.46f,.32f)
                    .box(Finish.BIND,-.61f,-5.23f,-.14f,1.22f,10.46f,.14f)
                    .box(Finish.BRASS,-1.09f,-3.21f,-.34f,2.18f,2.15f,.22f)
                    .box(Finish.BLACK,-.73f,-2.86f,-.57f,1.46f,1.46f,.23f)
                    .attach(body,"sling",0,5.22f,-3.23f,.78f);
            new Shape().box(Finish.MADDER,-4.51f,-.58f,-3.42f,9.02f,2.11f,6.64f)
                    .box(Finish.SCARF,-4.6f,.7f,-3.66f,9.2f,1.15f,6.93f)
                    .box(Finish.MADDER,-3.85f,1.85f,-3.58f,4.91f,.79f,.48f)
                    .box(Finish.WEAVE,-3.7f,2.64f,-3.5f,3.28f,.35f,.41f)
                    .attach(body,"scarf",0,0,0,-.14f);
        } else {
            new Shape().box(Finish.FIRE,-.44f,-2.57f,-.69f,.88f,.88f,.13f)
                    .attach(body,"gauge",0,5.22f,-3.23f,.78f);
        }
        for (int s : new int[]{-1,1}) nozzle(body,s,lit);
    }

    private static void nozzle(PartDefinition body,int s,boolean lit) {
        if (lit) {
            new Shape().box(Finish.FIRE,-1.34f,0,-.58f,2.68f,.12f,1.16f)
                    .box(Finish.RUBY,-.19f,-2.8f,1.12f,.38f,1.31f,.16f)
                    .attach(body,"port"+s,s*2,9.18f,4.48f,0);
            return;
        }
        var pod = new Shape().box(Finish.BLACK,-1.57f,1.48f,-1.21f,3.14f,7.12f,2.32f)
                .box(Finish.BRASS,-1.64f,7.49f,-1.28f,3.28f,.69f,2.56f)
                .box(Finish.IRON,-1.7f,8.18f,-1.32f,3.4f,.5f,2.64f)
                .attach(body,"pod"+s,s*2,.5f,4.48f,0);
        for (int i=0;i<2;i++) {
            // Overlapping vanes fan apart as the pack opens under thrust.
            float span=3.42f-.39f*i;
            new Shape().side(s,i==0 ? Finish.STEEL : Finish.INDIGO,0,0,0,span,2.69f,.53f)
                    .side(s,Finish.IRON,.7f,2.69f,0,span-.7f,.84f,.5f)
                    .side(s,Finish.SILVER,0,.17f,.53f,span,.43f,.17f)
                    .attach(pod,"fin"+i,-1.19f*s,1.12f+2.24f*i,1.66f-.44f*i,0);
        }
    }

    private static void arm(PartDefinition arm,int s,boolean lit) {
        if (lit) {
            new Shape().side(s,Finish.RUBY,.84f,6.44f,-2.68f,1.19f,.66f,.18f).attach(arm,"pin",0,0,0,0);
            return;
        }
        new Shape().side(s,Finish.INDIGO,-1.15f,-2.18f,-2.33f,4.45f,6.72f,4.66f)
                .side(s,Finish.IRON,-1.14f,.14f,-2.44f,4.61f,1.97f,4.88f)
                .side(s,Finish.HIDE,-1.12f,4.54f,-2.31f,4.47f,4.57f,4.62f)
                .side(s,Finish.BIND,-1.19f,4.8f,-2.39f,4.62f,.8f,4.78f)
                .side(s,Finish.STEEL,-.81f,5.74f,-2.52f,4.01f,2.42f,.31f)
                .side(s,Finish.BRASS,-1.16f,8.16f,-2.42f,4.63f,.44f,4.84f)
                .attach(arm,"bracer",0,0,0,0);
        new Shape().side(s,Finish.STEEL,0,-.78f,-2.63f,4.49f,1.94f,5.26f)
                .side(s,Finish.SILVER,.02f,1.16f,-2.72f,4.62f,.51f,5.44f)
                .side(s,Finish.IRON,.31f,-1.21f,-2.42f,3.51f,.43f,4.84f)
                .attach(arm,"pauldron",-.61f*s,-1.78f,0,s*.19f);
    }

    private static void belt(PartDefinition body,boolean lit) {
        if (lit) {
            new Shape().box(Finish.FIRE,-.6f,-.26f,-.16f,1.2f,.52f,.16f)
                    .attach(body,"lock",0,10.52f,-3.15f,0);
            return;
        }
        new Shape().box(Finish.INDIGO,-4.34f,9.53f,-2.52f,8.68f,2.41f,5.04f)
                .box(Finish.HIDE,-4.42f,9.91f,-2.67f,8.84f,1.53f,5.34f)
                .box(Finish.BRASS,-1.18f,9.75f,-3.14f,2.36f,1.55f,.47f)
                .box(Finish.HIDE,-4.63f,9.87f,-3.49f,2.46f,2.95f,1.22f)
                .box(Finish.BIND,-4.7f,9.81f,-3.67f,2.6f,1.19f,1.4f)
                .box(Finish.BRASS,-3.84f,10.7f,-3.81f,.78f,.57f,.27f)
                .attach(body,"belt",0,0,0,0);
    }

    private static void thigh(PartDefinition leg,int s,boolean lit) {
        if (lit) {
            new Shape().side(s,Finish.FIRE,2.64f,1.16f,-.52f,.26f,3.42f,1.04f).attach(leg,"rail",0,0,0,0);
            return;
        }
        // The skin overlay extends 2.25 pixels from each leg pivot. Stagger the return
        // faces slightly so the two wraps cannot flicker where the legs meet at rest.
        float seam = s*.012f;
        var plate = new Shape().side(s,Finish.INDIGO,-2.32f,-.18f+seam,-2.33f+seam,4.66f,6.21f,4.66f)
                .side(s,Finish.IRON,-1.84f,.12f,2.33f,4.13f,3.57f,.26f)
                .side(s,Finish.BIND,-1.85f,3.69f,2.33f,4.18f,.61f,.31f)
                .side(s,Finish.BLACK,-2.34f,4.3f+seam,-2.35f+seam,4.69f,1.73f,4.7f)
                .side(s,Finish.BLACK,2.23f,.67f,-1.29f,.48f,4.39f,2.58f)
                .side(s,Finish.BRASS,2.25f,.58f,-1.33f,.65f,.65f,2.66f)
                .side(s,Finish.BRASS,2.24f,4.32f,-1.33f,.69f,.8f,2.66f);
        for (int i=0;i<3;i++) {
            plate.side(s,i==2 ? Finish.STEEL : Finish.IRON,-1.79f+i*.19f,.1f+1.9f*i,-2.71f+i*.12f,4.23f-i*.19f,1.62f,.59f)
                    .side(s,i==2 ? Finish.SILVER : Finish.STEEL,-1.79f+i*.19f,1.72f+1.9f*i,-2.77f+i*.12f,4.23f-i*.19f,.28f,.64f);
        }
        plate.attach(leg,"scales",0,0,0,0);
        if (s>0) new Shape().box(Finish.MADDER,-1.22f,0,-.17f,3.03f,5.17f,.34f)
                .box(Finish.WEAVE,-1.23f,3.39f,-.23f,3.05f,.52f,.09f)
                .box(Finish.SCARF,-1.17f,5.17f,-.15f,2.28f,1.35f,.3f)
                .attach(leg,"sash",-.55f,-.53f,-3.04f,-.11f);
    }

    private static void boot(PartDefinition leg,int s,boolean lit) {
        if (lit) {
            new Shape().side(s,Finish.FIRE,2.39f,8.12f,-.39f,.29f,1.55f,.78f).attach(leg,"piston",0,0,0,0);
            new Shape().side(s,Finish.FIRE,2.12f,-.16f,-1.69f,2.56f,.32f,3.38f)
                    .side(s,Finish.RUBY,4.68f,-.1f,-.96f,1.35f,.2f,1.92f)
                    .attach(leg,"kick",0,11.88f,0,0);
            return;
        }
        float seam = s*.012f;
        new Shape().side(s,Finish.BLACK,-2.32f,6.03f+seam,-2.33f+seam,4.67f,6.28f,4.68f)
                .side(s,Finish.BIND,-2.36f,6.18f+seam,-2.39f+seam,4.87f,1.02f,4.78f)
                .side(s,Finish.SILVER,-1.72f,7.2f,-2.64f,4,2.68f,.43f)
                .side(s,Finish.ASH,-1.83f,9.88f,-3.23f,4.2f,1.52f,1.02f)
                .side(s,Finish.IRON,-2.35f,11.4f+seam,-3.25f+seam,4.79f,.58f,5.7f)
                .side(s,Finish.BLACK,2.23f,7.2f,-.89f,.34f,3.46f,1.78f)
                .side(s,Finish.BRASS,2.23f,7.36f,-1.14f,.55f,.76f,2.28f)
                .side(s,Finish.BRASS,2.23f,9.67f,-1.14f,.55f,.76f,2.28f)
                .attach(leg,"greave",0,0,0,0);
        new Shape().box(Finish.STEEL,-1.46f,0,0,2.92f,2.55f,.96f)
                .box(Finish.VENT,-1.2f,2.55f,0,2.4f,1.36f,.82f)
                .attach(leg,"heel",0,7.47f,2.35f,0);
    }

    static float pulse(EquipmentSlot slot, float age) {
        return switch (slot) {
            case HEAD -> fade(age,4,16);
            case CHEST -> fade(age,4,9);
            case LEGS -> fade(age,33,40);
            case FEET -> fade(age,2,9);
            default -> 0;
        };
    }

    private static float fade(float age,float sustain,float end) {
        float t=Math.clamp((age-sustain)/(end-sustain),0f,1f);
        return 1-t*t*(3-2*t);
    }

    static HumanoidModel<LivingEntity> displayModel(EquipmentSlot slot) {
        var rig = new Rig(slot);
        rig.animate(new GearCharge.State(0, Float.MAX_VALUE), 0, 0);
        return rig;
    }

    private static final class Rig extends HumanoidModel<LivingEntity> {
        final HumanoidModel<LivingEntity> lights;
        final EquipmentSlot slot;
        int light;
        Rig(EquipmentSlot slot) {
            super(mesh(slot,false));
            this.slot=slot;
            lights=new HumanoidModel<>(mesh(slot,true));
        }

        void animate(GearCharge.State state,float walk,float speed) {
            float age=state.age();
            float pulse = pulse(slot,age);
            if (slot==EquipmentSlot.LEGS) pulse *= Math.clamp(speed*2,0,1);
            int glow = state.amount()>0 ? 8 : 0;
            light = Math.max(glow,Math.round(15*pulse));
            if (slot==EquipmentSlot.LEGS) leftLeg.getChild("sash").xRot=-.08f-.24f*speed*(.5f+.5f*Mth.sin(walk));
            for (int s=-1;s<=1;s+=2) {
                var leg=s>0 ? leftLeg : rightLeg;
                var limb=s>0 ? lights.leftLeg : lights.rightLeg;
                switch (slot) {
                    case HEAD -> {
                        lights.head.getChild("valve"+s).y=.23f*pulse;
                        head.getChild("flap"+s).zRot=-s*.48f*pulse;
                    }
                    case CHEST -> {
                        var pod=body.getChild("pod"+s);
                        for (int i=0;i<2;i++) {
                            var fin=pod.getChild("fin"+i);
                            fin.xRot=.065f+pulse*(.31f+.12f*i);
                            fin.zRot=-s*(.12f+pulse*(.85f-.42f*i));
                        }
                    }
                    case FEET -> {
                        leg.getChild("heel").y=7.47f-pulse*.79f;
                        var kick=limb.getChild("kick");
                        kick.visible=pulse>.05f;
                        kick.x=kick.visible ? s*age*1.13f : 0;
                        kick.yScale=pulse;
                    }
                    default -> { }
                }
            }
        }

        @Override public void renderToBuffer(PoseStack pose,VertexConsumer vertices,int packed,int overlay,int color) {
            super.renderToBuffer(pose,vertices,packed,overlay,color);
            copyPropertiesTo(lights);
            int brightness=LightTexture.pack(Math.max(light,LightTexture.block(packed)),LightTexture.sky(packed));
            lights.renderToBuffer(pose,vertices,brightness,overlay,color);
        }
    }
}

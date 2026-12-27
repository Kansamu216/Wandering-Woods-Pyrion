package dev.kansamu.pyrion.forge.client.entity;

import dev.kansamu.pyrion.forge.entity.CrownStagEntity;
import dev.kansamu.pyrion.forge.combat.BossCombatController.Move;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class CrownStagRenderer extends MobRenderer<CrownStagEntity, CrownStagRenderer.Model> {
    CrownStagRenderer(EntityRendererProvider.Context context) { super(context, new Model(), 1.3f); }
    @Override public ResourceLocation getTextureLocation(CrownStagEntity entity) { return WoodlandModel.GRAIN; }

    static final class Model extends WoodlandModel<CrownStagEntity> {
        private static final int BARK = 0x252333, COAT = 0x374046, RUSSET = 0x99613b, BONE = 0xffedc1;
        private static final int SHADE = 0x0d373a, MOSS = 0x197869, LEAF = 0x86cf80, GOLD = 0xe8a846, GLINT = 0x77ffda;
        private final ModelPart[] sails=new ModelPart[6],train=new ModelPart[3];
        private ModelPart sun;
        private final ModelPart[] soles=new ModelPart[4];
        private final ModelPart chest, neck, head, tail;
        private final ModelPart[] growth = new ModelPart[4];
        private final ModelPart[] thighs = new ModelPart[4], knees = new ModelPart[4];
        private final ModelPart[] drops = new ModelPart[2], ears = new ModelPart[2], flares = new ModelPart[2];
        private final ModelPart[] leaves = new ModelPart[12];

        Model() {
            super(1.65f);
            chest = part(boxes().addBox(-5.45f,-6.7f,-12,10.9f,12,20).addBox(-4.5f,-5,7,9,9,6),
                    PartPose.offset(0,-17,0),COAT,false);
            child(chest,boxes().addBox(-4,2,-11,8,4,13).addBox(-3,1,10,6,3,3),PartPose.ZERO,0xdaa168,false);
            child(chest,boxes().addBox(-4,-6.6f,-6,8,2,16),PartPose.ZERO,RUSSET,false);
            tail = child(chest,boxes().addBox(-1.6f,0,-1,3.2f,6,3).addBox(-1,5,0,2,3,2),
                    PartPose.offsetAndRotation(0,-4,12,.52f,0,0),BONE,false);
            neck = child(chest,boxes().addBox(-4.15f,-13.4f,-4,8.3f,16,8.8f),
                    PartPose.offsetAndRotation(0,-1,-9,.36f,0,0),BARK,false);
            child(neck,boxes().addBox(-3,-9,-4.3f,6,9,2).addBox(-2,0,-4,4,3,2),PartPose.ZERO,0xe0bd85,false);
            head = child(neck,boxes().addBox(-3.6f,-4,-6,7.2f,7,8).addBox(-2.4f,-1,-10,4.8f,4,5),
                    PartPose.offsetAndRotation(0,-12.4f,0,-.06f,0,0),BARK,false);
            child(head,boxes().addBox(-2,1,-10.3f,4,2.6f,5).addBox(-1.3f,-4.5f,-6.6f,2.6f,5,2),PartPose.ZERO,BONE,false);
            child(head,boxes().addBox(-1.9f,-.5f,-10.8f,3.8f,2,1.8f),PartPose.ZERO,0x211722,false);
            child(head,boxes().addBox(-1,-1,-1,2,2,5),PartPose.offsetAndRotation(0,-.45f,-9,.38f,0,0),GOLD,false);
            child(head,boxes().addBox(-1.7f,-1.7f,-.55f,3.4f,3.4f,1),PartPose.offsetAndRotation(0,-3,-6.9f,0,0,.785f),0x844127,false);
            child(head,boxes().addBox(-.95f,-.95f,-.55f,1.9f,1.9f,1),PartPose.offsetAndRotation(0,-3,-7.4f,0,0,.785f),0xfff381,true);
            var pendant=child(neck,boxes().addBox(-1.8f,-1.8f,-.6f,3.6f,3.6f,1.2f),
                    PartPose.offsetAndRotation(0,-1.8f,-6.4f,-.18f,0,.785f),GOLD,false);
            child(pendant,boxes().addBox(-1.13f,-1.13f,-.85f,2.26f,2.26f,.45f),PartPose.ZERO,0x782737,false);
            child(pendant,boxes().addBox(-.62f,-.62f,-1,1.24f,1.24f,.36f),PartPose.ZERO,0xffdd54,true);
            regalia();
            for (int i = 0; i < 2; i++) {
                int side = i == 0 ? -1 : 1;
                crown(i,side);
                growCrest(i, side);
                mantle(i,side);
                leg(i,side,false);
                leg(i+2,side,true);
            }
        }

        // The upper leaf, keel and luminous vein rotate together about the base.
        private ModelPart plume(ModelPart parent,PartPose pivot,float length,float width,int dye,int edge) {
            float w=width*.5f;
            var leaf=child(parent,boxes().addBox(-w,-.58f,0,width,1.16f,length*.58f)
                            .addBox(-w*.68f,-.45f,length*.58f,width*.68f,.9f,length*.27f)
                            .addBox(-w*.3f,-.31f,length*.85f,width*.3f,.62f,length*.15f),pivot,dye,false);
            child(leaf,boxes().addBox(-.34f,-.86f,.6f,.68f,.51f,length*.72f)
                    .addBox(-.5f,-.6f,length*.80f,1,.52f,length*.20f),PartPose.ZERO,edge,false);
            child(leaf,boxes().addBox(-.22f,-.93f,length*.53f,.44f,.12f,length*.21f),PartPose.ZERO,GLINT,true);
            return leaf;
        }

        private void regalia() {
            // Amber seed framed by the two inner tines. The aperture opens on the second phase.
            sun=child(head,boxes().addBox(-2.35f,-2.35f,-.95f,4.7f,4.7f,1.9f),
                    PartPose.offsetAndRotation(0,-12.4f,-3,0,0,.7854f),GOLD,false);
            child(sun,boxes().addBox(-1.77f,-1.77f,-1.2f,3.54f,3.54f,2.4f),PartPose.ZERO,0x972f20,false);
            child(sun,boxes().addBox(-1.18f,-1.18f,-1.36f,2.36f,2.36f,2.72f),PartPose.ZERO,0xffda65,true);
            child(head,boxes().addBox(-.64f,-9,-3.45f,1.28f,6,1.2f),PartPose.ZERO,GOLD,false);
            // Split visor, high cheek and a ribbed shoulder shield.
            for(int i=0;i<2;i++) {
                int s=2*i-1;
                child(head,boxes().addBox(-1.25f,-1,-1,2.5f,4.8f,2),
                        PartPose.offsetAndRotation(s*1.48f,-5,-5.8f,-.19f,-s*.21f,s*.23f),BONE,false);
                child(head,boxes().addBox(-.55f,-.65f,-2,1.1f,1.3f,6.5f),
                        PartPose.offsetAndRotation(s*3.55f,-2.75f,-4.85f,-.53f,s*.26f,-s*.45f),GOLD,false);
                var plate=child(chest,boxes().addBox(-2.25f,-4,-4,4.5f,8,8)
                                .addBox(-1.6f,3,-3,3.2f,3,6),
                        PartPose.offsetAndRotation(s*5.1f,-2,-7,.31f,0,s*.17f),SHADE,false);
                child(plate,boxes().addBox(-.56f,-2.8f,-2.8f,1.12f,5.6f,5.6f),
                        PartPose.offsetAndRotation(s*2.1f,0,0,.785f,0,0),GOLD,false);
                child(plate,boxes().addBox(-.48f,-2.2f,-2.2f,.96f,4.4f,4.4f),
                        PartPose.offsetAndRotation(s*2.55f,0,0,.785f,0,0),BARK,false);
                child(plate,boxes().addBox(-.34f,-1.08f,-1.08f,.68f,2.16f,2.16f),
                        PartPose.offsetAndRotation(s*2.96f,0,0,.785f,0,0),GLINT,true);
                for(int j=0;j<3;j++) {
                    sails[3*i+j]=plume(chest,PartPose.offsetAndRotation(s*(3+j),-5.8f+j*1.2f,-9+j*1.45f,
                            .76f-j*.27f,s*(.26f+j*.14f),s*(.3f+j*.33f)),15.3f-j*.9f,5.8f-j*.64f,
                            j==0?MOSS:j==1?SHADE:0x22675b,j==1?LEAF:GOLD);
                    plume(neck,PartPose.offsetAndRotation(s*2.94f,-11+j*3.7f,1,
                            .53f-j*.28f,s*(.32f+j*.07f),s*.84f),10.2f-j*.77f,4.6f-j*.55f,
                            j==0?BONE:j==1?0xd59642:MOSS,j==0?GOLD:LEAF);
                }
                var haunch=child(chest,boxes().addBox(-1.45f,-2.54f,-3,2.9f,5.08f,7),
                        PartPose.offsetAndRotation(4.55f*s,-2,7,.35f,0,-.18f*s),SHADE,false);
                child(haunch,boxes().addBox(-.34f,-1.65f,-2,.68f,1.25f,5),PartPose.offset(1.36f*s,0,0),GOLD,false);
                plume(chest,PartPose.offsetAndRotation(4.5f*s,-4,6,-.18f,.22f*s,s*1.16f),
                        9.8f,4.25f,MOSS,LEAF);
            }
            train[0]=plume(chest,PartPose.offsetAndRotation(0,-4.7f,10,.35f,0,0),10,6,SHADE,GOLD);
            train[1]=plume(train[0],PartPose.offsetAndRotation(0,0,7.6f,-.83f,0,0),9.8f,4.7f,MOSS,LEAF);
            train[2]=plume(train[1],PartPose.offsetAndRotation(0,0,7.3f,-.26f,0,0),7.2f,3.3f,LEAF,GOLD);
        }

        private void leg(int i, int side, boolean rear) {
            thighs[i] = child(chest,boxes().addBox(-1.95f,-3,-3,3.9f,7,6).addBox(-1.36f,3,-1.8f,2.72f,6,3.6f),
                    PartPose.offsetAndRotation(side*3.7f,0,rear ? 9 : -8,rear ? .2f : -.08f,0,0),rear ? RUSSET : COAT,false);
            knees[i] = child(thighs[i],boxes().addBox(-1.1f,-1,-1.15f,2.2f,8.8f,2.3f),
                    PartPose.offsetAndRotation(0,8,0,rear ? -.39f : .11f,0,0),BARK,false);
            child(knees[i],boxes().addBox(-1.55f,-.3f,-1.72f,3.1f,4,3.44f)
                    .addBox(-.84f,3.7f,-1.67f,1.68f,1.4f,.9f),PartPose.ZERO,SHADE,false);
            child(knees[i],boxes().addBox(-1.66f,.12f,-1.82f,3.32f,.84f,3.64f)
                    .addBox(-.37f,.95f,-1.84f,.74f,2.5f,.48f),PartPose.ZERO,GOLD,false);
            float shin=rear ? 9.55f : 9;
            soles[i]=child(knees[i],boxes().addBox(-1.45f,7-shin,-2.35f,2.9f,shin-7,3.75f),
                    PartPose.offset(0,shin,0),0x251c27,false);
            child(knees[i],boxes().addBox(-1.28f,5,-1.32f,2.56f,1,2.64f).addBox(-.55f,1,1,1.1f,2,1.5f),PartPose.ZERO,GOLD,false);
        }

        private void mantle(int index, int side) {
            for (int i=0; i<6; i++) {
                float x = side*(4.25f + .38f*(i%2));
                var tuft = child(chest,boxes().addBox(-1,-1,-2.5f,2,7,5).addBox(-.72f,5,-1,1.44f,3,2),
                        PartPose.offsetAndRotation(x,-6.4f+i*.32f,-11+i*2.1f,.6f,side*.12f,-side*.27f),
                        i%2==0 ? SHADE : MOSS,false);
                leaves[index*6+i]=tuft;
                child(tuft,boxes().addBox(side*1.02f-.22f,1,-1,.44f,3.6f,1.4f),PartPose.ZERO,i%2==0 ? GOLD : LEAF,false);
            }
            for (int i=0; i<4; i++) {
                child(neck,boxes().addBox(-1,-1,-2,2,6,4).addBox(-.6f,4,-.9f,1.2f,2,1.8f),
                        PartPose.offsetAndRotation(side*3.7f,-10+i*2.6f,1+i*.4f,.68f,0,-side*.31f),i%2==0 ? LEAF : MOSS,false);
            }
            for (int row=0;row<3;row++) {
                float length=5.4f-row*.6f;
                var lock=child(neck,boxes().addBox(-1.3f,0,-1,2.6f,length,2)
                                .addBox(-.8f,length,-.72f,1.6f,1.5f,1.44f),
                        PartPose.offsetAndRotation(side*(2.8f-row*.45f),-6+row*3,-4.15f-row*.52f,-.18f,0,side*.44f),
                        row==0 ? 0xffe1a2 : row==1 ? 0xbb7430 : SHADE,false);
                child(lock,boxes().addBox(-.46f,.45f,-1.13f,.92f,length*.72f,.42f),PartPose.ZERO,
                        row==2 ? LEAF : BONE,false);
            }
            var flecks=boxes();
            for (int i=0; i<6; i++) flecks.addBox(side*5-.22f,-3+i%3,.45f+i*1.25f,.44f,1,1);
            child(chest,flecks,PartPose.ZERO,BONE,false);
        }

        // Tapered branches run between points in the skull's own coordinates.
        private void tine(int s, float x, float y, float z, float u, float v, float w, float d, int dye) {
            float dx=s*(u-x), dy=v-y, dz=w-z;
            float length=Mth.sqrt(dx*dx+dy*dy+dz*dz);
            child(head,boxes().addBox(-d/2,-length-.15f,-d/2,d,length+.35f,d),
                    PartPose.offsetAndRotation(s*x,y,z,(float)Math.asin(-dz/length),0,(float)Math.atan2(dx,-dy)),dye,false);
        }

        private void crown(int i, int s) {
            ears[i] = child(head,boxes().addBox(-1.35f,-6,-1,2.7f,6,2),
                    PartPose.offsetAndRotation(3*s,-1,0,-.3f,0,s*1.1f),COAT,false);
            child(ears[i],boxes().addBox(-.76f,-5,-1.14f,1.52f,4,.45f),PartPose.ZERO,0xedb279,false);
            var socket=child(head,boxes().addBox(-1.72f,-1.22f,-1,3.44f,2.44f,2),
                    PartPose.offsetAndRotation(3.32f*s,-.94f,-5.46f,0,-s*.7f,-s*.24f),0x2a1521,false);
            child(socket,boxes().addBox(-1.28f,-.62f,-1.2f,2.56f,1.24f,.56f),PartPose.ZERO,0xffc338,true);
            child(socket,boxes().addBox(-.48f,-.53f,-1.37f,.96f,1.06f,.37f),PartPose.ZERO,0xffffbc,true);
            child(socket,boxes().addBox(-2.25f,-1.93f,-1.25f,4.5f,.92f,2.1f),
                    PartPose.offsetAndRotation(0,0,0,0,0,-s*.14f),BONE,false);
            child(head,boxes().addBox(-.71f,0,-1.2f,1.42f,4.7f,2.4f),
                    PartPose.offsetAndRotation(3.84f*s,.12f,-5.25f,.43f,0,s*.47f),BONE,false);
            tine(s,2,-3,-1,5,-8,1,3.35f,BARK);
            tine(s,5,-8,1,13,-10,3,3.04f,COAT);
            tine(s,13,-10,3,20,-16,4,2.56f,GOLD);
            tine(s,20,-16,4,19,-21,3,1.74f,BONE);
            tine(s,19,-21,3,15,-24,1,1.02f,BONE);
            tine(s,5,-7,1,7.2f,-13,-2,2.06f,GOLD);
            tine(s,7.2f,-13,-2,4.6f,-17,-3,1.64f,BONE);
            tine(s,4.6f,-17,-3,2.2f,-18.3f,-3,.92f,GLINT);
            tine(s,12,-10,3,12,-16,1,1.94f,RUSSET);
            tine(s,12,-16,1,10,-20,-1,1.21f,BONE);
            tine(s,17,-13,4,23,-13,6,1.72f,RUSSET);
            tine(s,23,-13,6,26,-17,5,1.1f,GOLD);
            tine(s,9,-9,2,11,-12,8,1.64f,COAT);
            tine(s,11,-12,8,9,-16,11,1.08f,GOLD);
            plume(head,PartPose.offsetAndRotation(17*s,-13.8f,4,.47f,.81f*s,.31f*s),8.6f,3.75f,MOSS,GOLD);
            var sprig=child(head,boxes().addBox(-3,-1,-1.6f,6,2,3.2f).addBox(-1.5f,-2,-1,3,1,2),
                    PartPose.offsetAndRotation(15*s,-12.4f,3.3f,0,0,-s*.42f),MOSS,false);
            child(sprig,boxes().addBox(-1,-3,-.7f,2,1.3f,1.4f).addBox(-2,-2.4f,-1.35f,1.5f,1.5f,2.7f),PartPose.ZERO,LEAF,false);
            float h = i==0 ? 7 : 5;
            drops[i] = child(head,boxes().addBox(-.3f,0,-.3f,.6f,h,.6f),PartPose.offset(14*s,-12,3),GOLD,false);
            child(drops[i],boxes().addBox(-1.12f,-1.12f,-1.12f,2.24f,2.24f,2.24f),
                    PartPose.offsetAndRotation(0,h,0,0,0,.785f),0xffdf55,true);
            child(drops[i],boxes().addBox(-.58f,h+1,-.58f,1.16f,2.25f,1.16f),PartPose.ZERO,0xab3931,false);
            flares[i] = child(head,boxes().addBox(-.75f,-2,-.75f,1.5f,3.4f,1.5f),
                    PartPose.offsetAndRotation(8.55f*s,-14.5f,1,0,0,.785f),0xff8626,true);
        }

        private void growCrest(int i, int s) {
            ModelPart bough = child(head,boxes().addBox(-1,-8,-1,2,9,2),
                    PartPose.offsetAndRotation(12*s,-10,3,-.87f,0,.66f*s),GOLD,false);
            growth[i] = bough;
            for (int j=0;j<3;j++) {
                child(bough,boxes().addBox(-.7f,0,-.7f,1.4f,4+j,1.4f),
                        PartPose.offsetAndRotation(s*(1.2f+j*.76f),-6-j*1.12f,1,.54f,0,-s*.64f),j==1?LEAF:MOSS,false);
            }
            child(bough,boxes().addBox(-.65f,-7,-.65f,1.3f,8,1.3f),
                    PartPose.offsetAndRotation(0,-7,0,.55f,0,-.72f*s),BONE,false);
            child(bough,boxes().addBox(-.57f,-5,-.57f,1.14f,5,1.14f),
                    PartPose.offsetAndRotation(0,-6,0,.55f,0,.74f*s),0xffd67a,true);
            child(bough,boxes().addBox(-2,-2,-2,4,2,4),PartPose.offset(0,-6,0),MOSS,false);
            child(bough,boxes().addBox(-1,-1,-1,2,2,2),PartPose.offsetAndRotation(0,-9,0,0,0,.785f),0xffdd75,true);
            var mantle = child(chest,boxes().addBox(-1.25f,-7,-1.5f,2.5f,8,3),
                    PartPose.offsetAndRotation(4*s,-4,-6,-.96f,0,.39f*s),BARK,false);
            growth[i+2] = mantle;
            for (int j=0;j<3;j++) {
                var frond = child(mantle,boxes().addBox(-1,-6,-1.55f,2,7,3.1f),
                        PartPose.offsetAndRotation(0,-2-2*j,0,-.3f+.45f*j,0,(.66f-.35f*j)*s),
                        j==1 ? RUSSET : LEAF,false);
                child(frond,boxes().addBox(-.48f,-8,-.65f,.96f,4,1.3f),PartPose.ZERO,GOLD,true);
            }
        }

        @Override public void setupAnim(CrownStagEntity mob, float walk, float speed, float age, float yaw, float pitch) {
            reset();
            Move move = mob.clientMove();
            float time = idleTime(mob, age);
            float progress = Mth.clamp((mob.clientMoveAge() + age - mob.tickCount) / Math.max(1, move.duration()), 0, 1);
            float force = Mth.sin(progress * Mth.PI);
            float rear = move == Move.STAG_STOMP ? force : 0;
            float charge = move == Move.STAG_CHARGE ? force : 0;
            chest.xRot = .35f * rear - .1f * charge;
            chest.y -= 3 * rear + .2f * Mth.sin(time * .12f);
            neck.xRot += .48f * charge + .06f * Mth.sin(time * .12f);
            head.xRot += pitch * Mth.DEG_TO_RAD + .38f * charge;
            head.yRot = Mth.clamp(yaw, -55, 55) * Mth.DEG_TO_RAD;
            if (move == Move.STAG_SWEEP) neck.yRot = Mth.sin(progress * Mth.TWO_PI) * force;
            tail.yRot = .3f * Mth.cos(time * .18f);
            for (int i = 0; i < 4; i++) {
                float step = Mth.cos(walk * .67f) * speed * (i == 0 || i == 3 ? 1 : -1);
                thighs[i].xRot += step + (i < 2 ? -.8f : -.35f) * rear;
                knees[i].xRot += Math.max(0, -step) * .65f;
                soles[i].xRot = -thighs[i].xRot - knees[i].xRot - chest.xRot;
                float grow = move == Move.STAG_EVOLVE ? progress : mob.clientEnraged() ? 1 : 0;
                growth[i].xScale = growth[i].yScale = growth[i].zScale = Math.max(.001f, grow);
            }
            for (ModelPart leaf : leaves) leaf.xRot += .09f * Mth.sin(time * .14f + leaf.y);
        }
    }
}

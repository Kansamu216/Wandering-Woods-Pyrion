package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import net.minecraft.client.model.geom.ModelPart;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class CrownStagRenderer extends MobRenderer<CrownStag, CrownStagRenderer.Model> {
    CrownStagRenderer(EntityRendererProvider.Context context) { super(context, new Model(), 1.3f); }
    @Override public ResourceLocation getTextureLocation(CrownStag entity) { return WoodlandModel.GRAIN; }

    @Override public void render(CrownStag stag, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(stag, yaw, partial, pose, buffers, light);
        if (stag.isAlive()) StagEffects.draw(stag, partial, pose, buffers);
    }

    @Override public boolean shouldRender(CrownStag stag, Frustum frustum, double x, double y, double z) {
        return super.shouldRender(stag,frustum,x,y,z) || (stag.move()!=StagMove.IDLE
                && frustum.isVisible(stag.getBoundingBox().inflate(19,5,19)));
    }

    static final class Model extends WoodlandModel<CrownStag> {
        private static final int BARK = 0x483036, COAT = 0x854438, RUSSET = 0xb8673b, BONE = 0xffedc1;
        private static final int SHADE = 0x173834, MOSS = 0x397356, LEAF = 0x8bae51, GOLD = 0xdda04c;
        private final ModelPart chest, neck, head, tail;
        private final ModelPart[] growth = new ModelPart[4];
        private final ModelPart[] thighs = new ModelPart[4], knees = new ModelPart[4];
        private final ModelPart[] drops = new ModelPart[2], ears = new ModelPart[2], flares = new ModelPart[2];
        private final ModelPart[] leaves = new ModelPart[12];

        private static final Curve.Track REAR = new Curve.Track(0,0, .18f,0, .58f,.92f, .81f,1, 1,.91f);
        private static final Curve.Track WAIT = new Curve.Track(0,0, .1f,0, .42f,.87f, .65f,.71f, .91f,1.14f, 1,1.12f);
        private static final Curve.Track DROP = new Curve.Track(-6,1, -4,.94f, -2,.62f, 0,0);
        private static final Curve.Track LAND = new Curve.Track(-1,0, 1.8f,1, 4,.74f, 8,.12f, 12,0);
        private static final Curve.Track SHAKE = new Curve.Track(-1,0, 3,1, 8,-.34f, 13,0);
        private static final Curve.Track PIN = new Curve.Track(0,0, 5,.79f, 9,.55f, 14,1, 20,.91f, 24,.71f, 36,.82f, 44,0);
        private static final Curve.Track HIND = new Curve.Track(-12,0, -7,.65f, -3,.88f, 0,1, 3,.92f, 7,.46f, 12,0);
        private static final Curve.Track KICK = new Curve.Track(-5,0, -2,.13f, 0,1, 2,.96f, 5,.24f, 9,0);

        Model() {
            super(1.65f);
            chest = part(boxes().addBox(-5,-6,-12,10,11,20).addBox(-4.5f,-5,7,9,9,6),
                    PartPose.offset(0,-17,0),COAT,false);
            child(chest,boxes().addBox(-4,2,-11,8,4,13).addBox(-3,1,10,6,3,3),PartPose.ZERO,0xdaa168,false);
            child(chest,boxes().addBox(-4,-6.6f,-6,8,2,16),PartPose.ZERO,RUSSET,false);
            tail = child(chest,boxes().addBox(-1.6f,0,-1,3.2f,6,3).addBox(-1,5,0,2,3,2),
                    PartPose.offsetAndRotation(0,-4,12,.52f,0,0),BONE,false);
            neck = child(chest,boxes().addBox(-3.9f,-11,-3.8f,7.8f,14,8),
                    PartPose.offsetAndRotation(0,-1,-9,.36f,0,0),BARK,false);
            child(neck,boxes().addBox(-3,-9,-4.3f,6,9,2).addBox(-2,0,-4,4,3,2),PartPose.ZERO,0xe0bd85,false);
            head = child(neck,boxes().addBox(-3.6f,-4,-6,7.2f,7,8).addBox(-2.4f,-1,-10,4.8f,4,5),
                    PartPose.offsetAndRotation(0,-10,0,-.05f,0,0),BARK,false);
            child(head,boxes().addBox(-2,1,-10.3f,4,2.6f,5).addBox(-1.3f,-4.5f,-6.6f,2.6f,5,2),PartPose.ZERO,BONE,false);
            child(head,boxes().addBox(-1.9f,-.5f,-10.8f,3.8f,2,1.8f),PartPose.ZERO,0x211722,false);
            child(head,boxes().addBox(-1,-1,-1,2,2,5),PartPose.offsetAndRotation(0,-.45f,-9,.38f,0,0),GOLD,false);
            child(head,boxes().addBox(-1.7f,-1.7f,-.55f,3.4f,3.4f,1),PartPose.offsetAndRotation(0,-3,-6.9f,0,0,.785f),0x844127,false);
            child(head,boxes().addBox(-.95f,-.95f,-.55f,1.9f,1.9f,1),PartPose.offsetAndRotation(0,-3,-7.4f,0,0,.785f),0xfff381,true);
            var pendant=child(neck,boxes().addBox(-1.8f,-1.8f,-.6f,3.6f,3.6f,1.2f),
                    PartPose.offsetAndRotation(0,-1.8f,-6.4f,-.18f,0,.785f),GOLD,false);
            child(pendant,boxes().addBox(-1.13f,-1.13f,-.85f,2.26f,2.26f,.45f),PartPose.ZERO,0x782737,false);
            child(pendant,boxes().addBox(-.62f,-.62f,-1,1.24f,1.24f,.36f),PartPose.ZERO,0xffdd54,true);
            for (int i = 0; i < 2; i++) {
                int side = i == 0 ? -1 : 1;
                crown(i,side);
                growCrest(i, side);
                mantle(i,side);
                leg(i,side,false);
                leg(i+2,side,true);
            }
        }

        private void leg(int i, int side, boolean rear) {
            thighs[i] = child(chest,boxes().addBox(-1.95f,-3,-3,3.9f,7,6).addBox(-1.36f,3,-1.8f,2.72f,6,3.6f),
                    PartPose.offsetAndRotation(side*3.7f,0,rear ? 9 : -8,rear ? .2f : -.08f,0,0),rear ? RUSSET : COAT,false);
            knees[i] = child(thighs[i],boxes().addBox(-1.1f,-1,-1.15f,2.2f,8.8f,2.3f),
                    PartPose.offsetAndRotation(0,8,0,rear ? -.39f : .11f,0,0),BARK,false);
            child(knees[i],boxes().addBox(-1.45f,7,-2.35f,2.9f,rear ? 2.65f : 2,3.75f),PartPose.ZERO,0x251c27,false);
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
            tine(s,2,-3,-1,5,-8,1,2.8f,COAT);
            tine(s,5,-8,1,12,-10,3,2.42f,RUSSET);
            tine(s,12,-10,3,18,-15,4,1.95f,GOLD);
            tine(s,18,-15,4,19,-20,3,1.3f,BONE);
            tine(s,19,-20,3,17,-23,1,.75f,BONE);
            tine(s,5,-7,1,7,-13,-3,1.65f,GOLD);
            tine(s,7,-13,-3,6,-17,-4,.86f,BONE);
            tine(s,11,-10,3,12,-17,1,1.68f,GOLD);
            tine(s,12,-17,1,10,-21,0,1,BONE);
            tine(s,12,-16,1,15,-19,1,.85f,BONE);
            tine(s,16,-13,4,21,-14,6,1.42f,GOLD);
            tine(s,21,-14,6,24,-18,7,.85f,BONE);
            tine(s,9,-9,2,11,-12,8,1.45f,COAT);
            tine(s,11,-12,8,10,-16,11,1,BONE);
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

        // Solve the two leg links in chest space. A planted hoof keeps its
        // ground target as the shoulders roll and the pelvis shifts over it.
        private void hoof(int i, Quaternionf inverse, float x, float y, float z) {
            var thigh=thighs[i];
            var target=new Vector3f(x-chest.x,y-chest.y,z-chest.z).rotate(inverse);
            target.sub(thigh.x,thigh.y,thigh.z);
            float shin=i<2 ? 9 : 9.55f;
            float cosine=(target.lengthSquared()-64-shin*shin)/(16*shin);
            float knee=(i<2 ? 1 : -1)*(float)Math.acos(Math.clamp(cosine,-1,1));
            float vertical=(float)Math.hypot(target.x,target.y);
            thigh.zRot=(float)-Math.atan2(target.x,target.y);
            thigh.xRot=(float)(Math.atan2(target.z,vertical)-Math.atan2(shin*Mth.sin(knee),8+shin*Mth.cos(knee)));
            knees[i].xRot=knee;
        }

        @Override public void setupAnim(CrownStag mob, float walk, float speed, float age, float yaw, float pitch) {
            float partial=Mth.clamp(age-mob.tickCount,0,1);
            animate(mob.move(),mob.enraged(),mob.elapsed(partial),mob.recoil(partial),
                    walk,speed,idleTime(mob,age),yaw,pitch);
        }

        void animate(StagMove move,boolean enraged,float t,float deflect,
                     float walk,float speed,float age,float yaw,float pitch) {
            reset();
            int hit=move.hoofImpact(t);
            boolean rebound=move==StagMove.ECHO && hit==StagMove.REBOUND;
            boolean heavy=move.heavy(rebound ? 1 : 0);
            float start=rebound ? StagMove.RESET_HOOVES : 0;
            float progress=(t-start)/(hit-start-6);
            float lift=move.stomp() ? (heavy ? WAIT : REAR).at(progress)*DROP.at(t-hit) : 0;
            float load=move.stomp() ? Curve.hold(t,start,start+3,start+4,start+8) : 0;
            float leap=move.airborne(t);
            float gather=move==StagMove.BOUND ? Curve.hold(t,20,24,26,30) : 0;
            float offset=move==StagMove.BOUND ? t-move.secondHit() : t-hit;
            boolean landing=move.stomp() || move==StagMove.BOUND;
            float land=landing ? LAND.at(offset) : 0;
            float nod=landing ? SHAKE.at(offset) : 0;
            float hind=move==StagMove.BUCK ? HIND.at(t-move.secondHit()) : 0;
            float kick=move==StagMove.BUCK ? KICK.at(t-move.secondHit()) : 0;
            float evolution=move==StagMove.EVOLVE ? Curve.hold(t,0,15,22,36) : 0;
            float grow=move==StagMove.EVOLVE ? Curve.ease(t,13,43) : enraged ? 1 : 0;
            float brace=move==StagMove.CHARGE ? Curve.hold(t,0,16,20,26) : 0;
            float charge=move==StagMove.CHARGE ? PIN.at(t) : 0;
            float run=move==StagMove.CHARGE ? Curve.hold(t,21,26,35,41) : 0;
            float sweep=move.rack(t);
            float lead=move.rack(t+1.45f);
            float lag=move.rack(t-2.1f);
            float dip=move.antlerOpener() ? Curve.hold(t,0,9,16,26) : 0;
            if (move==StagMove.RETURN) dip+=Curve.hold(t,22,28,30,35);
            float toss=move==StagMove.RETURN ? Curve.hold(t,31,36,38,47) : 0;
            float invoke=switch(move) {
                case FORK -> Curve.hold(t,0,19,24,31);
                case TIDE -> Curve.hold(t,0,26,49,67);
                case EVOLVE -> Curve.hold(t,21,34,40,54);
                case RENEW -> Curve.ease(t,0,16);
                case STAGGER -> 1-Curve.ease(t,0,6);
                default -> 0;
            };
            float plant=move==StagMove.FORK ? Curve.hold(t,24,30,35,49) : 0;
            float spent=move==StagMove.TIDE ? Curve.hold(t,63,73,94,104) : 0;
            float broken=move==StagMove.STAGGER ? Curve.hold(t,1,9,40,55) : 0;
            float bow=evolution+.78f*spent+.85f*charge+1.15f*broken+.7f*plant+.52f*dip+.36f*gather;
            float breath=.14f*Mth.sin(age*.14f);
            float gait=speed*(move==StagMove.IDLE ? 1 : 1-Curve.ease(t,0,6));
            float gallop=move.travel(t)*.92f;
            // Settle toward the supporting foreleg while the hoof solver holds the planted pair.
            float support=gait*Mth.cos(walk*.58f);
            float follow=landing ? SHAKE.at(offset-1.8f) : 0;
            chest.xRot=-.47f*lift+.06f*bow+.13f*land+.05f*load+.34f*hind-.11f*leap+.09f*run*Mth.cos(gallop);
            chest.zRot=.14f*broken+.13f*lead-.06f*lag+.12f*deflect+.035f*support;
            chest.yRot=-.26f*lead;
            chest.y+=2*broken+breath-3.83f*lift+.96f*bow+1.95f*land+1.4f*load+2.3f*gather
                    -2.56f*hind+run*(.52f+.68f*Mth.sin(gallop))+.54f*dip;
            chest.z+=2.2f*lift-1.55f*land+1.73f*gather-1.46f*hind-1.1f*plant+1.62f*brace+1.8f*deflect;
            chest.x+=1.24f*lead+.39f*support;
            neck.xRot+=.59f*bow+.27f*nod-.22f*lift-.45f*invoke+.11f*load-.29f*toss-.27f*hind+.21f*leap-.32f*deflect;
            neck.yRot-=.43f*sweep;
            head.yRot=(move==StagMove.IDLE ? Mth.clamp(yaw,-35,35)*Mth.DEG_TO_RAD : 0)-.57f*sweep+.37f*hind;
            head.zRot=-.36f*sweep+.13f*lag-.29f*deflect;
            head.xRot+=(move==StagMove.IDLE ? pitch*.008f : 0)+.036f*Mth.sin(age*.12f)+.42f*bow-.19f*invoke+.19f*nod-.29f*toss;
            tail.zRot=Mth.sin(age*.23f)*.2f+.44f*lag-.19f*support;
            tail.xRot+=.33f*brace+.23f*lift+1.15f*hind+.42f*leap+.25f*follow;
            var inverse=new Quaternionf().rotationZYX(chest.zRot,chest.yRot,chest.xRot).conjugate();
            for (int i=0;i<4;i++) {
                boolean front=i<2;
                int side=i%2==0 ? -1 : 1;
                float stride=walk*.58f+(i==0 || i==3 ? 0 : Mth.PI);
                float bound=gallop+(front ? 0 : 3.43f)+side*.31f;
                float paw=i==0 ? brace*(.5f+.5f*Mth.cos(t*.57f)) : 0;
                float up=3.4f*gait*Math.max(0,Mth.cos(stride))+5.6f*run*Math.max(0,Mth.cos(bound));
                float z=(front ? -8 : 9)+5.7f*gait*Mth.sin(stride)+7.6f*run*Mth.sin(bound);
                if (front) {
                    up+=13.7f*lift+2.6f*paw+5.4f*leap+Math.max(0,side*lead)*1.65f;
                    z+=2.8f*lift-3.9f*paw-3.1f*leap+1.18f*side*lead;
                } else {
                    up+=6.2f*hind+4.2f*kick+3.8f*leap;
                    z+=-3.2f*hind+17.1f*kick+4.3f*leap;
                }
                hoof(i,inverse,side*(3.7f+.86f*land+.52f*brace),-up,z);
                var part=growth[i];
                part.visible=grow>0;
                part.xScale=part.yScale=part.zScale=Math.max(.001f,grow);
            }
            for (int i=0;i<leaves.length;i++) {
                float delay=(i%6)*.59f+(i/6)*.51f;
                float settle=landing ? SHAKE.at(offset-delay) : 0;
                leaves[i].xRot+=.42f*settle+.28f*lift+.27f*run*Mth.sin(gallop-delay)+.19f*leap;
                leaves[i].zRot+=.24f*move.rack(t-delay);
            }
            for (int i=0;i<2;i++) {
                ears[i].xRot+=.15f*follow-.09f*nod;
                ears[i].zRot+=.1f*Mth.sin(age*(.16f+.03f*i)+i)+(i==0 ? -.32f : .32f)*(charge+hind+dip);
                drops[i].xRot=-head.xRot-neck.xRot-chest.xRot+.17f*Mth.sin(age*.19f+i)+gait*.29f*Mth.sin(walk*.58f-.65f-.28f*i);
                drops[i].xRot+=.31f*nod+.26f*follow-.25f*brace+.31f*run*Mth.sin(gallop);
                drops[i].zRot=.09f*Mth.sin(age*.15f+i*3)+.65f*lag-.28f*sweep;
                flares[i].visible=grow>.5f || brace>.72f || lift>.78f;
                flares[i].y+=Mth.sin(age*.21f+i*1.3f)*.7f;
            }
        }
    }
}

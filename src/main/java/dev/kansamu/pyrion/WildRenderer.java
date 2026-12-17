package dev.kansamu.pyrion;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

final class WildRenderer<T extends Mob> extends MobRenderer<T,WildRenderer.Model<T>> {
    enum Kind { DOE, TORTOISE, SLATE, THORN, WRAITH }
    WildRenderer(EntityRendererProvider.Context context, Kind kind) { super(context,new Model<>(kind),.53f); }
    @Override public ResourceLocation getTextureLocation(T mob) { return WoodlandModel.GRAIN; }

    static final class Model<T extends Mob> extends WoodlandModel<T> {
        private final ModelPart head;
        private final ModelPart[] limbs=new ModelPart[4];
        private final Kind kind;

        Model(Kind kind) {
            super(kind==Kind.SLATE ? 1.2f : 1);
            this.kind=kind;
            head=switch(kind) {
                case DOE -> doe();
                case TORTOISE -> tortoise();
                case SLATE -> slate();
                case THORN -> thorn();
                case WRAITH -> wraith();
            };
        }

        private void legs(int x,int y,int z,int width,int color) {
            for (int i=0;i<4;i++) {
                limbs[i]=part(boxes().addBox(-width*.5f,-1,-width*.5f,width,y+1,width),
                        PartPose.offset(i%2==0 ? x : -x,-y,i<2 ? z : -z),color,false);
                child(limbs[i],boxes().addBox(-width*.55f,y-1.6f,-width*.65f,width*1.1f,1.65f,width*1.15f),PartPose.ZERO,0x362330,false);
            }
        }

        private ModelPart doe() {
            part(boxes().addBox(-2.7f,-10,-6,5.4f,1.65f,10),PartPose.ZERO,0xffdfac,false);
            for (int s : new int[]{-1,1}) {
                part(boxes().addBox(-.65f,0,-1.2f,1.3f,4.2f,2.4f),PartPose.offsetAndRotation(2.4f*s,-16,-8,.37f,0,-s*.26f),0xedd39f,false);
            }
            legs(3,10,6,2,0x824532);
            part(boxes().addBox(-4,-16,-8,8,7,16).addBox(-1,-15,8,2,3,3),PartPose.ZERO,0xc76d35,false);
            part(boxes().addBox(-2.6f,-6,-2,5.2f,9,5),PartPose.offsetAndRotation(0,-14,-6,.43f,0,0),0x974132,false);
            var skull=part(boxes().addBox(-3,-3,-4,6,6,6),PartPose.offset(0,-20,-9),0xc77737,false);
            child(skull,boxes().addBox(-2,0,-7,4,2.6f,4),PartPose.ZERO,0xffe4bc,false);
            child(skull,boxes().addBox(-1,-.3f,-7.3f,2,1.1f,1),PartPose.ZERO,0x321b24,false);
            for (int s : new int[]{1,-1}) {
                var spots=boxes();
                for (int j=0;j<5;j++) spots.addBox(4*s-.25f,-15+j%2*2,-4+j*2.2f,.5f,1.2f,1.2f);
                part(spots,PartPose.ZERO,0xffeac1,false);
                child(skull,boxes().addBox(-1.2f,-4,-.6f,2.4f,5,1.2f),PartPose.offsetAndRotation(2*s,-2,0,-.18f,0,.9f*s),0x703629,false);
                child(skull,boxes().addBox(2.65f*s-.7f,-1.6f,-4.3f,1.4f,1.7f,1.7f),PartPose.ZERO,0x2c1720,false);
            }
            return skull;
        }

        private ModelPart tortoise() {
            for (int s : new int[]{-1,1}) {
                for (int j=0;j<3;j++) part(boxes().addBox(-1,-1,-2,2,2,4),
                        PartPose.offsetAndRotation(7.24f*s,-7.08f,-4.5f+j*4.5f,0,0,.31f*s),j==1?0x97ac53:0x868743,false);
            }
            legs(6,4,5,4,0x718450);
            part(boxes().addBox(-8,-7,-8,16,4,16),PartPose.ZERO,0x615335,false);
            part(boxes().addBox(-7,-9,-7,14,3,14).addBox(-5,-10,-5,10,2,10),PartPose.ZERO,0x699342,false);
            for (int s : new int[]{-1,1}) {
                part(boxes().addBox(-2,-1,-3,4,1,6),PartPose.offsetAndRotation(2*s,-10,1,0,.4f,-.45f*s),0x9abc48,false);
            }
            part(boxes().addBox(-2,-12,-2,4,2,4).addBox(-1,-13,-1,2,1,2),PartPose.ZERO,0xffc643,false);
            var skull=part(boxes().addBox(-3,-2,-5,6,4,6),PartPose.offset(0,-5,-7),0x96a45d,false);
            child(skull,boxes().addBox(-3.2f,-1.5f,-5.2f,1.5f,1.5f,2).addBox(1.7f,-1.5f,-5.2f,1.5f,1.5f,2),PartPose.ZERO,0x241e29,false);
            return skull;
        }

        private ModelPart slate() {
            for(int s : new int[]{-1,1}) for (int j=0;j<3;j++) {
                part(boxes().addBox(-1,-2.5f,-1.5f,2,5,3),PartPose.offsetAndRotation(s*6,-10,-3.6f+j*4,.32f,.14f*s,.48f*s),
                        j==1 ? 0x977765 : 0x5c5669,false);
            }
            legs(5,6,5,5,0x574553);
            part(boxes().addBox(-7,-11,-8,14,7,16),PartPose.ZERO,0x50364a,false);
            for(int i=0;i<4;i++) {
                var plate=part(boxes().addBox(-7,-3,-2.3f,14,5,4.6f),PartPose.offsetAndRotation(0,-10,-6+i*4,-.38f,0,0),i%2==0?0x473e56:0x60596d,false);
                child(plate,boxes().addBox(-4,-4,-1,8,1.2f,2),PartPose.ZERO,0xf7ae45,true);
            }
            var skull=part(boxes().addBox(-5,-3,-6,10,7,7),PartPose.offset(0,-7,-7),0x372f40,false);
            child(skull,boxes().addBox(-4,-.5f,-6.2f,8,1,1),PartPose.ZERO,0xff961b,true);
            child(skull,boxes().addBox(-6,-4,-7,12,3,6).addBox(-5,2,-8,2,2,4).addBox(3,2,-8,2,2,4),PartPose.ZERO,0x878093,false);
            return skull;
        }

        private ModelPart thorn() {
            for(int j=0;j<5;j++) part(boxes().addBox(-.6f,-3,0,1.2f,4,2),
                    PartPose.offsetAndRotation(0,-7+j*.28f,-4+j*2.65f,-.55f,0,0),j<2 ? 0xcf943d : 0x879242,false);
            legs(5,4,4,3,0x5d6b38);
            part(boxes().addBox(-5,-8,-6,10,6,13).addBox(-2,-6,6,4,3,9),PartPose.ZERO,0x629249,false);
            for(int j=0;j<4;j++) part(boxes().addBox(-1,-4,-1,2,5,2),PartPose.offsetAndRotation(0,-8,-4+3*j,-.52f,0,0),0xd85d39,false);
            var skull=part(boxes().addBox(-6,-3,-6,12,5,8),PartPose.offset(0,-6,-5),0x748841,false);
            child(skull,boxes().addBox(-4,1,-6.1f,8,2,5),PartPose.ZERO,0xffac42,false);
            for(int s:new int[]{-1,1}) {
                child(skull,boxes().addBox(s*4-1.5f,-4,-5,3,2,3),PartPose.ZERO,0xff6b30,true);
                child(skull,boxes().addBox(-1,-5,-1,2,6,2),PartPose.offsetAndRotation(s*4,-2,-1,-.52f,0,s*.8f),0xcd5635,false);
            }
            return skull;
        }

        private ModelPart wraith() {
            var bell=part(boxes().addBox(-4,-5,-4,8,10,8).addBox(-5,3,-5,10,3,10),PartPose.offset(0,-16,0),0x4d385f,false);
            child(bell,boxes().addBox(-3,-3,-4.3f,6,6,1).addBox(-3,-7,-3,6,2,6),PartPose.ZERO,0x281f36,false);
            child(bell,boxes().addBox(-2.5f,-1,-4.6f,5,1.5f,1).addBox(-1.5f,6,-1.5f,3,3,3),PartPose.ZERO,0xe8b2ff,true);
            for (int i=0;i<4;i++) {
                int side=i%2==0 ? 1 : -1;
                limbs[i]=child(bell,boxes().addBox(-1,0,-2,2,i<2 ? 12 : 8,4),
                        PartPose.offset(side*4.3f,-2,i<2 ? 0 : 3),i<2 ? 0x8561a0 : 0x603e73,false);
                child(limbs[i],boxes().addBox(-1.05f,i<2 ? 9 : 6,-2.05f,2.1f,1,4.1f),PartPose.ZERO,0xffbb56,false);
            }
            for (int s : new int[]{-1,1}) child(bell,boxes().addBox(-.55f,-3,-.7f,1.1f,6,1.4f),
                    PartPose.offsetAndRotation(3.7f*s,0,-4.12f,0,0,.13f*s),0xc38a52,false);
            return bell;
        }

        @Override public void setupAnim(T mob,float walk,float speed,float age,float yaw,float pitch) {
            reset();
            float alert=mob instanceof CaveHunter hunter && hunter.winding()>0 ? 1 : 0;
            head.yRot=Mth.clamp(yaw,-35,35)*Mth.DEG_TO_RAD;
            head.xRot=pitch*.008f+.08f*Mth.sin(age*.14f)-alert*.35f;
            if (kind==Kind.WRAITH) head.y+=Mth.sin(age*.15f)-alert*2;
            for (int i=0;i<4;i++) {
                if (kind==Kind.WRAITH) limbs[i].zRot=(i%2==0?-1:1)*(.43f+alert+.26f*Mth.sin(age*.2f+i));
                else limbs[i].xRot=Mth.cos(walk*.68f)*speed*(i==0 || i==3 ? 1 : -1);
            }
        }
    }
}

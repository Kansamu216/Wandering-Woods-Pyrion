package dev.kansamu.pyrion;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Two masks from the drowned city. Local origin at the sash, forward along -Z. */
final class LossaSpiritModel {
    private static final int FACE=0, PEARL=1, DEEP=2, GOLD=3, GEM=4, SURF=5, VEIL=6, INK=7;
    private static final int[] SIDES = {-1, 1};
    private LossaSpiritModel() {}

    private static CubeListBuilder mat(CubeListBuilder b, int m) {
        return b.texOffs(m % 4 * 32, m / 4 * 24);
    }

    private static CubeListBuilder box(int m, float x, float y, float z, float w, float h, float d) {
        return mat(CubeListBuilder.create(), m).addBox(x,y,z,w,h,d);
    }

    private static PartDefinition part(PartDefinition parent, String name, float x, float y, float z,
                                       CubeListBuilder cubes) {
        return parent.addOrReplaceChild(name, cubes, PartPose.offset(x,y,z));
    }

    private static void jewel(PartDefinition parent, String name, float x, float y, float z, float size) {
        float r = size / 2;
        parent.addOrReplaceChild(name, box(GEM,-r,-r,-r,size,size,size),
                PartPose.offsetAndRotation(x,y,z,0,.38f,Mth.PI/4));
    }

    static void build(PartDefinition root, int slot) {
        boolean deep = slot == 1;
        var jacket = box(INK,-2,-4,-1.6f,4,5,3.2f);
        mat(jacket,deep ? DEEP : SURF).addBox(-2.6f,-6,-1.9f,5.2f,3.6f,3.8f);
        mat(jacket,GOLD).addBox(-2.4f,-.85f,-1.88f,4.8f,1.3f,3.76f);
        mat(jacket,INK).addBox(-1.35f,-7,-1.2f,2.7f,1.3f,2.4f);
        var chest = part(root,"chest",0,0,0,jacket);
        chest.addOrReplaceChild("setting",box(GOLD,-1.1f,-1.1f,-.21f,2.2f,2.2f,.42f),
                PartPose.offsetAndRotation(0,-4.65f,-1.98f,0,0,Mth.PI/4));
        jewel(chest,"heart",0,-4.65f,-2.24f,1.27f);
        jewel(chest,"buckle",0,-.15f,-2,1.05f);
        var face = box(FACE,-3,-6,-3,6,6,6);
        mat(face,deep ? DEEP : PEARL).addBox(-3.13f,-6.2f,-2.9f,6.26f,1.2f,6.1f);
        mat(face,SURF).addBox(-3.12f,-5.2f,2.3f,6.24f,5.1f,1.1f);
        mat(face,GOLD).addBox(-3.2f,-5.15f,-3.18f,6.4f,.59f,6.45f);
        var head = part(chest,"head",0,-6.45f,0,face);
        jewel(head,"star",0,-4.99f,-3.25f,1.24f);
        if (!deep) jewel(head,"sun",0,-7.5f,0,1.82f);
        for (int s : SIDES) {
            head.addOrReplaceChild("eye"+s,box(GEM,-.55f,-.39f,-.16f,1.1f,.78f,.32f),
                    PartPose.offsetAndRotation(s*1.41f,-2.54f,-3.04f,0,0,-s*.17f));
            var braid = box(deep ? VEIL : SURF,-.61f,0,-.7f,1.22f,deep?5.3f:2.72f,1.4f);
            mat(braid,GOLD).addBox(-.65f,deep?4.54f:2.29f,-.73f,1.3f,.45f,1.46f);
            part(head,"braid"+s,s*2.8f,-1.34f,1.6f,braid);
            // A split kelp crown on the deep spirit, a short sunburst on the shoal spirit.
            for (int k=0; k<(deep ? 2 : 3); k++) {
                float h = deep ? 4.7f - 1.58f*k : 3.1f - .6f*k;
                var fin = box(deep ? SURF : GOLD,-.58f,-h,-.65f,1.16f,h,1.3f);
                mat(fin,deep ? GEM : PEARL).addBox(-.39f,-h-.8f,-.45f,.78f,1,.9f);
                head.addOrReplaceChild("crown"+s+"_"+k,fin,PartPose.offsetAndRotation(
                        s*(1.68f+.68f*k),-5.34f+.67f*k,-.5f+k,-.34f,0,s*((deep?.18f:.31f)+k*.4f)));
            }
            var gill = box(deep ? VEIL : SURF,-.45f,-1.12f,-.5f,.9f,2.24f,4.7f);
            mat(gill,GOLD).addBox(-.5f,-1.32f,-.5f,1,.42f,5);
            head.addOrReplaceChild("ear"+s,gill,PartPose.offsetAndRotation(s*3,-2.45f,-.8f,.39f,s*.65f,0));
            jewel(head,"drop"+s,s*3.28f,-.5f,-.8f,.75f);
            var shoulder = box(DEEP,-.98f,-.82f,-1,1.96f,5.55f,2);
            mat(shoulder,deep ? GOLD : PEARL).addBox(-1.4f,-1.18f,-1.4f,2.8f,1.9f,2.8f);
            mat(shoulder,GOLD).addBox(-1.25f,.64f,-1.25f,2.5f,.53f,2.5f);
            var arm = part(chest,"arm"+s,s*LossaStroke.SHOULDER,-5,0,shoulder);
            var sleeve = box(SURF,-.94f,-.35f,-.94f,1.88f,4.65f,1.88f);
            mat(sleeve,GOLD).addBox(-1.1f,3.42f,-1.1f,2.2f,.76f,2.2f);
            var elbow = part(arm,"elbow",0,LossaStroke.ELBOW,0,sleeve);
            var wrist = part(elbow,"wrist",0,LossaStroke.WRIST,0,box(PEARL,-.76f,0,-.76f,1.52f,1.8f,1.52f));
            jewel(wrist,"palm",0,LossaStroke.PALM,0,.96f);
            var leg = part(root,"leg"+s,s*1.22f,.62f,0,box(INK,-1.05f,0,-1.05f,2.1f,5.95f,2.1f));
            var boot = box(DEEP,-.93f,-.32f,-.93f,1.86f,5.9f,1.86f);
            mat(boot,GOLD).addBox(-1.02f,1,-1.02f,2.04f,.65f,2.04f);
            var knee = part(leg,"knee",0,5.72f,0,boot);
            part(knee,"foot",0,5.45f,0,box(PEARL,-.89f,-.21f,-2.32f,1.78f,1.52f,3.21f));
            var cape = box(deep ? DEEP : PEARL,-2.1f,0,-.46f,4.2f,deep?7:4,.92f);
            mat(cape,GOLD).addBox(-2.14f,deep?6:3,-.5f,4.28f,.55f,1);
            var train = part(chest,"train"+s,s*1.82f,-5.8f,1.84f,cape);
            var streamer = part(train,"ribbon",0,deep?6.6f:3.65f,0,box(VEIL,-1.48f,0,-.28f,2.96f,6,.56f));
            var tip = part(streamer,"tip",0,5.85f,0,box(SURF,-.91f,0,-.25f,1.82f,deep?6:3,.5f));
            jewel(tip,"bead",0,deep?6:3,0,.85f);
        }
        for (int i=0; i<8; i++) {
            float h = (deep ? 6.5f : 3.9f) + (i%2)*1.35f + (i==0 || i==1 || i==7 ? 2.6f : 0);
            var skirt = box(i%2==0?SURF:deep?DEEP:PEARL,-1.44f,0,-.38f,2.88f,h,.76f);
            mat(skirt,GOLD).addBox(-1.46f,h-.68f,-.41f,2.92f,.55f,.82f);
            float a = i*Mth.PI/4;
            part(root,"petal"+i,2*Mth.sin(a),.35f,2*Mth.cos(a),skirt);
        }
    }

    private static void rotate(ModelPart part, LossaStroke.Joint j) { part.setRotation(j.x(),j.y(),j.z()); }

    static void dance(ModelPart root, LossaStroke pose) {
        float p = pose.phase(), wave = pose.drive(), fan = pose.flow();
        float sway = pose.body().z()+pose.chest().z();
        rotate(root,pose.body());
        var chest = root.getChild("chest");
        rotate(chest,pose.chest());
        rotate(chest.getChild("head"),pose.head());
        for (int s : SIDES) {
            chest.getChild("head").getChild("braid"+s).setRotation(.33f+.21f*Mth.sin(p-.7f)+.12f*s*wave,-.18f*sway,-.24f*s-.1f*wave);
            var arm = chest.getChild("arm"+s);
            var joints = s==pose.hand() ? pose.cast() : pose.counter();
            rotate(arm,joints.shoulder());
            var elbow = arm.getChild("elbow");
            rotate(elbow,joints.elbow());
            rotate(elbow.getChild("wrist"),joints.wrist());
            var leg = root.getChild("leg"+s);
            var line = s==pose.hand() ? pose.inside() : pose.outside();
            leg.setRotation(line.thigh(),-.16f*s,-s*line.turnout());
            var knee = leg.getChild("knee");
            knee.xRot = line.knee();
            knee.getChild("foot").xRot = line.toe();
            var cape = chest.getChild("train"+s);
            cape.setRotation(.52f+.28f*fan+.21f*Mth.sin(p)-.15f*pose.body().x(),.16f*s,-s*(.43f+.28f*fan)-.22f*sway);
            var ribbon = cape.getChild("ribbon");
            ribbon.setRotation(.36f*Mth.sin(p-1.2f),.31f*wave,.29f*Mth.sin(p-.8f*s));
            ribbon.getChild("tip").setRotation(.54f*Mth.sin(p-2.35f)+.16f*s*wave,.14f*wave-.25f*sway,.42f*Mth.sin(p-1.65f-.8f*s));
        }
        for(int i=0; i<8; i++) {
            float a=i*Mth.PI/4;
            root.getChild("petal"+i).setRotation(.39f+.32f*fan+.15f*Mth.sin(2*p+a),a-.15f*wave,.11f*Mth.sin(p+a));
        }
    }
}

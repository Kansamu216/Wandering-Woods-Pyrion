package dev.kansamu.pyrion;

import java.util.EnumMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/** Each slot has its own mesh. NeoForge copies the parent pose before drawing it. */
final class SteelArmorModels implements IClientItemExtensions {
    private final EnumMap<EquipmentSlot, HumanoidModel<?>> models = new EnumMap<>(EquipmentSlot.class);

    @Override public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack,
            EquipmentSlot slot, HumanoidModel<?> original) {
        return models.computeIfAbsent(slot, SteelArmorModels::create);
    }

    static HumanoidModel<LivingEntity> create(EquipmentSlot slot) {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var head = new Shape().attach(root, "head", 0, 0, 0, 0);
        new Shape().attach(root, "hat", 0, 0, 0, 0);
        var body = new Shape().attach(root, "body", 0, 0, 0, 0);
        if (slot == EquipmentSlot.HEAD) helmet(head);
        if (slot == EquipmentSlot.CHEST) cuirass(body);
        if (slot == EquipmentSlot.LEGS) belt(body);
        for (int sign : new int[]{-1, 1}) {
            String side = sign > 0 ? "left_" : "right_";
            var arm = new Shape().attach(root, side + "arm", 5 * sign, 2, 0, 0);
            var leg = new Shape().attach(root, side + "leg", 1.9f * sign, 12, 0, 0);
            if (slot == EquipmentSlot.CHEST) shoulder(arm, sign);
            if (slot == EquipmentSlot.LEGS) thigh(leg, sign);
            if (slot == EquipmentSlot.FEET) boot(leg, sign);
        }
        return new HumanoidModel<>(LayerDefinition.create(mesh, 160, 40).bakeRoot());
    }

    // Both sets use the same layout of 40 x 20 swatches in tools/driven-armor.cjs.
    enum Finish {
        IRON, STEEL, BLACK, SILVER, HIDE, BIND, WEAVE, VENT,
        BRASS, EDGE, INDIGO, MANTLE, RUBY, FIRE, IVORY, ASH,
        COPPER, GLINT, OXIDE, AMPLIFY, SPREAD, CHAIN, TIDE, FLIGHT, WARMTH, FIRE_GEM,
        CHAR, BLACKSTEEL, EMBER, HAMMERED
    }

    static final class Shape {
        private final CubeListBuilder boxes = CubeListBuilder.create();

        Shape box(Finish finish, float x, float y, float z, float w, float h, float d) {
            int index = finish.ordinal();
            boxes.texOffs(index % 4 * 40, index / 4 * 20).addBox(x, y, z, w, h, d);
            return this;
        }

        Shape side(int sign, Finish finish, float x, float y, float z, float w, float h, float d) {
            return box(finish, sign > 0 ? x : -x - w, y, z, w, h, d);
        }

        PartDefinition attach(PartDefinition parent, String name, float x, float y, float z, float roll) {
            return parent.addOrReplaceChild(name, boxes, PartPose.offsetAndRotation(x, y, z, 0, 0, roll));
        }
    }

    private static void helmet(PartDefinition head) {
        var helm = new Shape()
                .box(Finish.STEEL, -4.62f,-8.68f,-4.62f, 9.24f,2.09f,9.24f)
                .box(Finish.STEEL, -3.6f,-9.06f,-3.86f, 7.2f,.38f,7.72f)
                .box(Finish.SILVER, -.53f,-9.27f,-4.17f, 1.06f,.21f,8.34f)
                .box(Finish.IRON, -4.64f,-6.59f,4.03f, 9.28f,4.03f,.63f)
                .box(Finish.HIDE, -4.71f,-4.04f,4.58f, 9.42f,1.29f,.27f)
                .box(Finish.STEEL, -4.7f,-6.55f,4.6f, 9.4f,1.12f,.32f)
                .box(Finish.IRON, -.94f,-4.25f,4.78f, 1.88f,1.69f,.3f)
                .box(Finish.SILVER, -.6f,-3.94f,5.08f, 1.2f,.49f,.12f)
                .box(Finish.BLACK, -4.6f,-6.86f,-4.98f, 9.2f,.98f,.79f)
                .box(Finish.SILVER, -4.75f,-7.03f,-5.09f, 9.5f,.64f,.78f);
        for (int s : new int[]{-1,1}) {
            helm.side(s,Finish.STEEL,4.08f,-6.59f,-4.08f,.56f,4.26f,8.11f)
                    .side(s,Finish.IRON,3.56f,-6.38f,-4.76f,1.09f,3.96f,.87f)
                    .side(s,Finish.HIDE,4.27f,-3.65f,-4.12f,.47f,1.29f,8.7f)
                    .side(s,Finish.BIND,3.71f,-3.65f,-4.83f,1.02f,1.29f,.78f)
                    .side(s,Finish.SILVER,4.03f,-5.88f,-4.84f,.61f,2.23f,.1f);
            new Shape().box(Finish.WEAVE,-.15f,-.6f,0,.3f,1.2f,.1f)
                    .attach(head,"tie"+s,s*4.22f,-3.01f,-4.94f,s*.55f);
        }
        helm.attach(head,"helm",0,0,0,0);
    }

    private static void cuirass(PartDefinition body) {
        var jacket = new Shape()
                .box(Finish.HIDE,-4.28f,.14f,-2.32f,8.56f,9.58f,4.64f)
                .box(Finish.IRON,-4.21f,.51f,2.32f,8.42f,7.56f,.44f)
                .box(Finish.STEEL,-4.25f,1.17f,-2.89f,8.5f,3.92f,.61f)
                .box(Finish.SILVER,-4.27f,5.09f,-2.94f,8.54f,.42f,.65f)
                .box(Finish.IRON,-4.08f,5.51f,-2.73f,8.16f,2.41f,.48f)
                .box(Finish.STEEL,-4.1f,7.92f,-2.78f,8.2f,.51f,.51f)
                .box(Finish.BIND,-4.34f,8.6f,-2.41f,8.68f,1.12f,4.82f);
        for (int s : new int[]{-1,1}) {
            jacket.side(s,Finish.BIND,2.4f,-.21f,-2.95f,1.47f,1.82f,5.77f);
        }
        jacket.attach(body,"jacket",0,0,0,0);
        // A single stitched shoulder strap runs down the front and returns over the back.
        for (int face : new int[]{-1,1}) {
            var sling = new Shape()
                    .box(Finish.HIDE,-.82f,-5.08f,-.17f,1.64f,10.16f,.34f)
                    .box(Finish.BIND,-.56f,-5.06f,face*.19f-.05f,1.12f,10.12f,.1f)
                    .box(Finish.SILVER,-.93f,-2.24f,face*.34f-.11f,1.86f,1.44f,.22f)
                    .box(Finish.IRON,-.56f,-1.96f,face*.48f-.04f,1.12f,.88f,.08f)
                    .attach(body,"sling"+face,0,5.03f,face<0 ? -3.01f : 2.88f,.69f);
            for (int i = 0; i < 3; i++) {
                new Shape().box(Finish.WEAVE,-.56f,-.14f,-.05f,1.12f,.28f,.1f)
                        .attach(sling,"stitch"+i,0,.11f+1.12f*i,face*.29f,.34f);
            }
        }
    }

    private static void shoulder(PartDefinition arm, int s) {
        new Shape().side(s,Finish.HIDE,-1.17f,-2.09f,-2.32f,4.51f,5.24f,4.64f)
                .side(s,Finish.BLACK,-1.13f,3.15f,-2.31f,4.45f,2.49f,4.62f)
                .side(s,Finish.IRON,-1.11f,.06f,-2.41f,4.62f,1.58f,4.82f)
                .side(s,Finish.BIND,-1.16f,2.37f,-2.39f,4.61f,.78f,4.78f)
                .side(s,Finish.HIDE,-1.18f,5.64f,-2.34f,4.58f,3.16f,4.68f)
                .side(s,Finish.STEEL,-.76f,6.08f,-2.56f,3.83f,1.92f,.28f)
                .side(s,Finish.BIND,-1.21f,8,-2.44f,4.68f,.76f,4.88f)
                .attach(arm,"cuff",0,0,0,0);
        new Shape().side(s,Finish.STEEL,0,-.68f,-2.58f,4.07f,1.48f,5.16f)
                .side(s,Finish.SILVER,.03f,.8f,-2.67f,4.11f,.39f,5.34f)
                .side(s,Finish.IRON,.36f,-1.05f,-2.34f,3.34f,.37f,4.68f)
                .attach(arm,"pauldron",-.7f*s,-1.58f,0,s*.13f);
        new Shape().box(Finish.WEAVE,-.17f,-.93f,0,.34f,1.86f,.13f)
                .attach(arm,"stitch",s*1.24f,7.06f,-2.69f,s*.6f);
    }

    private static void belt(PartDefinition body) {
        new Shape().box(Finish.HIDE,-4.32f,9.75f,-2.53f,8.64f,2.38f,5.06f)
                .box(Finish.BIND,-4.39f,9.91f,-2.67f,8.78f,1.34f,5.34f)
                .box(Finish.SILVER,-1.14f,9.8f,-2.94f,2.28f,1.61f,.4f)
                .box(Finish.IRON,-.75f,10.09f,-3.04f,1.5f,1.03f,.1f)
                .attach(body,"belt",0,0,0,0);
    }

    private static void thigh(PartDefinition leg, int s) {
        float seam = s*.012f;
        new Shape().side(s,Finish.HIDE,-2.31f,.03f+seam,-2.32f+seam,4.65f,5.97f,4.64f)
                .side(s,Finish.STEEL,-1.74f,.19f,-2.62f,4.17f,2.56f,.41f)
                .side(s,Finish.IRON,2.28f,.19f,-2.21f,.25f,2.56f,4.49f)
                .side(s,Finish.BIND,-2.33f,2.75f+seam,-2.44f+seam,4.82f,1.12f,4.88f)
                .side(s,Finish.IRON,-1.61f,.24f,2.28f,3.86f,1.94f,.21f)
                .side(s,Finish.IRON,-1.71f,4.06f,-2.78f,3.91f,1.95f,.52f)
                .side(s,Finish.SILVER,-1.42f,4.11f,-2.92f,3.33f,.48f,.14f)
                .attach(leg,"tasset",0,0,0,0);
        new Shape().box(Finish.WEAVE,-.15f,-.59f,0,.3f,1.18f,.14f)
                .attach(leg,"tie",s*.95f,3.32f,-2.61f,s*.57f);
    }

    private static void boot(PartDefinition leg, int s) {
        float seam = s*.012f;
        new Shape().side(s,Finish.HIDE,-2.31f,6.04f+seam,-2.34f+seam,4.65f,5.46f,4.68f)
                .side(s,Finish.BIND,-2.34f,6.06f+seam,-2.43f+seam,4.81f,1.07f,4.86f)
                .side(s,Finish.STEEL,-1.74f,7.13f,-2.65f,3.9f,2.74f,.38f)
                .side(s,Finish.IRON,1.18f,7.2f,-2.73f,.82f,2.09f,.11f)
                .side(s,Finish.BIND,-2.33f,9.29f+seam,-2.71f+seam,4.75f,.64f,5.13f)
                .side(s,Finish.STEEL,-1.87f,9.93f,-3.24f,4.24f,1.57f,1.02f)
                .side(s,Finish.IRON,-1.69f,9.93f,2.29f,3.69f,1.57f,.36f)
                .side(s,Finish.VENT,-2.33f,11.5f+seam,-3.28f+seam,4.75f,.61f,5.94f)
                .attach(leg,"boot",0,0,0,0);
        new Shape().box(Finish.WEAVE,-.15f,-.6f,0,.3f,1.2f,.14f)
                .attach(leg,"tie",s*.95f,6.61f,-2.61f,s*.57f);
    }
}

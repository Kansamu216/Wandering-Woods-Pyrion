package dev.kansamu.pyrion;

import java.util.EnumMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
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
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeListBuilder head = CubeListBuilder.create();
        CubeListBuilder body = CubeListBuilder.create();
        if (slot == EquipmentSlot.HEAD) helmet(head);
        if (slot == EquipmentSlot.CHEST) cuirass(body);
        if (slot == EquipmentSlot.LEGS) sash(body);
        root.addOrReplaceChild("head", head, PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", body, PartPose.ZERO);
        for (boolean left : new boolean[] {false, true}) {
            String side = left ? "left_" : "right_";
            float sign = left ? 1 : -1;
            CubeListBuilder arm = CubeListBuilder.create();
            CubeListBuilder leg = CubeListBuilder.create();
            if (slot == EquipmentSlot.CHEST) shoulder(arm, left);
            if (slot == EquipmentSlot.LEGS) skirt(leg, left);
            if (slot == EquipmentSlot.FEET) boot(leg, left);
            root.addOrReplaceChild(side + "arm", arm, PartPose.offset(5 * sign, 2, 0));
            root.addOrReplaceChild(side + "leg", leg, PartPose.offset(1.9f * sign, 12, 0));
        }
        return new HumanoidModel<>(LayerDefinition.create(mesh, 128, 64).bakeRoot());
    }

    private enum Finish { PLATE, RIM, SHADE, HIDE, STRAP, CLOTH }

    // Each swatch is 64 by 16 texels. One texture pixel per model unit.
    private static void plate(CubeListBuilder part, Finish material, float x, float y, float z,
                              float width, float height, float depth) {
        int index = material.ordinal();
        part.texOffs(index % 2 * 64, index / 2 * 16).addBox(x, y, z, width, height, depth);
    }

    private static void paired(CubeListBuilder part, boolean left, Finish material, float x, float y,
                               float z, float width, float height, float depth) {
        plate(part, material, left ? x : -x - width, y, z, width, height, depth);
    }

    private static void helmet(CubeListBuilder head) {
        plate(head, Finish.SHADE, -3.15f,-8.83f,-3.65f,6.3f,.28f,7.1f);
        plate(head, Finish.RIM, -.52f,-8.97f,-4.43f,1.04f,.21f,8.33f);
        for (boolean left : new boolean[] {false,true}) {
            paired(head,left,Finish.STRAP,4.32f,-5.49f,-2.6f,.23f,1.22f,2.25f);
        }
        plate(head, Finish.PLATE, -4.35f, -8.55f, -4.38f, 8.7f, 1.98f, 8.76f);
        plate(head, Finish.RIM, -4.39f, -6.57f, -4.64f, 8.78f, 0.49f, 1.05f);
        plate(head, Finish.SHADE, -4.3f, -6.57f, 3.91f, 8.6f, 5.25f, 0.49f);
        for (boolean left : new boolean[] {false, true}) {
            paired(head, left, Finish.PLATE, 3.97f, -6.57f, -3.59f, 0.38f, 4.52f, 7.5f);
        }
        for (boolean left : new boolean[] {false, true}) {
            paired(head, left, Finish.HIDE, 3.99f, -2.05f, -3.58f, 0.32f, 0.72f, 7.49f);
        }
        for (boolean left : new boolean[] {false, true}) {
            paired(head, left, Finish.SHADE, 3.52f, -6.08f, -4.32f, 0.83f, 3.53f, 0.73f);
        }
    }

    private static void cuirass(CubeListBuilder body) {
        for (boolean left : new boolean[] {false,true}) {
            paired(body,left,Finish.SHADE,2.76f,1.6f,-2.78f,1.06f,4.3f,.18f);
            paired(body,left,Finish.RIM,2.63f,2.1f,-2.9f,1.32f,.68f,.12f);
        }
        plate(body, Finish.PLATE, -2.5f,2.15f,-2.74f,5,2.5f,.14f);
        plate(body, Finish.HIDE, -4.14f, 0.38f, -2.2f, 8.28f, 9.37f, 4.4f);
        plate(body, Finish.PLATE, -4.18f, 1.45f, -2.6f, 8.36f, 6.25f, 0.4f);
        plate(body, Finish.RIM, -4.18f, 7.7f, -2.62f, 8.36f, 0.42f, 0.42f);
        plate(body, Finish.SHADE, -4.12f, 0.9f, 2.2f, 8.24f, 7.2f, 0.38f);
        for (boolean left : new boolean[] {false, true}) {
            paired(body, left, Finish.STRAP, 2.64f, -0.18f, -2.63f, 1.2f, 1.63f, 5.27f);
        }
        plate(body, Finish.HIDE, -4.21f, 8.12f, -2.31f, 8.42f, 1.63f, 4.62f);
        plate(body, Finish.CLOTH, -4.23f, 8.83f, -2.37f, 8.46f, 0.65f, 0.06f);
    }

    private static void shoulder(CubeListBuilder arm, boolean left) {
        paired(arm,left,Finish.RIM,3.38f,-1.81f,-1.7f,.24f,.78f,3.4f);
        paired(arm, left, Finish.PLATE, -0.7f, -2.42f, -2.29f, 4.08f, 2.05f, 4.58f);
        paired(arm, left, Finish.SHADE, -0.7f, -0.37f, -2.27f, 4.05f, 0.46f, 4.54f);
        paired(arm, left, Finish.STRAP, -0.85f, 5.86f, -2.16f, 4.08f, 0.95f, 4.32f);
        paired(arm, left, Finish.HIDE, -0.85f, 6.81f, -2.16f, 4.08f, 1.19f, 4.32f);
    }

    private static void sash(CubeListBuilder body) {
        plate(body, Finish.STRAP, -4.23f, 9.75f, -2.48f, 8.46f, 1.47f, 4.96f);
        plate(body, Finish.SHADE, -0.85f, 9.79f, -2.73f, 1.7f, 1.39f, 0.25f);
        plate(body, Finish.HIDE, -4.13f, 11.22f, -2.22f, 8.26f, 0.78f, 4.44f);
    }

    private static void skirt(CubeListBuilder leg, boolean left) {
        paired(leg,left,Finish.SHADE,-1.13f,4.49f,-2.8f,2.74f,1.05f,.23f);
        paired(leg, left, Finish.HIDE, -1.89f, 0.03f, -2.18f, 4.15f, 5.98f, 4.36f);
        paired(leg, left, Finish.PLATE, -0.45f, 0.38f, -2.46f, 2.86f, 2.85f, 0.28f);
        paired(leg, left, Finish.STRAP, -1.89f, 3.23f, -2.25f, 4.2f, 0.78f, 4.5f);
        paired(leg, left, Finish.PLATE, -1.52f, 4.01f, -2.57f, 3.52f, 1.94f, 0.39f);
    }

    private static void boot(CubeListBuilder leg, boolean left) {
        paired(leg,left,Finish.PLATE,-1.43f,9.43f,-2.83f,3.35f,.6f,.34f);
        paired(leg,left,Finish.RIM,1.39f,6.13f,-2.6f,.7f,.61f,.21f);
        paired(leg, left, Finish.HIDE, -1.89f, 6.04f, -2.23f, 4.17f, 5.47f, 4.46f);
        paired(leg, left, Finish.STRAP, -1.89f, 6.03f, -2.39f, 4.21f, 0.83f, 0.16f);
        paired(leg, left, Finish.SHADE, -1.64f, 6.86f, -2.51f, 3.68f, 3.17f, 0.28f);
        paired(leg, left, Finish.PLATE, -1.87f, 10.03f, -2.94f, 4.14f, 1.48f, 0.71f);
        paired(leg, left, Finish.HIDE, -1.89f, 11.51f, -2.97f, 4.22f, 0.61f, 5.2f);
    }
}

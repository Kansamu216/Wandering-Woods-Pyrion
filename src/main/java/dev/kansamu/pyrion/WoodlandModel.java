package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.Mob;

/** Use the undyed cloth swatch of the existing atlas as a grain for separately tinted parts. */
abstract class WoodlandModel<T extends Mob> extends EntityModel<T> {
    static final ResourceLocation GRAIN = ResourceLocation.fromNamespaceAndPath(Pyrion.ID,"textures/entity/silk_hare.png");
    private record Piece(ModelPart part, int dye, boolean lit, Piece parent) {
        void transform(PoseStack pose) {
            if (parent != null) parent.transform(pose);
            part.translateAndRotate(pose);
        }
    }
    private final List<Piece> pieces = new ArrayList<>();
    private final float scale;

    WoodlandModel(float scale) { this.scale = scale; }

    static CubeListBuilder boxes() { return CubeListBuilder.create().texOffs(0, 27); }

    ModelPart part(CubeListBuilder shape, PartPose pivot, int dye, boolean lit) {
        return child(null, shape, pivot, dye, lit);
    }

    ModelPart child(ModelPart parent, CubeListBuilder shape, PartPose pivot, int dye, boolean lit) {
        var mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("piece", shape, pivot);
        var part = LayerDefinition.create(mesh, 64, 64).bakeRoot().getChild("piece");
        pieces.add(new Piece(part, 0xff000000 | dye, lit, parent == null ? null : pieces.stream()
                .filter(p -> p.part == parent).findFirst().orElseThrow()));
        return part;
    }

    // Only offset idle movement. Wind-ups and impacts stay on the server's clock.
    static float idleTime(Mob mob, float age) {
        return age + (mob.getId() & 63) * 5.31f;
    }

    static float windup(int remaining, int duration, float partial) {
        if (remaining <= 0) return 0;
        float t = Math.clamp((duration - remaining + partial) / 6f, 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    void reset() {
        for (var piece : pieces) piece.part.resetPose();
    }

    @Override public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int tint) {
        pose.pushPose();
        pose.translate(0, 1.5, 0);
        pose.scale(scale, scale, scale);
        for (var piece : pieces) {
            int shade = FastColor.ARGB32.multiply(piece.dye, tint);
            if (piece.parent != null) {
                pose.pushPose();
                piece.parent.transform(pose);
            }
            piece.part.render(pose, buffer, piece.lit ? LightTexture.FULL_BRIGHT : light, overlay, shade);
            if (piece.parent != null) pose.popPose();
        }
        pose.popPose();
    }
}

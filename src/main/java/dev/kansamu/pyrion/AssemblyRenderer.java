package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import dev.kansamu.pyrion.EquipmentAssembly.Operation;

/** Static cabinet and jib in the chunk mesh, moving fittings in the workshop rig. */
final class AssemblyRenderer implements BlockEntityRenderer<AssemblyTable> {
    // A worn model keeps its wearer's pose. Give the stationary workpiece its own neutral rig.
    private final EnumMap<EquipmentSlot, HumanoidModel<?>> steel = new EnumMap<>(EquipmentSlot.class);
    private final EnumMap<EquipmentSlot, HumanoidModel<?>> driven = new EnumMap<>(EquipmentSlot.class);
    private final EnumMap<EquipmentSlot, HumanoidModel<?>> reinforced = new EnumMap<>(EquipmentSlot.class);
    private static final ResourceLocation PLATE = Pyrion.id("textures/models/armor/pyrion_steel_layer_1.png");
    private static final ResourceLocation LEGS = Pyrion.id("textures/models/armor/pyrion_steel_layer_2.png");
    private static final ResourceLocation POWERED = Pyrion.id("textures/models/armor/driven.png");
    private static final ResourceLocation WALNUT = Pyrion.id("block/forge/walnut");
    private static final ResourceLocation BRASS = Pyrion.id("block/forge/old_brass");
    private static final ResourceLocation IRON = Pyrion.id("block/forge/blued");
    private static final ResourceLocation WOOL = Pyrion.id("block/forge/cochineal");
    private static final ResourceLocation GLASS = Pyrion.id("block/tank_glass");
    private static final ResourceLocation GARNET = Pyrion.id("block/forge/pyrion");
    private static final float BED = AssemblyMotion.BED;
    private static final float CHEST_PAD = 1.25f;
    private static final float PIVOT = 39.6f;
    private static final float LINK_LENGTH = 9;
    private static final float NOZZLE = 4.75f;
    private static final float WINDING_RADIUS = 5.45f;

    // The hoop and its spokes rotate as a single cached mesh. Overlap the joins at
    // alternating depths, so even a grazing camera cannot see a seam between facets.
    private static final MachineAnimation.Part DRUM = (pose, vertices, light, overlay) -> {
        var hub = new WorkshopRenderer.Parts(pose.last(), vertices, light, overlay);
        hub.box(IRON, -1, -1, .9f, 1, 1, 3.5f);
        hub.box(WALNUT, -1.7f, -1.7f, -.75f, 1.7f, 1.7f, .9f);
        hub.box(BRASS, -1.4f, -1.4f, -1.1f, 1.4f, 1.4f, -.75f);
        hub.box(IRON, -.92f, -.92f, -1.34f, .92f, .92f, -1.1f);
        hub.box(GARNET, -.48f, -.48f, -1.55f, .48f, .48f, -1.34f);
        for (int i = 0; i < 16; ++i) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(22.5f * i));
            var rim = new WorkshopRenderer.Parts(pose.last(), vertices, light, overlay);
            float lip = (i & 1) * .045f;
            rim.box(IRON, -1.35f, 5.45f, -.72f-lip, 1.35f, 6.72f, .8f+lip);
            rim.box(BRASS, -1.26f, 5.78f, -.95f-lip, 1.26f, 6.3f, -.72f-lip);
            if ((i & 1) == 0) {
                rim.box(BRASS, -.34f, 1.5f, -.28f, .34f, 5.6f, .3f);
                rim.box(WALNUT, -.65f, 4.35f, -.5f, .65f, 5.45f, .5f);
                rim.box(BRASS, -.55f, 6.72f, -.49f, .55f, 7.16f, .55f);
            }
            // A single enamel index shows winding direction even on the eight identical spokes.
            if (i == 0) rim.box(GARNET, -.61f, 5.65f, -1.08f, .61f, 6.46f, -.95f);
            pose.popPose();
        }
    };
    private static final MachineAnimation.Part STRUT = MachineAnimation.Part.boxes(p -> {
        p.box(WALNUT, -1.06f, 0, -1.4f, 1.06f, 14, 1.4f);
        p.box(BRASS, -.25f, 1, -1.6f, .25f, 13, -1.4f);
        p.box(IRON, -1.35f, .5f, -1.7f, 1.35f, 1.6f, 1.7f);
        p.box(IRON, -1.35f, 12.4f, -1.7f, 1.35f, 13.5f, 1.7f);
    });
    private static final MachineAnimation.Part WEIGHT = MachineAnimation.Part.boxes(p -> {
        p.box(IRON, 59.45f, 0, 18, 62, 4.5f, 23.5f);
        p.box(BRASS, 59.25f, .35f, 17.75f, 62.2f, .95f, 23.75f);
        p.box(BRASS, 59.25f, 3.55f, 17.75f, 62.2f, 4.15f, 23.75f);
        p.box(WOOL, 59.85f, .95f, 17.9f, 61.6f, 3.55f, 18);
    });
    private static final MachineAnimation.Part RUNNER = MachineAnimation.Part.boxes(p -> {
        p.box(IRON, -2.75f, 15, 6.5f, 0, 16, 15.5f);
        p.box(BRASS, -2.45f, 16, 7.15f, -.35f, 16.45f, 14.85f);
        p.box(IRON, -2, 16.45f, 9.5f, -.8f, 18.9f, 12.5f);
        p.box(BRASS, -1.9f, 15.25f, 6.2f, -.9f, 15.75f, 6.5f);
    });
    private static final MachineAnimation.Part JAW = MachineAnimation.Part.boxes(p -> {
        p.box(WALNUT, -2.4f, 16.45f, 9, -.35f, 19.35f, 13);
        p.box(IRON, -2.7f, 19.35f, 8.75f, 0, 20.35f, 13.25f);
        p.box(WOOL, 0, 18.9f, 9.3f, .48f, 20.55f, 12.7f);
        p.box(BRASS, -2, 17, 8.7f, -.75f, 18.35f, 9);
        p.box(IRON, -1.65f, 17.4f, 8.55f, -1.1f, 17.95f, 8.7f);
    });
    private static final MachineAnimation.Part CARRIAGE = MachineAnimation.Part.boxes(p -> {
        p.box(IRON, -3, 40.25f, 12.8f, 3, 41.75f, 17.2f);
        p.box(BRASS, -2.6f, 40.65f, 12.4f, 2.6f, 41.18f, 12.8f);
    });
    private static final MachineAnimation.Part CROSSFEED = MachineAnimation.Part.boxes(p -> {
        p.box(IRON, -1.25f, 40, -1.35f, 1.25f, 40.47f, 1.35f);
        p.box(BRASS, -1.36f, 40.1f, -1.3f, 1.36f, 40.33f, 1.3f);
    });
    private static final MachineAnimation.Part SLIDE = MachineAnimation.Part.boxes(p -> {
        p.box(WALNUT, -1.45f, 38.4f, 13, 1.45f, 40.07f, 16);
        p.box(BRASS, -.75f, 38.85f, 12.25f, .75f, 40, 13);
    });
    private static final MachineAnimation.Part ELBOW = MachineAnimation.Part.boxes(p -> {
        p.box(IRON, 0, -.7f, -.75f, LINK_LENGTH, .7f, .75f);
        p.box(BRASS, 1.5f, -.22f, -.92f, 7.5f, .22f, -.75f);
        p.box(BRASS, 7.95f, -1.05f, -3.95f, 10.05f, 1.05f, .96f);
        p.box(IRON, 8.35f, -.65f, -4.12f, 9.65f, .65f, -3.95f);
    });
    private static final MachineAnimation.Part LINK = MachineAnimation.Part.boxes(p -> {
        p.box(WALNUT, 0, -.76f, -.72f, LINK_LENGTH, .76f, .72f);
        p.box(BRASS, 1.1f, -.3f, -.92f, 7.9f, .3f, -.72f);
        p.box(IRON, 7.98f, -1.02f, -1.16f, 10.02f, 1.02f, 1.16f);
        p.box(BRASS, 8.46f, -.54f, -1.32f, 9.54f, .54f, -1.16f);
    });
    private static final MachineAnimation.Part HEAD = MachineAnimation.Part.boxes(p -> {
        p.box(IRON, -1.32f, -1.8f, -1.15f, 1.32f, .78f, 1.15f);
        p.box(BRASS, -1.47f, -2.21f, -1.29f, 1.47f, -1.8f, 1.29f);
        p.box(WALNUT, -1, -2.55f, -.93f, 1, -2.21f, .93f);
        p.box(BRASS, -.56f, -.56f, -1.45f, .56f, .56f, -1.15f);
        p.box(IRON, -.28f, -.28f, -1.58f, .28f, .28f, -1.45f);
    });
    private static final MachineAnimation.Part QUILL = MachineAnimation.Part.boxes(p -> {
        p.box(BRASS, -.34f, 0, -.34f, .34f, .68f, .34f);
        p.box(IRON, -.72f, .68f, -.72f, .72f, 1.1f, .72f);
        p.box(GARNET, -.6f, 1.1f, -.6f, .6f, 2.5f, .6f);
    });
    private static final MachineAnimation.Part FINGER = MachineAnimation.Part.boxes(p -> {
        p.box(BRASS, -.22f, -1.45f, -.32f, .22f, .08f, .32f);
        p.box(IRON, -.31f, -1.68f, -.36f, .24f, -1.45f, .36f);
        p.box(BRASS, -.54f, -1.85f, -.25f, .12f, -1.68f, .25f);
    });
    private static final MachineAnimation.Part JAW_BAR = MachineAnimation.Part.boxes(p -> {
        p.box(IRON, -1.98f, 2, -.29f, 1.98f, 2.3f, .29f);
        for (int side = -1; side <= 1; side += 2) {
            float center = side * 1.78f;
            p.box(BRASS, center-.22f, 1.93f, -.43f, center+.22f, 2.37f, .43f);
        }
    });
    private static final MachineAnimation.Part SUPPORT = MachineAnimation.Part.boxes(p -> {
        p.box(IRON, -1.25f, 15.6f, 9.75f, 1.25f, 17.2f, 12.25f);
        p.box(BRASS, -3.25f, 17.2f, 9.1f, 3.25f, 17.7f, 12.9f);
        p.box(WOOL, -3, 17.7f, 9.25f, 3, BED, 12.75f);
    });
    private static final MachineAnimation.Part CHEST_REST = MachineAnimation.Part.boxes(p -> {
        p.box(WALNUT, -2, BED, 10, 2, BED+.75f, 12);
        p.box(WOOL, -2.8f, BED+.75f, 9.6f, 2.8f, BED+CHEST_PAD, 12.4f);
    });

    @Override public AABB getRenderBoundingBox(AssemblyTable table) {
        return new AABB(table.getBlockPos()).inflate(2);
    }

    @Override public void render(AssemblyTable table, float partial, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        var item = table.display();
        boolean instanced = RenderBackend.active(table.getLevel());
        var motion = instanced && item.isEmpty() ? null : motion(table, partial);
        if (!instanced) {
            animate(table, motion, pose, new MachineAnimation.Direct(buffers, light, overlay));
        }
        pose.pushPose();
        WorkshopRenderer.mount(table, pose);
        renderGlassware(table, pose, buffers, light, overlay);
        if (!item.isEmpty()) {
            if (motion.operation() != Operation.ASSEMBLE) renderModules(table, motion, pose, buffers, light, overlay);
            pose.translate(32, BED + motion.lift(), 11);
            if (table.working()) WorkshopEffects.contact(table, motion, pose, buffers);
            if (item.getItem() instanceof ArmorItem armor && SteelGear.isSteelArmor(armor)) {
                pose.mulPose(Axis.YP.rotationDegrees(motion.turn()));
                renderArmor(item, table.fitting(), motion, pose, buffers, light, overlay);
            } else {
                renderTool(table, motion, pose, buffers, light, overlay);
            }
        }
        pose.popPose();
    }

    private static AssemblyMotion.Pose motion(AssemblyTable table, float partial) {
        var operation = EquipmentAssembly.operation(table.display(), table.fitting());
        return AssemblyMotion.of(table.display()).sample(table.animationPhase(partial), operation);
    }

    private static void renderModules(AssemblyTable table, AssemblyMotion.Pose motion, PoseStack pose,
                                      MultiBufferSource buffers, int light, int overlay) {
        var passes = motion.kind().passes(motion.operation());
        var tray = new WorkshopRenderer.Parts(pose.last(),
                buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), light, overlay);
        for (int side = -1; side <= 1; side += 2) {
            float x = 32 + side * AssemblyMotion.TRAY_X;
            float z = 11 + AssemblyMotion.TRAY_Z;
            tray.box(WALNUT, x-1.8f, 14.9f, z-1.8f, x+1.8f, 16.32f, z+1.8f);
            tray.box(BRASS, x-1.97f, 16.32f, z-1.97f, x+1.97f, 16.55f, z+1.97f);
            tray.box(WOOL, x-1.6f, 16.55f, z-1.6f, x+1.6f, AssemblyMotion.TRAY_Y, z+1.6f);
        }
        if (motion.operation() != Operation.INSTALL) {
            transfer(table, GearModule.installed(table.display()), motion, 0, pose, buffers, light, overlay);
        }
        if (motion.operation() != Operation.REMOVE) {
            transfer(table, GearModule.installed(table.fitting()), motion, passes.length-2, pose, buffers, light, overlay);
        }
    }

    private static void transfer(AssemblyTable table, ItemStack module, AssemblyMotion.Pose motion, int pick,
                                 PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var passes = motion.kind().passes(motion.operation());
        var pickup = passes[pick];
        var release = passes[pick+1];
        var point = motion.phase() < pickup.start() ? pickup.from() : release.from();
        boolean tray = point.z() == AssemblyMotion.TRAY_Z;
        boolean carried = motion.phase() >= pickup.start() && motion.phase() <= release.end();
        float height = AssemblyMotion.MODULE_HEIGHT;
        float y = tray ? AssemblyMotion.TRAY_Y + height : BED + motion.lift() + point.y();
        var pos = carried ? motion.tip() : point;
        float size = 1;
        if (!tray && !carried) {
            size = motion.phase() < pickup.start()
                    ? AssemblyMotion.ease(motion.phase(),pickup.start()-.07f,pickup.start())
                    : 1-AssemblyMotion.ease(motion.phase(),release.end(),release.end()+.045f);
        }
        if (size <= .001f) return;
        pose.pushPose();
        pose.translate(32 + pos.x(), (carried ? pos.y() : y) - height + height*size*.5f, 11 + pos.z());
        pose.scale(3.4f, height*size, 3.4f);
        Minecraft.getInstance().getItemRenderer().renderStatic(module, ItemDisplayContext.NONE,
                light, overlay, pose, buffers, table.getLevel(), 0);
        pose.popPose();
    }

    private static void renderTool(AssemblyTable table, AssemblyMotion.Pose motion, PoseStack pose,
                                   MultiBufferSource buffers, int light, int overlay) {
        var item = motion.reveal() > 0 && !table.fitting().isEmpty() ? table.fitting() : table.display();
        var renderer = Minecraft.getInstance().getItemRenderer();
        var model = renderer.getModel(item, table.getLevel(), null, 0);
        // Resolve the held geometry without the player's hand offset or view rotation.
        pose.pushPose();
        var held = model.applyTransform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, pose, false);
        pose.popPose();
        if (motion.kind() == AssemblyMotion.SHIELD) {
            // Seat the handle in the pad and keep the shield face level for both rim passes.
            pose.translate(0, 2.2f, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.scale(12, 12, 12);
        } else {
            // Slide the grip under the module press as the clamps close.
            if (motion.kind() == AssemblyMotion.BOW && motion.operation() != Operation.ASSEMBLE) {
                pose.translate(0, 0, -5.25f * motion.grip());
            }
            pose.translate(0, .83f, 0);
            pose.mulPose(Axis.XP.rotationDegrees(motion.roll()));
            pose.mulPose(Axis.ZP.rotationDegrees(-45));
            pose.scale(15, 15, 15);
        }
        renderer.render(item, ItemDisplayContext.NONE, false, pose, buffers, light, overlay, held);
    }

    private static void renderGlassware(AssemblyTable table, PoseStack pose,
                                        MultiBufferSource buffers, int light, int overlay) {
        var parts = new WorkshopRenderer.Parts(pose.last(),
                buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), light, overlay);
        if (table.liquidFraction() > 0) {
            float top = 18.54f + 8.9f * table.liquidFraction();
            parts.warm(9).box(PyrionClient.STILL_TEXTURE, 4.95f, 18.52f, 11.3f, 11.05f, top-.16f, 17.25f);
            parts.warm(12).box(PyrionClient.STILL_TEXTURE, 4.95f, top-.16f, 11.3f, 11.05f, top, 17.25f);
        }
        for (int mark = 1; mark < 8; mark++) {
            float y = 18.5f + mark * 1.125f;
            float length = mark == 4 ? 1.55f : mark % 2 == 0 ? 1 : .55f;
            parts.box(BRASS, 10.75f-length, y-.085f, 10.65f, 10.75f, y+.085f, 10.9f);
        }
        var glass = new WorkshopRenderer.Parts(pose.last(),
                buffers.getBuffer(RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)), light, overlay);
        glass.box(GLASS, 4.75f, 18.51f, 10.95f, 11.25f, 27.49f, 17.64f);
    }

    // Keep the input on the server. Each side of the display changes only as its own pass finishes.
    private void renderArmor(ItemStack stack, ItemStack fitting, AssemblyMotion.Pose motion, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        var input = (ArmorItem) stack.getItem();
        var slot = input.getEquipmentSlot();
        boolean red = GearCharge.reinforced(stack) || (motion.reveal() > 0 && GearCharge.reinforced(fitting));
        boolean assembling = motion.operation() == Operation.ASSEMBLE
                && fitting.getItem() instanceof PyrionArmor result && result.getEquipmentSlot() == slot;
        if (slot == EquipmentSlot.HEAD) {
            float fit = assembling ? motion.reveal() : 0;
            pose.translate(0, .5f * (1-fit) * fit, 0);
            section(slot, 0, input instanceof PyrionArmor || fit > 0, red, pose, buffers, light, overlay);
            return;
        }
        if (slot != EquipmentSlot.FEET) {
            float fit = assembling ? motion.reveal() : 0;
            pose.pushPose();
            if (fit > 0) pose.translate(0, .3f * (1-fit), -.72f * (1-fit));
            section(slot, 0, input instanceof PyrionArmor || fit > 0, red, pose, buffers, light, overlay);
            pose.popPose();
        }
        for (int side = -1; side <= 1; side += 2) {
            int first = slot == EquipmentSlot.LEGS ? 1 : -1;
            float fit = assembling ? motion.fitted(side == first ? 0 : 1) : 0;
            float seating = fit > 0 ? 1-fit : 0;
            pose.pushPose();
            pose.translate(side * motion.spread(), 0, 0);
            if (slot == EquipmentSlot.CHEST) {
                // Swing the new shoulder plate inward around the cuff, then let its weight settle.
                pose.translate(side * 5.4f, .5f * seating, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(-side * 8 * seating));
                pose.translate(-side * 5.4f, 0, 0);
            } else {
                pose.translate(side * .32f * seating, .64f * seating, -.25f * seating);
            }
            section(slot, side, input instanceof PyrionArmor || fit > 0, red, pose, buffers, light, overlay);
            pose.popPose();
        }
    }

    private void section(EquipmentSlot slot, int side, boolean powered, boolean red, PoseStack pose,
                         MultiBufferSource buffers, int light, int overlay) {
        var variants = red ? reinforced : driven;
        var model = powered ? variants.computeIfAbsent(slot, key -> DrivenArmorModels.displayModel(key, red))
                : steel.computeIfAbsent(slot, SteelArmorModels::create);
        model.young = false;
        // Visibility also propagates to the powered model's recessed lights.
        model.setAllVisible(false);
        if (side == 0) {
            model.head.visible = slot == EquipmentSlot.HEAD;
            model.body.visible = slot != EquipmentSlot.HEAD;
        } else if (slot == EquipmentSlot.CHEST) {
            model.leftArm.visible = side < 0;
            model.rightArm.visible = side > 0;
        } else {
            model.leftLeg.visible = side < 0;
            model.rightLeg.visible = side > 0;
        }
        var texture = powered ? POWERED : slot == EquipmentSlot.LEGS ? LEGS : PLATE;
        float scale = slot == EquipmentSlot.CHEST ? .86f : .9f;
        float bottom = switch (slot) {
            case HEAD -> powered ? 0 : -1.33f;
            case CHEST -> powered ? 9.55f : 9.75f;
            case LEGS -> 18;
            default -> 24.1f;
        };
        pose.translate(0, bottom * scale + (slot == EquipmentSlot.CHEST ? CHEST_PAD : 0), 0);
        pose.scale(-16 * scale, -16 * scale, 16 * scale);
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.armorCutoutNoCull(texture)), light, overlay);
    }

    // Sparks and the cooling seam are tied to spindle travel, even after a stop or a speed change.
    static void animate(AssemblyTable table, float partial, PoseStack pose, MachineAnimation.Output output) {
        animate(table, motion(table, partial), pose, output);
    }

    private static void animate(AssemblyTable table, AssemblyMotion.Pose motion, PoseStack pose,
                                MachineAnimation.Output output) {
        pose.pushPose();
        WorkshopRenderer.mount(table, pose);
        rig(motion, table.display().getItem() instanceof ArmorItem, pose, output);
        pose.popPose();
    }

    static void rig(AssemblyMotion.Pose motion, boolean armor, PoseStack pose, MachineAnimation.Output output) {
        float travel = motion.depth() * 11;
        pose.pushPose();
        pose.translate(55.5f, 36.5f, 10.5f);
        // The right-hand cord rises with the counterweight. One radius of travel winds one radian.
        pose.mulPose(Axis.ZP.rotation(travel / WINDING_RADIUS));
        output.part(DRUM, pose);
        pose.popPose();
        pose.pushPose();
        pose.translate(51.8f, 28.4f, 21.5f);
        pose.mulPose(Axis.ZP.rotationDegrees(28));
        output.part(STRUT, pose);
        pose.popPose();
        pose.pushPose();
        pose.translate(0, 20 + travel, 0);
        output.part(WEIGHT, pose);
        pose.popPose();
        boolean chest = motion.kind() == AssemblyMotion.CHEST;
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(32 + side * motion.jaw(side), 0, 0);
            if (side > 0) {
                pose.translate(0, 0, 22);
                pose.mulPose(Axis.YP.rotationDegrees(180));
            }
            output.part(RUNNER, pose);
            pose.translate(0, motion.lift() + (chest ? .65f * motion.grip() : 0), 0);
            output.part(JAW, pose);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(32, motion.lift(), 11);
        pose.mulPose(Axis.YP.rotationDegrees(motion.turn()));
        pose.translate(0, 0, -11);
        if (motion.kind() == AssemblyMotion.LEGS || motion.kind() == AssemblyMotion.BOOTS) {
            for (int side = -1; side <= 1; side += 2) {
                pose.pushPose();
                pose.translate(side * (1.9f + motion.spread()), 0, 0);
                pose.scale(.48f, 1, 1);
                output.part(SUPPORT, pose);
                pose.popPose();
            }
        } else {
            if (!armor) pose.scale(.55f, 1, 1);
            output.part(SUPPORT, pose);
            if (chest) output.part(CHEST_REST, pose);
        }
        pose.popPose();
        arm(motion, pose, output);
    }

    private static void arm(AssemblyMotion.Pose motion, PoseStack pose, MachineAnimation.Output output) {
        // Solve from the tip back to the rail so pitching the wrist keeps the bit on the same spot.
        float pitch = motion.wrist() * Mth.DEG_TO_RAD;
        float length = Mth.lerp(Math.min(1, motion.depth()*2.7f), 3.7f, NOZZLE);
        float feed = motion.tip().z() - length * Mth.sin(pitch);
        pose.translate(32 + motion.tip().x(), 0, 0);
        output.part(CARRIAGE, pose);
        pose.pushPose();
        pose.translate(0, 0, 14 + feed*.5f);
        pose.scale(1, 1, 1 + Math.abs(feed)/2.7f);
        output.part(CROSSFEED, pose);
        pose.popPose();
        pose.translate(0, 0, feed);
        output.part(SLIDE, pose);
        float drop = PIVOT - length * Mth.cos(pitch) - motion.tip().y();
        float angle = (float) Math.toDegrees(Math.asin(Math.clamp(drop / (2 * LINK_LENGTH), -1f, 1f)));
        pose.translate(0, PIVOT, 14);
        pose.mulPose(Axis.ZP.rotationDegrees(180 + angle));
        output.part(ELBOW, pose);
        pose.translate(LINK_LENGTH, 0, -3);
        pose.mulPose(Axis.ZP.rotationDegrees(180 - 2 * angle));
        output.part(LINK, pose);
        pose.translate(LINK_LENGTH, 0, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        pose.mulPose(Axis.XP.rotation(-pitch));
        output.part(HEAD, pose);
        pose.translate(0, -length, 0);
        float spin = 180 * (motion.index() + motion.travel());
        if (motion.operation() == Operation.REMOVE || motion.operation() == Operation.SWAP && motion.index() < 2) spin = -spin;
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        output.part(QUILL, pose);
        float closure = motion.pressure();
        if (motion.operation() != Operation.ASSEMBLE) {
            // Close around the module at pickup and release only after it reaches its seat.
            output.part(JAW_BAR, pose);
            var passes = motion.kind().passes(motion.operation());
            int pickup = motion.index() - motion.index() % 2;
            var lift = passes[pickup];
            var seat = passes[pickup + 1];
            closure = AssemblyMotion.ease(motion.phase(), lift.start(), lift.end())
                    * (1 - AssemblyMotion.ease(motion.phase(), seat.start(), seat.end()));
        }
        float knuckle = motion.operation() == Operation.ASSEMBLE ? 1.06f : 1.78f;
        pose.translate(knuckle, 2.15f, 0);
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(17 * (1-closure)));
            if (motion.operation() != Operation.ASSEMBLE) pose.scale(1, 1.42f, 1);
            output.part(FINGER, pose);
            pose.popPose();
            pose.translate(-2 * knuckle, 0, 0);
            pose.mulPose(Axis.YP.rotationDegrees(180));
        }
    }
}

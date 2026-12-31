package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import dev.kansamu.fx.minecraft.FxCanvas;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import dev.kansamu.pyrion.EquipmentAssembly.Operation;

/** Twin Hands. The left jaw receives the spent core, the right one sets the replacement. */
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
    private static final ResourceLocation GARNET = Pyrion.id("block/forge/pivot");
    private static final ResourceLocation PULSE = Pyrion.id("block/forge/pulse");
    private static final ResourceLocation PATINA = Pyrion.id("block/forge/patina");
    private static final float BED = AssemblyMotion.BED;
    private static final float CHEST_PAD = 1.25f;
    private static final ResourceLocation HONEY = Pyrion.id("block/forge/honey");
    private static final ResourceLocation POST = Pyrion.id("block/forge/post");
    private static final ResourceLocation OAK = Pyrion.id("block/forge/heartwood");
    private static final ResourceLocation RED = Pyrion.id("block/forge/enamel");
    private static final ResourceLocation SATIN = Pyrion.id("block/forge/satin");
    private static final ResourceLocation BLUE = Pyrion.id("block/forge/steelblue");
    private static final ResourceLocation EDGE = Pyrion.id("block/forge/edge");
    private static final ResourceLocation PAGE = Pyrion.id("block/forge/vellum");
    private static final ResourceLocation GOLD = Pyrion.id("block/forge/gilt");
    private static final ResourceLocation LIGHT = Pyrion.id("block/forge/gleam");

    private static final int[] SIDES = {1, -1};

    private record V(double x, double y, double z) {
        V plus(V v) { return new V(x+v.x, y+v.y, z+v.z); }
        V minus(V v) { return new V(x-v.x, y-v.y, z-v.z); }
        V mul(double k) { return new V(x*k, y*k, z*k); }
        double dot(V v) { return x*v.x+y*v.y+z*v.z; }
        double length() { return Math.sqrt(dot(this)); }
        V unit() { return mul(1/length()); }
        V mix(V v, double k) { return plus(v.minus(this).mul(k)); }
    }

    // In model pixels. The same normalized work phase drives the arms, cores and light.
    private static final class TwinHands {
        static final double A = 14.6, B = 13.8, RISE = 7.25;
        record Hand(V base, V elbow, V wrist, double open) {}
        static double ease(double u, double a, double b) {
            double v = Math.clamp((u-a)/(b-a), 0, 1);
            return v*v*(3-2*v);
        }
        static double span(double u, double a, double b, double c, double d) { return ease(u, a, b)*(1-ease(u, c, d)); }
        static V cup(int s) { return new V(32+12*s, 17.82, 5.7); }
        static V seal() { return new V(32, 25.76, 5.24); }
        static V station(int s) { return new V(32+10.96*s, 26.2, 16.12); }
        static V core(int s, double u) {
            double p = s > 0 ? ease(u, 21, 36) : 1-ease(u, 46, 61);
            double h = p*p*(3-2*p);
            V a = seal().mix(cup(s), h);
            return new V(a.x, a.y+4*p*(1-p)*5.2, a.z-1.5*4*p*(1-p));
        }
        static Hand at(int s, double u, boolean exchange) {
            V home = station(s), work = home, high = new V(32+12.25*s, 31.72, 11.62);
            double spread = 1.54;
            if (exchange) {
                V above = new V(32, 30.25, 5.32), wait = new V(32+12*s, 25.6, 5.7);
                if (s == 1) {
                    work = home.mix(high, ease(u, 2, 8)).mix(above, ease(u, 8, 15)).mix(seal(), ease(u, 15, 19));
                    if (u >= 21) work = core(s, u).mix(wait, ease(u, 39, 46)).mix(home, ease(u, 46, 55));
                    spread += 1.16*span(u, 6, 14, 18, 21)+.38*span(u, 18, 21, 36, 39)+1.15*span(u, 36, 39, 45, 52);
                } else {
                    work = home.mix(wait, ease(u, 26, 36)).mix(cup(s), ease(u, 36, 43));
                    if (u >= 46) work = core(s, u).mix(above, ease(u, 65, 70)).mix(high, ease(u, 70, 76)).mix(home, ease(u, 76, 80));
                    spread += 1.16*span(u, 30, 38, 43, 46)+.38*span(u, 43, 46, 61, 64)+1.16*span(u, 61, 64, 71, 77);
                }
            } else {
                double d = s < 0 ? 0 : 14.8;
                V over = new V(32+5.64*s, 33.17, 10.4), press = new V(32+5.64*s, 30.10, 10.4);
                work = home.mix(high, ease(u, 2+.73*d, 10+.73*d)).mix(over, ease(u, 10+.73*d, 19+d))
                        .mix(press, ease(u, 19+d, 25+d)).mix(over, ease(u, 29+d, 34+d));
                spread += .79*span(u, 7+d, 18+d, 21+d, 26+d)-.62*span(u, 21+d, 26+d, 29+d, 34+d);
                if (s > 0) work = work.mix(high, ease(u, 49, 59)).mix(home, ease(u, 59, 67));
                else if (u >= 34) {
                    V perch = new V(32-8.2, 31.5, 12.5);
                    work = work.mix(perch, ease(u, 34, 41)).mix(new V(32, 31.3, 5.24), ease(u, 42, 53))
                          .mix(seal(), ease(u, 53, 59)).mix(new V(32, 31.5, 5.24), ease(u, 62, 68)).mix(high, ease(u, 68, 75)).mix(home, ease(u, 75, 80));
                    spread -= .75*span(u, 42, 56, 62, 72);
                }
            }
            // Offset the elbow toward the outside of its own bay. No forearm scaling.
            V pivot = new V(32+s*13.85, 23.25, 22.15);
            V wrist = work.plus(new V(0, RISE, 0)), delta = wrist.minus(pivot);
            double r = delta.length(), joint = (r*r+A*A-B*B)/(2*r);
            V axis = delta.unit(), pole = new V(s*.72, 1, .33);
            V up = pole.minus(axis.mul(axis.dot(pole))).unit();
            V elbow = pivot.plus(axis.mul(joint)).plus(up.mul(Math.sqrt(Math.max(0, A*A-joint*joint))));
            return new Hand(pivot, elbow, wrist, spread);
        }
    }

    private static final MachineAnimation.Part BOOK = MachineAnimation.Part.boxes(p -> {
        p.box(WOOL, -6.55f, -.45f, -5.2f, 6.55f, .34f, 5.2f);
        p.box(BRASS, -.65f, -.5f, -5.34f, .65f, .6f, 5.34f);
        for (int k = 0; k < 2; k++) {
            float x = k == 0 ? -6 : .27f;
            p.box(HONEY, x, .34f, -4.83f, x+5.73f, 1.1f, 4.84f);
            p.box(PAGE, x, 1.1f, -4.83f, x+5.73f, 1.37f, 4.84f);
            p.box(PAGE, x+.9f, 1.37f, -4.79f, x+4.65f, 1.62f, 4.79f);
            if (k == 0) {
                p.box(POST, -4.9f, 1.63f, -1, -1.7f, 1.7f, 1.9f);
                p.box(POST, -5.53f, 1.64f, .72f, -1.1f, 1.74f, 2.45f);
                p.box(PAGE, -3.91f, 1.75f, 1.46f, -2.67f, 1.79f, 2.48f);
                p.box(WOOL, -3.76f, 1.76f, -.2f, -2.91f, 1.8f, .66f);
                p.box(POST, -4.82f, 1.63f, -2.57f, -2.07f, 1.73f, -2.21f);
                continue;
            }
            for (int j = 0; j < 4; j++) {
                float d = 2.78f-j*1.39f;
                p.box(k == 1 && j == 0 ? WOOL : POST, x+1.15f, 1.62f, d, x+(j == 3 ? 3.19f : 4.37f), 1.69f, d+.3f);
            }
        }
        p.box(WOOL, 1.46f, 1.71f, -5.65f, 2.42f, 1.8f, -1.1f);
    });
    private static final MachineAnimation.Part BOOM = MachineAnimation.Part.boxes(p -> {
        p.box(BLUE, 0, -1.64f, -1.88f, 14.6f, 1.65f, 1.88f);
        p.box(WALNUT, 2.15f, -2.38f, -2.16f, 10.84f, 2.37f, 2.16f);
        p.box(PATINA, 3.28f, -2.58f, -2.23f, 9.67f, 2.58f, 2.23f);
        p.box(EDGE, 3.26f, 1.5f, -2.28f, 9.67f, 2.15f, 2.28f);
        p.box(BRASS, 2.3f, -2.46f, -2.3f, 3.26f, 2.45f, 2.3f);
        p.box(EDGE, 10.1f, -1.91f, -2.08f, 12.33f, 1.94f, 2.08f);
    });
    // A tapered vermilion vambrace. Broken gilt ridges carry the apron motif.
    private static final MachineAnimation.Part SLEEVE = MachineAnimation.Part.boxes(p -> {
        p.box(BLUE, 0, -1.35f, -1.55f, 13.8f, 1.35f, 1.55f);
        p.box(BRASS, 2.1f, -2.32f, -2.29f, 3.52f, 2.32f, 2.29f);
        p.box(RED, 3.5f, -2.15f, -2.14f, 7.62f, 2.16f, 2.14f);
        p.box(RED, 7.61f, -1.79f, -1.97f, 9.82f, 1.79f, 1.97f);
        p.box(SATIN, 3.6f, 1.43f, -2.18f, 7.53f, 2.24f, 2.18f);
        p.box(SATIN, 7.57f, 1.08f, -2.02f, 9.78f, 1.8f, 2.02f);
        p.box(EDGE, 9.8f, -1.66f, -1.76f, 11.71f, 1.65f, 1.76f);
        p.box(BRASS, 9.79f, -1.85f, -1.99f, 10.53f, 1.85f, 1.99f);
        p.box(HONEY, 4.86f, -.91f, -2.17f, 5.76f, -.29f, 2.17f);
        p.box(GOLD, 5.71f, -.29f, -2.2f, 6.92f, .30f, 2.2f);
        p.box(HONEY, 6.60f, .30f, -2.17f, 7.53f, .94f, 2.17f);
    });
    private static final MachineAnimation.Part DISC = MachineAnimation.Part.boxes(p -> {
        p.box(BLUE, -3.05f, -1.98f, -2.52f, 3.05f, 1.98f, 2.52f);
        p.box(BLUE, -1.98f, -3.03f, -2.5f, 1.98f, 3.03f, 2.5f);
        p.box(BRASS, -2.46f, -1.26f, -2.71f, 2.46f, 1.26f, 2.71f);
        p.box(BRASS, -1.47f, -2.34f, -2.72f, 1.47f, 2.34f, 2.72f);
        p.box(HONEY, -1.87f, -1.85f, -2.8f, 1.87f, 1.85f, 2.8f);
        p.box(GOLD, -1.32f, 1.2f, -2.85f, 1.32f, 1.91f, 2.85f);
        p.box(BLUE, -1.22f, -1.18f, -2.93f, 1.22f, 1.18f, 2.93f);
        p.box(GARNET, -.74f, -.76f, -3.07f, .74f, .76f, 3.07f);
    });
    // The outer cheek of the hinge carries a small raised setting.
    private static final MachineAnimation.Part HINGE = MachineAnimation.Part.boxes(p -> {
        p.box(BLUE, -3.05f, -1.98f, -2.52f, 3.05f, 1.98f, 2.52f);
        p.box(BLUE, -1.98f, -3.03f, -2.5f, 1.98f, 3.03f, 2.5f);
        p.box(BRASS, -2.46f, -1.26f, 2.4f, 2.46f, 1.26f, 2.71f);
        p.box(BRASS, -1.47f, -2.34f, 2.4f, 1.47f, 2.34f, 2.72f);
        p.box(BLUE, -1.2f, -1.2f, 2.62f, 1.2f, 1.2f, 2.9f);
        p.box(GARNET, -.74f, -.76f, 2.87f, .74f, .76f, 3.07f);
    });
    private static final MachineAnimation.Part CAP = MachineAnimation.Part.boxes(p -> {
        p.box(BLUE, -2.47f, -1.56f, -2.67f, 2.47f, 1.56f, 1.66f);
        p.box(BLUE, -1.53f, -2.43f, -2.69f, 1.53f, 2.43f, 1.65f);
        p.box(BRASS, -2.20f, -1.25f, -2.96f, 2.20f, 1.25f, -2.58f);
        p.box(BRASS, -1.28f, -2.15f, -2.98f, 1.28f, 2.15f, -2.60f);
        p.box(HONEY, -1.75f, -1.74f, -3.02f, 1.75f, 1.74f, -2.62f);
        p.box(GOLD, -1.25f, 1.48f, -3.06f, 1.25f, 2.13f, -2.94f);
        p.box(BLUE, -1.47f, -1.45f, -3.13f, 1.47f, 1.45f, -3.01f);
        p.box(GARNET, -1.14f, -.72f, -3.35f, 1.14f, .72f, -3.11f);
        p.box(GARNET, -.72f, -1.16f, -3.37f, .72f, 1.16f, -3.12f);
        p.box(RED, -.72f, -.67f, -3.43f, .72f, .67f, -3.35f);
        p.box(PULSE, .08f, .28f, -3.49f, .69f, .91f, -3.36f);
        p.box(SATIN, -.68f, -1.03f, -3.40f, -.12f, -.67f, -3.36f);
    });
    private static V setting(V elbow, int s) {return elbow.plus(new V(s*1.85, .46, 0)); }
    private static final MachineAnimation.Part PALM = MachineAnimation.Part.boxes(p -> {
        p.box(BLUE, -2.13f, -1.62f, -1.89f, 2.13f, 1.2f, 1.91f);
        p.box(BLUE, -1.47f, -1.47f, -1.96f, 1.47f, 1.83f, 1.97f);
        p.box(RED, -1.75f, -.84f, -2.12f, 1.75f, .65f, 2.08f);
        p.box(RED, -1.12f, -1.44f, -2.13f, 1.12f, 1.26f, 2.1f);
        p.box(HONEY, -2.2f, -2.19f, -1.6f, 2.2f, -1.49f, 1.61f);
        p.box(BLUE, -1.67f, -2.54f, -1.34f, 1.67f, -2.19f, 1.38f);
        p.box(GARNET, -.36f, -.37f, -2.24f, .36f, .28f, 2.2f);
        p.box(BLUE, -2.78f, -3.36f, -1.15f, 2.78f, -2.54f, 1.14f);
    });
    private static final MachineAnimation.Part TINE = MachineAnimation.Part.boxes(p -> {
        p.box(BRASS, -.62f, -4.15f, -1.23f, .77f, -2.7f, 1.22f);
        p.box(BLUE, -.28f, -5.07f, -.91f, 1.05f, -4.15f, .94f);
        p.box(BLUE, .05f, -6.45f, -.82f, 1.17f, -5.07f, .82f);
        p.box(EDGE, -.22f, -7.1f, -.82f, .9f, -6.45f, .82f);
        p.box(GOLD, -.62f, -7.55f, -.7f, .49f, -7.1f, .7f);
    });
    private static void put(PoseStack ps, MachineAnimation.Output out, MachineAnimation.Part part, V a, double scale) {
        ps.pushPose();
        ps.translate(a.x(), a.y(), a.z());
        ps.scale((float)scale, (float)scale, (float)scale);
        out.part(part, ps);
        ps.popPose();
    }

    private static void link(PoseStack ps, MachineAnimation.Output out, MachineAnimation.Part part, V a, V b) {
        V d = b.minus(a);
        ps.pushPose();
        ps.translate(a.x(), a.y(), a.z());
        align(ps, part, d);
        out.part(part, ps);
        ps.popPose();
    }

    private static void align(PoseStack ps, MachineAnimation.Part part, V d) {
        if (part == BOOM) {
            ps.mulPose(Axis.ZP.rotation((float)Math.atan2(d.y(), d.x())));
            ps.mulPose(Axis.YP.rotation((float)-Math.atan2(d.z(), Math.hypot(d.x(), d.y()))));
        } else {
            ps.mulPose(Axis.YP.rotation((float)-Math.atan2(d.z(), d.x())));
            ps.mulPose(Axis.ZP.rotation((float)Math.atan2(d.y(), Math.hypot(d.x(), d.z()))));
        }
    }

    private static void arms(AssemblyMotion.Pose motion, PoseStack ps, MachineAnimation.Output out) {
        for (int s : SIDES) {
            var h = TwinHands.at(s, motion.phase()*80, motion.operation() != Operation.ASSEMBLE);
            put(ps, out, DISC, h.base(), .89);
            link(ps, out, BOOM, h.base(), h.elbow());
            put(ps, out, HINGE, h.elbow(), 1);
            put(ps, out, CAP, setting(h.elbow(), s), 1);
            link(ps, out, SLEEVE, h.elbow(), h.wrist());
            put(ps, out, PALM, h.wrist(), 1);
            for (int k = -1; k <= 1; k += 2) {
                ps.pushPose();
                ps.translate(h.wrist().x()+k*h.open(), h.wrist().y(), h.wrist().z());
                if (k < 0) ps.mulPose(Axis.YP.rotationDegrees(180));
                out.part(TINE, ps);
                ps.popPose();
            }
        }
    }

    private static final MachineAnimation.Part RUNNER = MachineAnimation.Part.boxes(p -> {
        p.box(WALNUT, -2.9f, 14.65f, 8, -.1f, 15.62f, 14);
        p.box(POST, -2.28f, 15.6f, 9, -.42f, 18.7f, 13);
    });
    private static final MachineAnimation.Part JAW = MachineAnimation.Part.boxes(p -> {
        p.box(OAK, -2.7f, 16.3f, 8.7f, -.3f, 18.8f, 13.3f);
        p.box(HONEY, -2.2f, 18.8f, 8.9f, -.43f, 19.46f, 13.1f);
        p.box(WOOL, -1.65f, 19.46f, 9.25f, .23f, 20.05f, 12.75f);
        p.box(WOOL, -.65f, 17.7f, 9.24f, .24f, 19.46f, 12.76f);
    });
    private static final MachineAnimation.Part SUPPORT = MachineAnimation.Part.boxes(p -> {
        p.box(IRON, -1.8f, 14.95f, 9.52f, 1.8f, 17.2f, 12.48f);
        p.box(HONEY, -3.25f, 17.05f, 9.1f, 3.25f, 17.7f, 12.9f);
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
        illuminate(table, motion, pose, buffers, light, overlay);
        if (!item.isEmpty()) {
            if (motion.operation() != Operation.ASSEMBLE) renderModules(table, motion, pose, buffers, light, overlay);
            pose.translate(32, BED + motion.lift(), 11);
            if (table.working() && motion.operation() == Operation.ASSEMBLE) {
                stitch(table, motion, pose, buffers);
                if (!(item.getItem() instanceof ArmorItem)) WorkshopEffects.contact(table, motion, pose, buffers);
            }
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
        float phase = table.display().isEmpty() ? 0 : table.animationPhase(partial);
        return AssemblyMotion.of(table.display()).sample(phase, operation);
    }

    private static void renderModules(AssemblyTable table, AssemblyMotion.Pose motion, PoseStack pose,
                                      MultiBufferSource buffers, int light, int overlay) {
        var tray = new WorkshopRenderer.Parts(pose.last(),
                buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), light, overlay);
        for (int side = -1; side <= 1; side += 2) {
            float x = 32 + side * AssemblyMotion.TRAY_X;
            float z = 11 + AssemblyMotion.TRAY_Z;
            tray.box(WALNUT, x-1.8f, 14.62f, z-1.8f, x+1.8f, 16.32f, z+1.8f);
            tray.box(side > 0 ? IRON : HONEY, x-1.97f, 16.32f, z-1.97f, x+1.97f, 16.55f, z+1.97f);
            tray.box(side > 0 ? WALNUT : WOOL, x-1.6f, 16.55f, z-1.6f, x+1.6f, AssemblyMotion.TRAY_Y, z+1.6f);
        }
        if (motion.operation() != Operation.INSTALL) {
            transfer(table, GearModule.installed(table.display()), motion, 0, pose, buffers, light, overlay);
        }
        if (motion.operation() != Operation.REMOVE) {
            transfer(table, GearModule.installed(table.fitting()), motion, 1, pose, buffers, light, overlay);
        }
    }

    static void sampleCore(ItemStack module, AssemblyMotion.Pose motion, int pick, PoseStack pose,
                           MultiBufferSource buffers, int light, int overlay) {
        transfer(null, module, motion, pick, pose, buffers, light, overlay);
    }

    private static void transfer(AssemblyTable table, ItemStack module, AssemblyMotion.Pose m, int pick,
                                 PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (module.isEmpty()) return;
        boolean old = pick == 0 && m.operation() != Operation.INSTALL;
        double u = m.phase()*80;
        int s = old ? 1 : -1;
        float scale = (float)(old ? TwinHands.ease(u, 13, 18) : 1-TwinHands.ease(u, 62, 66));
        if (scale < .001f) return;
        V c = TwinHands.core(s, u);
        float carried = (float)(old ? TwinHands.span(u, 14, 20, 34, 38) : TwinHands.span(u, 43, 47, 61, 66));
        float rest = (float)(old ? TwinHands.ease(u, 30, 36) : 1-TwinHands.ease(u, 46, 52));
        if (table != null && table.working()) {
            var fx = canvas(table, pose, buffers);
            int tint = old ? 0xff9e3b : 0xa7baff;
            double contact = old ? 21 : 61;
            float pulse = (float)TwinHands.span(u, contact-5, contact, contact+1, contact+7);
            if (pulse > 0) strike(fx, c.x(), c.y(), c.z()-.75f, (float)(u-contact+5)/13, pulse, tint);
            if (carried > .05f) {
                fx.light(PyrionEffects.GLOW, c.x(), c.y(), c.z()+.5f, 9.8f, tint, carried*.89f);
                for (int i = 0; i < 4; i++) {
                    V b = TwinHands.core(s, u-i*.92);
                    if (b.minus(c).length() < .8) continue;
                    fx.light(PyrionEffects.STAR, b.x(), b.y(), b.z(), 2.15f-.28f*i, tint, .91f*carried);
                }
            }
        }
        pose.pushPose();
        pose.translate(c.x(), c.y(), c.z());
        pose.mulPose(Axis.XP.rotationDegrees(31*rest));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        float radius = scale*(4.16f+.23f*carried);
        pose.scale(radius, scale*(3.97f-1.38f*rest), radius);
        Minecraft.getInstance().getItemRenderer().renderStatic(module, ItemDisplayContext.NONE, light, overlay, pose, buffers,
                table == null ? Minecraft.getInstance().level : table.getLevel(), 0);
        pose.popPose();
    }

    private static FxCanvas canvas(AssemblyTable table, PoseStack ps, MultiBufferSource buf) {
        return new FxCanvas(ps, buf, PyrionEffects.WORKSHOP, 180-table.getBlockState().getValue(WorkshopFrame.FACING).toYRot(),
                PyrionEffects.distance(table.getBlockPos().getCenter()));
    }

    private static void strike(FxCanvas fx, double x, double y, double z, float t, float pulse, int tint) {
        fx.light(PyrionEffects.GLOW, x, y, z, 10, tint, pulse);
        fx.light(PyrionEffects.STAR, x, y, z-.07, 4.4f, 0xfff4c8, pulse);
        for (int i = 0; i < 7; i++) {
            double a = (i+.15)*Math.PI*2/7, r = (1.3+4.5*t)*(i%2 == 0 ? 1 : .77);
            double dx = r*Math.cos(a), dy = r*Math.sin(a);
            fx.light(PyrionEffects.STAR, x+dx, y+dy, z-.33, 1.49f, tint, pulse);
            if (i%2 == 0) fx.light(PyrionEffects.GLOW, x+dx*.82, y+dy*.82, z-.3, 2.5f, tint, pulse*.84f);
        }
    }

    private static void stitch(AssemblyTable table, AssemblyMotion.Pose m, PoseStack pose, MultiBufferSource buffers) {
        var fx = canvas(table, pose, buffers);
        double u = m.phase()*80;
        for (int i = 0; i < 3; i++) {
            double at = i == 0 ? 28 : i == 1 ? 43 : 61;
            float k = (float)TwinHands.span(u, at-5, at, at+1, at+7);
            if (k < .01f) continue;
            strike(fx, i == 0 ? -5.64 : i == 1 ? 5.64 : 0, i == 2 ? 6.1 : 10.6, i == 2 ? -6.2 : -2.75, (float)(u-at+5)/12, k, 0xffb341);
        }
        float k = (float)TwinHands.span(u, 52, 60, 62, 68);
        if (k > .01f) for (int s : SIDES) {
            fx.ribbon(PyrionEffects.INK, r -> new Vec3(s*(1-r)*6, 10.8-4.56*r+1.2*Math.sin(Math.PI*r), -3-r*3.1), 0, TwinHands.ease(u, 52, 60), .82f, 0xffcc6b, k);
        }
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

    // Duration is in normalized motion samples. A spark travels with the armature, never in screen space.
    private record Beat(int side, double from, double hit, double end) {}
    private static final Beat[] FIT = {new Beat(-1, 8, 28, 34), new Beat(1, 24, 43, 49), new Beat(-1, 42, 61, 68)};
    private static final Beat[] SWAP = {new Beat(1, 3, 21, 28), new Beat(-1, 29, 46, 50), new Beat(-1, 46, 61, 69)};
    private static void illuminate(AssemblyTable table, AssemblyMotion.Pose m, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (m == null || table.display().isEmpty() || !table.working() || table.liquidFraction() <= 0) return;
        sampleLight(m, ps, buf, light, overlay);
        boolean swap = m.operation() != Operation.ASSEMBLE;
        double u = m.phase()*80;
        var beats = swap ? SWAP : FIT;
        var fx = canvas(table, ps, buf);
        for (var b : beats) {
            if (u <= b.from || u >= b.end) continue;
            var h = TwinHands.at(b.side, u, swap);
            double t = (u-b.from)/(b.hit-b.from);
            var c = setting(h.elbow(), b.side);
            float root = (float)TwinHands.span(t, 0, .09, .18, .39), knee = (float)TwinHands.span(t, .29, .46, .59, .85);
            float hand = (float)TwinHands.span(u, b.hit-4.5, b.hit-1, b.hit+.5, b.end);
            glint(fx, h.base(), h.elbow(), true, (t-.055)/.38);
            glint(fx, h.elbow(), h.wrist(), false, (t-.49)/.386);
            if (root > 0) fx.light(PyrionEffects.GLOW, h.base().x(), h.base().y(), h.base().z()-2.90, 7.2f, 0xff583c, root*.8f);
            if (knee > 0) fx.light(PyrionEffects.GLOW, c.x(), c.y(), c.z()-4.14, 9.2f, 0xff5438, knee*.81f);
            if (knee > .3f) fx.light(PyrionEffects.GLOW, c.x(), c.y(), c.z()-4.12, 3.5f, 0xffdf97, knee*.87f);
            if (hand > 0) fx.light(PyrionEffects.GLOW, h.wrist().x(), h.wrist().y(), h.wrist().z()-2.38, 7.3f, 0xff7449, .75f*hand);
        }
    }

    static void sampleLight(AssemblyMotion.Pose m, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        boolean swap = m.operation() != Operation.ASSEMBLE;
        double u = m.phase()*80;
        var beats = swap ? SWAP : FIT;
        for (var b : beats) {
            if (u <= b.from || u >= b.end) continue;
            var h = TwinHands.at(b.side, u, swap);
            double t = (u-b.from)/(b.hit-b.from);
            var p = new WorkshopRenderer.Parts(ps.last(), buf.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), light, overlay);
            double root = TwinHands.span(t, 0, .09, .22, .45), knee = TwinHands.span(t, .29, .44, .66, .94);
            double hand = TwinHands.span(u, b.hit-4.5, b.hit-1, b.hit+1, b.end);
            var cap = setting(h.elbow(), b.side);
            if (root > .01) jewel(p, h.base(), 0, root);
            if (knee > .01) jewel(p, cap, 1, knee);
            if (hand > .01) jewel(p, h.wrist(), 2, hand);
            inlay(ps, buf, light, overlay, h.base(), h.elbow(), BOOM, (t-.055)/.38);
            inlay(ps, buf, light, overlay, h.elbow(), h.wrist(), SLEEVE, (t-.49)/.386);
        }
    }

    private static void glint(FxCanvas fx, V a, V b, boolean upper, double travel) {
        if (travel < -.04 || travel > 1.12) return;
        V d = b.minus(a).unit();
        V up, front;
        if (upper) {
            up = new V(-d.y(), d.x(), 0).unit();
            front = new V(d.z()*up.y(), -d.z()*up.x(), -Math.hypot(d.x(), d.y()));
        } else {
            double r = Math.hypot(d.x(), d.z());
            up = new V(-d.y()*d.x()/r, r, -d.y()*d.z()/r);
            front = new V(-d.z()/r, 0, d.x()/r).mul(d.x() > 0 ? -1 : 1);
        }
        double k = Math.clamp(travel, 0, 1);
        V q = a.plus(d.mul(upper ? 2.95+8.38*k : 3.87+5.51*k)).plus(front.mul(2.64)).plus(up.mul(upper ? 0 : -1.02+1.95*k));
        float strength = (float)TwinHands.span(travel, -.04, .12, .89, 1.12);
        fx.light(PyrionEffects.GLOW, q.x(), q.y(), q.z(), 7f, 0xff5e32, .84f*strength);
        fx.light(PyrionEffects.GLOW, q.x(), q.y(), q.z(), 3.3f, 0xffde7c, .87f*strength);
    }

    private static void jewel(WorkshopRenderer.Parts p, V q, int joint, double level) {
        float x = (float)q.x(), y = (float)q.y(), z = (float)q.z()-(joint == 1 ? 3.52f : joint == 0 ? 2.78f : 2.27f);
        float r = joint == 1 ? 1.13f : joint == 0 ? .65f : .41f;
        var lit = p.warm((float)(7+8*level));
        var tone = level > .32 ? PULSE : RED;
        if (joint == 1) {
            lit.box(tone, x-r, y-.72f, z, x+r, y+.72f, z+.19f);
            lit.box(tone, x-.72f, y-r, z-.02f, x+.72f, y+r, z+.14f);
        } else lit.box(tone, x-r, y-r, z, x+r, y+r, z+.09f);
        if (level > .48) lit.box(level > .77 ? LIGHT : GOLD, x-.41f*r, y-.39f*r, z-.05f, x+.52f*r, y+.52f*r, z+.01f);
        if (level > .89 && joint == 1) lit.box(LIGHT, x+.2f, y+.44f, z-.07f, x+.64f, y+.86f, z);
    }
    // Run the leading amber edge over the patinated arm and over the existing gilt feather.
    private static void inlay(PoseStack ps, MultiBufferSource buf, int light, int overlay, V a, V b, MachineAnimation.Part part, double travel) {
        if (travel < -.06 || travel > 1.69) return;
        ps.pushPose();
        ps.translate(a.x(), a.y(), a.z());
        align(ps, part, b.minus(a));
        var p = new WorkshopRenderer.Parts(ps.last(), buf.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), light, overlay);
        boolean upper = part == BOOM;
        int count = upper ? 10 : 8;
        for (int i = 0; i < count; i++) {
            double age = travel*(count-1)-i;
            if (age < -.53 || age > 5.8) continue;
            float x = upper ? 2.55f+i*.93f : 3.5f+i*.79f;
            float y = upper ? 0f : (i < 2 ? -.96f : i == 2 ? -.55f : i <= 4 ? 0f : i == 5 ? .48f : .88f);
            float z = upper ? (i == 0 ? 2.38f : i < 8 ? 2.29f : 2.20f) : (i <= 5 ? 2.26f : 2.12f);
            float width = upper ? .93f : .79f;
            float r = age < 1 ? .51f : age < 3 ? .45f : .30f;
            var color = age < .76 ? LIGHT : age < 1.82 ? GOLD : age < 4.7 ? PULSE : SATIN;
            var lit = p.warm(age < 3 ? 15 : age < 4.2 ? 12 : 8);
            for (int sign = -1; sign <= 1; sign += 2) {
                float low = sign == 1 ? z-.33f : -z;
                lit.box(color, x, y-r, low, x+width, y+r, low+.33f);
                if (age >= -.5 && age <= 1.45) {
                    float edge = sign == 1 ? z : z*sign-.04f;
                    lit.box(PULSE, x, y-r-.18f, edge, x+width, y-r, edge+.04f);
                    lit.box(PULSE, x, y+r, edge, x+width, y+r+.18f, edge+.04f);
                }
            }
        }
        ps.popPose();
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
            float length = mark == 4 ? 1.55f : mark % 2 == 0 ? 1 : .34f;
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

    // Deterministic display from the synchronized work phase.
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
        pose.pushPose();
        pose.translate(55, 19.38f, 14.3f);
        pose.mulPose(Axis.XP.rotationDegrees(-37));
        output.part(BOOK, pose);
        pose.popPose();
        arms(motion, pose, output);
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
            if (motion.kind() == AssemblyMotion.OTHER) pose.scale(1.42f, 1, 1.42f);
            else if (!armor) pose.scale(.55f, 1, 1);
            output.part(SUPPORT, pose);
            if (chest) output.part(CHEST_REST, pose);
        }
        pose.popPose();
    }
}

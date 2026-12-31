package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** A lit workshop in model pixels. Only states are retained, so resource reloads pick up fresh models. */
final class WorkshopJeiScene {
    private static final int LIGHT = LightTexture.FULL_BRIGHT;
    private static final int OVERLAY = OverlayTexture.NO_OVERLAY;
    private static final ResourceLocation WATER = Pyrion.id("block/alchemy/tide");
    private static final ResourceLocation EMBER = Pyrion.id("block/forge/ember");
    private final BlockState[] cells;
    private final int width;
    private final int depth;
    private final int center;
    private final float pitch;
    private final float scale;
    private final int middleY;

    WorkshopJeiScene(Block station) {
        BlockState state = station.defaultBlockState();
        if (station instanceof WorkshopFrame frame) {
            width = frame.width;
            depth = frame.depth;
            cells = new BlockState[frame.count()];
            for (int i = 0; i < cells.length; i++) {
                cells[i] = state.setValue(frame.cellProperty(), i).setValue(WorkshopFrame.LIT, true);
            }
        } else if (station instanceof KilnBlock || station instanceof SteelFurnaceBlock) {
            width = 3;
            depth = 2;
            cells = new BlockState[SteelFurnaceBlock.CELLS];
            for (int i = 0; i < cells.length; i++) {
                cells[i] = state.setValue(SteelFurnaceBlock.CELL, i).setValue(SteelFurnaceBlock.LIT, true);
            }
        } else {
            width = depth = 1;
            cells = new BlockState[] { state };
        }
        center = width == 4 ? 104 : 89;
        pitch = station instanceof MechanicalBrewPot || station == Blocks.CAULDRON || station instanceof Apothecary ? 32 : 19;
        scale = switch (width) {
            case 4 -> .73f;
            case 3 -> .94f;
            default -> station instanceof BenchAnvil ? 1.62f : 1.84f;
        };
        middleY = station instanceof BenchAnvil ? 13 : cells.length / (width * depth) * 8;
    }

    void draw(GuiGraphics graphics, int cycleMillis, Consumer<Frame> animation) {
        float phase = (Util.getMillis() % cycleMillis) / (float) cycleMillis;
        arrow(graphics, width == 4 ? 131 : width == 3 ? 119 : 114, phase);
        graphics.flush();
        var pose = graphics.pose();
        var buffers = graphics.bufferSource();
        pose.pushPose();
        try {
            pose.translate(center, 30, 80);
            pose.scale(scale, -scale, scale);
            pose.mulPose(Axis.XP.rotationDegrees(pitch));
            pose.mulPose(Axis.YP.rotationDegrees(154));
            pose.translate(-width * 8, -middleY, -depth * 8);
            var output = new MachineAnimation.Direct(buffers, LIGHT, OVERLAY);
            pose.pushPose();
            pose.scale(16, 16, 16);
            for (int i = 0; i < cells.length; i++) {
                pose.pushPose();
                pose.translate(i % width, i / (width * depth), i / width % depth);
                output.block(cells[i], pose);
                pose.popPose();
            }
            pose.popPose();
            animation.accept(new Frame(pose, buffers, output, phase));
            buffers.endBatch();
        } finally {
            pose.popPose();
        }
    }

    private static void arrow(GuiGraphics graphics, int start, float phase) {
        int end = 142;
        int filled = start + Math.round(Mth.clamp(phase / .86f, 0, 1) * (end - start));
        int active = 0xffaf512d, idle = 0xff6c8879;
        int tip = Math.min(filled, end - 2);
        if (tip > start) graphics.fill(start, 29, tip, 31, active);
        if (tip < end - 2) graphics.fill(tip, 29, end - 2, 31, idle);
        for (int i = 0; i < 5; i++) {
            int x = end - 6 + i;
            int color = x < filled ? active : idle;
            graphics.fill(x, 25 + i, x + 2, 27 + i, color);
            graphics.fill(x, 33 - i, x + 2, 35 - i, color);
        }
    }

    record Frame(PoseStack pose, MultiBufferSource buffers, MachineAnimation.Direct output, float phase) {
        private WorkshopRenderer.Parts parts() {
            var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
            return new WorkshopRenderer.Parts(pose.last(), vertices, LIGHT, OVERLAY);
        }

        private void item(ItemStack stack, float x, float y, float z, float size, float tilt) {
            if (stack.isEmpty() || size < .1f) return;
            pose.pushPose();
            pose.translate(x, y, z);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.mulPose(Axis.ZP.rotationDegrees(tilt));
            pose.scale(size, size, size);
            var client = Minecraft.getInstance();
            client.getItemRenderer().renderStatic(stack, ItemDisplayContext.GUI, LIGHT, OVERLAY,
                    pose, buffers, client.level, 0);
            pose.popPose();
        }

        void hammer(ItemStack metal, ItemStack hammer, int hits) {
            float tick = phase * hits * SmithingHammer.CYCLE;
            var stroke = AnvilRenderer.HammerStroke.sample(tick);
            float lift = stroke.lift() + .24f * stroke.rebound();
            item(metal, 8, 14, 8, 6, 0);
            item(hammer, 3, 18 + 3 * lift - .7f * stroke.impact(), 8, 15, 119 - 55 * lift + 30 * stroke.impact());
            sparks(8, 15, 8, (tick % SmithingHammer.CYCLE - SmithingHammer.IMPACT) / 4);
        }

        void wash(ItemStack ore, ItemStack crystal) {
            float dip = Mth.sin(phase * Mth.PI);
            float water = 13 - 3 * phase;
            parts().box(WATER, 2, 4, 2, 14, water, 14);
            item(phase < .5f ? ore : crystal, 8, water + 6 - dip * 8, 8, 9, dip * 35);
            bubbles(water, 8, 8);
        }

        void melt() {
            var parts = parts();
            parts.hearth(phase, false);
            parts.retort(phase, true);
            sparks(16, 9, 2, phase * 3 % 1);
        }

        void steel(boolean red) {
            WorkshopRenderer.steel(pose, parts(), phase * 720, phase, true, true, 0, red);
            WorkshopRenderer.bell(pose, output, phase);
        }

        void forge(ForgingPlan plan, ItemStack input) {
            // The handle atlas has four 22-tile strokes followed by the recovery.
            // Keep billet compression and sparks on the same contact as the moving die.
            int duration = 4 * 22;
            float tick = phase * (duration + 10);
            int tile = (int) tick;
            float work = Math.min(tick / duration, 1);
            int stage = WorkshopMotion.strikes(work, duration);
            float elapsed = stage == 0 ? 10 : Math.max(0, tick - stage * 22);
            var profile = ForgeWorkpiece.Profile.sample(stage, elapsed, work, duration);
            float height = profile.height(plan.operation);
            float angle = WorkshopRenderer.heavyAngle(tile, plan.operation, height);
            WorkshopRenderer.drawCoupling(pose, output, phase * 720, WorkshopMotion.clutchTravel(work, duration, true));
            var piece = new ForgeWorkpiece(parts(), profile);
            switch (plan.operation) {
                case ROLLING -> piece.press();
                case INLAY -> piece.inlay();
                case ASSEMBLY -> piece.assemble();
                case FITTING -> piece.fit();
                case GENERIC -> item(input, WorkshopMotion.BILLET_X, WorkshopMotion.BILLET_Y, 16, 8, 0);
            }
            sparks(WorkshopMotion.BILLET_X, WorkshopMotion.ANVIL_Y + height, 14, elapsed / 6);
            var strike = new WorkshopRenderer.Strike(work, plan.operation, profile, true, angle);
            WorkshopRenderer.charge(strike, pose, buffers, OVERLAY, tile);
            WorkshopRenderer.hammer(pose, output, angle);
        }

        void assemble(ItemStack gear, EquipmentAssembly.Operation operation, ItemStack incoming, ItemStack returned) {
            var motion = AssemblyMotion.of(gear).sample(phase, operation);
            item(gear, 32, AssemblyMotion.BED + motion.lift() + 5, 11, 13, motion.turn());
            AssemblyRenderer.rig(motion, gear.getItem() instanceof ArmorItem, pose, output);
            AssemblyRenderer.sampleLight(motion, pose, buffers, LIGHT, OVERLAY);
            if (!returned.isEmpty()) AssemblyRenderer.sampleCore(returned, motion, 0, pose, buffers, LIGHT, OVERLAY);
            if (!incoming.isEmpty()) AssemblyRenderer.sampleCore(incoming, motion, 1, pose, buffers, LIGHT, OVERLAY);
        }

        void brew(Apothecary.Contents pot) {
            if (pot.mechanical()) {
                pose.translate(24, 0, 8);
                ApothecaryRenderer.retort(pot, pose, buffers, LIGHT, OVERLAY, phase, true);
            } else {
                pose.translate(8, 0, 8);
                ApothecaryRenderer.kettle(pot, 0, pose, buffers, LIGHT, OVERLAY, 0, phase, true);
            }
        }

        private void bubbles(float y, float x, float z) {
            var parts = parts();
            for (int i = 0; i < 3; i++) {
                float age = (2 * phase + i / 3f) % 1;
                float dx = x + 2.6f * Mth.cos(2.1f * i);
                float dy = y + 5 * age;
                float dz = z + 2.6f * Mth.sin(2.1f * i);
                float r = .48f * (1 - age);
                parts.box(WATER, dx - r, dy, dz - r, dx + r, dy + 2 * r, dz + r);
            }
        }

        private void sparks(float x, float y, float z, float age) {
            if (age < 0 || age >= 1) return;
            var parts = parts();
            for (int i = 0; i < 5; i++) {
                float dx = x + (i - 2) * 6 * age;
                float dy = y + (24 + (i % 2) * 12) * age * (1 - age);
                float dz = z - (4 + i) * age;
                float r = .93f * (1 - age);
                parts.box(EMBER, dx - r, dy, dz - r, dx + r, dy + 2 * r, dz + r);
            }
        }
    }
}

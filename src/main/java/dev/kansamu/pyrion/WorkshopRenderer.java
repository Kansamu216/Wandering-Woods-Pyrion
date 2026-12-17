package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/** Moving parts in the same north-facing, 16 units/block coordinate system as the shell. */
final class WorkshopRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
    private static final ResourceLocation EMBER = material("ember");
    private static final ResourceLocation COALS = material("hot_coal");
    private static final ResourceLocation STEEL = material("steel_edge");
    private static final ResourceLocation DARK = material("indigo");
    private static final ResourceLocation COPPER = material("copper");
    private static final ResourceLocation GOLD = material("stud");
    private static final ResourceLocation GARNET = material("pyrion");
    private static final ResourceLocation LEATHER = material("mill_wine");
    private static final ResourceLocation IVORY = material("ivory_slip");

    private static ResourceLocation material(String name) {
        return Pyrion.id("block/forge/" + name);
    }

    // The player's world and camera can be paused or thousands of blocks from a Ponder scene.
    static int previewTime(BlockEntity unit) {
        var level = unit.getLevel();
        if (level == Minecraft.getInstance().level || !Pyrion.withCreate()) return -1;
        return WorkshopPonder.previewTime(level);
    }

    private record Piece(WorkshopParts.Part shape, ResourceLocation texture, int faces) {}

    private static final Piece[] BELL = prepare(WorkshopParts.BELL);
    private static final Piece[] HAMMER = prepare(WorkshopParts.HAMMER);
    private static final Piece[] RAM = prepare(WorkshopParts.RAM);

    private static Piece[] prepare(WorkshopParts.Part[] shapes) {
        var masks = WorkshopFaces.bake(shapes);
        var pieces = new Piece[shapes.length];
        for (int i = 0; i < shapes.length; i++) {
            pieces[i] = new Piece(shapes[i], material(shapes[i].material()), masks[i]);
        }
        return pieces;
    }

    // Keep the moving silhouette visible beyond the default four-chunk cutoff.
    @Override public int getViewDistance() { return 128; }

    @Override public AABB getRenderBoundingBox(T entity) {
        var state = entity.getBlockState();
        if (state.getBlock() instanceof WorkshopFrame frame) {
            var front = state.getValue(WorkshopFrame.FACING);
            var root = entity.getBlockPos();
            var first = frame.location(root, front, 0);
            var last = frame.location(root, front, frame.count() - 1);
            return new AABB(first).minmax(new AABB(last)).inflate(.025);
        }
        if (entity instanceof SteelFurnace || entity instanceof Kiln) {
            var front = state.getValue(SteelFurnaceBlock.FACING);
            var pos = entity.getBlockPos();
            return new AABB(SteelFurnaceBlock.location(pos, front, 0)).minmax(new AABB(SteelFurnaceBlock.location(pos, front, 17))).inflate(.03);
        }
        return new AABB(entity.getBlockPos()).inflate(1, 2, 1);
    }

    private static final MachineAnimation.Part BELL_MODEL = MachineAnimation.Part.boxes(parts -> drawPieces(parts, BELL));
    private static final MachineAnimation.Part HAMMER_MODEL = MachineAnimation.Part.boxes(parts -> drawPieces(parts, HAMMER));
    private static final MachineAnimation.Part RAM_MODEL = MachineAnimation.Part.boxes(hammer -> {
        drawPieces(hammer, RAM);
        hammer.box(STEEL, 26, 23, 9.2f, 27, 25, 22.8f);
        hammer.box(GOLD, 26.4f, 23.4f, 8.6f, 27.6f, 24.6f, 9.2f);
        hammer.box(GOLD, 26.4f, 23.4f, 22.8f, 27.6f, 24.6f, 23.4f);
    });
    private static final MachineAnimation.Part SOCKET = MachineAnimation.Part.boxes(port -> {
        port.box(DARK, -5, -5, -4, 5, 5, .15f);
        port.box(COPPER, -4, -3, .15f, 4, 3, .62f);
        port.box(COPPER, -3, -4, .15f, 3, -3, .62f);
        port.box(COPPER, -3, 3, .15f, 3, 4, .62f);
        port.box(LEATHER, -3, -3, .64f, 3, 3, .82f);
        port.box(GARNET, -2, -2, .82f, 2, 2, .91f);
        port.box(IVORY, -1, 4.7f, .16f, 1, 5.7f, .5f);
        port.box(IVORY, -2, 3.7f, .65f, -1, 4.7f, .9f);
        port.box(IVORY, 1, 3.7f, .65f, 2, 4.7f, .9f);
    });

    static int mount(BlockEntity entity, PoseStack pose) {
        var state = entity.getBlockState();
        var front = state.getValue(KilnBlock.FACING);
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - front.toYRot()));
        pose.scale(1f / 16, 1f / 16, 1f / 16);
        int offset = state.getBlock() instanceof WorkshopFrame frame ? frame.anchor * 16 + 8 : 24;
        pose.translate(-offset, 0, -8);
        return offset;
    }

    private static float bellLift(float phase) {
        return 3 * (1 - Parts.smooth((phase - .08f) / .24f) * Parts.smooth((.92f - phase) / .18f));
    }

    private record Strike(float phase, ForgingPlan.Operation operation, ForgeWorkpiece.Profile profile,
                          boolean striking, float angle) {
        static Strike sample(ForgingTable table, float partialTick) {
            float phase = table.animationPhase(partialTick);
            float elapsed = table.sinceImpact(partialTick);
            var operation = table.operation(elapsed);
            int stage = table.stage(phase, elapsed);
            boolean striking = phase > 0 || elapsed < 1;
            var profile = ForgeWorkpiece.Profile.sample(stage, elapsed, phase, table.animationDuration());
            float height = striking ? profile.height(operation) : WorkshopMotion.BILLET_Y - WorkshopMotion.ANVIL_Y;
            float angle = table.hammerAngle(phase, elapsed, height);
            if (striking) {
                float leverage = switch (operation) {
                    case INLAY -> .36f;
                    case FITTING -> .58f;
                    case ASSEMBLY -> .78f;
                    default -> 1f;
                };
                if (angle > WorkshopMotion.REST) angle = WorkshopMotion.REST + (angle - WorkshopMotion.REST) * leverage;
            }
            return new Strike(phase, operation, profile, striking, angle);
        }
    }

    static void animate(BlockEntity entity, float partialTick, PoseStack pose, MachineAnimation.Output output) {
        pose.pushPose();
        int offset = mount(entity, pose);
        if (entity instanceof SteelFurnace furnace) {
            fluidSocket(pose, output, 48, 24, 90, false);
            pose.translate(0, bellLift(furnace.animationPhase(partialTick)), 0);
            output.part(BELL_MODEL, pose);
        } else if (entity instanceof ForgingTable table) {
            fluidSocket(pose, output, offset, 32, 0, false);
            float angle = Strike.sample(table, partialTick).angle();
            pose.translate(WorkshopMotion.PIN_X, WorkshopMotion.PIN_Y, 16);
            pose.mulPose(Axis.ZP.rotationDegrees(angle));
            pose.translate(-WorkshopMotion.PIN_X, -WorkshopMotion.PIN_Y, -16);
            output.part(HAMMER_MODEL, pose);
            pose.translate(WorkshopMotion.WRIST_X, WorkshopMotion.PIN_Y, 16);
            pose.mulPose(Axis.ZP.rotationDegrees(WorkshopMotion.wristCorrection(angle)));
            pose.translate(-WorkshopMotion.WRIST_X, -WorkshopMotion.PIN_Y, -16);
            output.part(RAM_MODEL, pose);
        } else if (entity instanceof Kiln) {
            fluidSocket(pose, output, 0, 8, -90, true);
            fluidSocket(pose, output, 48, 8, 90, true);
            fluidSocket(pose, output, 24, 32, 0, true);
        }
        pose.popPose();
    }

    @Override public void render(T entity, float partialTick, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        if (!MachineVisual.active(entity)) {
            animate(entity, partialTick, pose, new MachineAnimation.Direct(buffers, light, overlay));
        }
        var state = entity.getBlockState();
        boolean active = state.getValue(KilnBlock.LIT);
        Direction front = state.getValue(KilnBlock.FACING);
        pose.pushPose();
        mount(entity, pose);
        var parts = new Parts(pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)), light, overlay);
        if (entity instanceof SteelFurnace furnace) {
            float angle = inputAngle(furnace, front, partialTick);
            drawBellows(pose, parts, angle);
            drawHub(pose, parts, angle, 0);
            float phase = furnace.animationPhase(partialTick);
            float lift = bellLift(phase);
            parts.box(STEEL, 21, 25+lift, 11, 27, 29, 17);
            int layers = furnace.trayLayers();
            if (active) parts.hearth(phase, true);
            if (furnace.hasIron()) parts.infuse(phase, active, layers);
            for (int layer = 0; layer < layers; layer++) {
                parts.billet(12 + layer * 1.75f, 2, 1, 1, furnace.redOutput());
            }
            if (active) WorkshopEffects.hearth(furnace, phase, partialTick, furnace.hasIron(), pose, buffers);
        } else if (entity instanceof ForgingTable table) {
            var strike = Strike.sample(table, partialTick);
            if (strike.striking()) {
                workpiece(new ForgeWorkpiece(parts, strike.profile()), table, strike.operation(), pose, buffers, light, overlay);
            } else if (!table.displayOutput().isEmpty()) {
                boolean machine = table.displayOutput().getItem() instanceof net.minecraft.world.item.BlockItem;
                if (!machine || strike.profile().elapsed() >= 5) {
                    sample(table, table.displayOutput(), WorkshopMotion.BILLET_X, 16, machine ? 15 : 11, pose, buffers, light, overlay);
                }
            } else {
                ingredients(table, pose, buffers, light, overlay);
            }
            // The work clock can predict the next lift for one frame after the shaft disappears.
            float shaftAngle = inputAngle(table, front, partialTick);
            float engagement = WorkshopMotion.clutchTravel(strike.phase(), table.animationDuration(), active && table.inputConnected());
            drawCoupling(pose, parts, shaftAngle, engagement);
            drawLinkage(pose, parts, strike.angle());
            float elapsed = strike.profile().elapsed();
            if (elapsed > 0 && elapsed < 7) {
                pose.pushPose();
                pose.translate(WorkshopMotion.BILLET_X, WorkshopMotion.BILLET_Y, WorkshopMotion.BILLET_Z);
                PyrionEffects.workshop(PyrionEffects.HAMMER, elapsed / 7, pose, buffers, 180 - front.toYRot(), 1);
                pose.popPose();
            }
        } else if (entity instanceof Kiln kiln) {
            var outlet = kiln.directSide();
            if (outlet != null) drawShortPipe(pose, parts, front, outlet);
            float phase = kiln.animationPhase(partialTick);
            if (active) parts.hearth(phase, false);
            float retained = kiln.retainedFraction();
            if (retained > 0) parts.sightGlass(retained);
            else if (kiln.hasCrystal()) parts.retort(phase, active);
            if (active) WorkshopEffects.hearth(kiln, phase, partialTick, retained <= 0 && kiln.hasCrystal(), pose, buffers);
        }
        pose.popPose();
    }

    // Raise the coupling above the touching base plates so it remains visible from both fronts.
    private static void drawShortPipe(PoseStack pose, Parts parts, Direction front, Direction side) {
        pose.pushPose();
        if (side == front.getOpposite()) {
            pose.translate(24, 8, 32);
        } else {
            boolean right = side == front.getClockWise();
            pose.translate(right ? 48 : 0, 8, 8);
            pose.mulPose(Axis.YP.rotationDegrees(right ? 90 : -90));
        }
        var pipe = new Parts(pose.last(), parts.out(), parts.light(), parts.overlay());
        pipe.box(COPPER, -2, 3, -5, 2, 9, -1);
        pipe.box(COPPER, -2, 3, 1, 2, 9, 5);
        pipe.box(COPPER, -2, 9, -5, 2, 13, 5);
        pipe.box(DARK, -2.5f, 8.5f, -4, 2.5f, 13.5f, -2);
        pipe.box(DARK, -2.5f, 8.5f, 2, 2.5f, 13.5f, 4);
        pipe.box(GARNET, -2.25f, 8.75f, -1, 2.25f, 13.25f, 1);
        pose.popPose();
    }

    // The collar is centred on the pipe face. The chevron points down for intake, up for discharge.
    private static void fluidSocket(PoseStack pose, MachineAnimation.Output output, int x, int z, int yaw, boolean discharge) {
        pose.pushPose();
        pose.translate(x, 8, z);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        if (!discharge) pose.mulPose(Axis.ZP.rotationDegrees(180));
        output.part(SOCKET, pose);
        pose.popPose();
    }

    private static float inputAngle(WorkshopMachine machine, Direction front, float partialTick) {
        var level = machine.getLevel();
        var outward = front.getCounterClockWise();
        var shaft = machine.getBlockPos().relative(outward, 2);
        if (level == null || !level.isLoaded(shaft)
                || MechanicalDrive.owner(level, shaft.relative(outward.getOpposite()), outward.getOpposite()) != machine) return machine.holdInput();
        float degrees;
        if (level.getBlockEntity(shaft) instanceof DriveRotor unit) {
            var state = level.getBlockState(shaft);
            if (!DriveBlock.feeds(state, outward.getAxis())) return machine.holdInput();
            degrees = unit.angle(partialTick);
        } else if (Pyrion.withCreate()) {
            degrees = CreateCoupling.degrees(level, shaft, outward);
        } else return machine.holdInput();
        return machine.trackInput(WorkshopMotion.localInputAngle(outward, degrees));
    }

    // Side elevation uses local Z for depth along the shaft, with negative depth inside the case.
    private static void drawBellows(PoseStack pose, Parts base, float angle) {
        var link = WorkshopMotion.bellows(angle);
        pose.pushPose();
        pose.mulPose(Axis.YN.rotationDegrees(90));
        var side = new Parts(pose.last(), base.out(), base.light(), base.overlay());
        float y = link.sliderY();
        // The moving lower board squeezes three leather folds against a fixed outlet.
        side.box(STEEL, 6, y - .7f, -2.9f, 20, y + .7f, -1.32f);
        side.box(DARK, 7, y + .7f, -2.75f, 19, y + 1.25f, -.75f);
        float fold = (30 - y - 1.25f) / 3;
        for (int i = 0; i < 3; i++) {
            float start = y + 1.25f + i * fold;
            float ridge = start + fold * .54f;
            side.box(LEATHER, 7, start, -2.75f, 19, ridge, -.72f);
            side.box(DARK, 7.75f, ridge, -2.6f, 18.25f, start + fold, -1.05f);
        }
        bar(pose, side, 8, 8, link.pinZ(), link.pinY(), -.56f, -.18f, .86f, COPPER);
        bar(pose, side, link.pinZ(), link.pinY(), 11, y, -1.14f, -.76f, .55f, STEEL);
        side.box(GOLD, link.pinZ() - .68f, link.pinY() - .68f, -1.32f,
                link.pinZ() + .68f, link.pinY() + .68f, -.06f);
        side.box(COPPER, 10.2f, y - .65f, -1.47f, 11.8f, y + .65f, -.58f);
        // End the input stub at the crank. The rod sweeps behind it at bottom dead centre.
        side.box(STEEL, 7.15f, 7.15f, -.18f, 8.85f, 8.85f, 0);
        pose.popPose();
    }

    private static void drawCoupling(PoseStack pose, Parts base, float shaftAngle, float engagement) {
        // A dark timber shoe carries the brass seat. The pale key marks one turn of the input wheel.
        base.box(DARK, .86f, 3, 3, 2, 13, 13);
        base.box(COPPER, .64f, 4, 4, .86f, 12, 12);
        base.box(STEEL, .02f, 5, 5, .64f, 11, 11);
        drawHub(pose, base, shaftAngle, engagement);

        // A fork rides outside the swept rim. The ivory latch travels along the front guide.
        base.box(DARK, .2f, 11, 2.25f, 5, 12, 4.25f);
        base.box(COPPER, .2f, 12, 2.75f, 5, 12.55f, 3.75f);
        float fork = 2.45f - 2.25f * engagement;
        base.box(GOLD, fork, 12.55f, 2.65f, fork + 1.65f, 13.2f, 4.1f);
        base.box(IVORY, fork, 11.25f, 1.92f, fork + 1.65f, 13.2f, 2.65f);
        base.box(COPPER, fork, 12.55f, 4.1f, fork + .75f, 13.2f, 7.9f);
        base.box(DARK, fork, 11.9f, 7.9f, fork + .75f, 13.2f, 8.7f);
    }

    private static void drawHub(PoseStack pose, Parts base, float shaftAngle, float engagement) {
        pose.pushPose();
        pose.translate(0, 8, 8);
        pose.mulPose(Axis.XP.rotationDegrees(shaftAngle));
        var wheel = new Parts(pose.last(), base.out(), base.light(), base.overlay());
        wheel.box(DARK, -.78f, -3, -3, -.56f, 3, 3);
        wheel.box(COPPER, -.78f, -4, -2, -.56f, -3, 2);
        wheel.box(COPPER, -.78f, 3, -2, -.56f, 4, 2);
        wheel.box(COPPER, -.78f, -2, -4, -.56f, 2, -3);
        wheel.box(COPPER, -.78f, -2, 3, -.56f, 2, 4);
        wheel.box(IVORY, -.88f, 2, -.65f, -.78f, 4, .65f);
        wheel.box(STEEL, -.56f, -2, -2, .02f, 2, 2);
        float slide = .42f * engagement;
        wheel.box(GOLD, -.12f - slide, -2.55f, -2.55f, .01f - slide, 2.55f, 2.55f);
        pose.popPose();
    }

    private static void drawLinkage(PoseStack pose, Parts base, float angle) {
        var link = WorkshopMotion.linkage(angle);
        float x = WorkshopMotion.HUB_X, y = WorkshopMotion.HUB_Y;
        // Front take-off from the lower bearing. Each moving layer has its own depth.
        base.box(DARK, .45f, 5, 3.04f, 5, 11, 6);
        base.box(STEEL, x - 1, y - 1, 2.65f, x + 1, y + 1, 3.12f);
        base.box(STEEL, 8.25f, 23.25f, 2.62f, 9.75f, 24.75f, 3.08f);
        bar(pose, base, x, y, link.crankX(), link.crankY(), 1.48f, 2.78f, 1.02f, COPPER);
        bar(pose, base, WorkshopMotion.PIN_X, WorkshopMotion.PIN_Y, link.heelX(), link.heelY(),
                1.48f, 2.78f, .95f, DARK);
        bar(pose, base, link.crankX(), link.crankY(), link.heelX(), link.heelY(), .54f, 1.4f, .52f, STEEL);
        pin(base, link.crankX(), link.crankY());
        pin(base, link.heelX(), link.heelY());
        base.box(GOLD, 8.4f, 23.4f, 1.22f, 9.6f, 24.6f, 1.5f);
    }

    private static void pin(Parts parts, float x, float y) {
        parts.box(COPPER, x - .83f, y - .83f, .31f, x + .83f, y + .83f, 1.8f);
        parts.box(DARK, x - .45f, y - .45f, .14f, x + .45f, y + .45f, .32f);
    }

    private static void bar(PoseStack pose, Parts base, float x, float y, float endX, float endY,
                            float front, float rear, float halfWidth, ResourceLocation texture) {
        float dx = endX - x, dy = endY - y;
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.mulPose(Axis.ZP.rotation((float) Math.atan2(-dx, dy)));
        var part = new Parts(pose.last(), base.out(), base.light(), base.overlay());
        part.box(texture, -halfWidth, -halfWidth * .55f, front, halfWidth,
                (float) Math.hypot(dx, dy) + halfWidth * .55f, rear);
        pose.popPose();
    }

    private static void workpiece(ForgeWorkpiece piece, ForgingTable table, ForgingPlan.Operation operation,
                                   PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        switch (operation) {
            case ROLLING -> piece.press();
            case INLAY -> piece.inlay();
            case ASSEMBLY -> piece.assemble();
            case FITTING -> {
                sample(table, table.sample(0), 42, 16, 9, pose, buffers, light, overlay);
                piece.fit();
            }
            case GENERIC -> ingredients(table, pose, buffers, light, overlay);
        }
    }

    private static void ingredients(ForgingTable table, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        int count = 0;
        for (int i = 0; i < ForgingTable.OUTPUT; i++) if (!table.sample(i).isEmpty()) count++;
        float size = count > 2 ? 4 : 6;
        float x = WorkshopMotion.BILLET_X - (count - 1) * size / 2;
        for (int i = 0; i < ForgingTable.OUTPUT; i++) {
            if (table.sample(i).isEmpty()) continue;
            sample(table, table.sample(i), x, 16, size, pose, buffers, light, overlay);
            x += size;
        }
    }

    private static void sample(ForgingTable table, net.minecraft.world.item.ItemStack sample, float x, float z, float size,
                               PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (sample.isEmpty()) return;
        pose.pushPose();
        boolean block = sample.getItem() instanceof net.minecraft.world.item.BlockItem;
        pose.translate(x, WorkshopMotion.ANVIL_Y + (block ? size * .33 : size / 32), z);
        if (!block) pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(size, size, size);
        Minecraft.getInstance().getItemRenderer().renderStatic(sample, net.minecraft.world.item.ItemDisplayContext.FIXED,
                light, overlay, pose, buffers, table.getLevel(), 0);
        pose.popPose();
    }

    private static void drawPieces(Parts parts, Piece[] pieces) {
        for (var piece : pieces) {
            if (piece.faces() == 0) continue;
            var part = piece.shape();
            parts.box(piece.texture(), part.x(), part.y(), part.z(), part.maxX(), part.maxY(), part.maxZ(), piece.faces());
        }
    }

    record Parts(PoseStack.Pose transform, VertexConsumer out, int light, int overlay) {
        private static float smooth(float t) {
            float u = Math.clamp(t, 0f, 1f);
            return u * u * (3 - 2 * u);
        }

        Parts warm(float minimum) {
            return new Parts(transform, out, WorkshopGlow.light(light, minimum), overlay);
        }

        // A recessed bed behind the grate. Only the exposed north face needs another quad.
        void hearth(float phase, boolean blast) {
            double cycle = phase * Math.PI * 2;
            float heat = (float)(.5 + .32 * Math.sin(2 * cycle) + .18 * Math.sin(5 * cycle));
            int front = WorkshopFaces.bit(Direction.NORTH);
            if (blast) {
                float injection = WorkshopMotion.injection(phase, true);
                for (int slot = 0; slot < 4; slot++) {
                    float x = 16 + 4 * slot;
                    warm(12 + heat + injection).box(COALS, x, 8, .96f, x+3, 10, 1, front);
                    warm(13 + injection).box(EMBER, x+.3f, 8.2f, .91f, x+2.7f, 8.55f+.28f*heat, .96f, front);
                }
            } else {
                warm(13 + heat).box(COALS, 10, 6, 2.96f, 24, 13, 3, front);
                for (int i = 0; i < 4; i++) {
                    float x = 11 + i * 3;
                    float flicker = .45f + .32f * (float)Math.sin(3*cycle + i*1.9);
                    warm(14 + heat).box(EMBER, x, 6.6f, 2.91f, x+1.94f, 7.2f+flicker, 2.96f, front);
                }
            }
        }

        // Share the final profile with the ingot waiting for pickup on the tray.
        void billet(float floor, float z, float penetration, float cooled, boolean red) {
            float edge = 5 * penetration;
            if (edge < 5) {
                box(STEEL, 19, floor, z-1.75f, 24-edge, floor+1, z+1.75f);
                box(STEEL, 24+edge, floor, z-1.75f, 29, floor+1, z+1.75f);
            }
            if (edge > 0) box(red ? LEATHER : DARK, 24-edge, floor, z-1.75f, 24+edge, floor+1, z+1.75f);
            box(red ? COPPER : STEEL, 20, floor+1, z-1.5f, 28, floor+1.5f, z+1.5f);
            float seam = 3 * penetration - 2 * cooled;
            if (seam > 0) {
                warm(7 + 6 * (1 - cooled)).box(GARNET, 24-seam, floor+1.5f, z-1, 24+seam, floor+1.75f, z+1);
            }
        }

        void infuse(float phase, boolean running, int layers) {
            float slide = 4 * (1 - smooth(phase / .16f)) - 12 * smooth((phase - .78f) / .16f);
            float floor = 17 - (5 - 1.75f * layers) * smooth((phase - .94f) / .06f);
            float width = WorkshopMotion.infusedWidth(phase);
            billet(floor, 14+slide, width / 3, running ? smooth((phase - .68f) / .24f) : 1, false);
            float stream = WorkshopMotion.injection(phase, running);
            if (stream > .01f) {
                float base = floor + (width > 0 ? 1.75f : 1.5f);
                warm(11 + 3 * stream).box(PyrionClient.FLOWING_TEXTURE, 24-stream, base, 14-stream, 24+stream, 20, 14+stream);
            }
        }

        void sightGlass(float fraction) {
            if (fraction > 0) box(GARNET, 38.25f, 9, 5.85f, 41.75f, 9 + 10 * fraction, 6);
        }

        void retort(float phase, boolean running) {
            float r = 3.5f * (1 - smooth(phase / .73f));
            if (r > .05f) {
                float shoulder = 35 + r * 1.3f;
                warm(running ? 9 + 4 * smooth(phase / .5f) : 7).box(GARNET, 22-r, 35, 10-r, 22+r, shoulder, 10+r);
                warm(running ? 9 + 3 * smooth(phase / .5f) : 7).box(GARNET, 22-r*.72f, shoulder, 10-r*.72f, 22+r*.72f, 35+r*1.7f, 10+r*.72f);
                box(IVORY, 22-r*.35f, 35+r*1.7f, 10-r*.35f, 22+r*.35f, 35+r*2, 10+r*.35f);
            }
            warm(running ? 10 : 7).sightGlass(smooth((phase - .42f) / .52f));
            if (!running || phase <= .32f || phase >= .94f) return;
            // The leading edge crosses the lip before the drop. Drain in the same direction.
            float head = smooth((phase - .32f) / .06f);
            float tail = smooth((phase - .84f) / .06f);
            if (head > tail) {
                warm(12).box(PyrionClient.FLOWING_TEXTURE, 32+8*tail, 28, 11, 32+8*head, 28.7f, 15);
            }
            float fall = smooth((phase - .38f) / .04f);
            float drain = smooth((phase - .90f) / .04f);
            if (fall > drain) {
                warm(13).box(PyrionClient.FLOWING_TEXTURE, 39, 28-4*fall*fall, 12, 40, 28-4*drain*drain, 14);
            }
        }


        void box(ResourceLocation texture, float x, float y, float z, float X, float Y, float Z) {
            box(texture, x, y, z, X, Y, Z, -1);
        }

        private void box(ResourceLocation texture, float x, float y, float z, float X, float Y, float Z, int mask) {
            var sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(texture);
            int brightness = texture.equals(GARNET) || texture == PyrionClient.FLOWING_TEXTURE || texture == PyrionClient.STILL_TEXTURE
                    ? LightTexture.pack(Math.max(7, LightTexture.block(light)), LightTexture.sky(light)) : light;
            if ((mask & WorkshopFaces.bit(Direction.NORTH)) != 0) face(sprite, brightness, Direction.NORTH, X,Y,z, x,Y,z, x,y,z, X,y,z);
            if ((mask & WorkshopFaces.bit(Direction.SOUTH)) != 0) face(sprite, brightness, Direction.SOUTH, x,Y,Z, X,Y,Z, X,y,Z, x,y,Z);
            if ((mask & WorkshopFaces.bit(Direction.WEST)) != 0) face(sprite, brightness, Direction.WEST, x,Y,z, x,Y,Z, x,y,Z, x,y,z);
            if ((mask & WorkshopFaces.bit(Direction.EAST)) != 0) face(sprite, brightness, Direction.EAST, X,Y,Z, X,Y,z, X,y,z, X,y,Z);
            if ((mask & WorkshopFaces.bit(Direction.UP)) != 0) face(sprite, brightness, Direction.UP, x,Y,z, X,Y,z, X,Y,Z, x,Y,Z);
            if ((mask & WorkshopFaces.bit(Direction.DOWN)) != 0) face(sprite, brightness, Direction.DOWN, x,y,Z, X,y,Z, X,y,z, x,y,z);
        }

        private void face(TextureAtlasSprite sprite, int brightness, Direction normal,
                          float x, float y, float z, float X, float Y, float Z,
                          float a, float b, float c, float A, float B, float C) {
            float u = (Math.abs(X-x) + Math.abs(Z-z)) / 16;
            float v = (Math.abs(b-Y) + Math.abs(c-Z)) / 16;
            vertex(sprite, brightness, normal, x,y,z, 0,0);
            vertex(sprite, brightness, normal, A,B,C, 0,v);
            vertex(sprite, brightness, normal, a,b,c, u,v);
            vertex(sprite, brightness, normal, X,Y,Z, u,0);
        }

        private void vertex(TextureAtlasSprite sprite, int brightness, Direction normal,
                            float x, float y, float z, float u, float v) {
            out.addVertex(transform.pose(), x, y, z).setColor(-1).setUv(sprite.getU(Math.min(1, u)), sprite.getV(Math.min(1, v)))
                    .setOverlay(overlay).setLight(brightness)
                    .setNormal(transform, normal.getStepX(), normal.getStepY(), normal.getStepZ());
        }
    }
}

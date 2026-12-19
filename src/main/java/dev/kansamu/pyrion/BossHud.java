package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Monster;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class BossHud {
    private static final Map<UUID, Monster> bosses = new HashMap<>();
    private static final int INK = 0xff27202a;
    private static final int BRONZE = 0xffb98955;
    private static final int GOLD = 0xfff5d69b;
    private static final int HINT_TICKS = 60;
    private static Component hint;
    private static float opacity;
    private static int bottom;

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, Pyrion.id("encounter_hint"), BossHud::drawHint);
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide()) return;
        var entity = event.getEntity();
        if (entity instanceof CrownStag || entity instanceof ForgeGolem || entity instanceof LossaGuardian) {
            bosses.put(entity.getUUID(), (Monster)entity);
        }
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) bosses.remove(event.getEntity().getUUID(), event.getEntity());
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) bosses.clear();
    }

    // Use the tracked encounter, independent of the HUD, camera direction and which player is targeted.
    @SubscribeEvent
    public static void arenaImpact(ViewportEvent.ComputeCameraAngles event) {
        if (bosses.isEmpty()) return;
        var viewer = event.getCamera().getEntity();
        if (viewer == null || !viewer.isAlive()) return;
        float scale = Minecraft.getInstance().options.screenEffectScale().get().floatValue();
        if (scale <= 0) return;
        float partial = (float)event.getPartialTick();
        for (var entity : bosses.values()) {
            if (!entity.isAlive() || entity.level() != viewer.level()) continue;
            if (entity instanceof LossaGuardian guard && guard.kind() == LossaGuardian.Kind.GUARD
                    && guard.inside(viewer.getBoundingBox().getCenter())) {
                LossaTideRenderer.shake(event, guard, scale);
                return;
            }
            if (entity instanceof CrownStag stag && CrownStone.inside(viewer.blockPosition())) {
                float age = stag.elapsed(partial);
                if (stag.move() == StagMove.EVOLVE) impact(event, age - 39, 13, .85f * scale);
                if (stag.move() == StagMove.TIDE) impact(event, age - StagMove.TIDE.impact, 8, .49f * scale);
                if (stag.move() == StagMove.STAGGER) impact(event, age, 7, .43f * scale);
                return;
            }
            if (entity instanceof ForgeGolem golem && CrownStone.inForge(viewer.blockPosition())) {
                float age = golem.elapsed(partial);
                if (golem.move().transforming()) impact(event, age - ForgeSalvo.FIRST_LAUNCH, 11, .8f * scale);
                if (golem.move() == WardenMove.INFUSE) impact(event, age - WardenMove.IGNITION, 14, 1.1f * scale);
                if (golem.move() == WardenMove.EXPOSED) impact(event, age, 8, .53f * scale);
                return;
            }
        }
    }

    static void impact(ViewportEvent.ComputeCameraAngles event, float time, float duration, float strength) {
        if (time <= 0 || time >= duration) return;
        float decay = 1 - time / duration;
        float force = strength * decay * decay;
        event.setPitch(event.getPitch() + force * Mth.sin(1.68f * time));
        event.setRoll(event.getRoll() + force * .39f * Mth.sin(2.41f * time));
    }

    @SubscribeEvent
    public static void begin(RenderGuiEvent.Pre event) {
        hint = null;
        bottom = 0;
    }

    @SubscribeEvent
    public static void health(CustomizeGuiOverlayEvent.BossEventProgress event) {
        var bar = event.getBossEvent();
        var boss = bosses.get(bar.getId());
        if (boss == null || boss.level() != Minecraft.getInstance().level) {
            bottom = Math.max(bottom, event.getY() + event.getIncrement() - 10);
            return;
        }
        event.setCanceled(true);
        event.setIncrement(35);
        var gui = event.getGuiGraphics();
        int center = gui.guiWidth() / 2;
        int y = event.getY() - 7;
        int half = Mth.clamp(Math.round(gui.guiWidth() * .21f), 74, 148);
        var subtitle = Component.translatable(boss.getType().getDescriptionId() + ".epithet");
        centered(gui, boss.getName(), center, y, 1.2f, half * 2, 0xfffff9eb);
        centered(gui, subtitle, center, y + 12, .88f, half * 2, 0xfff0dfc2);
        int jewel = switch (boss) {
            case CrownStag stag -> 0xffa7df86;
            case ForgeGolem golem -> 0xffffa552;
            case LossaGuardian guardian -> switch (guardian.kind()) {
                case GUARD -> 0xff83dfec;
                case MARLIN -> 0xffc4e6ff;
                case EEL -> 0xffc5a4ff;
            };
            default -> GOLD;
        };
        healthTrack(gui, center, y + 25, half, bar.getProgress(), jewel);
        bottom = y + 31;
        cue(boss, event.getPartialTick().getGameTimeDeltaPartialTick(false));
    }

    private static void centered(GuiGraphics gui, Component text, int x, int y, float size, int width, int color) {
        var font = Minecraft.getInstance().font;
        int pixels = font.width(text);
        float scale = Math.min(size, width / (float)Math.max(1, pixels));
        var pose = gui.pose();
        pose.pushPose();
        pose.translate(x - pixels * scale / 2, y, 0);
        pose.scale(scale, scale, 1);
        gui.drawString(font, text, 0, 0, color);
        pose.popPose();
    }

    // Draw the stepped ends and inlays in one GUI batch, even on a wide display.
    @SuppressWarnings("deprecation")
    private static void healthTrack(GuiGraphics gui, int center, int y, int half, float fraction, int jewel) {
        int left = center - half, right = center + half;
        int edge = left + Math.round(2 * half * Mth.clamp(fraction, 0, 1));
        gui.drawManaged(() -> {
            gui.fill(left + 2, y - 4, right - 2, y + 4, INK);
            gui.fill(left, y - 2, right, y + 2, INK);
            gui.fill(left + 3, y - 3, right - 3, y - 2, BRONZE);
            for (int row = -2; row <= 2; row++) {
                int inset = Math.abs(row);
                gui.fill(left + inset, y + row, right - inset, y + row + 1, 0xff482e39);
                int color = switch (row) {
                    case -2 -> 0xffff9d80;
                    case 1 -> 0xffe6444a;
                    case 2 -> 0xffb32a41;
                    default -> 0xffff5953;
                };
                int end = Math.min(right - inset, edge - inset);
                if (end > left + inset) gui.fill(left + inset, y + row, end, y + row + 1, color);
            }
            finial(gui, left, y, -1, jewel);
            finial(gui, right, y, 1, jewel);
        });
    }

    private static void finial(GuiGraphics gui, int x, int y, int direction, int jewel) {
        var pose = gui.pose();
        pose.pushPose();
        pose.translate(x, direction < 0 ? y + 1 : y, 0);
        pose.scale(direction, direction, 1);
        gui.fill(1, -1, 15, 2, INK);
        gui.fill(3, 0, 16, 1, BRONZE);
        for (int i = -4; i <= 4; i++) {
            int inset = Math.abs(i);
            gui.fill(1 - inset, i, 4 - inset, i + 1, INK);
            int metal = i * direction < 0 ? GOLD : BRONZE;
            gui.fill(2 - inset, i, 3 - inset, i + 1, metal);
            gui.fill(4 + inset, i, 13 - inset, i + 1, INK);
            if (inset < 4) gui.fill(5 + inset, i, 12 - inset, i + 1, metal);
            if (inset < 3) gui.fill(6 + inset, i, 11 - inset, i + 1, INK);
            if (inset < 2) gui.fill(7 + inset, i, 10 - inset, i + 1, jewel);
        }
        pose.popPose();
    }

    private static void cue(Monster boss, float partial) {
        if (hint != null) return;
        float age;
        String key;
        if (boss instanceof LossaGuardian guard && guard.move() == LossaGuardian.Move.TIDECALL) {
            age = guard.elapsed(partial) - LossaTide.BRACE;
            if (age < 0) return;
            key = "pyrion.lossa_guard.tide";
        } else if (boss instanceof CrownStag stag && stag.move() == StagMove.RENEW) {
            age = stag.elapsed(partial);
            key = "pyrion.stag.channel";
        } else if (boss instanceof CrownStag stag && stag.move() == StagMove.TIDE) {
            age = stag.elapsed(partial);
            key = "pyrion.stag.tide";
        } else if (boss instanceof ForgeGolem golem && golem.move() == WardenMove.INFUSE) {
            age = golem.elapsed(partial);
            key = golem.hasValve() ? "pyrion.golem.valve" : "pyrion.golem.infuse";
        } else return;
        if (age >= HINT_TICKS) return;
        opacity = Math.min(1, Math.min(age / 4, (HINT_TICKS - age) / 10));
        hint = Component.translatable(key, Component.translatable(key + ".focus").withColor(0xffd37c));
    }

    @SuppressWarnings("deprecation")
    private static void drawHint(GuiGraphics gui, DeltaTracker delta) {
        if (hint == null || opacity < .02f || Minecraft.getInstance().options.hideGui) return;
        int center = gui.guiWidth() / 2;
        int middle = Math.max(bottom + 13, Math.round(gui.guiHeight() * .195f));
        int half = Math.min(center - 22, Minecraft.getInstance().font.width(hint) / 2 + 12);
        gui.drawManaged(() -> {
            int ink = Math.round(166 * opacity) << 24 | 0x101827;
            gui.fill(center - half, middle - 8, center + half, middle + 9, ink);
            for (int i = 0; i < 14; i++) {
                int tint = Math.round((14 - i) * 11 * opacity) << 24 | 0x101827;
                gui.fill(center - half - i - 1, middle - 8, center - half - i, middle + 9, tint);
                gui.fill(center + half + i, middle - 8, center + half + i + 1, middle + 9, tint);
            }
        });
        centered(gui, hint, center, middle - 4, 1, half * 2 - 12, Math.round(255 * opacity) << 24 | 0xfff8ec);
    }

}

package dev.kansamu.pyrion;

import com.mojang.math.Axis;
import dev.kansamu.boss.Curve;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Matching notches remain legible in fog. Only breakable pearls get off-screen bearings. */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class LossaTideGuide {
    private record Mark(int x, int y, int index, boolean pearl, boolean charged, float bearing) {}
    private static final List<Mark> marks = new ArrayList<>(6);

    @SubscribeEvent
    public static void locate(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        marks.clear();
        var game = Minecraft.getInstance();
        if (game.player == null || game.level == null || game.options.hideGui || game.screen != null
                || game.level.dimension() != GroveTravel.WOODS) return;
        var site = LossaTrials.GUARD;
        if (!game.player.position().closerThan(site.center.getCenter(), 36)) return;
        var guards = game.level.getEntitiesOfClass(LossaGuardian.class, new AABB(site.center).inflate(site.radius),
                boss -> boss.isAlive() && boss.move() == LossaGuardian.Move.TIDECALL && boss.participant(game.player));
        if (guards.isEmpty() || !(guards.getFirst().behavior instanceof LossaGuardCombat combat)) return;
        var boss = guards.getFirst();
        var tide = combat.tide;
        float age = boss.elapsed(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        var eye = event.getCamera().getPosition();
        var view = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        int firing = LossaTide.shotAge(age) < 0 ? tide.firingPort((int)age) : -1;
        for (int i = 0; i < tide.cores.length; i++) {
            if (!tide.intact(i)) continue;
            var pearl = tide.risingStone(i, Curve.ease(age, 0, LossaTide.RISE));
            project(view, pearl.subtract(eye), i, true, firing == i);
            project(view, tide.port(i).subtract(eye), i, false, firing == i);
        }
    }

    private static void project(Matrix4f view, Vec3 delta, int index, boolean pearl, boolean charged) {
        var window = Minecraft.getInstance().getWindow();
        int cx = window.getGuiScaledWidth() / 2, cy = window.getGuiScaledHeight() / 2;
        var clip = view.transform(new Vector4f((float)delta.x, (float)delta.y, (float)delta.z, 1));
        float dx = clip.x * cx, dy = -clip.y * cy;
        // Keep camera-space signs behind the viewer and leave room for the boss bar and hotbar.
        if (clip.w <= 0 && Math.abs(dx) + Math.abs(dy) < .01f) dx = 1;
        int limitX = cx - 19, limitY = cy - 49;
        if (limitX < 1 || limitY < 1) return;
        float boundary = Math.max(Math.abs(dx) / limitX, Math.abs(dy) / limitY);
        boolean edge = clip.w <= boundary;
        if (edge && !pearl) return;
        float scale = edge ? boundary : clip.w;
        int x = cx + Math.round(dx / scale);
        int y = cy + Math.round(dy / scale);
        if (!edge) y -= pearl ? 13 : 9;
        for (var other : marks) {
            if (Math.abs(other.x - x) >= 13 || Math.abs(other.y - y) >= 13) continue;
            if (edge && Math.abs(x - cx) == limitX) y += y > cy ? -14 : 14;
            else x += x > cx ? -14 : 14;
        }
        marks.add(new Mark(x, y, index, pearl, charged, edge ? (float)Math.atan2(dy, dx) : Float.NaN));
    }

    @SubscribeEvent
    public static void draw(RenderGuiEvent.Post event) {
        if (marks.isEmpty()) return;
        var gui = event.getGuiGraphics();
        for (var mark : marks) drawMark(gui, mark);
        marks.clear();
    }

    private static void drawMark(GuiGraphics gui, Mark mark) {
        var pose = gui.pose();
        pose.pushPose();
        pose.translate(mark.x, Math.max(mark.y, BossHud.markerTop()), 0);
        int tint = 0xff000000 | LossaTideRenderer.color(mark.index);
        int edge = mark.charged ? 0xffffffff : tint;
        gui.fill(-6, -3, 6, 4, 0xe20c1c2a);
        gui.fill(-4, -4, 4, -3, edge);
        gui.fill(-4, 4, 4, 5, edge);
        for (int n = 0; n <= mark.index; n++) {
            int x = (2 * n - mark.index) * 2;
            gui.fill(x - 1, -2, x + 1, 3, tint);
        }
        if (mark.charged) {
            gui.fill(-7, -3, -6, 4, edge);
            gui.fill(6, -3, 7, 4, edge);
        }
        if (mark.pearl) {
            if (!Float.isNaN(mark.bearing)) pose.mulPose(Axis.ZP.rotation(mark.bearing - (float)Math.PI / 2));
            gui.fill(-2, 6, 3, 7, edge);
            gui.fill(-1, 7, 2, 8, edge);
            gui.fill(0, 8, 1, 9, edge);
        }
        pose.popPose();
    }
}

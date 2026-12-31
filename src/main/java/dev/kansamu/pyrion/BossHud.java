package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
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
    private static boolean drawnPair;
    private static final Map<UUID, Trail> trails = new HashMap<>();
    private static final Set<UUID> visible = new HashSet<>();
    private static final int HINT_TICKS = 40;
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
            trails.remove(entity.getUUID());
            bosses.put(entity.getUUID(), (Monster)entity);
        }
    }

    @SubscribeEvent
    public static void leave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) return;
        UUID id = event.getEntity().getUUID();
        if (bosses.remove(id, event.getEntity())) {
            trails.remove(id);
            visible.remove(id);
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            bosses.clear();
            trails.clear();
            visible.clear();
            hint = null;
        }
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
            if (entity instanceof LossaGuardian marlin && marlin.kind() == LossaGuardian.Kind.MARLIN
                    && marlin.sharedLife() && marlin.inside(viewer.getBoundingBox().getCenter())) {
                float distance = (float)event.getCamera().getPosition().distanceTo(marlin.getPosition(partial));
                var motion = LossaDuetCamera.sample(marlin.move(), marlin.duoSlot(), marlin.elapsed(partial),
                        distance, marlin.radius(), scale);
                event.setPitch(event.getPitch() + motion.pitch());
                event.setRoll(event.getRoll() + motion.roll());
            }
            if (entity instanceof LossaGuardian guard && guard.kind() == LossaGuardian.Kind.GUARD
                    && guard.inside(viewer.getBoundingBox().getCenter())) {
                LossaTideRenderer.shake(event, guard, scale);
                return;
            }
            if (entity instanceof CrownStag stag && CrownStone.inside(viewer.blockPosition())) {
                float age = stag.elapsed(partial);
                if (stag.move() == StagMove.EVOLVE) impact(event, age - 39, 13, .85f * scale);
                if (stag.move() == StagMove.TIDE) impact(event, age - StagMove.TIDE.impact, 8, .49f * scale);
                if (stag.move() == StagMove.REND)
                    impact(event, age - stag.move().hoofImpact(age), 7, .56f * scale);
                if (stag.move() == StagMove.STAGGER) impact(event, age, 7, .43f * scale);
                return;
            }
            if (entity instanceof ForgeGolem golem && CrownStone.inForge(viewer.blockPosition())) {
                float age = golem.elapsed(partial);
                if (golem.move().transforming()) impact(event, age - ForgeSalvo.FIRST_LAUNCH, 11, .8f * scale);
                if (golem.move() == WardenMove.INFUSE) impact(event, age - WardenMove.IGNITION, 14, 1.1f * scale);
                if (golem.move() == WardenMove.EXPOSED || golem.move() == WardenMove.VALVE_BREAK)
                    impact(event, age, 8, .53f * scale);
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
        visible.clear();
        bottom = 0;
        drawnPair = false;
    }

    @SubscribeEvent
    public static void end(RenderGuiEvent.Post event) {
        // An encounter can leave the overlay while the mob is still tracked for camera effects.
        trails.keySet().retainAll(visible);
    }

    @SubscribeEvent
    public static void health(CustomizeGuiOverlayEvent.BossEventProgress event) {
        var boss = bosses.get(event.getBossEvent().getId());
        if (boss == null || boss.level() != Minecraft.getInstance().level) {
            bottom = Math.max(bottom, event.getY() + event.getIncrement() - 10);
            return;
        }
        event.setCanceled(true);
        event.setIncrement(drawBoss(event.getGuiGraphics(), event.getY(), boss,
                event.getPartialTick().getGameTimeDeltaPartialTick(false)));
    }

    static int drawBoss(GuiGraphics gui, int eventY, Monster boss, float partial) {
        boolean pair = boss instanceof LossaGuardian guard && guard.duo() && !guard.sharedLife();
        if (pair && drawnPair) return 0;
        drawnPair |= pair;
        var ribbon = new BossRibbon(gui, eventY);
        var subtitle = Component.translatable(boss.getType().getDescriptionId() + ".epithet");
        var shared = boss instanceof LossaGuardian guard && guard.sharedLife() ? guard : null;
        var title = pair || shared != null ? Component.translatable("pyrion.lossa_marlin.duo") : boss.getName();
        if (pair) {
            var guard = (LossaGuardian)boss;
            int ticks = guard.downSlot() >= 0 ? guard.duoWindow() : 0;
            int down = ticks > 0 ? guard.downSlot() : -1;
            ribbon.pair(title, subtitle, twin(guard, 0, down, partial), twin(guard, 1, down, partial), down, ticks);
        } else {
            float ward = shared == null ? 0 : shared.ward() / LossaGuardian.WARD_CAPACITY;
            ribbon.single(title, subtitle, sample(boss, partial), ward, shared == null ? -1 : shared.marked());
        }
        bottom = Math.max(bottom, ribbon.bottom());
        cue(boss, partial);
        return ribbon.bottom() + 10 - eventY;
    }

    private static BossRibbon.Life twin(LossaGuardian guard, int slot, int down, float partial) {
        UUID id = guard.site.guardianId(slot);
        var fish = bosses.get(id);
        if (slot == down || fish == null || fish.level() != guard.level()) {
            trails.remove(id);
            return null;
        }
        return sample(fish, partial);
    }

    // Read synchronized health directly. The vanilla bar interpolates a single hit across many frames.
    private static BossRibbon.Life sample(Monster boss, float partial) {
        UUID id = boss.getUUID();
        visible.add(id);
        float hp = Mth.clamp(boss.getHealth() / boss.getMaxHealth(), 0, 1);
        double now = boss.tickCount + (double)partial;
        Trail trail = trails.get(id);
        if (trail == null || hp > trail.health() || now < trail.hit()) {
            trail = new Trail(hp, hp, now);
        } else if (hp < trail.health()) {
            // Chain hits from the current gold edge, never from an expired high-water mark.
            trail = new Trail(hp, trail.edge(now), now);
        }
        trails.put(id, trail);
        return new BossRibbon.Life(hp, trail.edge(now));
    }

    private record Trail(float health, float from, double hit) {
        float edge(double now) {
            float remaining = 1 - Mth.clamp((float)(now - hit - 3) / 12, 0, 1);
            return Mth.lerp(remaining * remaining, health, from);
        }
    }

    // Match the sail and flank light even when the twins swap combat roles.
    private static int twinColor(int slot) {
        return slot == 0 ? 0xffffc252 : 0xff59edff;
    }

    private static void cue(Monster boss, float partial) {
        if (hint != null) return;
        float age;
        String key;
        Component focus = null;
        if (boss instanceof LossaGuardian guard && guard.sharedLife() && guard.ward() > 0) {
            age = guard.wardAge() + partial;
            key = "pyrion.lossa_marlin.duo.ward";
        } else if (boss instanceof LossaGuardian guard && guard.duo() && !guard.sharedLife() && guard.downSlot() >= 0 && guard.duoWindow() > 0) {
            age = LossaTrials.DUO_WINDOW_TICKS - guard.duoWindow() + partial;
            key = "pyrion.lossa_marlin.duo.finish";
            focus = LossaTrials.duoName(guard.downSlot()).withColor(twinColor(guard.downSlot()) & 0xffffff);
        } else if (boss instanceof LossaGuardian guard && guard.move() == LossaGuardian.Move.TIDECALL) {
            age = guard.elapsed(partial) - LossaTide.BRACE;
            key = "pyrion.lossa_guard.tide";
        } else if (boss instanceof LossaGuardian eel && eel.kind() == LossaGuardian.Kind.EEL
                && eel.move() == LossaGuardian.Move.CHARGE) {
            age = eel.elapsed(partial);
            key = "pyrion.lossa_eel.charge";
        } else if (boss instanceof CrownStag stag && stag.move().sows()) {
            age = stag.elapsed(partial);
            key = stag.move() == StagMove.BLOOM ? "pyrion.stag.first_seed" : "pyrion.stag.sow";
        } else if (boss instanceof CrownStag stag && stag.move() == StagMove.RENEW) {
            age = stag.elapsed(partial);
            key = "pyrion.stag.channel";
            focus = Component.translatable(Pyrion.RESONANT_FRUIT.get().getDescriptionId()).withColor(0xffac75);
        } else if (boss instanceof CrownStag stag && stag.move() == StagMove.TIDE) {
            age = stag.elapsed(partial);
            key = "pyrion.stag.tide";
        } else if (boss instanceof ForgeGolem golem && golem.move().transforming()) {
            age = golem.elapsed(partial);
            key = "pyrion.golem.salvo";
        } else if (boss instanceof ForgeGolem golem && golem.move() == WardenMove.INFUSE) {
            age = golem.elapsed(partial);
            key = "pyrion.golem.infuse";
        } else return;
        // One line on entry. Movement, follow-up attacks and safe areas are communicated in-world.
        if (age < 0 || age >= HINT_TICKS) return;
        opacity = Math.min(1, Math.min(age / 4, (HINT_TICKS - age) / 8));
        // Only parameterized translations expose a separate target. Never parse localized prose.
        if (focus != null) {
            hint = Component.translatable(key, focus);
        } else {
            int tint = boss instanceof LossaGuardian guard ? switch (guard.kind()) {
                case GUARD -> 0x9af2ff;
                case EEL -> 0xd7c2ff;
                case MARLIN -> 0x91ebff;
            } : 0xffac75;
            hint = Component.translatable(key).withColor(tint);
        }
    }

    static void drawHint(GuiGraphics gui, DeltaTracker delta) {
        if (hint == null || opacity < .02f || Minecraft.getInstance().options.hideGui) return;
        new BossRibbon(gui, 12).hint(hint, opacity, bottom);
    }
}

package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import dev.kansamu.pyrion.LossaGuardian.Move;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Fixed-camera MARLIN trial in the generated Wandering Woods, for an isolated render-lab world. */
public final class TideScene {
    private static final LossaTrials SITE = LossaTrials.MARLIN;
    private static final Vec3 PIVOT = SITE.center.getCenter().add(0, -5.5, 0);
    private static final AABB AREA = new AABB(SITE.center).inflate(SITE.radius);
    public static final Vec3 VIEW = PIVOT.add(6.5, 2.2, 6.5);
    public static final float YAW = 135f, PITCH = 22.5f;

    private static volatile TideScene active;
    private static boolean wired;
    private final ServerLevel world;
    private final UUID viewer;
    private final FakePlayer target;
    private final LossaGuardian[] pair = new LossaGuardian[2];
    private final LossaDuet[] duet = new LossaDuet[2];
    private long last = Long.MIN_VALUE;
    private int step;

    private TideScene(ServerLevel world, ServerPlayer player) {
        this.world = world;
        viewer = player.getUUID();
        // Untracked target, never added to the world's player list. Shots cross the stage, not the lens.
        target = new FakePlayer(world, new GameProfile(
                UUID.fromString("9d66acb2-7241-4d0a-b582-9b7cceb951b3"), "TideAim"));
        target.setPos(PIVOT.x, PIVOT.y - target.getBbHeight() * .5, PIVOT.z + 2);
    }

    public static void build(MinecraftServer server, ServerPlayer player) {
        ServerLevel woods = server.getLevel(GroveTravel.WOODS);
        if (woods == null) throw new IllegalStateException("Wandering Woods dimension is missing");
        if (!wired) {
            NeoForge.EVENT_BUS.addListener(TideScene::keepPair);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, TideScene::camera);
            NeoForge.EVENT_BUS.addListener(TideScene::stopped);
            wired = true;
        }
        server.overworld().setDayTime(6000);
        // Give readback and encoding two frame intervals. Output still samples exactly 3 frames/tick.
        if (System.getProperty("pyrion.renderLab","").startsWith("movie"))
            server.tickRateManager().setTickRate(10f);
        player.setGameMode(GameType.SPECTATOR);
        player.setCamera(player);
        player.stopUsingItem();
        player.teleportTo(woods, VIEW.x, VIEW.y, VIEW.z, YAW, PITCH);
        player.setDeltaMovement(Vec3.ZERO);
        player.setAirSupply(player.getMaxAirSupply());
        player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, -1, 0, false, false, false));
        player.removeEffect(MobEffects.NIGHT_VISION);
        active = new TideScene(woods, player);
        tick(server);
    }

    private static void stopped(ServerStoppedEvent event) {
        TideScene scene = active;
        if (scene != null && scene.world.getServer() == event.getServer()) active = null;
    }

    private static void keepPair(MobDespawnEvent event) {
        TideScene scene = active;
        if (scene != null && event.getEntity() instanceof LossaGuardian boss
                && boss.level() == scene.world && SITE.matches(boss))
            event.setResult(MobDespawnEvent.Result.DENY);
    }

    // BossHud normally adds pitch and roll even to a spectator. Only pin this lab camera.
    private static void camera(ViewportEvent.ComputeCameraAngles event) {
        TideScene scene = active;
        var eye = event.getCamera().getEntity();
        if (scene == null || eye == null || !scene.viewer.equals(eye.getUUID())
                || eye.level().dimension() != GroveTravel.WOODS || eye.distanceToSqr(VIEW) > 1) return;
        event.setYaw(YAW);
        event.setPitch(PITCH);
        event.setRoll(0);
    }

    public static void tick(MinecraftServer server) {
        TideScene scene = active;
        if (scene == null || server != scene.world.getServer()) return;
        ServerPlayer player = server.getPlayerList().getPlayer(scene.viewer);
        if (player == null || player.level() != scene.world) return;
        if (player.distanceToSqr(VIEW) > 1.0e-6 || Math.abs(Mth.wrapDegrees(player.getYRot() - YAW)) > .01f
                || Math.abs(player.getXRot() - PITCH) > .01f)
            player.teleportTo(scene.world, VIEW.x, VIEW.y, VIEW.z, YAW, PITCH);
        player.setDeltaMovement(Vec3.ZERO);
        scene.advance();
    }

    private boolean ready() {
        // Let the spectator ticket load real terrain and entity sections before resolving the trial UUIDs.
        if (!world.isPositionEntityTicking(SITE.center) || !world.isLoaded(SITE.cache)) return false;
        for (int x = -14; x <= 14; x += 14)
            for (int z = -14; z <= 14; z += 14)
                if (!world.isPositionEntityTicking(SITE.center.offset(x, 0, z))) return false;
        if (!world.getBlockState(SITE.cache).is(LossaTrials.CACHE.get())
                || !world.isWaterAt(SITE.center) || !world.isWaterAt(BlockPos.containing(VIEW)))
            throw new IllegalStateException("Missing generated MARLIN cache or underwater arena at " + SITE.center);
        return true;
    }

    private boolean acquire() {
        if (!ready()) return false;
        for (int i = 0; i < 2; i++) {
            var entity = world.getEntity(SITE.guardianId(i));
            pair[i] = entity instanceof LossaGuardian boss && boss.isAlive() && SITE.matches(boss) ? boss : null;
        }
        if (pair[0] == null || pair[1] == null) {
            // Only remove an orphan belonging to this trial. Keep all generated blocks and cache contents.
            for (var boss : pair) if (boss != null) boss.discard();
            var state = world.getBlockState(SITE.cache);
            if (state.getValue(LossaCache.ACTIVE) || state.getValue(RainCache.STAGE) == 1)
                world.setBlockAndUpdate(SITE.cache, state.setValue(LossaCache.ACTIVE, false).setValue(RainCache.STAGE, 0));
            var server = world.getServer();
            Difficulty difficulty = world.getDifficulty();
            // The stock start gate checks difficulty. Restore the lab setting before any world tick.
            try {
                if (difficulty == Difficulty.PEACEFUL) server.setDifficulty(Difficulty.NORMAL, true);
                if (!SITE.start(world)) return false;
            } finally {
                if (difficulty == Difficulty.PEACEFUL) server.setDifficulty(difficulty, true);
            }
            for (int i = 0; i < 2; i++) {
                if (!(world.getEntity(SITE.guardianId(i)) instanceof LossaGuardian boss)) return false;
                pair[i] = boss;
            }
        }
        for (var boss : pair) {
            boss.setNoAi(true); // Bypass opponent selection and the unattended-arena timeout.
            boss.setInvulnerable(true);
            boss.setPersistenceRequired();
            boss.configureDuo(true);
        }
        return true;
    }

    private void advance() {
        long now = world.getGameTime();
        if (now == last) return;
        if (now != last + 1 || pair[0] == null || pair[1] == null
                || !pair[0].isAlive() || !pair[1].isAlive()) {
            if (!acquire()) return;
            step = 0;
        }
        last = now;
        if (step == 0) {
            // Fresh directors repeat the same lanes and clear reaction history at the 400-tick seam.
            for (int i = 0; i < 2; i++) duet[i] = new LossaDuet(pair[i]);
        }
        for (int i = 0; i < 2; i++) {
            var boss = pair[i];
            Vec3 center = PIVOT.add(LossaDuet.path(i, step));
            boss.setPos(center.x, center.y - boss.getBbHeight() * .5, center.z);
            Vec3 look = LossaDuet.look(i, step);
            float yaw = LossaDuet.facing(look);
            boss.setYRot(yaw);
            boss.setYBodyRot(yaw);
            boss.setYHeadRot(yaw);
            boss.setXRot((float) (-Math.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG));
        }
        for (int i = 0; i < 2; i++) {
            var boss = pair[i];
            // Native begin(), dance, palm releases, collision clips, jets and sweep cues run once each tick.
            duet[i].engage(world, target);
            boss.setDeltaMovement(Vec3.ZERO);
            // SLUICE is synced and otherwise exclusive to GUARD. Tag each MARLIN phrase, including
            // repeated WATER_BLADES casts whose move IDs and elapsed times alone are indistinguishable.
            if (boss.elapsed(0) == 0) boss.sluice(step + 1);
        }
        step = (step + 1) % LossaDuet.PERIOD;
    }

    public static int phase(ClientLevel level) {
        if (level == null || level.dimension() != GroveTravel.WOODS) return -1;
        LossaGuardian outer = null, inner = null;
        for (var boss : level.getEntitiesOfClass(LossaGuardian.class, AREA)) {
            if (!SITE.matches(boss) || !boss.isAlive() || !boss.sharedLife() || boss.downSlot() >= 0
                    || !SITE.center.equals(boss.center)) continue;
            if (boss.duoSlot() == 0) outer = boss;
            else if (boss.duoSlot() == 1) inner = boss;
        }
        if (outer == null || inner == null) return -1;
        int start = outer.sluice() - 1, other = inner.sluice() - 1;
        int end = phraseEnd(start), otherEnd = phraseEnd(other);
        if (end < 0 || otherEnd < 0 || outer.move() != LossaDuet.part(0, start)) return -1;
        Move expected = LossaDuet.part(1, other);
        if (inner.move() != expected && !(expected == Move.TAIL_SWEEP && inner.move() == Move.SPIRAL)) return -1;
        // Two separate entity packets may straddle a frame. Hold only a genuine adjacent handoff.
        if (start != other) {
            if (end % LossaDuet.PERIOD == other && inner.elapsed(0) <= 2) return end - 1;
            if (otherEnd % LossaDuet.PERIOD == start && outer.elapsed(0) <= 2) return otherEnd - 1;
            return -1;
        }
        int age = (int) outer.elapsed(0);
        if ((int) inner.elapsed(0) != Math.min(age, inner.move().ticks)) return -1;
        return start + Math.min(age, end - start - 1);
    }

    private static int phraseEnd(int start) {
        if (start == 0) return LossaDuet.OPEN;
        if (start == LossaDuet.OPEN) return LossaDuet.SOLO;
        if (start == LossaDuet.SOLO) return start + Move.WATER_BLADES.ticks;
        if (start == LossaDuet.SOLO + Move.WATER_BLADES.ticks) return LossaDuet.GATHER;
        return start == LossaDuet.GATHER ? LossaDuet.PERIOD : -1;
    }
}

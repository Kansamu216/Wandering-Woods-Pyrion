package dev.kansamu.pyrion;

import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Screenshot;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import dev.kansamu.pyrion.LossaGuardian.Move;
import static dev.kansamu.pyrion.TrailBag.log;
import static dev.kansamu.pyrion.TrailClient.*;

/** Staged render frames in a fresh trench. Fixed creative cameras film a scripted encounter with an untracked diver. */
final class TrailEelShow {
    private static final Vec3 CENTER = LossaTrials.EEL.center.getCenter();
    private static final Vec3 EAST_SPIRE = LossaRift.anchor(1).getCenter();
    private static final int WARMUP = 30;
    // 82 + 32 + 14 + 46 + 48 + 8 + 34 = 264 ticks before the second round.
    private static final int SECOND_ROUND = Move.ABYSS.ticks + Move.AIM.ticks + Move.DASH.ticks
            + Move.HUNT.ticks + Move.CHARGE.ticks + Move.SHOCK.ticks + Move.REBOUND.ticks;
    private static final int BREAK_AGE = 28;
    private static final int LENGTH = SECOND_ROUND + Move.COIL.ticks + Move.FAN.ticks + BREAK_AGE + 18;
    private static final EnumSet<Move> captured = EnumSet.noneOf(Move.class);
    private static volatile int entityId = -1;
    private static volatile boolean complete;
    private static volatile String failure;
    private static boolean sawBreak;
    private static final Path OUTPUT = ROOT.resolve("screenshots");
    private static final ThreadPoolExecutor writers = new ThreadPoolExecutor(7, 7, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(18), Thread.ofPlatform().daemon().name("eel-png-", 0).factory());
    private record Frame(String file, long ns, Move move, float age, boolean interrupted) {}
    private static final ArrayList<String> motion = new ArrayList<>();
    private static final ArrayList<Frame> timeline = new ArrayList<>();
    private static CompletableFuture<Void> manifest;
    private static long origin, stopNs;
    private static long lastSlot = -1;
    private static int dropped;

    private final LossaGuardian boss;
    private final FakePlayer diver;
    private final ServerPlayer camera;
    private int time;
    private boolean broken;

    private static void positionCamera(ServerPlayer player, Vec3 eye, Vec3 focus) {
        var delta = focus.subtract(eye);
        float yaw = (float) Math.toDegrees(-Math.atan2(delta.x, delta.z));
        float pitch = (float) Math.toDegrees(-Math.atan2(delta.y, delta.horizontalDistance()));
        var level = player.getServer().getLevel(GroveTravel.WOODS);
        if (!player.teleportTo(level, eye.x, eye.y - player.getEyeHeight(), eye.z, Set.of(), yaw, pitch))
            throw new IllegalStateException("Eel camera failed");
    }

    private static void prepare(ServerPlayer player) {
        var world = player.getServer().getLevel(GroveTravel.WOODS);
        world.getChunkAt(LossaTrials.EEL.center);
        world.setDayTime(6000);
        world.setWeatherParameters(6000, 0, false, false);
        player.setGameMode(GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        // Look down from the south across both mouths and the three conductive tips.
        positionCamera(player, CENTER.add(0, 6, 19), CENTER.add(0, -10, 0));
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 2400, 0, false, false));
    }

    private TrailEelShow(ServerPlayer player) {
        camera = player;
        var world = player.serverLevel();
        diver = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "EelShow"));
        // Aim diagonally out of the trench, leaving room for the HUNT arc.
        diver.setPos(LossaRift.anchor(2).getCenter().add(3, 1, -6));
        boss = LossaTrials.EEL.type().create(world);
        boss.setNoAi(true);
        boss.setNoGravity(true);
        // Cycle zero dives towards the west mouth. Start at the east lip with the tail across the rift.
        var head = LossaRift.mouth(1).getCenter();
        boss.moveTo(head.x, head.y - boss.getBbHeight() * .5, head.z, -90, 0);
        boss.anchor(LossaTrials.EEL.center);
        if (!world.addFreshEntity(boss)) throw new IllegalStateException("Eel spawn failed");
        entityId = boss.getId();
        NeoForge.EVENT_BUS.addListener(this::animate);
        log("EEL_SHOW STAGED 摆拍 night_vision=true center=" + CENTER
                + " links=" + LossaEel.LINKS + " pitch=" + LossaEel.PITCH + " abyss=" + Move.ABYSS.ticks
                + " second_round=" + SECOND_ROUND + " ticks=" + LENGTH);
    }

    private void animate(EntityTickEvent.Pre event) {
        if (event.getEntity() != boss || complete || failure != null) return;
        try {
            step((ServerLevel) boss.level());
        } catch (RuntimeException error) {
            failure = error.toString();
            error.printStackTrace();
        }
    }

    private void step(ServerLevel world) {
        int age = time - WARMUP;
        if (age > 0) trace(boss);
        if (age == 0) boss.begin(Move.ABYSS);
        // Skip the idle swim after the first recovery. Keep the full attack windows.
        if (age == SECOND_ROUND) {
            if (boss.move() != Move.REBOUND) throw new IllegalStateException("Missing return pulse");
            diver.setPos(EAST_SPIRE.add(0, 1, 0));
            positionCamera(camera, EAST_SPIRE.add(-6, 16, 11), EAST_SPIRE.add(-2, 4, 0));
            boss.begin(Move.COIL);
        }
        if (age >= 0) {
            boss.engage(world, diver);
            // NoAI skips travel. Apply the production steering vector once, without running target AI.
            boss.faceHeading();
            boss.setPos(boss.position().add(boss.getDeltaMovement()));
            boss.setDeltaMovement(Vec3.ZERO);
            if (age >= SECOND_ROUND && boss.move() == Move.CHARGE && boss.elapsed(0) == 2) {
                // Frame the actual locked node after spine synchronization, then hold through recovery.
                var target = ((LossaEel) boss.behavior).links[6].getBoundingBox().getCenter();
                var eye = target.lerp(CENTER, .35).add(0, 10, 5);
                positionCamera(camera, eye, target);
            }
            if (age >= SECOND_ROUND && !broken && boss.move() == Move.CHARGE && boss.elapsed(0) >= BREAK_AGE) {
                var eel = (LossaEel) boss.behavior;
                var node = eel.links[6];
                diver.setPos(node.getBoundingBox().getCenter().add(0, -1, 1.5));
                diver.baseTick();
                if (!node.hurt(world.damageSources().playerAttack(diver), 6) || !eel.grounded
                        || boss.move() != Move.RECOVER) throw new IllegalStateException("Node interrupt failed");
                broken = true;
                log("EEL_SHOW grounded node=6 t=" + time);
            }
        }
        if (++time == WARMUP + LENGTH) {
            if (!broken) throw new IllegalStateException("Missing interrupt");
            complete = true;
        }
    }

    private static void trace(LossaGuardian subject) {
        var line = new StringBuilder(subject.move().toString()).append(',').append(subject.elapsed(0));
        var eel = (LossaEel) subject.behavior;
        for (int i = -1; i < eel.links.length; i++) {
            var at = (i < 0 ? subject : eel.links[i]).getBoundingBox().getCenter();
            line.append(',').append(at.x).append(',').append(at.y).append(',').append(at.z);
        }
        motion.add(line.toString());
    }

    private static void afterFrame(RenderFrameEvent.Post event) {
        if (stage != 32 || complete || failure != null || entityId < 0) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.screen != null || mc.getOverlay() != null || mc.isPaused()) return;
        if (!(mc.level.getEntity(entityId) instanceof LossaGuardian eel)) return;
        long now = System.nanoTime();
        if (timeline.isEmpty()) {
            if (eel.move() != Move.ABYSS) return;
            origin = now;
        }
        // Use absolute slots to avoid rounding a 75 Hz render loop down to 37.5 fps.
        long ns = now - origin;
        long slot = ns * 60 / 1_000_000_000L;
        if (slot <= lastSlot) return;
        lastSlot = slot;
        if (writers.getQueue().remainingCapacity() == 0) {
            dropped++;
            return;
        }
        boolean interrupted = ((LossaEel) eel.behavior).interrupted();
        float age = eel.elapsed(mc.getTimer().getGameTimeDeltaPartialTick(false));
        String file = String.format(Locale.ROOT, "%05d-STAGED-%s.png", timeline.size(), eel.move());
        var image = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        try {
            writers.execute(() -> {
                try (image) {
                    Files.createDirectories(OUTPUT);
                    image.writeToFile(OUTPUT.resolve(file));
                } catch (IOException | RuntimeException error) {
                    failure = file + " " + error;
                }
            });
        } catch (RuntimeException error) {
            image.close();
            failure = error.toString();
            return;
        }
        timeline.add(new Frame(file, ns, eel.move(), age, interrupted));
        captured.add(eel.move());
        sawBreak |= interrupted;
    }

    private static void writeManifest() {
        try (var csv = Files.newBufferedWriter(OUTPUT.resolve("frames.csv"));
             var concat = Files.newBufferedWriter(OUTPUT.resolve("eel.ffconcat"))) {
            Files.write(OUTPUT.resolve("motion.csv"), motion);
            csv.write("file,t_ns,duration_ns,move,age,interrupted\n");
            concat.write("ffconcat version 1.0\n");
            for (int i = 0; i < timeline.size(); i++) {
                Frame frame = timeline.get(i);
                long end = i + 1 < timeline.size() ? timeline.get(i + 1).ns : stopNs;
                long duration = end - frame.ns;
                csv.write(frame.file + "," + frame.ns + "," + duration + "," + frame.move
                        + "," + frame.age + "," + frame.interrupted + "\n");
                concat.write("file '" + frame.file + "'\noption framerate 1000\n");
                concat.write(String.format(Locale.ROOT, "duration %.9f\n", duration / 1e9));
            }
            concat.write("file '" + timeline.getLast().file + "'\noption framerate 1000\n");
        } catch (IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
    }

    static void tick(Minecraft mc) {
        if (failure != null) {
            writers.shutdown();
            throw new IllegalStateException(failure);
        }
        if (stage == 1) {
            if (mc.player.tickCount < 70) return;
            mc.options.hideGui = true;
            mc.options.fov().set(84);
            mc.options.renderDistance().set(9);
            NeoForge.EVENT_BUS.addListener(TrailEelShow::afterFrame);
            run(mc, 31, TrailEelShow::prepare);
        } else if (stage == 31) {
            if (mc.level.dimension() == GroveTravel.WOODS && ticks >= 85)
                run(mc, 32, player -> new TrailEelShow(player));
        } else if (stage == 32 && complete) {
            stopNs = System.nanoTime() - origin;
            writers.shutdown();
            next(33);
        } else if (stage == 33 && writers.isTerminated()) {
            if (timeline.isEmpty()) throw new IllegalStateException("No ABYSS frames");
            if (manifest == null) manifest = CompletableFuture.runAsync(TrailEelShow::writeManifest);
            if (!manifest.isDone()) return;
            manifest.join();
            if (failure != null) throw new IllegalStateException(failure);
            if (!sawBreak || !captured.containsAll(EnumSet.of(Move.ABYSS, Move.AIM, Move.DASH, Move.HUNT,
                    Move.COIL, Move.FAN, Move.CHARGE, Move.SHOCK, Move.REBOUND)))
                throw new IllegalStateException("Missing eel shots " + captured + " interrupted=" + sawBreak);
            log("EEL_SHOW complete STAGED ticks=" + LENGTH + " frames=" + timeline.size()
                    + " duration_ns=" + stopNs + " queue_drops=" + dropped + " moves=" + captured);
            stage = -1;
            mc.stop();
        }
    }
}
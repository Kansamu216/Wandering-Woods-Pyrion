package dev.kansamu.pyrion;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AccessibilityOnboardingScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value=Pyrion.ID, dist=Dist.CLIENT)
public final class RenderLab {
    public RenderLab(net.neoforged.bus.api.IEventBus modBus) {
        ArtTrial.mark("mod");
        if (System.getProperty("pyrion.renderLab","").startsWith("mill"))
            modBus.addListener(net.neoforged.bus.api.EventPriority.LOWEST,MillTrial::register);
        if (System.getProperty("pyrion.renderLab","").startsWith("gpu"))
            modBus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, GpuTrial::register);
        if (System.getProperty("pyrion.renderLab","").startsWith("duet")) return;
        if (System.getProperty("pyrion.renderLab")!=null && FMLEnvironment.dist == Dist.CLIENT) {
            new Run().register();
        }
    }

    private static final class Run {
        private enum Stage { TITLE, LOADING, BUILDING, SYNC, RUNNING, DONE }
        private static final long SEED = 20261221L;
        private final String scenario = System.getProperty("pyrion.renderLab");
        private final boolean rig = scenario.startsWith("rig");
        private final boolean gpu = scenario.startsWith("gpu");
        private final boolean fight = scenario.startsWith("gpufight");
        private GpuTrial profile;
        private final MillScene mill=scenario.startsWith("mill")?new MillScene(scenario):null;
        // First row, framing the forging table at x=2 and the press at x=7.
        private static final Vec3 MILL_CLOSE=new Vec3(4.5,-57.62,15.2);
        private volatile IntegratedServer millHost;
        private MillTrial millTrial;
        private long tickStart;
        private void startTick(ServerTickEvent.Pre e) {
            if (e.getServer()==millHost) tickStart=System.nanoTime();
        }
        private RigTrial trial;
        private final boolean tide = scenario.matches("(tide|scout|movie)[0-9]+");
        private Vec3 VIEW=tide?TideScene.VIEW:WorkshopScene.VIEW;
        private float YAW=tide?TideScene.YAW:WorkshopScene.YAW,PITCH=tide?TideScene.PITCH:WorkshopScene.PITCH;
        private volatile IntegratedServer tideHost;
        private TideSample tideSample;
        private final String world = "renderlab-" + UUID.randomUUID();
        private Stage stage = Stage.TITLE;
        private long entered = System.nanoTime();
        private Path save, results;
        private IntegratedServer server;
        private CompletableFuture<Void> build;
        private boolean boss;
        private volatile IntegratedServer bossHost,shopHost;
        private void drive(ServerTickEvent.Post e) {
            if (e.getServer()==millHost) {
                mill.tick(millHost.overworld());
                MillTrial.tick(e.getServer().getTickCount(),System.nanoTime()-tickStart);
            }
            if (e.getServer()==tideHost) TideScene.tick(e.getServer());
            if(e.getServer()==shopHost && bossHost==null) WorkshopScene.tick(e.getServer().overworld());
            if(e.getServer()==bossHost) BossScene.tick(bossHost.overworld());
        }
        private String audit(Minecraft mc) {
            if (mill!=null) return mill.audit(mc.level);
            if (fight) return FightScene.audit(mc);
            if (tide) {
                int t = TideScene.phase(mc.level);
                return t < 0 ? null : mc.level.dimension().location()+" phase="+t;
            }
            return boss?BossScene.audit(mc.level):WorkshopScene.audit(mc.level);
        }
        private LabSample samples;
        private int syncTicks;

        void register() {
            if (mill!=null) {
                VIEW=mill.large?new Vec3(.5,-9,64.5):MillScene.VIEW; YAW=180; PITCH=mill.large?23:19;
                NeoForge.EVENT_BUS.addListener(this::startTick);
                NeoForge.EVENT_BUS.addListener(MillTrial::stage);
            }
            if (gpu) NeoForge.EVENT_BUS.addListener(GpuTrial::stage);
            if (rig || gpu) {
                boss = true;
                VIEW = BossScene.VIEW; YAW = BossScene.YAW; PITCH = BossScene.PITCH;
            }
            NeoForge.EVENT_BUS.addListener(this::tick);
            NeoForge.EVENT_BUS.addListener(this::drive);
            NeoForge.EVENT_BUS.addListener(this::beforeFrame);
            NeoForge.EVENT_BUS.addListener(this::afterFrame);
        }

        private void enter(Stage next) {
            stage = next;
            entered = System.nanoTime();
            System.out.println("[LAB] " + next);
        }

        private void tick(ClientTickEvent.Post event) {
            if (stage == Stage.DONE) return;
            Minecraft mc = Minecraft.getInstance();
            try {
                if (stage != Stage.RUNNING && System.nanoTime() - entered > 180_000_000_000L) {
                    throw new IllegalStateException("Timeout at " + stage + " screen=" + mc.screen);
                }
                if (stage == Stage.TITLE) {
                    // Never take over a session opened by quick play or an existing connection.
                    if (mc.level != null || mc.getSingleplayerServer() != null || mc.getConnection() != null) {
                        enter(Stage.DONE);
                        return;
                    }
                    if (mc.getOverlay() != null) return;
                    if (mc.screen instanceof AccessibilityOnboardingScreen || mc.screen instanceof TitleScreen) {
                        ArtTrial.mark("title");
                        ArtTrial.validate(mc);
                        create(mc);
                    }
                    return;
                }
                if (stage == Stage.LOADING) {
                    if (mc.screen instanceof TitleScreen) throw new IllegalStateException("World creation failed");
                    if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null
                            || mc.screen != null || mc.getOverlay() != null) return;
                    server = mc.getSingleplayerServer();
                    checkWorld(server);
                    if (rig) RigVisual.install();
                    UUID playerId = mc.player.getUUID();
                    enter(Stage.BUILDING);
                    build = CompletableFuture.runAsync(() -> prepare(server, playerId), server);
                    return;
                }
                if (mc.getSingleplayerServer() != server || mc.level == null || mc.player == null) {
                    throw new IllegalStateException("Lost benchmark world");
                }
                if (stage == Stage.BUILDING && build.isDone()) {
                    build.join();
                    syncTicks=0;
                    enter(Stage.SYNC);
                }
                if (fight && stage==Stage.RUNNING) FightScene.drive(mc);
                if (stage==Stage.SYNC && ++syncTicks%20==0 && mc.screen==null && mc.getOverlay()==null) {
                    String audit=audit(mc);
                    System.out.println("[LAB] waiting "+audit+" at "+mc.player.position());
                    if (audit!=null && (fight ? !mc.player.isSpectator() : mc.player.isSpectator() && mc.player.position().distanceToSqr(VIEW)<.01)) {
                        mc.levelRenderer.allChanged();
                        if (mill!=null) millTrial=new MillTrial(results,scenario,mill);
                        else if (gpu) profile = new GpuTrial(results,scenario);
                        else if (rig) trial = new RigTrial(results,scenario);
                        else if(tide) tideSample = new TideSample(results,scenario);
                        else samples=new LabSample(results,boss?"boss":"workshop");
                        enter(Stage.RUNNING);
                    } else if (syncTicks>=1000) throw new IllegalStateException("Sync timed out");
                }
            } catch (Exception | LinkageError e) {
                fail(mc, e);
            }
        }

        private void create(Minecraft mc) throws IOException {
            Path game = mc.gameDirectory.toPath().toRealPath();
            Path saves = mc.getLevelSource().getBaseDir().toRealPath();
            if (game.getParent() == null || game.endsWith(".minecraft") || !saves.equals(game.resolve("saves"))
                    || (scenario != null && (!game.endsWith(scenario) || !game.getParent().endsWith("renderlab")))) {
                throw new IOException("Refusing non-isolated game directory " + game);
            }
            try (var entries = Files.list(saves)) {
                if (entries.findAny().isPresent()) throw new IOException("Refusing nonempty " + saves);
            }
            // Both creates must be exclusive. No existing world is opened, reused or deleted.
            results = Files.createDirectory(game.resolve("captures"));
            save = Files.createDirectory(saves.resolve(world));
            System.out.println("[LAB] " + save + " -> " + results);

            if (mc.screen instanceof AccessibilityOnboardingScreen onboarding) onboarding.onClose();
            if (!(mc.screen instanceof TitleScreen)) throw new IllegalStateException("Expected title screen");
            var opt = mc.options;
            opt.pauseOnLostFocus = false;
            opt.hideGui = true;
            opt.renderDistance().set(mill==null?5:mill.large?13:8);
            opt.simulationDistance().set(mill==null?5:mill.large?13:8);
            opt.setCameraType(fight?CameraType.THIRD_PERSON_BACK:CameraType.FIRST_PERSON);
            opt.fov().set(tide?53:68);
            opt.fovEffectScale().set(0.0);
            opt.bobView().set(false);
            opt.cloudStatus().set(CloudStatus.OFF);
            opt.enableVsync().set(false);
            opt.framerateLimit().set(260); // Minecraft skips limitDisplayFPS at 260.
            mc.getWindow().updateVsync(false);
            mc.getWindow().setFramerateLimit(260);

            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_DO_TRADER_SPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_DO_PATROL_SPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_RANDOMTICKING).set(0, null);
            var settings = new LevelSettings(world, GameType.SPECTATOR, false, fight?Difficulty.NORMAL:Difficulty.PEACEFUL,
                    true, rules, WorldDataConfiguration.DEFAULT);
            enter(Stage.LOADING);
            mc.createWorldOpenFlows().createFreshLevel(world, settings, new WorldOptions(SEED, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                            .value().createWorldDimensions(), mc.screen);
        }

        private void checkWorld(IntegratedServer current) throws IOException {
            if (current.isPublished() || !current.getWorldPath(LevelResource.ROOT).toRealPath().equals(save)
                    || !world.equals(current.getWorldData().getLevelName())) {
                throw new IOException("Refusing unexpected world");
            }
        }

        private void prepare(IntegratedServer current, UUID playerId) {
            try {
                checkWorld(current);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            var level = current.overworld();
            var player = current.getPlayerList().getPlayer(playerId);
            if (player == null || player.serverLevel() != level || current.getPlayerCount() != 1
                    || !(level.getChunkSource().getGenerator() instanceof FlatLevelSource)) {
                throw new IllegalStateException("Expected one player in a flat overworld");
            }
            level.setDayTime(mill!=null && mill.tour ? 3400 : 6000);
            level.setWeatherParameters(1_000_000, 0, false, false);
            player.setGameMode(GameType.SPECTATOR);
            if (fight) {
                FightScene.build(current,player);
                return;
            }
            if(tide) {
                TideScene.build(current,player);
                tideHost=current;
                return;
            }
            player.teleportTo(level, VIEW.x, VIEW.y, VIEW.z, YAW, PITCH);
            if (mill!=null) { mill.build(level); millHost=current; return; }
            if (boss) { BossScene.build(level); bossHost=current; }
            else { WorkshopScene.build(level); shopHost=current; }
        }

        private void beforeFrame(RenderFrameEvent.Pre event) {
            if (stage != Stage.RUNNING) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.getSingleplayerServer() == server) {
                if (tide) tideSample.prepare(mc);
                if (!fight) {
                    mc.player.setDeltaMovement(Vec3.ZERO);
                    if (mill!=null && millTrial.route!=null) millTrial.route.move(mc,VIEW);
                    else if (mill!=null && millTrial.closeUp()) mc.player.moveTo(mill.large?millTrial.inspection():MILL_CLOSE,180,20);
                    else mc.player.moveTo(VIEW, YAW, PITCH);
                }
                if (gpu) profile.begin();
                if (mill!=null) millTrial.begin();
            }
        }

        private void afterFrame(RenderFrameEvent.Post event) {
            if (stage != Stage.RUNNING) return;
            long now = System.nanoTime();
            Minecraft mc = Minecraft.getInstance();
            try {
                if (mc.getSingleplayerServer() != server || mc.level == null || mc.player == null
                        || mc.screen != null || ((mc.getOverlay() != null || mc.isPaused()) && !(mill!=null && millTrial.reloading()))
                        || fight==mc.player.isSpectator()) {
                    throw new IllegalStateException("Benchmark interrupted");
                }
                if (rig || tide || gpu || mill!=null) {
                    if (mill!=null) {
                        if (!millTrial.end(mc,now)) return;
                        millTrial.close();
                    } else if (gpu) {
                        if (!profile.end(mc, now)) return;
                        profile.close();
                    } else if (rig) {
                        if (!trial.frame(mc,now)) return;
                    } else {
                        if (!tideSample.frame(mc,now)) return;
                        tideSample.close();
                    }
                    Files.writeString(results.resolve("DONE.txt"),"complete");
                    enter(Stage.DONE);
                    mc.stop();
                } else if (samples.frame(mc,now)) {
                    var state=audit(mc);
                    if (state==null) throw new IllegalStateException("scene lost");
                    Files.writeString(results.resolve((boss?"boss":"workshop")+".txt"),state+"\n");
                    if(!boss) {
                        boss=true;
                        VIEW=BossScene.VIEW; YAW=BossScene.YAW; PITCH=BossScene.PITCH;
                        UUID id=mc.player.getUUID();
                        enter(Stage.BUILDING);
                        build=CompletableFuture.runAsync(()->prepare(server,id),server);
                        return;
                    }
                    Files.writeString(results.resolve("DONE.txt"),"complete");
                    enter(Stage.DONE);
                    mc.stop();
                }
            } catch (Exception | LinkageError e) {
                fail(mc, e);
            }
        }

        private void fail(Minecraft mc, Throwable error) {
            if (millTrial!=null) millTrial.close();
            if (profile!=null) profile.close();
            if(tideSample!=null) try { tideSample.close(); } catch (IOException e) { error.addSuppressed(e); }
            String reason = "[LAB] FAILED at " + stage + " " + error;
            System.err.println(reason);
            error.printStackTrace();
            enter(Stage.DONE);
            if (results != null) {
                try {
                    Files.writeString(results.resolve("FAILED.txt"), reason + "\n");
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
            if (mc.level == null || (server != null && mc.getSingleplayerServer() == server
                    && world.equals(server.getWorldData().getLevelName()))) mc.stop();
        }
    }
}

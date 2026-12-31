package dev.kansamu.pyrion;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** Only compiled by client.init.gradle. Never distributed. Runs on a fresh or explicitly cloned test save. */
@EventBusSubscriber(modid=Pyrion.ID, value=Dist.CLIENT)
public final class PlaytestDriver {
    private static final String NAME="P0-Survival";
    private static final boolean RESTORE=Boolean.getBoolean("pyrion.restore");
    private static final Path ROOT=Path.of(System.getProperty("pyrion.testDir")).toAbsolutePath().normalize();
    private static final long START=System.nanoTime();
    private static int stage,ticks;
    private static boolean arenaReady;
    private static CompletableFuture<?> pending;
    private static void check(boolean ok,String description) {
        if(!ok) throw new IllegalStateException(description);
    }
    private static void next(int value) {
        System.out.println("P0_STAGE "+value);
        stage=value;
        ticks=0;
    }
    private static void verifyResources(Minecraft mc) throws Exception {
        var resources=mc.getResourceManager();
        for(String key:new String[]{"textures/item/pyrion_crystal.png","sounds/album/beds/veyra.ogg"}) {
            try(var in=resources.getResourceOrThrow(Pyrion.id(key)).open()) {
                check(in.readNBytes(16).length==16,"Empty "+key);
            }
        }
        String text=net.minecraft.client.resources.language.I18n.get("manual.pyrion.lossa.body");
        check(!text.isBlank() && !text.contains("fifteen seconds") && !text.contains("十五秒")
                && text.contains("潮息露") && text.contains("禁卫") && text.contains("雷鳗") && text.contains("双锋")
                && text.contains("首领箱"), "Missing challenge order, gear or chest instructions " + text);
        check(net.minecraft.client.resources.language.I18n.get("manual.pyrion.trail_home.body").contains("门枕"),
                "Missing return instructions");
        for (var id : java.util.List.of("trail_elan", "trail_sova", "trail_canyon", "trail_lossa",
                "seal_guard", "seal_eel", "seal_duet", "stag", "golem")) {
            var k = "manual.pyrion." + id + ".body";
            check(net.minecraft.client.resources.language.I18n.exists(k), "Missing journal section " + k);
        }
        System.out.println("P0_RESOURCES journal="+text.length()+" sound and texture read");
    }
    private static void exercise(ServerPlayer player) throws Exception {
        var level=player.serverLevel();
        check(player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL && level.getDifficulty()==Difficulty.NORMAL,"expected normal survival");
        check(player.getInventory().countItem(Pyrion.JOURNAL.get())==1,"missing or duplicate first journal");
        check(!player.isInvulnerable() && player.getActiveEffects().isEmpty(),"unexpected benefits");
        var positions=ROOT.resolve("machine-pos.txt");
        BlockPos at;
        if(!RESTORE) {
            at=player.blockPosition().offset(4,4,0);
            Files.writeString(positions,Long.toString(at.asLong()));
            var steel=Pyrion.STEEL_FURNACE.get();
            var state=steel.defaultBlockState();
            level.setBlockAndUpdate(at,state);
            steel.setPlacedBy(level,at,state,player,ItemStack.EMPTY);
            level.setBlockAndUpdate(at.south(5),Pyrion.TANK.get().defaultBlockState());
            var f=(SteelFurnace)level.getBlockEntity(at);
            var t=(Tank)level.getBlockEntity(at.south(5));
            f.inventory.setItem(SteelFurnace.IRON,new ItemStack(Items.IRON_INGOT,3));
            f.inventory.setItem(SteelFurnace.COAL,new ItemStack(Items.COAL,2));
            check(t.port().fill(new FluidStack(Pyrion.SOURCE.get(),2162),FluidAction.EXECUTE)==2162,"tank setup");
            check(f.pullDose(t.port()),"fill furnace");
            // Fixed paused batch injected for serialization coverage only.
            f.progress=47;
            f.setChanged();
            check(WorkshopKnowledge.learn(player,"glue"),"failed to record research");
        } else {
            at=BlockPos.of(Long.parseLong(Files.readString(positions)));
            check(at.closerThan(player.blockPosition(),24),"unexpected save or player");
        }
        var furnace=(SteelFurnace)level.getBlockEntity(at);
        var tank=(Tank)level.getBlockEntity(at.south(5));
        check(furnace!=null && tank!=null,"lost machines");
        check(furnace.inventory.getItem(0).is(Items.IRON_INGOT) && furnace.inventory.getItem(0).getCount()==3,"iron");
        check(furnace.inventory.getItem(1).is(Items.COAL) && furnace.inventory.getItem(1).getCount()==2,"coal");
        check(furnace.inventory.getItem(2).isEmpty() && furnace.progress==47 && furnace.requestedDose()==0,"paused batch");
        check(tank.stored().getAmount()==2037,"liquid");
        check(WorkshopKnowledge.known(player).contains("glue"),"research");
        System.out.println("P0_STATE restore="+RESTORE+" normal survival journal=1 iron=3 coal=2 paused=47 tank=2037 research=glue");
        WorkshopGuide.consult(player,"");
    }
    // These cases use a copied world, an injected test gate and totem. The crossing,
    // cooldown, inventory, server-side arrival job and save/load are the live game paths.
    private static final String TRIP=System.getProperty("pyrion.trip","none");
    private static void arena(ServerPlayer p) {
        var level=p.serverLevel();
        var site=LossaTrials.MARLIN;
        var cache=site.cache;
        check(level.dimension()==GroveTravel.WOODS && p.isAlive(),"lost woods data");
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        var hit=new net.minecraft.world.phys.BlockHitResult(cache.getCenter(),net.minecraft.core.Direction.UP,cache,false);
        if(TRIP.equals("arena-start")) {
            // Isolated save/reload fixture. The survival trail earns these clears by fighting.
            LossaSeals.visit(level).record(LossaTrials.GUARD);
            LossaSeals.visit(level).record(LossaTrials.EEL);
            level.getChunkAt(cache);
            level.getChunkAt(site.center);
            p.teleportTo(cache.getX()+.5,cache.getY()+1,cache.getZ()+.5);
            check(p.isHolding(Pyrion.TOTEM.get()),"no totem");
            level.getBlockState(cache).useItemOn(p.getMainHandItem(),level,p,hand,hit);
        }
        var state=level.getBlockState(cache);
        if(TRIP.equals("arena-start") || TRIP.equals("arena-win")) {
            var boss=(LossaGuardian)level.getEntity(site.guardianId(0));
            var other=(LossaGuardian)level.getEntity(site.guardianId(1));
            check(state.getValue(LossaCache.ACTIVE) && boss!=null && other!=null,"duet missing "+state);
            var strike=level.damageSources().playerAttack(p);
            p.teleportTo(site.center.getX()+2.5,site.center.getY(),site.center.getZ()+.5);
            if(TRIP.equals("arena-start")){
                for(int i=0;i<48 && boss.ward()<0;i++) {
                    boss.invulnerableTime=0;
                    boss.hurt(strike,16);
                }
                boss.invulnerableTime=0;
                boss.hurt(strike,12);
                check(boss.ward()>0 && boss.marked()==boss.duoSlot(),"ward mark failed");
                System.out.println("P0_WARD raising="+boss.ward()+" marked="+boss.marked());
            } else {
                check(boss.ward()>0 && boss.marked()==boss.duoSlot() && other.ward()==boss.ward(),"missing restored shield");
                other.invulnerableTime=0;
                other.hurt(strike,12);
                check(boss.ward()==0 && other.ward()==0,"switch failed");
                other.invulnerableTime=0;
                other.hurt(strike,1000);
                check(level.getBlockState(cache).getValue(RainCache.STAGE)==1,"victory failed");
                p.teleportTo(cache.getX()+.5,cache.getY()+1,cache.getZ()+.5);
                System.out.println("P0_WARD restored switched defeated unclaimed=1");
            }
        } else if(TRIP.equals("arena-claim")) {
            check(state.getValue(RainCache.STAGE)==1 && !state.getValue(LossaCache.ACTIVE),"lost pending reward");
            p.getInventory().selected=7;
            check(p.getMainHandItem().isEmpty(),"claim slot");
            state.useWithoutItem(level,p,hit);
            check(level.getBlockState(cache).getValue(RainCache.STAGE)==2,"cannot claim");
            System.out.println("P0_LOOT claimed=1");
        } else {
            check(TRIP.equals("arena-rematch") && state.getValue(RainCache.STAGE)==2,"loot rolled back");
            p.getInventory().selected=1;
            check(p.isHolding(Pyrion.TOTEM.get()),"lost totem");
            state.useItemOn(p.getMainHandItem(),level,p,hand,hit);
            check(site.occupied(level) && level.getBlockState(cache).getValue(RainCache.STAGE)==2,"cannot rematch");
            System.out.println("P0_LOOT rematch=1 noSecondChest=true");
        }
    }
    private static void trip(ServerPlayer p) throws Exception {
        var overworld=p.getServer().overworld();
        var at=BlockPos.of(Long.parseLong(Files.readString(ROOT.resolve("machine-pos.txt"))));
        var sill=at.offset(-4,0,-4);
        var level=p.serverLevel();
        check(RESTORE && WorkshopKnowledge.known(p).contains("glue"),"not a known test copy");
        if(TRIP.equals("arena-start")) {
            var cache=LossaTrials.MARLIN.cache;
            p.teleportTo(cache.getX()+.5,cache.getY()+1,cache.getZ()+.5);
            return;
        }
        if(TRIP.startsWith("arena-")) { arena(p); return; }
        if(TRIP.equals("enter")) {
            check(level==overworld && sill.closerThan(p.blockPosition(),14),"invalid home");
            for(int x=-1;x<=2;x++) {
                var base=sill.offset(x,0,0);
                level.setBlockAndUpdate(base.below(),net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState());
                for(int y=0;y<=4;y++) level.setBlockAndUpdate(base.above(y),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            }
            check(GroveFrame.tryBuild(level,sill,net.minecraft.core.Direction.EAST),"build frame");
            p.teleportTo(sill.getX()+.5,sill.getY()+1,sill.getZ()+.5);
            p.getInventory().selected=1;
            check(p.getMainHandItem().isEmpty(),"totem slot occupied");
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Pyrion.TOTEM.get()));
            use(p,sill);
        } else {
            check(level.dimension()==GroveTravel.WOODS && GroveTravel.origin(p.getPersistentData(),overworld).equals(sill),"lost origin crossing restart");
            var exit=GroveLanding.get(level).exit();
            check(exit!=null && p.isHolding(Pyrion.TOTEM.get()),"missing return target or item");
            System.out.println("P0_RESTORED_WOODS feet="+p.blockPosition()+" exit="+exit+" origin="+sill);
            if(TRIP.equals("death")) {
                check(!level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY),"unexpected keepInventory");
                p.kill();
                return;
            }
            check(TRIP.equals("return"),"invalid trip");
            overworld.setBlockAndUpdate(sill.above(),net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState());
            var floor=exit.below();
            check(!level.getBlockState(floor).isAir(),"missing base block");
            level.setBlockAndUpdate(exit,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            p.teleportTo(exit.getX()+.5,exit.getY(),exit.getZ()+.5);
            use(p,floor);
            check(p.level()==overworld && p.blockPosition().closerThan(sill,3) && !p.blockPosition().equals(sill.above())
                    && GroveTravel.safe(overworld,p.blockPosition()),"blocked gate did not recover");
            check(p.isHolding(Pyrion.TOTEM.get()) && p.getInventory().countItem(Pyrion.JOURNAL.get())==1,"lost items");
            System.out.println("P0_BROKEN_GATE safe="+p.blockPosition());
        }
    }
    private static void use(ServerPlayer p,BlockPos clicked) {
        var hit=new net.minecraft.world.phys.BlockHitResult(clicked.getCenter(),net.minecraft.core.Direction.UP,clicked,false);
        var use=new net.minecraft.world.item.context.UseOnContext(p,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
        check(p.getMainHandItem().useOn(use).consumesAction(),"totem ignored click");
    }
    static void finish(Minecraft mc) {
        next(4);
        mc.level.disconnect();
        mc.disconnect(new TitleScreen());
    }
    // Deterministically exercise the stale callback observed on immediate exit. The
    // synthetic holder has no chunk, never enters the map and never acquires tickets.
    @SubscribeEvent public static void probeStoppedUnload(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        if(!TRIP.equals("probe")) return;
        try {
            var level=event.getServer().getLevel(GroveTravel.WOODS);
            var source=level.getChunkSource();
            var map=source.chunkMap;
            var pos=new net.minecraft.world.level.ChunkPos(3_000_000,3_000_000);
            var h=new net.minecraft.server.level.ChunkHolder(pos,45,level,source.getLightEngine(),null,null);
            var type=net.minecraft.server.level.ChunkMap.class;
            var schedule=type.getDeclaredMethod("scheduleUnload",long.class,net.minecraft.server.level.ChunkHolder.class);
            var access=type.getDeclaredField("unloadQueue");
            schedule.setAccessible(true);
            access.setAccessible(true);
            var queue=(java.util.Queue<?>)access.get(map);
            h.increaseGenerationRefCount();
            var before=queue.size();
            try {
                check(h.getSaveSyncFuture().isDone() && !h.isReadyForSaving(),"inconsistent synthetic holder");
                schedule.invoke(map,pos.toLong(),h);
                check(before==queue.size(),"stale callback requeued");
            } finally { h.decreaseGenerationRefCount(); }
            System.out.println("P0_UNLOAD stale=ignored refs=released");
        } catch(Exception ex) { System.out.println("P0_PROBE_FAILED "+ex); }
    }
    @SubscribeEvent public static void journalHud(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) {
        if (TRIP.equals("journal")) JournalProbe.hud(event.getGuiGraphics());
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(Boolean.getBoolean("pyrion.trail")) { TrailClient.tick(); return; }
        if(stage<0) return;
        var mc=Minecraft.getInstance();
        try {
            check(System.nanoTime()-START<210_000_000_000L,"timeout stage="+stage+" screen="+mc.screen);
            if(mc.getOverlay()!=null) return;
            ticks++;
            if(stage==0 && mc.screen instanceof TitleScreen) {
                check(ROOT.toRealPath().equals(mc.gameDirectory.toPath().toRealPath()),"unrecognized game directory");
                check(ROOT.getFileName().toString().matches("p0-[0-9]+"),"unrecognized sandbox");
                check(Files.exists(ROOT.resolve("saves/"+NAME))==RESTORE,"unexpected save");
                if (TRIP.equals("audio")) {
                    if (SoundtrackProbe.tick(mc)) { stage=-1; mc.stop(); }
                    return;
                }
                if (TRIP.equals("boss-audio")) {
                    if (BossAudioProbe.tick(mc)) { stage=-1; mc.stop(); }
                    return;
                }
                mc.options.pauseOnLostFocus=false;
                mc.options.renderDistance().set(5);
                mc.options.simulationDistance().set(5);
                verifyResources(mc);
                next(1);
                if(RESTORE) mc.createWorldOpenFlows().openWorld(NAME,()->{throw new IllegalStateException("save load cancelled");});
                else mc.createWorldOpenFlows().createFreshLevel(NAME,
                        new LevelSettings(NAME,GameType.SURVIVAL,false,Difficulty.NORMAL,false,new GameRules(),WorldDataConfiguration.DEFAULT),
                        new WorldOptions(20261225L,true,false),WorldPresets::createNormalWorldDimensions,mc.screen);
            } else if(stage==1 && RESTORE && mc.screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen backup
                    && backup.getTitle().getString().equals(net.minecraft.network.chat.Component.translatable("selectWorld.backupQuestion.experimental").getString())) {
                var backupButton=net.minecraft.network.chat.Component.translatable("selectWorld.backupJoinConfirmButton").getString();
                for(var widget:backup.children()) {
                    if(widget instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals(backupButton)){
                        System.out.println("P0_BACKUP experimental test copy");
                        b.onPress();
                        break;
                    }
                }
            } else if(stage==1 && ticks%120==0 && mc.screen!=null) {
                System.out.println("P0_AWAIT "+mc.screen.getClass().getSimpleName()+" "+mc.screen.getTitle().getString());
            } else if(stage==1 && mc.player!=null && mc.level!=null && mc.screen==null && mc.player.tickCount>=25) {
                var s=mc.getSingleplayerServer();
                check(s!=null && !s.isPublished() && s.getWorldPath(LevelResource.ROOT).toRealPath().equals(ROOT.resolve("saves/"+NAME).toRealPath()),"wrong save");
                var id=mc.player.getUUID();
                next(2);
                pending=s.submit(()->{
                    try {
                        var p=s.getPlayerList().getPlayer(id);
                        if(TRIP.equals("journal")) WorkshopGuide.consult(p,"");
                        else if(TRIP.equals("none") || TRIP.equals("probe")) exercise(p);
                        else trip(p);
                    }
                    catch(Exception ex){throw new RuntimeException(ex);}
                });
            } else if(stage==2 && pending.isDone()) {
                pending.join();
                if (TRIP.equals("journal")) {
                    if (ticks > 1200) throw new IllegalStateException("journal screen did not open");
                    if (mc.screen instanceof WorkshopGuideScreen guide && ticks > 16) {
                        JournalProbe.step(mc, guide, ROOT);
                    } else if (ticks > 16) JournalProbe.scene(mc, ROOT);
                } else if(TRIP.equals("arena-start") && !arenaReady) {
                    if(ticks<60) return;
                    var server=mc.getSingleplayerServer();
                    var id=mc.player.getUUID();
                    arenaReady=true;
                    ticks=0;
                    pending=server.submit(()->{arena(server.getPlayerList().getPlayer(id));});
                } else if(!TRIP.equals("none") && !TRIP.equals("probe")) {
                    if(TRIP.equals("death") && mc.player!=null && mc.player.isDeadOrDying() && ticks>25) {
                        next(6);
                        mc.player.respawn();
                    } else if(!TRIP.equals("death") && mc.player!=null && mc.screen==null && ticks>(TRIP.startsWith("arena-")?32:80) &&
                            mc.level.dimension()==(TRIP.equals("enter") || TRIP.startsWith("arena-")?GroveTravel.WOODS:Level.OVERWORLD)) {
                        System.out.println("P0_CROSS "+TRIP+" at="+mc.player.blockPosition()+" ticks="+ticks);
                        finish(mc);
                    } else if(ticks>1400) throw new IllegalStateException("trip did not finish "+TRIP+" stage="+mc.screen);
                } else if(mc.screen instanceof WorkshopGuideScreen && ticks>16) {
                    Screenshot.grab(ROOT.toFile(),"journal.png",mc.getMainRenderTarget(),msg->System.out.println("P0_CAPTURE "+msg.getString()));
                    mc.setScreen(null);
                    next(3);
                    pending=mc.reloadResourcePacks();
                }
            } else if(stage==3 && pending.isDone() && ticks>=12) {
                pending.join();
                verifyResources(mc);
                finish(mc);
            
            } else if(stage==6 && mc.player!=null && !mc.player.isDeadOrDying() && mc.screen==null && ticks>40) {
                var s=mc.getSingleplayerServer();
                var id=mc.player.getUUID();
                next(7);
                pending=s.submit(()->{
                    var p=s.getPlayerList().getPlayer(id);
                    check(p.level()==s.overworld() && p.getInventory().countItem(Pyrion.TOTEM.get())==0,"death drop/respawn");
                    check(WorkshopKnowledge.known(p).contains("glue"),"lost research after death");
                    System.out.println("P0_RESPAWN overworld research=glue invTotems=0");
                });
            } else if(stage==7 && pending.isDone()) {
                pending.join();
                finish(mc);
            } else if(stage==4 && mc.getSingleplayerServer()==null && ticks>10) {
                check(Files.isRegularFile(ROOT.resolve("saves/"+NAME+"/level.dat")),"missing saved level");
                System.out.println("P0_PASS restore="+RESTORE);
                next(-1);
                mc.stop();
            }
        } catch(Throwable t) {
            t.printStackTrace();
            System.out.println("P0_FAIL stage="+stage+" "+t);
            next(-1);
            mc.stop();
        }
    }
}

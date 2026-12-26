package dev.kansamu.pyrion;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.*;
import static dev.kansamu.pyrion.TrailBag.*;
import static net.minecraft.world.InteractionHand.*;

final class TrailClient {
    static final String NAME="Trail-Survival";
    static final Path ROOT=Path.of(System.getProperty("pyrion.testDir"));
    static final long BEGIN=System.nanoTime();
    static final BlockPos[] SEALS={CrownStone.SITE,CrownStone.FORGE,LossaTrials.GUARD.cache,LossaTrials.EEL.cache,LossaTrials.MARLIN.cache};
    static TrailBag bag;
    static TrailStart start;
    static final String STAG_CHECK=System.getProperty("pyrion.stagCheck","");
    static TrailFight fight;
    static TrailSave saved;
    static int stage, ticks, index, frames;
    static long stageStart=BEGIN;
    static float low,last;
    static String label="";
    static CompletableFuture<?> wait;
    static void next(int n){log("STAGE "+n+" after="+ticks+" trial="+index);stage=n;ticks=0;stageStart=System.nanoTime();}
    static void run(Minecraft mc,int n,Consumer<ServerPlayer> job) {
        var server=mc.getSingleplayerServer();
        var id=mc.player.getUUID();
        wait=server.submit(()->job.accept(server.getPlayerList().getPlayer(id)));
        next(n);
    }
    static void photo(Minecraft mc, String key){
        String file=String.format(Locale.ROOT,"%04d-%s-%04d.png",frames++,key,ticks);
        Screenshot.grab(ROOT.toFile(),file,mc.getMainRenderTarget(),msg->{});
    }
    static void warp(ServerPlayer p,BlockPos pos){
        p.serverLevel().getChunkAt(pos);
        p.teleportTo(pos.getX()+.5,pos.getY()+.05,pos.getZ()+.5);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance=0;
    }
    static void totem(ServerPlayer p,BlockPos pos) {
        warp(p,pos.above());
        var hit=new BlockHitResult(pos.getCenter(),Direction.UP,pos,false);
        check(p.getMainHandItem().is(Pyrion.TOTEM.get()),"lost totem");
        var ctx=new net.minecraft.world.item.context.UseOnContext(p,MAIN_HAND,hit);
        check(p.getMainHandItem().useOn(ctx).consumesAction(),"totem ignored at "+pos);
    }
    static void enter(ServerPlayer p){
        if(!p.isHolding(Pyrion.TOTEM.get()))p.setItemInHand(MAIN_HAND,bag.take(Pyrion.TOTEM.get(),1));
        totem(p,start.sill);
    }
    static void home(ServerPlayer p){
        totem(p,GroveLanding.get(p.serverLevel()).exit());
    }
    static void sampleAndReturn(ServerPlayer p) {
        TrailGlue.source(bag);
        TrailGuide.record(p,"woods_sample");
        firstReturn(p);
    }
    static void firstReturn(ServerPlayer p) {
        if(p.level().dimension()==Level.OVERWORLD)return;
        check(p.level().dimension()==GroveTravel.WOODS,"unexpected first return dimension "+p.level().dimension());
        // useOn consumes the interaction even when the server's travel cooldown blocks it.
        if(p.getCooldowns().isOnCooldown(Pyrion.TOTEM.get())){
            log("FIRST_RETURN waiting for totem cooldown");
            return;
        }
        home(p);
        check(p.level().dimension()==Level.OVERWORLD,"totem failed to return from forest at "+p.position());
        log("FIRST_RETURN totem reached overworld");
    }
    static void startTrip(ServerPlayer p) {
        TrailGuide.record(p,"empty");
        bag=new TrailBag(p);start=new TrailStart(bag);
        start.build();
        bag.report();
    }
    static void equip(ServerPlayer p) {
        var inv=p.getInventory();
        inv.setItem(2,p.getMainHandItem());inv.selected=2;
        if(TrailLoadout.ISSUED) TrailLoadout.issue(p);
        else {
            p.setItemSlot(EquipmentSlot.HEAD,bag.take(SteelGear.HELMET.get(),1));
            p.setItemSlot(EquipmentSlot.CHEST,bag.take(SteelGear.CHEST.get(),1));
            p.setItemSlot(EquipmentSlot.LEGS,bag.take(SteelGear.LEGS.get(),1));
            p.setItemSlot(EquipmentSlot.FEET,bag.take(SteelGear.BOOTS.get(),1));
            p.setItemInHand(OFF_HAND,bag.take(PyrionShield.STEEL.get(),1));
            inv.setItem(0,bag.take(SteelGear.SWORD.get(),1));
            inv.setItem(3,bag.take(Infusion.TIDE.vial.get(),12));
        }
        var meat=bag.count(Items.COOKED_BEEF)>=bag.count(Items.COOKED_PORKCHOP)?Items.COOKED_BEEF:Items.COOKED_PORKCHOP;
        inv.setItem(1,bag.take(meat,bag.count(meat)));
        inv.setItem(4,bag.take(Pyrion.RESONANT_FRUIT.get(),2));
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(2));
        p.inventoryMenu.broadcastChanges();
        log("GEAR "+p.getArmorSlots()+" meals="+inv.getItem(1)+" vials="+inv.getItem(3));
    }
    static void position(ServerPlayer p){
        if (Boolean.getBoolean("pyrion.duetAudio") && index == 4) {
            // Isolated soundcheck only. The full route must earn both prerequisite seals.
            var route = LossaSeals.visit(p.serverLevel());
            route.record(LossaTrials.GUARD);
            route.record(LossaTrials.EEL);
            log("DUET_AUDIO fixture=guard+eel");
        }
        var seal=SEALS[index];
        var site=LossaTrials.at(seal);
        warp(p,site==null?seal.north(2):seal.above());
        log("ARRIVE "+seal+" state="+p.level().getBlockState(seal)+" hp="+p.getHealth());
    }
    static void summon(ServerPlayer p){
        TrailGuide.boss(p,index,"before");
        var seal=SEALS[index];var world=p.serverLevel();
        var inv=p.getInventory();inv.selected=2;
        check(p.getMainHandItem().is(Pyrion.TOTEM.get()),"missing totem "+inv.items);
        var hit=new BlockHitResult(seal.getCenter(),Direction.UP,seal,false);
        var state=world.getBlockState(seal);
        state.useItemOn(p.getMainHandItem(),world,p,MAIN_HAND,hit);
        check(CrownStone.guarded(world,seal),"summon failed "+seal+" "+state);
        inv.selected=0;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
        TrailLoadout.audit(p,index,false);
        log("SUMMON "+index+" hp="+p.getHealth()+" food="+p.getFoodData().getFoodLevel()+" armor="+p.getArmorValue());
    }
    static void collect(ServerPlayer p) {
        var level=p.serverLevel();var seal=SEALS[index];var site=LossaTrials.at(seal);
        check(p.isAlive() && !CrownStone.guarded(level,seal),"fight not won");
        if(site!=null){
            check(FieldJournal.discoveries(p).contains(LossaSeals.mark(site)),"no credit");
            warp(p,seal.above());
            var s=level.getBlockState(seal);
            var hit=new BlockHitResult(seal.getCenter(),Direction.UP,seal,false);
            check(s.getValue(RainCache.STAGE)==1,"no cache");
            var pack = p.getInventory();
            int held = pack.selected;
            for (int i = 4; i < 9; i++) if (pack.getItem(i).isEmpty()) { pack.selected = i; break; }
            check(p.getMainHandItem().isEmpty(),"no free hand for cache");
            try { s.useWithoutItem(level,p,hit); }
            finally { pack.selected = held; }
            check(level.getBlockState(seal).getValue(RainCache.STAGE)==2,"claim failed");
        }
        var area=site!=null?new AABB(site.center).inflate(33):index==0?CrownStone.AREA:CrownStone.FORGE_AREA;
        for(var drop:level.getEntitiesOfClass(ItemEntity.class,area)) {
            if(drop.isAlive() && drop.getItem().getItem().builtInRegistryHolder().key().location().getNamespace().equals(Pyrion.ID)){
                bag.keep(drop.getItem().copy());drop.discard();
            }
        }
        var inv=p.getInventory();
        // With a tide core there is no vial stack. A cache can place its relic into slot 3.
        if (!inv.getItem(3).is(Infusion.TIDE.vial.get())) bag.keep(inv.removeItemNoUpdate(3));
        for(int i=4;i<36;i++)bag.keep(inv.removeItemNoUpdate(i));
        TrailLoadout.audit(p,index,true);
        TrailGuide.boss(p,index,"loot");
        log("LOOT "+index+" vials="+inv.getItem(3)+" meat="+inv.getItem(1)+" hp="+p.getHealth()+" shield="+p.getOffhandItem().getDamageValue());
        if(index==0)check(bag.count(Pyrion.SHED_CROWN.get())>0,"missing crown");
        if(index==1)check(bag.count(Pyrion.GOLEM_CORE.get())>0,"missing core");
        if(site!=null)check(bag.count(LossaSeals.relic(site))>0,"missing relic");
        if(index==4) {
            check(LossaSeals.visit(level).open(),"no lift");
            check(LossaSeals.embark(level,seal,p),"could not begin lift");
        }
    }
    static void tick(){
        if(stage<0)return;
        var mc=Minecraft.getInstance();
        try {
            check(System.nanoTime()-BEGIN<1_400_000_000_000L,"whole client timeout");
            TrailRestore.monitor(mc);
            if(mc.getOverlay()!=null)return;
            if(wait!=null){
                if(!wait.isDone())return;
                wait.join();wait=null;
            }
            ticks++;
            if(stage==0 && mc.screen instanceof TitleScreen){
                boolean fromClone=!TrailRestore.SOURCE.isEmpty();
                if(!fromClone) TrailRestore.sandbox(mc,false);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.pauseOnLostFocus=false;
                mc.options.renderDistance().set(6);mc.options.simulationDistance().set(5);
                if(fromClone){TrailRestore.open(mc);return;}
                next(1);
                mc.createWorldOpenFlows().createFreshLevel(NAME,
                        new LevelSettings(NAME,GameType.SURVIVAL,false,Difficulty.NORMAL,false,new GameRules(),WorldDataConfiguration.DEFAULT),
                        new WorldOptions(20261225L,true,false),WorldPresets::createNormalWorldDimensions,mc.screen);
                return;
            }
            if(stage==20){
                if(mc.getSingleplayerServer()!=null || ticks<=12 || !(mc.screen instanceof TitleScreen))return;
                if(saved!=null) TrailRestore.open(mc);
                else {
                    TrailRestore.sandbox(mc,true);
                    log("PASS frames="+frames+TrailCombat.totals()
                            +(TrailRestore.SOURCE.isEmpty()?"":" clone="+TrailRestore.SOURCE));
                    stage=-1;mc.stop();
                }
                return;
            }
            if(ticks>5400)throw new IllegalStateException("stage timeout "+stage+" "+mc.screen+" "+label);
            if(mc.player==null||mc.level==null||mc.screen!=null && !mc.player.isDeadOrDying())return;
            var player=mc.player;
            if(player.isDeadOrDying())throw new IllegalStateException("death "+label+" t="+ticks);
            if(Boolean.getBoolean("pyrion.eelShow")){TrailEelShow.tick(mc);return;}
            if(TrailLandscape.active()){TrailLandscape.tick(mc);return;}
            switch(stage){
                case 1 -> {if(ticks>95 && player.tickCount>70){TrailCombat.verify(mc);photo(mc,"empty");run(mc,2,TrailClient::startTrip);}}
                case 2 -> {if(ticks>24){photo(mc,"steel");run(mc,3,p->{TrailGuide.record(p,"steel_gate");TrailFood.prepare(bag);enter(p);});}}
                case 3 -> {
                    if(mc.level.dimension()==GroveTravel.WOODS && ticks>80){
                        photo(mc,"arrival");
                        if(TrailGuideTour.enabled()) run(mc,23,TrailGuideTour::begin);
                        else run(mc,4,p->{TrailGuide.record(p,"woods");sampleAndReturn(p);});
                    }
                }
                case 23 -> TrailGuideTour.tick(mc);
                case 4 -> {
                    if(mc.level.dimension()==GroveTravel.WOODS && ticks%10==0){
                        // Keep the stage timeout running and never repeat the harvest.
                        var server=mc.getSingleplayerServer();
                        var id=player.getUUID();
                        wait=server.submit(()->firstReturn(server.getPlayerList().getPlayer(id)));
                    }else if(mc.level.dimension()==Level.OVERWORLD && ticks>75)run(mc,5,p->{
                        TrailGuide.record(p,"first_return");
                        TrailBrewing.prepare(bag);TrailGlue.process(bag);bag.report();
                    });
                }
                case 5 -> {if(ticks>22){photo(mc,"brewing");run(mc,6,p->{TrailGuide.record(p,"brewed");equip(p);enter(p);});}}
                case 6 -> {
                    if(Boolean.getBoolean("pyrion.eelCheck"))index=3;
                    else if(Boolean.getBoolean("pyrion.duetAudio"))index=4;
                    if(mc.level.dimension()==GroveTravel.WOODS && ticks>60)run(mc,7,TrailClient::position);}
                case 7 -> {if(ticks>(index<2?45:18) && mc.level.hasChunkAt(SEALS[index])){
                    photo(mc,"seal"+index);fight=new TrailFight(SEALS[index]);last=low=player.getHealth();
                    run(mc,8,TrailClient::summon);
                }}
                case 8 -> {
                    boolean done=fight.tick(mc);
                    String now=fight.label();
                    if(last>player.getHealth())log("WOUND "+now+" t="+ticks+" hp="+player.getHealth()+" air="+player.getAirSupply());
                    if((!STAG_CHECK.isEmpty() && (now.equals("STAG_REND") || now.equals("STAG_RENEW")))
                            || (Boolean.getBoolean("pyrion.eelCheck") && now.equals("EEL_CHARGE") && ticks%3==0) || ticks%24==0 || !now.equals(label) || last>player.getHealth())photo(mc,now);
                    low=Math.min(low,player.getHealth());last=player.getHealth();label=now;
                    if(done){
                        log("WIN "+label+" ticks="+ticks+" low="+low+TrailCombat.totals());
                        if(!STAG_CHECK.isEmpty() && index==0) {
                            log("STAG_CHECK "+STAG_CHECK+" complete");stage=-1;mc.stop();
                        } else if(Boolean.getBoolean("pyrion.eelCheck")) {
                            log("EEL_CHECK complete");stage=-1;mc.stop();
                        } else if(Boolean.getBoolean("pyrion.duetAudio")) {
                            log("DUET_AUDIO complete");stage=-1;mc.stop();
                        } else next(9);
                    }
                }
                case 9 -> {if(ticks>25)run(mc,10,TrailClient::collect);}
                case 10 -> {
                    if(index==4){
                        if(player.getEyeY()>=Lossa.SEA-1 && ticks>10) {
                            photo(mc,"surface");player.getInventory().selected=2;next(11);
                        }else check(ticks<260,"ascent stopped "+player.position());
                    }else if(ticks>10){index++;run(mc,7,TrailClient::position);}
                }
                case 11 -> {if(ticks>8)run(mc,12,p->{TrailGuide.record(p,"surface");home(p);});}
                case 12 -> {if(mc.level.dimension()==Level.OVERWORLD && ticks>44)run(mc,13,p->{
                    TrailGuide.record(p,"factory");
                    TrailReturn.finish(bag);
                    TrailGuide.record(p,"conch");
                    TrailRegional.finish(bag);bag.report();
                    check(bag.count(Pyrion.TIDE_CONCH.get())>=1,"no conch");
                    bag.keep(p.getMainHandItem());p.setItemInHand(MAIN_HAND,bag.take(Pyrion.TIDE_CONCH.get(),1));
                    warp(p,bag.at(9,1));
                });}
                case 13 -> {if(ticks>40){
                    photo(mc,"return");run(mc,16,p->{TrailGuide.record(p,"upgraded");saved=TrailSave.store(bag);});
                }}
                case 16 -> {if(ticks>15){
                    bag=null;start=null;fight=null;
                    next(20);mc.level.disconnect();mc.disconnect(new TitleScreen());
                }}
                case 14 -> {if(player.tickCount>50 && ticks>75){
                    if(saved==null){
                        TrailCombat.verify(mc);
                        run(mc,16,p->saved=TrailSave.fromClone(p));
                    } else run(mc,15,p->{TrailGuide.record(p,"reloaded");saved.verify(p);});
                }}
                case 15 -> {if(ticks>18){
                    photo(mc,"restored");saved=null;next(20);
                    mc.level.disconnect();mc.disconnect(new TitleScreen());
                }}
            }
        }catch(Throwable t){
            if(fight!=null && mc.player!=null)fight.release(mc);
            t.printStackTrace();log("FAIL stage="+stage+" "+t);stage=-1;mc.stop();
        }
    }
}
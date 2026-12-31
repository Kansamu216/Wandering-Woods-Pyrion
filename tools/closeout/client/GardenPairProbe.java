package dev.kansamu.pyrion;
import java.nio.file.*;
import java.net.InetAddress;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value="pyrion",dist=Dist.CLIENT)
public class GardenPairProbe {
    final boolean guest=Boolean.getBoolean("pair.guest");
    final int port=Integer.getInteger("pair.port",0);
    final Path sync=Path.of(System.getProperty("pair.sync","."));
    final long start=System.nanoTime();
    boolean launched,joined,exiting;
    volatile boolean stopped;
    int step,age,wait;
    public GardenPairProbe(){
        if(port>0 && Files.exists(Path.of("isolation.marker")) && Path.of(".").toAbsolutePath().normalize().getParent().endsWith("build/industry")){
            NeoForge.EVENT_BUS.addListener(this::client);
            if(!guest)NeoForge.EVENT_BUS.addListener(this::server);
        }
    }
    static void log(String line){try{Files.writeString(Path.of("result.txt"),line+"\n",StandardOpenOption.CREATE, StandardOpenOption.APPEND);}catch(Exception e){throw new RuntimeException(e);}}
    static void check(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}
    boolean flag(String name){return Files.exists(sync.resolve(name));}
    void signal(String name) throws Exception{Files.createFile(sync.resolve(name));}
    void fail(Throwable x){
        log("FAIL step="+step+" "+x);x.printStackTrace();
        try{signal("fail");}catch(Exception ignored){}
        stopped=true;
    }
    void connect(Minecraft m){
        var ip="127.0.0.1:"+port;
        ConnectScreen.startConnecting(new TitleScreen(),m,ServerAddress.parseString(ip),
            new ServerData("loopback",ip,ServerData.Type.OTHER),false,null);
    }
    void client(ClientTickEvent.Post ev){
        if(exiting)return;
        var m=Minecraft.getInstance();
        try{
            if(stopped||flag("fail")||flag("pass")){
                if(++wait>25){exiting=true;m.stop();}
                return;
            }
            if(System.nanoTime()-start>180000000000L)throw new IllegalStateException("timeout "+m.screen);
            if(!launched && m.screen instanceof TitleScreen && m.getOverlay()==null){
                if(guest&&!flag("ready"))return;
                launched=true;
                log("starting "+m.getUser().getName());
                if(guest)connect(m);
                else m.createWorldOpenFlows().openWorld("Industry",()->fail(new Exception("cancelled")));
                return;
            }
            if(m.player==null || m.level==null || m.getOverlay()!=null)return;
            if(!joined && m.screen==null){joined=true;signal(guest?"bob":"alice");log("playing "+m.player.getUUID());}
            String who=guest?"B":"A";
            if(flag("breathe")&&!flag("air"+who)&&m.player.isUnderWater()&&m.player.getAirSupply()>240){
                log("client air "+m.player.getAirSupply());signal("air"+who);
            }
            if(flag("fork")&&!flag("fork"+who)&&m.level.dimension()==net.minecraft.world.level.Level.OVERWORLD){
                var open=net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;
                var target=m.level.getBlockState(new BlockPos(13,-59,20));
                if(target.is(Pyrion.BREATH_GARDEN.get())&&target.getValue(open)){
                    log("client fork east OPEN");signal("fork"+who);
                }
            }
            if(flag("loot")&&!flag("loot"+who)&&m.player.getInventory().countItem(Pyrion.TWIN_CREST.get())==1){
                log("client crest=1");signal("loot"+who);
            }
        }catch(Throwable x){fail(x);}
    }
    void next(){log("step "+step+" took "+age+" ticks");step++;age=0;}
    static void at(ServerPlayer p,ServerLevel level,BlockPos pos){
        p.teleportTo(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        p.setDeltaMovement(0,0,0);
    }
    static void verify(ServerPlayer p){
        check(p.getInventory().countItem(Pyrion.TWIN_CREST.get())==1,"wrong loot "+p);
        check(FieldJournal.discoveries(p).contains(LossaSeals.mark(LossaTrials.MARLIN)),"no mark "+p);
    }
    void server(ServerTickEvent.Post ev){
        if(stopped||!flag("alice")||flag("fail"))return;
        try{
            var srv=ev.getServer();
            var w=srv.overworld();
            var woods=srv.getLevel(GroveTravel.WOODS);
            var pl=srv.getPlayerList();
            var p=pl.getPlayerByName("Dev");var q=pl.getPlayerByName("PyrionTwo");
            var pos=new BlockPos(7,-59,20);
            var site=LossaTrials.MARLIN;
            if(++age>1300)throw new IllegalStateException("timeout "+pl.getPlayers());
            switch(step){
                case 0 -> {
                    log("original difficulty "+w.getDifficulty());
                    srv.setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
                    srv.setUsesAuthentication(false);
                    srv.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"),port);
                    signal("ready");next();
                }
                case 1 -> {
                    if(q==null||!flag("bob"))return;
                    for(var x:BlockPos.betweenClosed(pos.offset(-3,-1,-2),pos.offset(7,3,2)))
                        w.setBlockAndUpdate(x,x.getY()<pos.getY()?Blocks.STONE.defaultBlockState():Blocks.WATER.defaultBlockState());
                    for(var u:pl.getPlayers()){
                        u.setGameMode(GameType.SURVIVAL);u.getInventory().clearContent();
                        at(u,w,u==p?pos.west():pos.east());
                    }
                    log("players "+p+" "+q);next();
                }
                case 2 -> {
                    if(age<40||!p.isUnderWater()||!q.isUnderWater())return;
                    p.setAirSupply(50);q.setAirSupply(90);
                    w.setBlockAndUpdate(pos,Pyrion.BREATH_GARDEN.get().defaultBlockState());
                    next();
                }
                case 3 -> {
                    if(age<8)return;
                    log("first "+p.getAirSupply()+" / "+q.getAirSupply());
                    check(p.getAirSupply()>280&&q.getAirSupply()>280,"missed breath");
                    signal("breathe");next();
                }
                case 4 -> {
                    if(!flag("airA")||!flag("airB"))return;
                    p.setAirSupply(120);q.setAirSupply(150);next();
                }
                case 5 -> {
                    if(age==27){
                        for(var branch:java.util.List.of(pos.west(2),pos.east(6)))
                            w.setBlockAndUpdate(branch,Pyrion.BREATH_GARDEN.get().defaultBlockState());
                        p.setYRot(-90);
                        BreathGarden.guide(w,p);
                    }
                    if(age==45){
                        var open=net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;
                        log("positions "+p+" "+q+" branch "+w.getBlockState(pos.west(2))+" "+w.getBlockState(pos)+" "+w.getBlockState(pos.east(6)));
                        check(w.getBlockState(pos.east(6)).getValue(open)&&!w.getBlockState(pos.west(2)).getValue(open),"turned back");
                        log("fork east 6 OPEN west 2 CLOSED");
                        signal("fork");
                    }
                    if(age==15){
                        log("cooldown "+p.getAirSupply()+" / "+q.getAirSupply());
                        check(p.getAirSupply()<=120&&q.getAirSupply()<=150,"early breath");
                    }
                    if(age<85)return;
                    check(flag("forkA")&&flag("forkB"),"client route missing");
                    log("again "+p.getAirSupply()+" / "+q.getAirSupply());
                    check(p.getAirSupply()>260&&q.getAirSupply()>260,"cooldown stuck");
                    at(p,woods,site.center.west(2));at(q,woods,site.center.east(2));next();
                }
                case 6 -> {
                    if(age<55||!site.arenaLoaded(woods))return;
                    at(p,woods,site.center.west(2));at(q,woods,site.center.east(2));next();
                }
                case 7 -> {
                    if(age<6 || !p.isInWaterOrBubble()||!q.isInWaterOrBubble())return;
                    log("arena "+p+" "+q+" "+p.getAbilities().invulnerable+" "+q.getAbilities().invulnerable);
                    log("cache "+woods.getBlockState(site.cache)+" center "+woods.getBlockState(site.center)+" difficulty "+woods.getDifficulty()+" occupied "+site.occupied(woods));
                    check(site.start(woods),"cannot start");
                    var a=(LossaGuardian)woods.getEntity(site.guardianId(0));
                    var b=(LossaGuardian)woods.getEntity(site.guardianId(1));
                    check(a.participant(p)&&a.participant(q),"outside");
                    check(b.hurt(q.damageSources().playerAttack(q),7),"partner hit rejected");
                    check(b.contributed(q),"partner credit");
                    var src=p.damageSources().playerAttack(p);
                    check(a.hurt(src,7),"first hit rejected");
                    log("split hits "+a.getHealth()+" / "+b.getHealth());
                    a.setHealth(0);a.die(src);
                    LossaTrials.victory(a,src);
                    verify(p);verify(q);
                    check(!woods.getBlockState(site.cache).getValue(LossaCache.ACTIVE),"active after victory");
                    log("server crest=1+1 marks=1+1 duplicate settlement rejected");
                    signal("loot");next();
                }
                case 8 -> {
                    if(!flag("lootA")||!flag("lootB")||age<30)return;
                    verify(p);verify(q);log("PASS");signal("pass");stopped=true;
                }
            }
        }catch(Throwable x){fail(x);}
    }
}

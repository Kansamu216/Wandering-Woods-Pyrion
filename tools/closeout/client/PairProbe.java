package dev.kansamu.pyrion;
import java.nio.file.*;
import java.net.InetAddress;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value="pyrion",dist=Dist.CLIENT)
public class PairProbe {
    final boolean guest=Boolean.getBoolean("pair.guest");
    final int port=Integer.getInteger("pair.port",0);
    final Path sync=Path.of(System.getProperty("pair.sync","."));
    final long start=System.nanoTime();
    final BlockPos bench=new BlockPos(10,-60,5), a=new BlockPos(2,-60,12), b=new BlockPos(13,-60,12);
    boolean launched,joined,clicked,respawning,rejoined,snapped,exiting;
    int step,age,wait;
    boolean buckets;
    final BlockPos furnace=new BlockPos(5,-60,7);
    volatile String shot;
    volatile boolean stopped;
    ServerPlayer dead;
    BlockPos exit;
    public PairProbe(){
        if(port>0 && Files.exists(Path.of("isolation.marker")) && Path.of(".").toAbsolutePath().normalize().getParent().endsWith("build/industry")){
            NeoForge.EVENT_BUS.addListener(this::client);
            if(!guest)NeoForge.EVENT_BUS.addListener(this::server);
        }
    }
    static void log(String line){SaveProbe.log(line);}
    static void check(boolean ok,String why){SaveProbe.check(ok,why);}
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
            if(guest && flag("reconnect") && m.screen instanceof DisconnectedScreen && !rejoined){
                rejoined=true;log("reconnecting");connect(m);return;
            }
            if(m.player==null || m.level==null || m.getOverlay()!=null)return;
            if(!joined && m.screen==null){joined=true;signal(guest?"bob":"alice");log("playing "+m.player.getUUID());}
            if(!snapped && m.player.containerMenu instanceof ForgingMenu menu && menu.getSlot(4).getItem().getCount()==4){
                snapped=true;signal(guest?"menuB":"menuA");log("both see 4, "+menu.containerId);
            }
            if(snapped && !clicked && flag("click")){
                clicked=true;
                var menu=m.player.containerMenu;
                check(menu instanceof ForgingMenu,"lost menu");
                log("shift-click "+menu.getSlot(4).getItem()+" at "+System.currentTimeMillis());
                m.gameMode.handleInventoryMouseClick(menu.containerId,4,0,ClickType.QUICK_MOVE,m.player);
                signal(guest?"clickB":"clickA");
            }
            if(guest && !buckets && m.player.containerMenu instanceof KilnMenu stove && stove.getSlot(2).getItem().getCount()==3 && stove.getSlot(1).getItem().is(Items.BUCKET)){
                buckets=true;
                log("shift-click 3 buckets");
                m.gameMode.handleInventoryMouseClick(stove.containerId,2,0,ClickType.QUICK_MOVE,m.player);
                signal("buckets");
            }
            if(guest && m.player.isDeadOrDying() && !respawning){
                respawning=true;m.player.respawn();log("requested respawn");
            }
            if(guest && rejoined && m.screen==null && m.level.dimension()==GroveTravel.WOODS && !flag("back")){
                signal("back");log("returned "+m.player.getUUID());
            }
            if(shot!=null){var name=shot;shot=null;Screenshot.grab(m.gameDirectory,name+".png",m.getMainRenderTarget(),msg->log(msg.getString()));}
        }catch(Throwable x){fail(x);}
    }
    void next(){log("step "+step+" took "+age+" ticks");step++;age=0;}
    static void build(ServerLevel w,BlockPos sill,ServerPlayer p){
        for(int i=-1;i<=2;i++)w.setBlockAndUpdate(sill.east(i).below(),Blocks.STONE.defaultBlockState());
        check(GroveFrame.tryBuild(w,sill,Direction.EAST),"gate build "+sill);
        p.teleportTo(w,sill.getX()+.5,-60,sill.getZ()-2,0,0);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Pyrion.TOTEM.get()));
        GroveTravel.enter(p,sill);
    }
    static void near(ServerPlayer p,ServerLevel w,BlockPos exit){
        var spot=GroveTravel.returnSpot(w,exit);
        if(spot==null)spot=GroveTravel.fallbackSpot(w,exit);
        check(spot!=null,"no spot near gate");
        p.teleportTo(w,spot.getX()+.5,spot.getY(),spot.getZ()+.5,0,0);
    }
    void server(ServerTickEvent.Post ev){
        if(stopped || !flag("alice")||flag("fail"))return;
        try{
            var srv=ev.getServer();
            var w=srv.overworld();
            var woods=srv.getLevel(GroveTravel.WOODS);
            var pl=srv.getPlayerList();
            var p=pl.getPlayerByName("Dev");var q=pl.getPlayerByName("PyrionTwo");
            if(++age>1300)throw new IllegalStateException("timeout "+pl.getPlayers());
            switch(step){
                case 0 -> {
                    srv.setUsesAuthentication(false);
                    srv.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"),port);
                    signal("ready");next();
                }
                case 1 -> {
                    if(q==null||!flag("bob"))return;
                    for(var player:pl.getPlayers()){
                        player.setGameMode(GameType.SURVIVAL);
                        player.teleportTo(w,player==p?9:11,-60,2,0,5);
                    }
                    log("players "+p+" "+q);next();
                }
                case 2 -> {
                    if(age==15)shot="workshop";
                    if(age<35)return;
                    for(var player:pl.getPlayers()){
                        var hit=new BlockHitResult(bench.getCenter(),Direction.NORTH,bench,false);
                        player.setShiftKeyDown(true);
                        w.getBlockState(bench).useWithoutItem(w,player,hit);
                        player.setShiftKeyDown(false);
                        check(player.containerMenu instanceof ForgingMenu,"open failed");
                    }
                    next();
                }
                case 3 -> {
                    if(!flag("menuA")||!flag("menuB"))return;
                    if(age<20)return;
                    signal("click");next();
                }
                case 4 -> {
                    if(age<24||!flag("clickA")||!flag("clickB"))return;
                    int x=p.getInventory().countItem(Pyrion.FOCUS.get()),y=q.getInventory().countItem(Pyrion.FOCUS.get());
                    log("take "+x+"+"+y);
                    check(x+y==4 && (x==0||y==0),"duplicate/lost");
                    for(var player:pl.getPlayers()){
                        check(player.containerMenu.getSlot(4).getItem().isEmpty()&&player.containerMenu.getCarried().isEmpty(),"residual");
                        player.closeContainer();
                    }
                    // Bank the test output before testing death with keepInventory off.
                    if(y>0){q.getInventory().clearOrCountMatchingItems(s->s.is(Pyrion.FOCUS.get()),4,q.inventoryMenu.getCraftSlots());p.getInventory().add(new ItemStack(Pyrion.FOCUS.get(),4));}
                    var kiln=(Kiln)w.getBlockEntity(furnace);
                    kiln.setItem(1,new ItemStack(Items.BUCKET));
                    q.teleportTo(w,5.5,-60,4.5,0,10);
                    q.getInventory().setItem(9,new ItemStack(Items.BUCKET,3));
                    w.getBlockState(furnace).useWithoutItem(w,q,new BlockHitResult(furnace.getCenter(),Direction.NORTH,furnace,false));
                    check(q.containerMenu instanceof KilnMenu,"kiln");
                    step=41;age=0;
                }
                case 41 -> {
                    if(age<35||!flag("buckets"))return;
                    int in=((Kiln)w.getBlockEntity(furnace)).getItem(1).getCount(),bag=q.getInventory().countItem(Items.BUCKET);
                    log("empty bucket fuelSlot="+in+" bag="+bag);
                    if(!Boolean.getBoolean("pair.before"))check(in==1&&bag==3,"bad bucket move");
                    q.closeContainer();
                    build(w,a,p);build(w,b,q);step=5;age=0;
                }
                case 5 -> {
                    if(age%100==0)log("entry "+p+" "+q);
                    if(p.level()!=woods||q.level()!=woods)return;
                    check(GroveTravel.origin(p.getPersistentData(),w).equals(a)&&GroveTravel.origin(q.getPersistentData(),w).equals(b),"origin");
                    exit=GroveLanding.get(woods).exit();
                    log("entered "+p+" "+q+" exit="+exit);
                    next();
                }
                case 6 -> {
                    if(age==30)shot="woods";
                    if(age<60)return;
                    near(q,woods,exit);
                    q.setRespawnPosition(GroveTravel.WOODS,q.blockPosition(),0,true,false);
                    if(!Boolean.getBoolean("pair.modern")){
                        var data=q.getPersistentData();
                        data.getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).remove("pyrion:grove_sill");
                        data.putLong("pyrion:grove_sill",b.asLong());
                        log("legacy root field origin before death "+GroveTravel.origin(data,w));
                    }
                    dead=q;q.kill();next();
                }
                case 7 -> {
                    if(q==null||q==dead||!q.isAlive())return;
                    log("respawned "+q+" origin="+GroveTravel.origin(q.getPersistentData(),w));
                    check(GroveTravel.origin(q.getPersistentData(),w).equals(b),"lost origin after death");
                    check(q.getInventory().countItem(Pyrion.TOTEM.get())==0,"retained totem");
                    check(q.level()==woods,"respawn world");
                    next();
                }
                case 8 -> {
                    if(age<20)return;
                    signal("reconnect");q.connection.disconnect(Component.literal("Rejoin test"));next();
                }
                case 9 -> {
                    if(!flag("back")||q==null||age<40)return;
                    check(q.level()==woods&&GroveTravel.origin(q.getPersistentData(),w).equals(b),"lost origin after reconnect");
                    log("rejoined "+q);
                    near(q,woods,exit);q.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Pyrion.TOTEM.get()));
                    GroveTravel.home(q,exit);
                    check(q.level()==w&&q.blockPosition().equals(b.above()),"guest wrong gate "+q);
                    check(GroveTravel.origin(p.getPersistentData(),w).equals(a),"host changed");
                    near(p,woods,exit);GroveTravel.home(p,exit);
                    check(p.level()==w&&p.blockPosition().equals(a.above()),"host wrong gate "+p);
                    log("homes "+p+" "+q);next();
                }
                case 10 -> {
                    if(age==20)shot="return";
                    if(age<40)return;
                    for(var player:pl.getPlayers())check(GroveTravel.origin(player.getPersistentData(),w).equals(w.getSharedSpawnPos()),"stale origin");
                    check(p.getInventory().countItem(Pyrion.FOCUS.get())==4,"bank");
                    srv.saveEverything(false,true,true);log("PASS pair");signal("pass");stopped=true;
                }
            }
        }catch(Throwable x){fail(x);}
    }
}


package dev.kansamu.pyrion;
import java.nio.file.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

@Mod(value="pyrion",dist=Dist.CLIENT)
public class SaveProbe {
    final String mode=System.getProperty("industry.run","");
    final BlockPos core=new BlockPos(5,-60,7), buffer=core.east(2), root=buffer.east(3).north(2), shaft=root.west(2);
    final String name="Industry";
    boolean launched,confirmed,ending;
    volatile boolean ready,done;
    volatile String shot;
    int tick, delay;
    java.util.concurrent.CompletableFuture<Void> reload;
    Object recipes;
    long start=System.nanoTime();
    String last="";
    public SaveProbe(){
        if(!mode.isEmpty() && Path.of(".").toAbsolutePath().normalize().getParent().endsWith("build/industry")
                && Files.exists(Path.of("isolation.marker"))){
            NeoForge.EVENT_BUS.addListener(this::client);
            NeoForge.EVENT_BUS.addListener(this::server);
        }
    }
    static void log(String line){
        System.out.println("INDUSTRY "+line);
        try{Files.writeString(Path.of("result.txt"),line+"\n",StandardOpenOption.CREATE, StandardOpenOption.APPEND);}catch(Exception e){throw new RuntimeException(e);}
    }
    static String key(Component c){return c.getContents() instanceof TranslatableContents t?t.getKey():"";}
    void client(ClientTickEvent.Post ev){
        if(ending)return;
        Minecraft m=Minecraft.getInstance();
        try{
            if(System.nanoTime()-start>150000000000L)throw new IllegalStateException("timeout");
            String screen=m.screen==null?"none":m.screen.getClass().getSimpleName()+" "+m.screen.getTitle().getString();
            if(!last.equals(screen)){last=screen;log("screen "+screen);}
            if(!launched && m.getOverlay()==null && m.screen instanceof TitleScreen && m.level==null && m.getConnection()==null){
                launched=true;
                if(mode.equals("seed")){
                    var settings=new LevelSettings(name,GameType.CREATIVE,false,Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT);
                    m.createWorldOpenFlows().createFreshLevel(name,settings,new WorldOptions(729123L,false,false),
                        a->a.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),m.screen);
                }else m.createWorldOpenFlows().openWorld(name,()->{log("CANCEL");done=true;});
                return;
            }
            if(!launched)return;
            if(!confirmed && m.screen!=null && m.level==null && m.getSingleplayerServer()==null){
                String title=key(m.screen.getTitle());
                String action=title.equals("selectWorld.backupQuestion.experimental")?"selectWorld.backupJoinSkipButton":
                    title.equals("selectWorld.warning.experimental.title")?"gui.yes":"";
                if(!action.isEmpty())for(var child:m.screen.children())if(child instanceof Button b&&b.active&&b.visible&&key(b.getMessage()).equals(action)){confirmed=true;b.onPress();return;}
            }
            if(m.player!=null && m.level!=null && m.getSingleplayerServer()!=null && m.screen==null && m.getOverlay()==null){
                ready=true;
                if(shot!=null){String file=shot;shot=null;Screenshot.grab(m.gameDirectory,file+".png",m.getMainRenderTarget(),msg->log("capture "+msg.getString()));}
            }
            if(done && ++delay>32){ending=true;m.stop();}
        }catch(Throwable e){log("FAIL "+e);e.printStackTrace();ending=true;m.stop();}
    }
    static void check(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}
    static void put(IItemHandler port,int slot,ItemStack stack){check(port.insertItem(slot,stack,false).isEmpty(),"insert "+slot+" "+stack);}
    void server(ServerTickEvent.Post ev){
        if(!ready||done)return;
        var srv=ev.getServer();
        if(srv.isPublished()||srv.getPlayerCount()!=1)return;
        var p=srv.getPlayerList().getPlayers().getFirst();
        var w=srv.overworld();
        tick++;
        try{
            if(mode.equals("move")){
                var pos = new BlockPos(11,-60,12);
                var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                if(tick==1){
                    p.setGameMode(GameType.SURVIVAL);
                    p.teleportTo(w,11.5,-60,9.5,0,14);
                    p.setItemInHand(hand,new ItemStack(Pyrion.STILL.get()));
                }
                if(tick==10 || tick==60 || tick==105){
                    var stack=p.getMainHandItem();
                    var hit=new net.minecraft.world.phys.BlockHitResult(pos.getBottomCenter(),Direction.UP,pos.below(),false);
                    check(stack.is(Pyrion.STILL.get().asItem()) && stack.useOn(new net.minecraft.world.item.context.UseOnContext(p,hand,hit)).consumesAction() && stack.isEmpty(),"place");
                    var still=(SailRotor)w.getBlockEntity(pos);
                    if(tick==10)still.output.setFluid(new net.neoforged.neoforge.fluids.FluidStack(Pyrion.SOURCE.get(),375));
                    check(still.output.getFluidAmount()==375,"loss on placement");
                    log("placed tick="+tick+" stored=375");
                }
                if(tick==45 || tick==90){
                    p.setItemInHand(hand,new ItemStack(Items.IRON_PICKAXE));
                    var still=(SailRotor)w.getBlockEntity(pos);
                    var front=still.getBlockState().getValue(SailHub.FRONT);
                    int cell=tick==45?12:1;
                    check(p.gameMode.destroyBlock(CondenserBlock.location(pos,front,cell)),"destroy");
                    for(int n=1;n<=12;n++)check(w.isEmptyBlock(CondenserBlock.location(pos,front,n)),"orphan "+n);
                    var drops=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(pos).inflate(4));
                    check(drops.size()==1&&drops.getFirst().getItem().getCount()==1,"drops "+drops);
                    p.setItemInHand(hand,drops.getFirst().getItem().copy());
                    drops.getFirst().discard();
                    log("survival broke cell="+cell+" drop="+p.getMainHandItem());
                }
                if(tick==118)shot="condenser";
                if(tick==142){
                    check(((SailRotor)w.getBlockEntity(pos)).output.getFluidAmount()==375,"stored");
                    srv.saveEverything(false,true,true);log("PASS survival move 375");done=true;
                }
                return;
            }
            if(mode.equals("trail")){
                if(tick==10||tick==75){
                    log("TRAIL "+p.level().dimension().location()+" bag="+p.getInventory().save(new net.minecraft.nbt.ListTag())+" player="+p.getPersistentData());
                    shot="trail";
                    if(tick==75){srv.saveEverything(false,true,true);log("PASS trail");done=true;}
                }
                return;
            }
            var item=Capabilities.ItemHandler.BLOCK;
            if(tick==1){
                p.teleportTo(w,7.7,-60, -2.5, 0, 9);
                if(mode.equals("seed")){
                    for(int x=0;x<16;x++)for(int z=-4;z<15;z++)w.setBlockAndUpdate(new BlockPos(x,-61,z),Blocks.STONE_BRICKS.defaultBlockState());
                    var kb=Pyrion.CORE.get();
                    var ks=kb.defaultBlockState().setValue(KilnBlock.CELL,KilnBlock.CORE).setValue(KilnBlock.FACING,Direction.NORTH);
                    w.setBlockAndUpdate(core,ks);kb.setPlacedBy(w,core,ks,null,ItemStack.EMPTY);
                    var fb=Pyrion.FORGING_TABLE.get();
                    var fs=fb.defaultBlockState().setValue(WorkshopFrame.FACING,Direction.NORTH);
                    w.setBlockAndUpdate(root,fs);fb.setPlacedBy(w,root,fs,null,ItemStack.EMPTY);
                    w.setBlockAndUpdate(buffer,Pyrion.TANK.get().defaultBlockState());
                    for(int i=1;i<=3;i++)w.setBlockAndUpdate(buffer.east(i),Pyrion.PIPE.get().defaultBlockState());
                    w.setBlockAndUpdate(shaft,Pyrion.CRANK.get().defaultBlockState());
                    p.getInventory().setItem(7,new ItemStack(Pyrion.CRYSTAL.get(),11));
                    var port=w.getCapability(item,core.above(2),Direction.UP);
                    var oldKiln=(Kiln)w.getBlockEntity(core);
                    oldKiln.setItem(0,new ItemStack(Pyrion.CRYSTAL.get(),4));oldKiln.setItem(1,new ItemStack(Items.COAL,2));
                }else if(mode.equals("bridge")){
                    var input=w.getCapability(item,root.east().above(),Direction.UP);
                    put(input,0,new ItemStack(Pyrion.TIDE_PEARL.get(),2));put(input,1,new ItemStack(Pyrion.WIND_FLOSS.get(),2));
                    put(input,2,new ItemStack(Pyrion.FROST_RESIN.get(),2));put(input,3,new ItemStack(HorizonMaterials.SULFUR.get(),2));
                }
            }
            var kiln=(Kiln)w.getBlockEntity(core);
            var forge=(ForgingTable)w.getBlockEntity(root);
            var tank=w.getCapability(Capabilities.FluidHandler.BLOCK,buffer,Direction.EAST);
            var crank=(DriveUnit)w.getBlockEntity(shaft);
            int fuel=tank.getFluidInTank(0).getAmount(),stored=forge.data.get(0), work=forge.data.get(1);
            int stock=forge.inventory.getItem(0).getCount(), out=forge.inventory.getItem(ForgingTable.OUTPUT).getCount();
            String state="heat="+kiln.menuValue(0)+" t="+tick+" crystals="+kiln.getItem(0).getCount()+" coal="+kiln.getItem(1).getCount()+" tank="+fuel+" forge="+stored+" work="+work+" stock="+stock+" focus="+out+" bag="+p.getInventory().getItem(7).getCount();
            if(tick==1||tick%30==0)log(state);
            check(p.getInventory().getItem(7).is(Pyrion.CRYSTAL.get())&&p.getInventory().getItem(7).getCount()==11,"inventory");
            if(tick==70)shot=mode;
            if(mode.equals("seed")){

                if(tick==240){
                    check(kiln.menuValue(0)>0&&fuel==500&&stored==0&&out==0&&stock==0,"seed "+state);
                    srv.saveEverything(false,true,true);log("PASS seed "+state);done=true;
                }
            }else if(mode.equals("bridge")){
                if(tick==1)check(kiln.getItem(0).getCount()*250+fuel+kiln.menuValue(2)==1000 && fuel>=500 && kiln.getItem(1).getCount()==1,"old kiln "+state);
                if(tick>=220 && tick<=280 && tick%5==0)crank.turn(false);
                if(tick==320){
                    check(work>0&&fuel==500&&stored==500&&out==0&&stock==2,"bridge "+state);
                    srv.saveEverything(false,true,true);log("PASS bridge "+state);done=true;
                }
            }else if(mode.equals("upgrade") || mode.equals("reload")){
                if(tick==10){
                    log("restored "+state);
                    check(work==Integer.getInteger("industry.expected") && work>0&&fuel==500&&stored==500&&stock==2&&out==0,"restore "+state);
                }
                if(mode.equals("reload")){
                    if(tick==12){
                        recipes=srv.getRecipeManager();
                        reload=srv.reloadResources(srv.getPackRepository().getSelectedIds());
                    }
                    if(tick==25){
                        if(!reload.isDone()){tick--;return;}
                        reload.join();
                        check(recipes!=srv.getRecipeManager(),"recipe manager unchanged");
                        check(work==Integer.getInteger("industry.expected")&&stored==500&&fuel==500&&stock==2&&out==0,"reload "+state);
                        log("reloaded "+state);
                    }
                }
                if(tick>30&&tick%5==0)crank.turn(false);
                if(tick==335){
                    for(int i=0;i<4;i++)check(forge.inventory.getItem(i).isEmpty(),"residual "+i);
                    check(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(forge.inventory.getItem(ForgingTable.OUTPUT).getItem()).toString().equals("pyrion:pyrion_focus"),"product");
                    check(out==4&&stock==0&&stored+fuel==0&&kiln.getItem(1).getCount()==1,"balance "+state);
                    srv.saveEverything(false,true,true);log("PASS "+mode+" "+state);done=true;
                }
            }else if(tick==85){
                check(out==4&&stock==0&&stored+fuel==0&&work==0,"repeat "+state);
                srv.saveEverything(false,true,true);log("PASS repeat "+state);done=true;
            }
        }catch(Throwable e){log("FAIL "+e);e.printStackTrace();done=true;}
    }
}

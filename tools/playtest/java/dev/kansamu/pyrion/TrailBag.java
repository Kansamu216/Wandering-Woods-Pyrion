package dev.kansamu.pyrion;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Test-only workshop ledger. A debit always transfers an existing stack, including its wear. */
final class TrailBag {
    final ServerPlayer player;
    final BlockPos base;
    final ServerLevel home;
    final List<ItemStack> stock=new ArrayList<>();
    private final Map<Block,BlockPos> sources=new IdentityHashMap<>();
    private int mined,recipes,smelted;

    TrailBag(ServerPlayer p) {
        player=p;
        home=p.serverLevel();
        check(p.getInventory().getItem(0).is(Pyrion.JOURNAL.get()),"missing login journal");
        keep(p.getInventory().removeItemNoUpdate(0));
        check(home.dimension()==Level.OVERWORLD && p.getInventory().isEmpty() && !p.isCreative()
                && !p.isSpectator() && home.getDifficulty()==net.minecraft.world.Difficulty.NORMAL,"not a fresh survival spawn");
        base=home.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,p.blockPosition());
        log("EMPTY at="+base+" seed="+home.getSeed()+" assists=terrain_grade,coordinate_search,remote_harvest,ledger,station_placement,accelerated_processing,travel_between_sites");
        for(int x=-9;x<=20;x++) for(int z=-8;z<=10;z++) {
            var pos=at(x,z);
            if(!home.getBlockState(pos.below()).isSolidRender(home,pos.below()))
                home.setBlock(pos.below(),Blocks.DIRT.defaultBlockState(),2);
            for(int y=0;y<=6;y++) if (!home.isEmptyBlock(pos.above(y)))
                home.setBlock(pos.above(y),Blocks.AIR.defaultBlockState(),2);
        }
        p.teleportTo(base.getX()+.5,base.getY(),base.getZ()+.5);
    }
    BlockPos at(int x,int z){return base.offset(x,0,z);}
    static void log(String line){System.out.println("TRAIL "+line);}
    static void check(boolean ok,String desc){if(!ok)throw new IllegalStateException(desc);}
    int count(ItemLike what){return stock.stream().filter(s->s.is(what.asItem())).mapToInt(ItemStack::getCount).sum();}
    void keep(ItemStack item){
        if(item.isEmpty())return;
        // The stock ledger replaces inventory slots. Deliver precisely the acquired stack to the real listener.
        if (Boolean.getBoolean("pyrion.guideTour")) FieldJournal.receive(player, item);
        for(var s:stock) if(ItemStack.isSameItemSameComponents(s,item)){
            int n=Math.min(item.getCount(),Math.max(0,s.getMaxStackSize()-s.getCount()));
            s.grow(n);item.shrink(n);
            if(item.isEmpty())return;
        }
        stock.add(item);
    }
    ItemStack take(ItemLike what,int n){
        check(n>0 && count(what)>=n,"need "+n+" "+what.asItem()+", have "+count(what)+" "+stock);
        var out=ItemStack.EMPTY;
        for(var s:stock) if(s.is(what.asItem()) && (out.isEmpty()||ItemStack.isSameItemSameComponents(out,s))){
            var a=s.split(n);n-=a.getCount();
            if(out.isEmpty())out=a;else out.grow(a.getCount());
            if(n==0)break;
        }
        stock.removeIf(ItemStack::isEmpty);
        check(n==0,"incompatible stacks "+what);
        return out;
    }
    void craft(ItemLike result,int width,ItemLike... cells){
        var slots=new ArrayList<ItemStack>();
        for(var item:cells)slots.add(item==null ? ItemStack.EMPTY : take(item,1));
        var grid=CraftingInput.of(width,cells.length/width,slots);
        var recipe=home.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,home)
                .orElseThrow(()->new IllegalStateException("no recipe for "+slots));
        var output=recipe.value().assemble(grid,home.registryAccess());
        check(output.is(result.asItem()),"recipe "+slots+" got "+output+" need "+result);
        keep(output);recipe.value().getRemainingItems(grid).forEach(this::keep);
        recipes++;
    }
    void cook(ItemLike in,int n,ItemLike out){
        var pos=at(1,3);
        var oven=(AbstractFurnaceBlockEntity)home.getBlockEntity(pos);
        check(oven!=null,"missing oven "+pos);
        while(n>0){
            int batch=Math.min(64,n);
            oven.setItem(0,take(in,batch));
            int t=0;
            while(!oven.getItem(0).isEmpty() && t++<=batch*201){
                if(oven.getItem(1).isEmpty() && count(Items.COAL)>0)oven.setItem(1,take(Items.COAL,1));
                AbstractFurnaceBlockEntity.serverTick(home,pos,home.getBlockState(pos),oven);
            }
            keep(oven.removeItem(1,64));
            var product=oven.removeItem(2,64);
            check(product.is(out.asItem()) && product.getCount()==batch,"smelt "+in+" x"+batch+" got "+product+" fuel="+count(Items.COAL));
            keep(product);smelted+=batch;n-=batch;
        }
    }
    void install(BlockPos pos,BlockState state){
        var stack=take(state.getBlock(),1);
        check(home.getBlockState(pos).canBeReplaced() && home.setBlockAndUpdate(pos,state),"cannot place "+stack+" at "+pos);
        state.getBlock().setPlacedBy(home,pos,state,null,stack);
    }
    private BlockPos source(Block b){
        var biome=b==WorkshopTrees.REDHEART.log.get()?Biomes.SAVANNA:
                b==WorkshopTrees.JADEVEIN.log.get()?Biomes.TAIGA:
                b==Blocks.OAK_LOG?Biomes.FOREST:null;
        if(biome==null)return base;
        var gen=home.getChunkSource().getGenerator().getBiomeSource();
        var sample=home.getChunkSource().randomState().sampler();
        for(int r=0;r<=176;r++) for(int x=-r;x<=r;x++) for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            var p=base.offset(40*x,0,40*z);
            if(gen.getNoiseBiome(p.getX()>>2,17,p.getZ()>>2,sample).is(biome)
                    && gen.getNoiseBiome((p.getX()+40)>>2,17,(p.getZ()+40)>>2,sample).is(biome))return p;
        }
        throw new IllegalStateException("no biome "+biome);
    }
    void gather(Block b,int n){
        if(n<=0)return;
        var origin=sources.computeIfAbsent(b,this::source);
        var section=new ChunkPos(origin);
        Block alt=b==Blocks.DIAMOND_ORE?Blocks.DEEPSLATE_DIAMOND_ORE:b==Blocks.IRON_ORE?Blocks.DEEPSLATE_IRON_ORE:
            b==Blocks.COPPER_ORE?Blocks.DEEPSLATE_COPPER_ORE:b==Blocks.COAL_ORE?Blocks.DEEPSLATE_COAL_ORE:b;
        Predicate<BlockState> ok=s->s.is(b)||s.is(alt);
        int needed=n;
        log("SEARCH block="+b+" amount="+n+" center="+section);
        for(int r=0;r<=9;r++) for(int x=-r;x<=r;x++) for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            var chunk=home.getChunk(section.x+x,section.z+z);
            for(int sy=chunk.getSections().length-1;sy>=0;sy--){
                var layer=chunk.getSection(sy);
                if(!layer.maybeHas(ok))continue;
                for(int k=0;k<4096;k++){
                    var state=layer.getBlockState(k&15,k>>8,(k>>4)&15);
                    if(!ok.test(state))continue;
                    var p=chunk.getPos().getBlockAt(k&15,(home.getSectionYFromSectionIndex(sy)<<4)+(k>>8),(k>>4)&15);
                    if(p.getY()>=base.getY()-1 && Math.abs(p.getX()-base.getX())<=21 && Math.abs(p.getZ()-base.getZ())<=11)continue;
                    ItemStack tool=ItemStack.EMPTY;
                    if(state.requiresCorrectToolForDrops()){
                        for(var s:stock) if(s.isCorrectToolForDrops(state) && s.getItem() instanceof PickaxeItem){tool=s;break;}
                        check(!tool.isEmpty(),"no suitable tool for "+state+" stock="+stock);
                    }
                    var drops=Block.getDrops(state,home,p,home.getBlockEntity(p),player,tool);
                    check(!drops.isEmpty() && home.destroyBlock(p,false,player),"harvest "+state+" "+p);
                    if(!tool.isEmpty())tool.mineBlock(home,state,p,player);
                    drops.forEach(this::keep);mined++;
                    if(--needed==0){log("MINED "+b+" x"+n+" last="+p+" total="+mined);return;}
                }
            }
        }
        throw new IllegalStateException("missing "+needed+" of "+b+" at "+origin);
    }
    void report(){log("LEDGER mined="+mined+" crafts="+recipes+" smelted="+smelted+" stock="+stock);}
}

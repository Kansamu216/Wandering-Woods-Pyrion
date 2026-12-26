package dev.kansamu.pyrion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import static dev.kansamu.pyrion.TrailBag.*;

/** Persist the assisted ledger into crafted chests. Do not carry live entities or levels across a reload. */
record TrailSave(BlockPos forge, List<String> marks, List<ItemStack> worn,
                 Map<BlockPos,List<ItemStack>> stores) {
    private static List<ItemStack> snapshot(Container source) {
        List<ItemStack> result = new ArrayList<>();
        for (int i=0; i<source.getContainerSize(); i++) result.add(source.getItem(i).copy());
        return result;
    }

    static TrailSave store(TrailBag bag) {
        var p=bag.player;
        check(p.serverLevel()==bag.home && p.getMainHandItem().is(Pyrion.TIDE_CONCH.get()),"not holding the conch at home");
        var plank=WorkshopTrees.REDHEART.planks.get();
        var wood=WorkshopTrees.REDHEART.log.get();
        int boxes=(bag.stock.size()+26)/27;
        for(int i=0;i<boxes;i++) {
            if(bag.count(Blocks.CHEST)==0) {
                while(bag.count(plank)<8) {
                    if(bag.count(wood)==0) bag.gather(wood,1);
                    bag.craft(plank,1,wood);
                }
                bag.craft(Blocks.CHEST,3,plank,plank,plank,plank,null,plank,plank,plank,plank);
            }
            bag.install(bag.at(7+2*i,-6),Blocks.CHEST.defaultBlockState());
        }
        Map<BlockPos,List<ItemStack>> stored=new LinkedHashMap<>();
        int count=0;
        for(int i=0;i<boxes;i++) {
            var at=bag.at(7+2*i,-6);
            var chest=(Container)bag.home.getBlockEntity(at);
            for(int slot=0;slot<chest.getContainerSize()&&!bag.stock.isEmpty();slot++) {
                chest.setItem(slot,bag.stock.removeFirst());
                count++;
            }
            chest.setChanged();
            stored.put(at,snapshot(chest));
        }
        check(bag.stock.isEmpty(),"not enough storage");
        var notes=List.copyOf(FieldJournal.discoveries(p));
        for(var site:LossaTrials.SITES) check(notes.contains(LossaSeals.mark(site)),"missing discovery "+site);
        log("WAREHOUSE boxes="+boxes+" stacks="+count+" marks="+notes.size());
        return new TrailSave(bag.at(14,-2),notes,snapshot(p.getInventory()),stored);
    }

    private static Container chest(Level home, BlockPos at) {
        check(home.getBlockState(at).is(Blocks.CHEST) && home.getBlockEntity(at) instanceof Container,
                "missing chest at "+at);
        return (Container)home.getBlockEntity(at);
    }

    // Old runs have no in-memory ledger. Check the completed route before taking a new baseline.
    static TrailSave fromClone(ServerPlayer p) {
        var home=p.serverLevel();
        check(home.dimension()==Level.OVERWORLD && home.getSeed()==20261225L
                && p.getMainHandItem().is(Pyrion.TIDE_CONCH.get()),"not a completed trail at home");
        var base=p.blockPosition().offset(-9,0,-1); // parked at bag.at(9,1) before storage
        Map<BlockPos,List<ItemStack>> stores=new LinkedHashMap<>();
        for(int i=0;i<2;i++) {
            var pos=base.offset(7+2*i,0,-6);
            var stacks=snapshot(chest(home,pos));
            check(stacks.stream().anyMatch(s->!s.isEmpty()),"empty store "+pos);
            stores.put(pos,stacks);
        }
        var notes=List.copyOf(FieldJournal.discoveries(p));
        for(var site:LossaTrials.SITES) check(notes.contains(LossaSeals.mark(site)),"missing discovery "+site);
        var baseline=new TrailSave(base.offset(14,0,-2),notes,snapshot(p.getInventory()),stores);
        if ("p0-622".equals(TrailRestore.SOURCE)) {
            // Independent evidence from the original WAREHOUSE log and the regional craft.
            check(baseline.stackCount()==39 && notes.size()==14,"unexpected p0-622 totals: "+baseline.summary());
            check(stores.values().stream().flatMap(List::stream).filter(s->s.is(Pyrion.REED_SPRING.get()))
                    .mapToInt(ItemStack::getCount).sum()==4,"p0-622 spring stock");
        }
        baseline.verifyWorld(p);
        log("BASELINE "+baseline.summary()+" discoveries="+notes);
        return baseline;
    }

    private long stackCount() {
        return stores.values().stream().flatMap(List::stream).filter(s->!s.isEmpty()).count();
    }

    private String summary() {
        return "inventory="+worn.size()+" stores="+stores.size()+" marks="+marks.size()+" stacks="+stackCount();
    }

    private static void compare(List<ItemStack> expected,Container actual,String label) {
        check(actual.getContainerSize()==expected.size(),"size "+label);
        for(int i=0;i<expected.size();i++) {
            check(ItemStack.matches(expected.get(i),actual.getItem(i)),
                    label+" slot "+i+" expected "+expected.get(i)+" got "+actual.getItem(i));
        }
    }

    void verify(ServerPlayer p) {
        var home=p.serverLevel();
        verifyWorld(p);
        compare(worn,p.getInventory(),"inventory");
        var actual=FieldJournal.discoveries(p);
        check(new HashSet<>(actual).equals(new HashSet<>(marks)),"discoveries expected "+marks+" got "+actual);
        stores.forEach((pos,items)->compare(items,chest(home,pos),"store "+pos));
        log("RESTORED "+summary()+" forge=empty lift=open caches=3");
    }

    private void verifyWorld(ServerPlayer p) {
        var home=p.serverLevel();
        check(home.dimension()==Level.OVERWORLD && p.isAlive() && !p.isSpectator() && !p.isCreative(),"wrong player after load");
        check(home.getBlockEntity(forge) instanceof ForgingTable table && table.inventory.isEmpty()
                && home.getBlockEntity(forge.south(3)) instanceof Kiln && home.getBlockEntity(forge.west(2)) instanceof DriveUnit,
                "missing workshop assembly or duplicated output");
        var woods=p.getServer().getLevel(GroveTravel.WOODS);
        check(LossaSeals.visit(woods).open(),"surface lift locked after reload");
        for (var trial:LossaTrials.SITES) {
            check(woods.getBlockState(trial.cache).getValue(RainCache.STAGE)==2,"cache reset "+trial);
        }
    }
}

package dev.kansamu.pyrion;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.nbt.CompoundTag;
@GameTestHolder(Pyrion.ID) @PrefixGameTestTemplate(false)
public class LandingSurvey {
 @GameTest(template="tree_test",timeoutTicks=1500, batch="pyrion_landing")
 public static void survey(GameTestHelper test) {
    NaturalWorld.enable(test);
  var woods=test.getLevel().getServer().getLevel(GroveTravel.WOODS);
  test.assertTrue(woods!=null,"woods missing");
  var landing=GroveLanding.get(woods);
  var a=new BlockPos(250000,80,-182000);
  var b=new BlockPos(-130000,64,600000);
  GroveArrival[] jobs={new GroveArrival(woods,a,new BlockPos(-100,0,0)),new GroveArrival(woods,b,new BlockPos(-101,0,0))};
  var original = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
  BlockPos[] hits=new BlockPos[2]; int[] phase={0};
  test.onEachTick(()->{
   java.util.concurrent.locks.LockSupport.parkNanos(45000000);
   for(int i=0;i<2;i++)if(jobs[i]!=null && jobs[i].advance()){
    hits[i]=jobs[i].result();jobs[i].release();jobs[i]=null;
    System.out.println("LANDING stage="+phase[0]+" job="+i+" feet="+hits[i]+" anchor="+landing.anchor()+" tick="+test.getTick());
   }
   if(jobs[0]!=null||jobs[1]!=null)return;
   var anchor=landing.anchor();test.assertTrue(anchor!=null,"no anchor");
   if(phase[0]==0){
    test.assertTrue(anchor.equals(hits[0])&&anchor.equals(hits[1])&&GroveTravel.safe(woods,anchor),"two gates diverged");
    test.assertTrue(anchor.equals(HighwoodPlan.ARRIVAL), "Unexpected first landing " + anchor);
    var reload=GroveLanding.load(landing.save(new CompoundTag(),woods.registryAccess()),woods.registryAccess());
    test.assertTrue(!reload.establish(woods,b) && reload.anchor().equals(anchor),"persistence failed");
    var gate = landing.exit();
    test.assertTrue(gate != null && gate.equals(reload.exit()) && gate.closerThan(anchor, 16)
            && woods.getBlockState(gate).is(Pyrion.GROVE_SILL.get()) && GroveFrame.matches(woods,gate),
            "The forest needs one persistent, complete return gate near the arrival");
    // Snapshot the unmodified road before either obstruction test.
    for (var pos : BlockPos.betweenClosed(anchor.offset(-4,-1,-4), anchor.offset(4,2,4))) {
        original.put(pos.immutable(), woods.getBlockState(pos));
    }
    woods.setBlockAndUpdate(anchor,Blocks.STONE.defaultBlockState());woods.setBlockAndUpdate(anchor.above(),Blocks.STONE.defaultBlockState());
   }else if(phase[0]==1){
    test.assertTrue(hits[0]!=null&&!anchor.equals(hits[0])&&anchor.distSqr(hits[0])<=17 && GroveTravel.safe(woods,hits[0]),"unsafe detour");
    woods.setBlockAndUpdate(anchor, original.get(anchor));
    woods.setBlockAndUpdate(anchor.above(), original.get(anchor.above()));
   }else if(phase[0]==2){
    test.assertTrue(anchor.equals(hits[0]),"landing drifted");
    for(var p:BlockPos.betweenClosed(anchor.offset(-4,-1,-4),anchor.offset(4,2,4)))woods.setBlock(p,Blocks.STONE.defaultBlockState(),2);
   } else {
    original.forEach((pos, state) -> woods.setBlock(pos, state, 2));
    test.assertTrue(hits[0]==null && anchor.equals(hits[1]),"blocked landing must fail closed");
    test.assertTrue(original.entrySet().stream().allMatch(entry -> woods.getBlockState(entry.getKey()) == entry.getValue()),
            "Landing test failed to restore the trail");
    test.succeed();
    return;
   }
   phase[0]++;jobs[0]=new GroveArrival(woods,b,new BlockPos(-104,0,0));
  });
 }
}

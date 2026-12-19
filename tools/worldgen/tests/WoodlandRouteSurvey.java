package dev.kansamu.pyrion;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;
@GameTestHolder(Pyrion.ID) @PrefixGameTestTemplate(false)
public class WoodlandRouteSurvey {
 @GameTest(template="tree_test",timeoutTicks=600,skyAccess=true)
 public static void survey(GameTestHelper test) {
    NaturalWorld.enable(test);
  var w=test.getLevel().getServer().getLevel(GroveTravel.WOODS);
  var key=Pyrion.id("boatyard");
  test.assertTrue(!w.registryAccess().registryOrThrow(Registries.STRUCTURE).containsKey(key), "Retired arena structure");
  test.assertTrue(!w.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).containsKey(key), "Retired arena placement");
  test.assertTrue(!BuiltInRegistries.ENTITY_TYPE.containsKey(Pyrion.id("ferry_crab")), "Retired boss");
  System.out.println("FOREST retired_arena=absent");
  for (String name : new String[]{"kiln_base", "kiln_outlet", "kiln_hood", "kiln_chimney", "mooring_post", "pyrion_enricher", "advanced_pyrion_enricher"}) {
      test.assertTrue(!BuiltInRegistries.BLOCK.containsKey(Pyrion.id(name))
              && !BuiltInRegistries.ITEM.containsKey(Pyrion.id(name)), "Retired registry entry " + name);
  }
  test.assertTrue(BuiltInRegistries.ITEM.get(Pyrion.id("precision_sail_hub")) == Pyrion.PRECISION_HUB.get().asItem()
          && BuiltInRegistries.BLOCK.get(Pyrion.id("precision_sail_hub")) == Pyrion.PRECISION_HUB.get(), "Precision hub");
  System.out.println("REGISTRY retired=7 precision=1");
  int pathCells = 0, planks = 0;
  BlockPos prior = null;
  for (int z = HighwoodPlan.ARRIVAL.getZ(); z < HighwoodPlan.TRAIL_END; z++) {
      int x = HighwoodPlan.roadX(z), next = HighwoodPlan.roadX(z + 1);
      int step = Integer.compare(next, x);
      for (;;) {
          var feet = new BlockPos(x, HighwoodPlan.pathY(z), z);
          var surface = w.getBlockState(feet.below());
          boolean bridge = surface.is(WorkshopTrees.BANNERFIG.planks.get());
          test.assertTrue(bridge || surface.is(Blocks.COARSE_DIRT) || surface.is(Blocks.ROOTED_DIRT),
                  "Gap at " + feet + " floor=" + surface);
          if (bridge) planks++;
          var space = new AABB(feet).expandTowards(0, 2, 0).deflate(0.001);
          test.assertTrue(!w.getBlockCollisions(null, space).iterator().hasNext()
                  && w.getFluidState(feet).isEmpty(), "Blocked path at " + feet);
          if (prior != null) {
              int distance = Math.abs(prior.getX() - x) + Math.abs(prior.getZ() - z);
              test.assertTrue(distance == 1 && Math.abs(prior.getY() - feet.getY()) <= 1,
                      "Broken connection " + prior + " to " + feet);
          }
          prior = feet;
          pathCells++;
          if (x == next) break;
          x += step;
      }
  }
  test.assertTrue(prior != null && prior.getZ() == HighwoodPlan.TRAIL_END - 1
          && prior.getX() == HighwoodPlan.roadX(HighwoodPlan.TRAIL_END), "Incomplete woodland trail");
  System.out.println("TRAIL cells=" + pathCells + " planks=" + planks);
  int lights = 0;
  for (int row : new int[]{98, 126, 159, 188, 222, 251, 277, 298}) {
      var post = FerryTrail.beacon(row);
      test.assertTrue(w.getBlockState(post).is(WorkshopTrees.BANNERFIG.log.get())
              && w.getBlockState(post.above()).is(Pyrion.TRAIL_POST.get())
              && w.getBlockState(post.above(2)).is(Blocks.LANTERN)
              && w.getBlockState(post.below()).is(Blocks.TUFF),
              "Incomplete ferry beacon at " + post + " base=" + w.getBlockState(post)
              + " cap=" + w.getBlockState(post.above(2)));
      lights++;
  }
  System.out.println("TRAIL lights=" + lights);
  boolean gather = java.nio.file.Files.exists(java.nio.file.Path.of("..", "gather-route.flag"));
  var resin = BendSurvey.verify(test, w, gather);
  WildFigSurvey.verify(test, w);
  QuarrySurvey.verify(test, w, resin);
  int wetCount=0;
  for(int z=96;z<=780;z++){
    int x=(int)Math.round(WoodlandAtlas.inletX(z));
    if(z>WoodlandAtlas.channel(x))break;
    var p=new BlockPos(x,62,z);
    if(w.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER))wetCount++;
    else throw new IllegalStateException("dry tributary at "+p);
  }
  System.out.println("STREAM water="+wetCount);
  test.assertTrue(wetCount>480,"short stream");
  for (int y = 63; y <= 82; y++) {
    test.assertTrue(w.getFluidState(new BlockPos(104,y,495)).is(net.minecraft.tags.FluidTags.WATER), "Broken falls at " + y);
  }
  test.succeed();
 }
}

package dev.kansamu.pyrion;

import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SidePassageSurvey {
    private static ServerLevel world(GameTestHelper test) {
        NaturalWorld.enable(test);
        return test.getLevel().getServer().getLevel(GroveTravel.WOODS);
    }

    // Search only between the mouths and below the surface, through both interior waypoints.
    private static void walk(GameTestHelper test, ServerLevel w, BlockPos a, BlockPos b, int margin) {
        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        test.assertTrue(stand(w, a), "Blocked entrance " + a);
        queue.add(a);
        seen.add(a);
        while (!queue.isEmpty()) {
            var p = queue.remove();
            if (p.equals(b)) return;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int dy = -1; dy <= 1; dy++) {
                    var q = p.relative(d).above(dy);
                    if (q.getX() < Math.min(a.getX(),b.getX()) - margin || q.getX() > Math.max(a.getX(),b.getX()) + margin
                            || q.getZ() < Math.min(a.getZ(),b.getZ()) - margin || q.getZ() > Math.max(a.getZ(),b.getZ()) + margin
                            || q.getY() < Math.min(a.getY(),b.getY()) - 2 || q.getY() > Math.max(a.getY(),b.getY()) + 2) continue;
                    if (dy > 0 && !free(w, p.above(2)) || dy < 0 && !free(w, q.above(2))) continue;
                    if (seen.add(q) && stand(w, q)) queue.add(q);
                }
            }
        }
        test.fail("No through route " + a + " to " + b + ", visited " + seen.size());
    }

    private static boolean stand(ServerLevel w, BlockPos p) {
        return !w.getBlockState(p.below()).getCollisionShape(w,p.below()).isEmpty()
                && free(w,p) && free(w,p.above());
    }

    private static boolean free(ServerLevel w, BlockPos p) {
        return w.getBlockState(p).getCollisionShape(w,p).isEmpty() && w.getFluidState(p).isEmpty();
    }

    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void rimWindow(GameTestHelper t) {
        var w = world(t);
        var inside = new BlockPos(-583,142,22);
        walk(t,w,new BlockPos(-585,152,31),inside,3);
        walk(t,w,inside,new BlockPos(-575,150,31),4);
        for (int z=16; z<=20; z++) t.assertTrue(free(w,new BlockPos(-583,144,z)), "Blocked northern window " + z);
        for (int x=-582; x<=-581; x++) {
            var p = new BlockPos(x,142,21);
            t.assertTrue(w.getBlockState(p).is(Pyrion.WIND_FLAX.get()) && w.getBlockState(p).canSurvive(w,p), "Missing wind flax " + p);
        }
        for (int x=-585; x<=-581; x++) {
            var edge = new BlockPos(x,142,20);
            t.assertTrue(w.getBlockState(edge).isFaceSturdy(w,edge,Direction.UP), "Open window ledge " + edge);
        }
        var inner = new BlockPos(-580,142,22);
        t.assertTrue(w.getBlockState(inner).is(Pyrion.WIND_FLAX.get()) && w.getBlockState(inner).canSurvive(w,inner), "Lost inner flax");
        t.succeed();
    }

    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void glacierFork(GameTestHelper t) {
        var w = world(t);
        for (int x : new int[]{-1195,-1187}) {
            var fork = new BlockPos(x,55,1786);
            walk(t,w,new BlockPos(-1194,63,1762),fork,4);
            walk(t,w,fork,new BlockPos(-1193,63,1810),4);
        }
        t.assertTrue(w.getBlockState(new BlockPos(-1199,56,1786)).is(Pyrion.RESIN_ICE.get()), "Missing west resin");
        for (int z : new int[]{1785,1787}) {
            var p = new BlockPos(-1198,55,z);
            t.assertTrue(w.getBlockState(p).is(HorizonMaterials.FROSTBERRY.get()) && w.getBlockState(p).canSurvive(w,p), "Missing sprig " + p);
        }
        for (int z : new int[]{1784,1786}) t.assertTrue(w.getBlockState(new BlockPos(-1186,56,z)).is(Pyrion.RESIN_ICE.get()),"Lost resin ice " + z);
        t.succeed();
    }

    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void hotGallery(GameTestHelper t) {
        var w = world(t);
        var high = new BlockPos(-543,89,2444);
        var low = new BlockPos(-531,84,2446);
        walk(t,w,new BlockPos(-562,81,2461),high,8);
        walk(t,w,high,low,7);
        var bend = new BlockPos(-519,87,2437);
        walk(t,w,low,bend,6);
        walk(t,w,bend,new BlockPos(-511,81,2449),6);
        for (var p : new BlockPos[]{new BlockPos(-550,89,2441),new BlockPos(-531,85,2450),new BlockPos(-518,89,2432)})
            t.assertTrue(w.getBlockState(p).is(HorizonMaterials.SULFUR_CRUST.get()), "Missing sulfur " + p);
        t.succeed();
    }

    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void submergedCove(GameTestHelper t) {
        var w = world(t);
        for (int x=12; x<=22; x++) {
            for (int y=x<22?58:59; y<=(x<22?59:60); y++) {
                var p = new BlockPos(x,y,875);
                t.assertTrue(w.getFluidState(p).is(FluidTags.WATER) && w.getBlockState(p).getCollisionShape(w,p).isEmpty(),"Plugged inlet " + p);
            }
        }
        for (int y=60; y<=64; y++) {
            var p = new BlockPos(22,y,875);
            t.assertTrue(y<63 ? w.getFluidState(p).is(FluidTags.WATER) : free(w,p), "Blocked air pocket " + p);
        }
        boolean pearl = false;
        for (int y=60; y<=63; y++) pearl |= w.getBlockState(new BlockPos(24,y,874)).is(Pyrion.PEARL_REEF.get());
        t.assertTrue(pearl, "Lost reef shelf");
        walk(t,w,new BlockPos(26,64,878),new BlockPos(29,65,878),2);
        t.succeed();
    }
}

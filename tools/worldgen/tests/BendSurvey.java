package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;

final class BendSurvey {
    static net.minecraft.world.item.ItemStack verify(GameTestHelper test, ServerLevel world, boolean gather) {
        for (int coordinate = -64; coordinate <= 64; coordinate++) {
            for (int after : new int[]{4, 6}) {
                int center = ResinBend.inset(coordinate, 4, after);
                int chunk = Math.floorDiv(coordinate, 16);
                test.assertTrue(Math.floorDiv(center - 4, 16) == chunk && Math.floorDiv(center + after, 16) == chunk
                        && ResinBend.inset(center, 4, after) == center, "Unsafe site " + coordinate);
            }
        }
        for (int z : new int[]{ResinBend.START, ResinBend.END}) {
            test.assertTrue(ResinBend.x(z) == HighwoodPlan.roadX(z), "Missing junction " + z);
        }
        BlockPos prior = null;
        int count = 0;
        for (int z = ResinBend.START; z <= ResinBend.END; z++) {
            int next = ResinBend.x(z + 1);
            for (int x = ResinBend.x(z); ; x += Integer.compare(next, x)) {
                var p = new BlockPos(x, HighwoodPlan.pathY(z), z);
                var base = world.getBlockState(p.below());
                test.assertTrue(base.is(Blocks.COARSE_DIRT) || base.is(Blocks.ROOTED_DIRT)
                        || base.is(WorkshopTrees.BANNERFIG.planks.get()), "Unpaved bend " + p + base);
                test.assertTrue(base.isCollisionShapeFullBlock(world, p.below()), "Bend floor " + p + base);
                test.assertTrue(!world.getBlockCollisions(null, new AABB(p).expandTowards(0, 2, 0).deflate(.001)).iterator().hasNext()
                        && world.getFluidState(p).isEmpty(), "Bend obstruction " + p);
                if (prior != null) test.assertTrue(Math.abs(prior.getY() - p.getY()) <= 1
                        && Math.abs(x - prior.getX()) + Math.abs(z - prior.getZ()) == 1, "Bend disconnected at " + p);
                prior = p;
                count++;
                if (x == next) break;
            }
        }
        for (int z : new int[]{ResinBend.START - 2, ResinBend.END + 2}) {
            test.assertTrue(world.getBlockState(ResinBend.post(z, 1).above()).is(Pyrion.SPUR_POST.get()), "Spur sign " + z);
            test.assertTrue(world.getBlockState(ResinBend.post(z, -1).above()).is(Pyrion.TRAIL_POST.get()), "Trail sign " + z);
        }
        for (int side : new int[]{-1, 1}) {
            test.assertTrue(world.getBlockState(ResinBend.site(-3, side)).is(Pyrion.RING_ORE.get()), "Missing ore");
            var state = world.getBlockState(ResinBend.site(3, side).above());
            test.assertTrue(state.is(Pyrion.SAP_KNOT.get()) && state.getValue(SapKnot.RIPE), "Missing resin " + side);
        }
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var crown = GroveArch.point(0, 6, 0);
        test.assertTrue(world.getBlockState(crown).is(Blocks.CALCITE), "No arrival arch " + crown);
        for (int x : new int[]{-4, 4, 5}) {
            var foot = GroveArch.point(x, -1, 0);
            var support = foot.below();
            test.assertTrue(world.getBlockState(support).isCollisionShapeFullBlock(world, support), "Floating root " + foot);
        }
        var origin = Vec3.atBottomCenterOf(HighwoodPlan.ARRIVAL).add(0, 1.62, 0);
        var view = world.clip(new ClipContext(origin, Vec3.atCenterOf(crown), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        test.assertTrue(view.getType() == HitResult.Type.BLOCK && view.getBlockPos().equals(crown), "Arch obscured " + view.getBlockPos());
        var fork = ResinBend.post(ResinBend.START - 2, 1).above(2);
        var exit = Vec3.atBottomCenterOf(GroveArch.point(0, 0, 0)).add(0, 1.62, 0);
        var guide = world.clip(new ClipContext(exit, Vec3.atCenterOf(fork), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        test.assertTrue(guide.getType() == HitResult.Type.BLOCK && guide.getBlockPos().equals(fork), "Fork hidden " + guide.getBlockPos());
        System.out.println("ARCH visible crown=" + crown + " fork=" + fork);
        var returnLight = ResinBend.post(ResinBend.END + 2, 1).above(2);
        int row = ResinBend.END + 10;
        var homeward = new Vec3(HighwoodPlan.roadX(row) + .5, HighwoodPlan.pathY(row) + 1.62, row + .5);
        var back = world.clip(new ClipContext(homeward, Vec3.atCenterOf(returnLight), ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player));
        test.assertTrue(back.getType() == HitResult.Type.BLOCK && back.getBlockPos().equals(returnLight),
                "Return lamp obscured " + back.getBlockPos());
        var fans = new BlockPos[]{GroveArch.point(5, 3, -1), GroveArch.point(6, 4, 0),
                ResinBend.site(2, -2).above(2), ResinBend.site(2, 3).above()};
        for (var fan : fans) {
            var state = world.getBlockState(fan);
            test.assertTrue(state.is(Pyrion.APRICOT_BRACKET.get()) && state.canSurvive(world, fan)
                    && state.getCollisionShape(world, fan).isEmpty(), "Missing or obstructive bracket " + fan + state);
        }
        int roots = 0;
        for (var root : new BlockPos[]{GroveArch.point(3, 6, -2), GroveArch.point(7, 6, 0),
                GroveArch.point(4, 6, 2), ResinBend.site(2, -3).above(4), ResinBend.site(3, 2).above(4),
                ResinBend.site(-2, 0).above(4)}) {
            var state = world.getBlockState(root);
            test.assertTrue(state.is(Blocks.HANGING_ROOTS) && state.canSurvive(world, root)
                    && world.getBlockState(root.above()).is(WorkshopTrees.BANNERFIG.log.get()),
                    "Unsupported hanging root " + root + state + world.getBlockState(root.above()));
            roots++;
        }
        System.out.println("FIG brackets=" + fans.length + " roots=" + roots);
        var spot = ResinBend.site(0, 0);
        player.setPos(spot.getX() + .5, spot.getY(), spot.getZ() + .5);
        var knot = ResinBend.site(3, -1).above();
        var box = ResinBend.site(3, 0);
        var eye = player.getEyePosition();
        var pick = world.clip(new ClipContext(eye, Vec3.atCenterOf(knot).add(.46, 0, 0), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        var hit = world.clip(new ClipContext(eye, Vec3.atCenterOf(box), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        test.assertTrue(pick.getType() == HitResult.Type.BLOCK && hit.getType() == HitResult.Type.BLOCK
                && pick.getBlockPos().equals(knot) && hit.getBlockPos().equals(box) && eye.distanceTo(pick.getLocation()) < 4.5 && eye.distanceTo(hit.getLocation()) < 4.5, "Blocked interaction");
        world.getBlockState(knot).useWithoutItem(world, player, pick);
        var resin = player.getMainHandItem();
        test.assertTrue(resin.is(Pyrion.RING_RESIN.get()), "No harvest");
        var sealed = world.getBlockState(box);
        test.assertTrue(sealed.is(RainCache.get()) && sealed.getValue(RainCache.STAGE) == 0, "Missing seal");
        if (!gather) {
            sealed.useItemOn(resin, world, player, InteractionHand.MAIN_HAND, hit);
            test.assertTrue(resin.isEmpty() && world.getBlockState(box).getValue(RainCache.STAGE) == 1, "Unlock failed");
            world.getBlockState(box).useWithoutItem(world, player, hit);
            int raw = player.getInventory().countItem(Pyrion.RAW_RING.get());
            test.assertTrue(raw == 1 && world.getBlockState(box).getValue(RainCache.STAGE) == 2, "Missing payout");
            int crystals = player.getInventory().countItem(Pyrion.CRYSTAL.get());
            test.assertTrue(crystals >= 2 && crystals <= 3, "Crystal payout " + crystals);
            test.assertTrue(!RainCache.open(world, box, player), "Second payout");
        }
        var second = ResinBend.site(3, 1).above();
        var other = world.clip(new ClipContext(eye, Vec3.atCenterOf(second).add(.46, 0, 0), ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player));
        test.assertTrue(other.getType() == HitResult.Type.BLOCK && other.getBlockPos().equals(second)
                && eye.distanceTo(other.getLocation()) < 4.5, "Second knot blocked");
        player.getInventory().selected = player.getInventory().getFreeSlot();
        world.getBlockState(second).useWithoutItem(world, player, other);
        test.assertTrue(player.getInventory().countItem(Pyrion.RING_RESIN.get()) == (gather ? 2 : 1), "No resin to take home");
        for (var harvested : new BlockPos[]{knot, second}) {
            test.assertTrue(!world.getBlockState(harvested).getValue(SapKnot.RIPE)
                    && world.getBlockTicks().hasScheduledTick(harvested, Pyrion.SAP_KNOT.get()), "Missing regrowth " + harvested);
            test.assertTrue(!SapKnot.harvest(world, harvested), "Duplicate harvest " + harvested);
        }
        System.out.println("BEND return=" + returnLight + " regrowth=2");
        System.out.println("BEND passed cells=" + count + " cache=" + box + " ore=2 knots=2");
        if (!gather) return net.minecraft.world.item.ItemStack.EMPTY;
        test.assertTrue(world.getBlockState(box).getValue(RainCache.STAGE) == 0, "Resin route opened the bend cache");
        return resin.split(1);
    }
}

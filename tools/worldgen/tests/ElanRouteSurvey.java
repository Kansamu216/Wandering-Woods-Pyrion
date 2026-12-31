package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Read-only survey: share the low island with RegionSurvey and WatershedSurvey. */
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ElanRouteSurvey {
    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void orchardRoundTrip(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        int previous = -1;
        int steps = 0;
        for (int x = -504; x >= -584; x--) {
            int y = ElanTrail.floor(world, x);
            int z = ElanTrail.z(x);
            if (previous >= 0) {
                test.assertTrue(Math.abs(y - previous) <= 1, "Cliff at " + x);
                steps += Math.abs(y - previous);
                // A cardinal step at the bend avoids requiring diagonal jumps.
                walk(test, world, new BlockPos(x, y, ElanTrail.z(x + 1)));
            }
            walk(test, world, new BlockPos(x, y, z));
            previous = y;
        }

        int foot = previous;
        banks(test, world, foot);
        int landing = foot;
        int fruit = 0;
        for (int z : new int[]{44, 40, 36}) {
            walk(test, world, new BlockPos(-584, landing, z + 1));
            var base = new BlockPos(-584, landing, z);
            test.assertTrue(world.getBlockState(base).isFaceSturdy(world, base, Direction.UP), "No stop " + base);
            var rung = base.above();
            while (world.getBlockState(rung).is(Blocks.LADDER)) {
                var state = world.getBlockState(rung);
                test.assertTrue(state.getValue(LadderBlock.FACING) == Direction.SOUTH && state.canSurvive(world, rung)
                        && world.getFluidState(rung).isEmpty(), "Loose rung " + rung);
                rung = rung.above();
            }
            test.assertTrue(rung.getY() > landing + 4 && world.isEmptyBlock(rung) && world.isEmptyBlock(rung.above()),
                    "Blocked hatch " + rung);
            landing = rung.getY() - 1;
            for (int d = 1; d <= (z == 36 ? 2 : 3); d++) {
                walk(test, world, new BlockPos(-584, landing, z - d));
            }
            if (z == 40) {
                for (int x = -583; x <= -580; x++) walk(test, world, new BlockPos(x, landing, 38));
                test.assertTrue(world.getBlockState(new BlockPos(-579, landing + 1, 38)).is(Blocks.OAK_FENCE),
                        "Waterfall deck has no rail");
                var from = new net.minecraft.world.phys.Vec3(-580.5, landing + 2.62, 38.5);
                var fall = new net.minecraft.world.phys.Vec3(-573.5, landing + 2, 36.5);
                var view = world.clip(new net.minecraft.world.level.ClipContext(from, fall,
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE,
                        net.minecraft.world.phys.shapes.CollisionContext.empty()));
                test.assertTrue(view.getType() == net.minecraft.world.phys.HitResult.Type.MISS
                        && world.getBlockState(BlockPos.containing(fall)).is(Blocks.WATER),
                        "Waterfall obscured by " + view.getBlockPos());
            }
            if (z == 36) {
                for (int x = -585; x <= -583; x++) {
                    test.assertTrue(world.getBlockState(new BlockPos(x, landing + 1, 37)).is(Blocks.OAK_FENCE),
                            "Missing south stop at " + x);
                }
            }
            if (z == 44) {
                for (int x : new int[]{-585, -583}) {
                    var pos = new BlockPos(x, landing + 2, 42);
                    test.assertTrue(world.getBlockState(pos).is(Pyrion.DRIFTFRUIT.get())
                            && Driftfruit.host(world.getBlockState(pos.above())), "Lost living bough " + pos);
                    fruit++;
                }
            }
        }

        int floss = 0;
        for (var p : BlockPos.betweenClosed(-586, landing + 1, 33, -582, landing + 1, 36)) {
            var state = world.getBlockState(p);
            if (!state.is(Pyrion.WIND_FLAX.get())) continue;
            test.assertTrue(state.canSurvive(world, p) && FieldStudy.at(state) == FieldStudy.DRIFT, "Bad flax " + p);
            var drops = Block.getDrops(state, world, p.immutable(), null, null, ItemStack.EMPTY);
            test.assertTrue(drops.size() == 1 && drops.getFirst().is(Pyrion.WIND_FLOSS.get())
                    && Alchemy.recipes().source(drops.getFirst()), "Unusable sample " + drops);
            floss += drops.getFirst().getCount();
        }
        test.assertTrue(floss >= 6, "Short harvest " + floss);
        int rim = landing;
        for (int x = -583; x <= -555; x++) {
            int y = x <= -582 ? landing : 151 + (int)Math.floor(-.16 * (x + 584));
            test.assertTrue(Math.abs(y - rim) <= 1, "Broken shoulder " + x);
            walk(test, world, new BlockPos(x, y, 34));
            rim = y;
        }
        int roots = 0;
        int teeth = 0;
        int open = 0;
        for (int x = -590; x <= -560; x++) {
            for (int y = foot + 5; y < landing - 4; y++) {
                var state = world.getBlockState(new BlockPos(x, y, 40));
                if (state.is(HorizonMaterials.SKY_ROOT.get())) roots++;
                if (state.is(Pyrion.WIND_TUFF.get()) || state.is(Blocks.TUFF)) teeth++;
                if (state.isAir()) open++;
            }
        }
        test.assertTrue(roots >= 20 && open > 0 && teeth > 0, "Missing root or cliff section");
        test.assertTrue(world.getBlockState(new BlockPos(-581, foot + 4, 45)).is(Blocks.YELLOW_WOOL)
                && world.getBlockState(new BlockPos(-581, landing + 4, 37)).is(Blocks.YELLOW_WOOL), "Lost pennant");
        System.out.println("ELAN seed=" + world.getSeed() + " window=" + ElanTrail.floor(world, -504)
                + " grade=" + steps + " foot=" + foot + " orchard=" + (foot + (landing - foot) / 3)
                + " rise=" + (landing - foot) + " meadow=" + landing + " rim=" + rim
                + " fruit=" + fruit + " floss=" + floss + " roots=" + roots + " rock=" + teeth + " air=" + open);
        test.succeed();
    }

    private static void banks(GameTestHelper test, ServerLevel world, int foot) {
        for (var toe : new BlockPos[]{new BlockPos(-579, foot, 37), new BlockPos(-589, foot, 47)}) {
            test.assertTrue(world.getBlockState(toe).is(HorizonMaterials.SKY_ROOT.get()), "Missing buttress " + toe);
        }
        int moss = 0;
        int herbs = 0;
        int shrubs = 0;
        int fringe = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int x = -582; x <= -504; x += 2) {
            int trail = ElanTrail.z(x);
            int y = ElanTrail.floor(world, x);
            for (int z = trail - 16; z <= trail + 13; z++) {
                for (int h = Math.max(63, y - 9); h <= y + 11; h++) {
                    var state = world.getBlockState(pos.set(x, h, z));
                    if (state.is(Blocks.MOSS_BLOCK)) moss++;
                    if (state.is(WorkshopTrees.FAN_FERN.get()) || state.is(ForestFlora.RAIN_CUP.block.get())) herbs++;
                    if (state.is(WorkshopTrees.CLOUDCROWN.leaves.get()) || state.is(HorizonTrees.Species.WINDPLUM.leaves.get())) {
                        if (x >= -576 && h >= y + 1 && h <= y + 3) {
                            test.assertTrue(Math.abs(z - 44 - .04 * (x + 584)) >= 2
                                    && Math.abs(z - 36 - .16 * (x + 574)) >= 2, "Obscured view " + pos);
                        }
                        shrubs++;
                    }
                }
            }
        }
        for (var p : BlockPos.betweenClosed(-589, foot + 12, 24, -559, 143, 48)) {
            if (world.getBlockState(p).is(Blocks.HANGING_ROOTS)) fringe++;
        }
        if (world.getSeed() == 0) {
            test.assertTrue(moss > 0 && herbs > 0 && shrubs > 0 && fringe > 0, "Empty spray or bank");
        }
        System.out.println("ELAN banks moss=" + moss + " herbs=" + herbs + " leaves=" + shrubs + " fringe=" + fringe);
    }

    private static void walk(GameTestHelper test, ServerLevel world, BlockPos floor) {
        test.assertTrue(world.getBlockState(floor).isFaceSturdy(world, floor, Direction.UP), "Missing tread " + floor);
        for (int dy = 1; dy <= 2; dy++) {
            var p = floor.above(dy);
            test.assertTrue(world.getBlockState(p).getCollisionShape(world, p).isEmpty()
                    && world.getFluidState(p).isEmpty(), "Blocked or flooded " + p);
        }
    }
}

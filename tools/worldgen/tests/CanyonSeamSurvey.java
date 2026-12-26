package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CanyonSeamSurvey {
    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void followSteam(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        // The isolated western spring has a raised back and a low creek-facing outlet.
        var center = new BlockPos(-817, 67, 2552);
        test.assertTrue(world.getFluidState(center).isSource() && world.getFluidState(center.below()).isSource(),
                "Lost deep spring");
        int lips = 0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = 6; dx <= 9; dx++) {
                var lip = center.offset(-dx, 1, dz);
                if (world.getBlockState(lip).is(HorizonMaterials.SINTER.get())) {
                    test.assertTrue(world.getBlockState(lip.below()).is(HorizonMaterials.SINTER.get()), "Floating lip");
                    lips++;
                }
            }
        }
        test.assertTrue(lips >= 3, "Missing raised rim at " + center);
        test.assertTrue(world.isEmptyBlock(center.offset(7, 1, 0)), "Blocked outlet");
        var mouth = new BlockPos(-692, 66, 2373);
        var vent = HorizonMaterials.STEAM_VENT.get();
        test.assertTrue(world.getFluidState(new BlockPos(-717, 62, 2373)).isSource(), "Dry canyon creek");
        for (int side : new int[]{-1, 1}) {
            var pool = mouth.offset(-7, 0, 3 * side);
            test.assertTrue(world.getFluidState(pool).isSource(), "Lost spring at " + pool);
        }

        // Sightline from standing eye height on the first tread to the exposed face of the amber.
        int trailY = 62;
        for (int x = -713; x <= -689; x++) {
            if (x == -711 || x == -707 || x == -703 || x == -698) trailY++;
            var floor = new BlockPos(x, trailY, 2373);
            walk(test, world, floor);
            test.assertTrue(world.getBlockState(floor).is(x == -708 ? vent : HorizonMaterials.RED_SHALE.get()),
                    "Lost red trail at " + floor);
            double ray = 64.62 + (69.5 - 64.62) * Math.max(0, x + 712.5) / 24.5;
            test.assertTrue(world.isEmptyBlock(new BlockPos(x, (int) ray, 2373)), "Hidden amber at " + x);
        }
        test.assertTrue(world.getBlockState(mouth.offset(4, 3, 0)).is(Pyrion.GLOW_AMBER.get()), "Lost amber marker");
        test.assertTrue(world.getBlockState(mouth.offset(4, 2, 0)).is(HorizonMaterials.SULFUR_CRUST.get()), "Lost seam");
        int hot = world.getBlockState(mouth.offset(5, 0, -2)).is(vent) ? -1 : 1;
        var entry = mouth.offset(-2, 0, hot);
        test.assertTrue(world.getBlockState(entry).is(vent) && world.isEmptyBlock(entry.above()), "Buried entry vent");
        var plume = mouth.offset(5, 0, 2 * hot);
        test.assertTrue(world.getBlockState(plume).is(vent), "Missing fork plume");
        for (int step = -3; step <= 2; step++) walk(test, world, mouth.offset(3, 0, step * hot));
        walk(test, world, mouth.offset(4, 0, -3 * hot));
        walk(test, world, mouth.offset(5, 0, -3 * hot));
        test.assertTrue(world.getBlockState(mouth.offset(6, 1, -3 * hot)).is(HorizonMaterials.STONEWOOD.get()),
                "Missing petrified branch");

        // Check the plug in place. Only these two blocks need mining to reach the lit chamber.
        for (int dx = 4; dx <= 9; dx++) {
            var floor = mouth.offset(dx, 0, 2 * hot);
            if (dx == 7) {
                test.assertTrue(world.getBlockState(floor).is(HorizonMaterials.SINTER.get()), "Missing sill");
                for (int y = 1; y <= 2; y++) {
                    drop(test, world, floor.above(y), HorizonMaterials.SULFUR_CRUST.get(), HorizonMaterials.SULFUR.get());
                }
                test.assertTrue(world.isEmptyBlock(floor.above(3)), "Blocked skylight over sulfur");
            } else {
                walk(test, world, floor);
            }
        }
        walk(test, world, mouth.offset(9, 0, hot));
        walk(test, world, mouth.offset(10, 0, hot));
        var log = HorizonTrees.Species.EMBERTHORN.log.get();
        drop(test, world, mouth.offset(11, 1, hot), log, log);
        var amber = Pyrion.GLOW_AMBER.get();
        drop(test, world, mouth.offset(10, 2, 2 * hot), amber, amber);
        drop(test, world, mouth.offset(11, 2, 0), amber, amber);
        System.out.println("CANYON seed=" + world.getSeed() + " plume=" + plume + " raisedRim=" + lips + " chamberAmber=2 plugSulfur=2");
        test.succeed();
    }

    private static void walk(GameTestHelper test, ServerLevel world, BlockPos floor) {
        var state = world.getBlockState(floor);
        test.assertTrue(state.is(HorizonMaterials.SINTER.get()) || state.is(HorizonMaterials.RED_SHALE.get())
                        || state.is(HorizonMaterials.STEAM_VENT.get()),
                "Missing footing at " + floor);
        for (int y = 1; y <= 3; y++) {
            test.assertTrue(world.isEmptyBlock(floor.above(y)), "Obstruction at " + floor.above(y));
        }
    }

    private static void drop(GameTestHelper test, ServerLevel world, BlockPos pos, Block block, ItemLike item) {
        var state = world.getBlockState(pos);
        test.assertTrue(state.is(block), "Missing " + block + " at " + pos);
        var drops = Block.getDrops(state, world, pos, null, null, new ItemStack(Items.IRON_PICKAXE));
        test.assertTrue(drops.size() == 1 && drops.getFirst().is(item.asItem()), "Unexpected drops at " + pos);
    }
}

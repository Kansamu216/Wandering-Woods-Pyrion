package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SovaIcewaySurvey {
    private static final BlockPos BEND = new BlockPos(-1182, 62, 1432);

    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void glacierBend(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        int previous = -1192;
        int blue = 0;
        for (int z = 1360; z <= 1599; z++) {
            int x = SovaIceway.channel(z);
            test.assertTrue(Math.abs(x - previous) <= 1, "Gap across bend at " + z);
            previous = x;
            for (int lane = -2; lane <= 2; lane++) {
                var floor = new BlockPos(x + lane, 62, z);
                walk(test, world, floor);
                if (world.getBlockState(floor).is(Blocks.BLUE_ICE)) blue++;
            }
        }
        test.assertTrue(previous == -1224 && blue > 0, "Lost blue channel to cleft");
        check(test, world, new BlockPos(-1194, 64, 1401), HorizonTrees.Species.SNOWCEDAR.log.get());
        check(test, world, new BlockPos(-1192, 64, 1399), Blocks.LANTERN);
        for (int dz = -5; dz <= 5; dz++) {
            check(test, world, new BlockPos(-1191, 63, 1401 + dz), Math.abs(dz) <= 1 ? Blocks.SNOW_BLOCK : Blocks.RAIL);
        }
        var window = new BlockPos(-1187, 62, 1478);
        check(test, world, window, Blocks.ICE);
        check(test, world, window.below(), HorizonMaterials.FROZEN_WOOD.get());
        check(test, world, window.below().north(2).west(3), HorizonMaterials.FROZEN_WOOD.get());
        check(test, world, window.north(4), HorizonMaterials.FROZEN_WOOD.get());
        check(test, world, window.south(2).east(), Blocks.AIR);
        check(test, world, window.south(2).east().below(), HorizonMaterials.FROZEN_WOOD.get());
        check(test, world, window.south(5).west(2).above(2), HorizonMaterials.FROZEN_WOOD.get());
        check(test, world, window.south(5).east(2).above(3), HorizonMaterials.FROZEN_WOOD.get());

        // Both bypasses lead from the ice to the snow saddle. Keep sight through the mouth at eye height.
        for (int v = -18; v <= 18; v++) check(test, world, BEND.offset(0, 2, v), Blocks.AIR);
        for (int side : new int[]{-1, 1}) {
            for (int u = 0; u <= 20; u++) walk(test, world, BEND.offset(u * side, 0, -9));
            for (int v = -9; v <= 9; v++) walk(test, world, BEND.offset(20 * side, 0, v));
            for (int u = 0; u <= 20; u++) walk(test, world, BEND.offset(u * side, 0, 9));
            for (int v = -1; v <= 1; v++) {
                walk(test, world, BEND.offset(3 * side, 0, v));
                walk(test, world, BEND.offset(4 * side, 0, v));
                loot(test, world, BEND.offset(5 * side, v == 0 ? 3 : 2, v),
                        Pyrion.RESIN_ICE.get(), Pyrion.FROST_RESIN.get());
            }
            loot(test, world, BEND.offset(side * 2, 11, side * 2), RegionalCraft.ORCHID.get(), RegionalCraft.ORCHID.get());
        }
        int last = 0;
        for (int u = -20; u <= 20; u++) {
            int step = Math.min(10, (20 - Math.abs(u)) * 2 / 3);
            test.assertTrue(Math.abs(step - last) <= 1, "Broken ascent at " + u);
            for (int lane = -1; lane <= 1; lane++) walk(test, world, BEND.offset(u, step, lane));
            last = step;
        }
        check(test, world, BEND.above(10), Blocks.SNOW_BLOCK);
        test.assertTrue(!world.isEmptyBlock(BEND.offset(-8, 20, -4))
                && !world.isEmptyBlock(BEND.offset(9, 14, 4)), "Lost flanking ice fins");
        int cracks = fissures(test, world);
        String banks = banks(test, world);
        System.out.println("SOVA seed=" + world.getSeed() + " lanes=1200 blue=" + blue
                + " saddle=123 rails=8 resin=6 orchids=2 cracks=" + cracks + " " + banks);
        test.succeed();
    }

    private static int fissures(GameTestHelper test, ServerLevel world) {
        int count = 0;
        for (int v = -23; v <= 15; v++) {
            if (v > -11 && v < 10) continue;
            int row = 0;
            for (int u = -15; u <= 12; u++) {
                var gap = BEND.offset(u, 0, v);
                if (!world.isEmptyBlock(gap)) continue;
                check(test, world, gap.below(), Pyrion.FROST_GNEISS.get());
                walk(test, world, gap.below());
                row++;
            }
            test.assertTrue(row >= 1 && row <= 2, "Unexpected fissure width " + row + " at " + v);
            count += row;
        }
        return count;
    }

    // Sample the moraine and the shoulders beyond the trail.
    private static String banks(GameTestHelper test, ServerLevel world) {
        int ice = 0, snow = 0, rock = 0, trees = 0, peaks = 0;
        for (int z : new int[]{1384, 1416, 1456, 1496}) {
            int center = SovaIceway.channel(z);
            for (int x = center - 52; x <= center + 52; x++) {
                world.getChunk(x >> 4, z >> 4);
                int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
                var ground = world.getBlockState(new BlockPos(x, y, z));
                if (ground.is(Blocks.SNOW)) ground = world.getBlockState(new BlockPos(x, --y, z));
                if (ground.is(Pyrion.BANDED_ICE.get()) || ground.is(Blocks.BLUE_ICE)) ice++;
                if (ground.is(Blocks.SNOW_BLOCK)) snow++;
                if (ground.is(Pyrion.FROST_GNEISS.get())) rock++;
                if (ground.is(HorizonTrees.Species.SNOWCEDAR.leaves.get())) trees++;
                if (y >= 66 && Horizons.iceDistance(x, z) < 27) peaks++;
            }
        }
        test.assertTrue(ice > 0 && snow > 0, "Missing ice or snow bank " + ice + "/" + snow);
        return "ice=" + ice + " snow=" + snow + " rock=" + rock + " cedar=" + trees + " raised=" + peaks;
    }

    private static void walk(GameTestHelper test, ServerLevel world, BlockPos floor) {
        var state = world.getBlockState(floor);
        test.assertTrue(state.isCollisionShapeFullBlock(world, floor) && state.getFluidState().isEmpty(),
                "Missing footing at " + floor + " " + state);
        for (int dy = 1; dy <= 3; dy++) {
            var p = floor.above(dy);
            var space = world.getBlockState(p);
            test.assertTrue(space.getFluidState().isEmpty() && space.getCollisionShape(world, p).isEmpty()
                    && !space.is(Blocks.POWDER_SNOW), "Blocked at " + p + " " + space);
        }
    }

    private static void check(GameTestHelper test, ServerLevel world, BlockPos p, Block block) {
        var state = world.getBlockState(p);
        test.assertTrue(state.is(block) && state.canSurvive(world, p), "Expected " + block + " at " + p + ", got " + state);
    }

    private static void loot(GameTestHelper test, ServerLevel world, BlockPos p, Block block, ItemLike item) {
        check(test, world, p, block);
        var drops = Block.getDrops(world.getBlockState(p), world, p, null, null, new ItemStack(Items.IRON_PICKAXE));
        test.assertTrue(drops.size() == 1 && drops.getFirst().is(item.asItem()), "Bad drops at " + p + " " + drops);
    }
}

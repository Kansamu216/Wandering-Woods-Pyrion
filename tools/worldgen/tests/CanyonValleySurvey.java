package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Finished columns in three remote basins, clear of the kiln, expedition and border samples. */
@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CanyonValleySurvey {
    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void sideValleys(GameTestHelper test) {
        NaturalWorld.enable(test);
        ServerLevel world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        basin(test, world, -1152, 2432, Blocks.CLAY);
        BlockPos trunk = surface(world, -1152, 2413);
        for (int dy = 0; dy <= 4; dy++) {
            test.assertTrue(world.getBlockState(trunk.below(dy)).is(HorizonMaterials.STONEWOOD.get()),
                    "Detached fossil at " + trunk.below(dy));
        }
        basin(test, world, -1104, 2592, HorizonMaterials.SINTER.get());
        vent(test, world, -1104, 2608, -1, false);
        vent(test, world, -352, 2456, 1, true);

        // Follow the winding floor across chunk boundaries to the foot of the hot stacks.
        BlockPos last = null;
        int steps = 0;
        for (int x = -426; x <= -366; x++) {
            int dx = x + 352;
            int z = 2450 + (int) Math.round(17 * Math.sin(dx / 46.0) + 6 * Math.sin(dx / 17.0));
            if (last != null && last.getZ() != z) {
                last = walk(test, world, last, x - 1, z);
                steps++;
            }
            last = walk(test, world, last, x, z);
            steps++;
        }
        System.out.println("CANYON valleys seed=" + world.getSeed() + " pools=2 vents=2 steps=" + steps);
        test.succeed();
    }

    private static BlockPos surface(ServerLevel world, int x, int z) {
        world.getChunk(x >> 4, z >> 4);
        return new BlockPos(x, world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1, z);
    }

    private static BlockPos walk(GameTestHelper test, ServerLevel world, BlockPos last, int x, int z) {
        var floor = surface(world, x, z);
        test.assertTrue(floor.getY() >= 78 && floor.getY() <= 86, "Lost high wash at " + floor);
        test.assertTrue(last == null || Math.abs(floor.getY() - last.getY()) <= 1, "Broken step " + last + " to " + floor);
        for (int dy = 1; dy <= 3; dy++) {
            var p = floor.above(dy);
            test.assertTrue(world.getBlockState(p).getCollisionShape(world, p).isEmpty(), "Blocked wash at " + p);
        }
        return floor;
    }

    private static void basin(GameTestHelper test, ServerLevel world, int x, int z, Block sediment) {
        int band = 0;
        for (int dx = -4; dx <= 4; dx++) {
            var bed = surface(world, x + dx, z);
            test.assertTrue(bed.getY() >= 56 && bed.getY() <= 60, "Unexpected pond depth at " + bed);
            test.assertTrue(world.getBlockState(bed.below()).is(Pyrion.CREEKSTONE.get()), "Lost footing " + bed);
            if (world.getBlockState(bed).is(sediment)) band++;
            for (int y = bed.getY() + 1; y <= 62; y++) {
                test.assertTrue(world.getFluidState(new BlockPos(x + dx, y, z)).isSource(), "Dry pool at " + bed);
            }
        }
        test.assertTrue(band > 0, "Missing basin sediment at " + x + ", " + z);
    }

    private static void vent(GameTestHelper test, ServerLevel world, int x, int z, int direction, boolean hot) {
        var vent = surface(world, x, z);
        test.assertTrue(world.getBlockState(vent).is(HorizonMaterials.STEAM_VENT.get())
                && world.isEmptyBlock(vent.above()), "Sealed steam slot " + vent);
        test.assertTrue(world.getBlockState(vent.below()).is(HorizonMaterials.SINTER.get()), "Thin vent " + vent);
        for (int side : new int[]{-1, 1}) {
            var pos = surface(world, x, z + side);
            var state = world.getBlockState(pos);
            test.assertTrue(state.is(HorizonMaterials.SULFUR_CRUST.get()), "Lost sulfur " + pos);
            var drops = Block.getDrops(state, world, pos, null, null, new ItemStack(Items.IRON_PICKAXE));
            test.assertTrue(drops.size() == 1 && drops.getFirst().is(HorizonMaterials.SULFUR.get()), "Wrong ore " + pos);
        }
        var face = surface(world, x + direction, z);
        test.assertTrue(world.getBlockState(face).is(Pyrion.GLOW_AMBER.get()), "Missing night marker " + face);
        if (hot) test.assertTrue(world.getBlockState(face.below()).is(HorizonMaterials.SULFUR_CRUST.get()),
                "No sulfur under amber " + face);
    }
}

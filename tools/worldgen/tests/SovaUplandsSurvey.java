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

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class SovaUplandsSurvey {
    @GameTest(template = "tree_test", timeoutTicks = 1200)
    public static void westernSnowShelf(GameTestHelper test) {
        NaturalWorld.enable(test);
        var world = test.getLevel().getServer().getLevel(GroveTravel.WOODS);
        world.getChunk(-1960 >> 4, 2072 >> 4);
        int floor = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, -1967, 2072) - 1;
        var center = new BlockPos(-1960, floor, 2072);
        for (int dx = -8; dx <= 3; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                var ground = center.offset(dx, 0, dz);
                test.assertTrue(world.getBlockState(ground).isCollisionShapeFullBlock(world, ground),
                        "Broken hollow floor at " + ground);
                for (int dy = 1; dy <= 3; dy++) {
                    var p = ground.above(dy);
                    var space = world.getBlockState(p);
                    test.assertTrue(space.getCollisionShape(world, p).isEmpty() && space.getFluidState().isEmpty(),
                            "Obstructed hollow at " + p);
                }
            }
        }
        for (int dz = -2; dz <= 2; dz++) {
            var fossil = center.offset(4, 1, dz);
            test.assertTrue(world.getBlockState(fossil).is(HorizonMaterials.FROZEN_WOOD.get()),
                    "Broken fossil at " + fossil);
        }
        var amber = center.offset(4, 2, 0);
        var state = world.getBlockState(amber);
        test.assertTrue(state.is(Pyrion.RESIN_ICE.get()), "Missing resin at " + amber);
        var drops = Block.getDrops(state, world, amber, null, null, new ItemStack(Items.IRON_PICKAXE));
        test.assertTrue(drops.size() == 1 && drops.getFirst().is(Pyrion.FROST_RESIN.get()), "Bad resin drop " + drops);

        int glow = 0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dy = 3; dy <= 7; dy++) {
                var p = center.offset(2, dy, dz);
                var light = world.getBlockState(p);
                if (light.is(Blocks.GLOW_LICHEN) && light.canSurvive(world, p)) glow++;
            }
        }
        test.assertTrue(glow == 3, "Lost ceiling lichen " + glow);
        int ice = tarn(test, world);
        int tall = woods(test, world);
        System.out.println("SOVA uplands seed=" + world.getSeed() + " floor=" + floor
                + " passage=36 glow=" + glow + " ice=" + ice + " veterans=" + tall);
        test.succeed();
    }

    // Check both sides of the chunk edge only where the original bench reaches lake level.
    private static int tarn(GameTestHelper test, ServerLevel world) {
        var source = world.getChunkSource();
        int ice = 0;
        for (int z = 2060; z <= 2076; z += 4) {
            int x = -1992;
            world.getChunk(x >> 4, z >> 4);
            int y = source.getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, world,
                    source.randomState()) - 1;
            if (y < 75 || y > 77) continue;
            var surface = new BlockPos(x, 76, z);
            var top = world.getBlockState(surface);
            test.assertTrue(top.is(Blocks.ICE) || top.is(Pyrion.BANDED_ICE.get()), "Missing tarn at " + surface);
            var base = world.getBlockState(surface.below(2));
            test.assertTrue(base.is(Blocks.BLUE_ICE) || base.is(Blocks.PACKED_ICE), "Thin tarn at " + surface);
            test.assertTrue(world.getBlockState(surface.above()).getCollisionShape(world, surface.above()).isEmpty(),
                    "Blocked tarn at " + surface);
            ice++;
        }
        return ice;
    }

    private static int woods(GameTestHelper test, ServerLevel world) {
        int tall = 0, soil = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int x = -2016; x < -1936; x++) {
            int z = 2024;
            if ((x & 15) == 0) world.getChunk(x >> 4, z >> 4);
            for (int dz = -7; dz <= 7; dz++) {
                int run = 0;
                for (int y = 70; y <= 151; y++) {
                    var block = world.getBlockState(pos.set(x, y, z + dz));
                    if (block.is(Blocks.PODZOL) || block.is(Blocks.MOSS_BLOCK)) soil++;
                    run = block.is(HorizonTrees.Species.SNOWCEDAR.log.get()) ? run + 1 : 0;
                    if (run == 15) tall++;
                }
            }
        }
        if (world.getSeed() == 0 || world.getSeed() == 20261225L) {
            test.assertTrue(soil > 12 && tall > 0, "Missing sheltered woods " + soil + "/" + tall);
        }
        return tall;
    }
}

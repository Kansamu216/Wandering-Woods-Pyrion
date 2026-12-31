package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class WoodlandArchGameTest {
    private static BlockPos clearing(GameTestHelper test) {
        var base = test.absolutePos(new BlockPos(15, 6, 15));
        for (var p : BlockPos.betweenClosed(base.offset(-7, -1, -7), base.offset(7, -1, 7))) {
            test.getLevel().setBlock(p, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        return base;
    }

    private static void walk(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        test.assertTrue(level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty(),
                "Passage obstructed or unsupported at " + pos);
    }

    @GameTest(template = "root_walk_test")
    public static void rootSpanAndFlowerPocket(GameTestHelper test) {
        var level = test.getLevel();
        var base = clearing(test);
        var dip = base.offset(-5, -1, 2);
        level.setBlock(dip.below(2), Blocks.DIRT.defaultBlockState(), 2);
        level.setBlock(dip, Blocks.AIR.defaultBlockState(), 2);
        test.assertTrue(WoodlandArch.build(level, base), "Dry forest clearing rejected");
        test.assertTrue(level.getBlockState(dip.below()).is(Blocks.DIRT), "Floating root over a shallow dip");
        for (int z = -6; z <= 7; z++) walk(test, base.south(z));
        for (int x = 1; x <= 4; x++) walk(test, base.offset(x, 0, -4));
        var wood = WorkshopTrees.CLOUDCROWN_WOOD.get();
        test.assertTrue(level.getBlockState(base.west(5)).is(wood) && level.getBlockState(base.east(4)).is(wood)
                && level.getBlockState(base.above(6)).is(wood), "Missing root or crown");
        int lilies = 0, cups = 0;
        for (var p : BlockPos.betweenClosed(base.offset(-7, 0, -7), base.offset(7, 8, 7))) {
            var state = level.getBlockState(p);
            if (state.is(ForestFlora.MOTH_LILY.block.get())) lilies++;
            if (state.is(ForestFlora.RAIN_CUP.block.get())) cups++;
            if (state.getBlock() instanceof FanFern || state.is(Blocks.HANGING_ROOTS) || state.is(Blocks.MOSS_CARPET)) {
                test.assertTrue(state.canSurvive(level, p), "Unsupported plant at " + p);
            }
        }
        test.assertTrue(lilies == 2 && cups == 2 && level.getBlockState(base.offset(4, 3, -4)).isSolidRender(level, base.offset(4, 3, -4)),
                "Missing harvest or open roof");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void easternTerraceKeepsNeighbouringTrunks(GameTestHelper test) {
        var level = test.getLevel();
        var base = test.absolutePos(new BlockPos(15, 6, 15));
        // Soil heights relative to Y=79, sampled north to south in seed 729123 at (312, 391).
        String[] ground = {
                "222222222222222", "222222222222222", "222222222222222", "222222222222222",
                "222112222222222", "221111112222223", "111111112222223", "111111112222233",
                "111111111222233", "111111111222233", "111111111222233", "011111111222233",
                "001111111222233", "000011111222233", "000000111222233"
        };
        for (int row = 0; row < ground.length; row++) {
            for (int col = 0; col < ground[row].length(); col++) {
                var surface = base.offset(col - 7, ground[row].charAt(col) - '2', row - 7);
                level.setBlock(surface, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int h = 1; h <= 3; h++) level.setBlock(surface.below(h), Blocks.DIRT.defaultBlockState(), 2);
            }
        }
        var trunk = base.offset(-7, -1, 4);
        var fig = WorkshopTrees.BANNERFIG.log.get();
        for (int h = 0; h < 10; h++) level.setBlock(trunk.above(h), fig.defaultBlockState(), 2);
        test.assertTrue(WoodlandArch.build(level, base), "Terrace rejected");
        for (int h = 0; h < 10; h++) test.assertTrue(level.getBlockState(trunk.above(h)).is(fig), "Fig severed");
        for (int z = -6; z <= 7; z++) walk(test, base.south(z));
        for (int x = 1; x <= 4; x++) walk(test, base.offset(x, 0, -4));
        test.assertTrue(level.getBlockState(base.above(6)).is(WorkshopTrees.CLOUDCROWN_WOOD.get()),
                "Missing arch on the terrace");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void protectedArchFootprintIsUntouched(GameTestHelper test) {
        var level = test.getLevel();
        var base = clearing(test);
        var marker = base.offset(0, 0, 7);
        for (var block : new net.minecraft.world.level.block.Block[]{Blocks.CHEST, Blocks.WATER, Blocks.DIRT_PATH}) {
            level.setBlock(marker, block.defaultBlockState(), 2);
            test.assertFalse(WoodlandArch.build(level, base), "Overwrote " + block);
            test.assertTrue(level.getBlockState(marker).is(block) && level.isEmptyBlock(base.above(6))
                    && level.isEmptyBlock(base.offset(4, 1, -5)), "Partial placement before veto");
        }
        level.setBlock(marker, Blocks.AIR.defaultBlockState(), 2);
        var trunk = base.east(4);
        var log = WorkshopTrees.BANNERFIG.log.get();
        for (int h = 0; h < 11; h++) level.setBlock(trunk.above(h), log.defaultBlockState(), 2);
        test.assertFalse(WoodlandArch.build(level, base), "Replaced a living trunk with the arch foot");
        for (int h = 0; h < 11; h++) test.assertTrue(level.getBlockState(trunk.above(h)).is(log), "Trunk cut");
        var owner = new ChunkPos(new BlockPos(WoodlandArch.X, 0, WoodlandArch.Z));
        test.assertFalse(WoodlandArch.place(level, new ChunkPos(owner.x + 1, owner.z)), "Adjacent chunk claimed the arch");
        for (int x = WoodlandArch.X - 7; x <= WoodlandArch.X + 7; x++) {
            for (int z = WoodlandArch.Z - 7; z <= WoodlandArch.Z + 7; z++) {
                test.assertTrue(owner.equals(new ChunkPos(new BlockPos(x, 0, z)))
                        && RegionMap.at(x, z) == RegionMap.Region.VEYRA && !HighwoodPlan.onRoad(x, z, 12)
                        && !QuarryTrail.near(x, z, 12) && !ResinBend.near(x, z, 12)
                        && !ForestSanctuary.near(x, z, 16) && !CrownStone.within(x, z, 36),
                        "Arch crossed a chunk boundary, landmark or trail");
            }
        }
        test.succeed();
    }
}

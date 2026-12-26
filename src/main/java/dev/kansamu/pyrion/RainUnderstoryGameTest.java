package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RainUnderstoryGameTest {
    @GameTest(template = "root_walk_test")
    public static void willowBankAndPlumBloom(GameTestHelper test) {
        var level = test.getLevel();
        var origin = test.absolutePos(new BlockPos(9, 6, 9));
        // Keep both test banks within a single chunk wherever the test structure lands.
        int dx = (origin.getX() & 15) < 8 ? 3 : -3;
        int dz = (origin.getZ() & 15) < 8 ? 3 : -3;
        var bank = origin.offset(dx, 0, dz);
        var plum = bank.above(6);
        level.setBlockAndUpdate(bank.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(bank.west(), WorkshopTrees.SILVERWILLOW.log.get().defaultBlockState());
        level.setBlock(bank.east().below(), Blocks.WATER.defaultBlockState(), 2);
        RainUnderstory.place(level, bank, RandomSource.create(11));
        test.assertTrue(level.getBlockState(bank).is(Blocks.MOSS_CARPET)
                && level.getBlockState(bank.east().below()).is(Blocks.WATER), "Willow fringe lost its waterline");
        level.setBlockAndUpdate(plum, WorkshopTrees.HONEYPLUM.log.get().defaultBlockState());
        for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(plum.relative(side).below(), Blocks.GRASS_BLOCK.defaultBlockState());
        }
        RainUnderstory.place(level, plum, RandomSource.create(19));
        int flowers = 0;
        for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(plum.relative(side)).is(Blocks.DANDELION)) flowers++;
        }
        test.assertTrue(flowers == 1, "Expected one golden accent around an unobstructed plum");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void resinAccessStaysOpen(GameTestHelper test) {
        var level = test.getLevel();
        var position = test.absolutePos(new BlockPos(10, 6, 10));
        var support = position.south(2);
        level.setBlockAndUpdate(position.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(support, WorkshopTrees.BANNERFIG.log.get().defaultBlockState());
        var knot = Pyrion.SAP_KNOT.get().defaultBlockState().setValue(SapKnot.FACE, net.minecraft.core.Direction.NORTH);
        for (boolean ripe : new boolean[]{true, false}) {
            level.setBlockAndUpdate(position.south(), knot.setValue(SapKnot.RIPE, ripe));
            test.assertTrue(!RainUnderstory.place(level, position, RandomSource.create(109)),
                    "A reserved column counted as a successful planting");
            test.assertTrue(level.isEmptyBlock(position) && level.getBlockState(position.below()).is(Blocks.GRASS_BLOCK),
                    "Understory obstructed resin access");
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void shedShellOnWorkshopBeam(GameTestHelper test) {
        var level = test.getLevel();
        var beam = new BlockPos(5, 3, 5);
        test.setBlock(beam, Blocks.OAK_LOG);
        var shell = Pyrion.CICADA_SHELL.get();
        for (var face : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var pos = test.absolutePos(beam.relative(face));
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(test.absolutePos(beam)),
                    face, test.absolutePos(beam), false);
            var player = test.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(shell));
            var context = new net.minecraft.world.item.context.BlockPlaceContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    player.getMainHandItem(), hit);
            var item = (net.minecraft.world.item.BlockItem) shell.asItem();
            test.assertTrue(item.place(context).consumesAction(), "Cannot rehang shell facing " + face);
            var state = level.getBlockState(pos);
            test.assertTrue(state.is(shell) && state.getValue(FigCicada.FACE) == face, "Shell faces into beam");
            test.assertTrue(state.getCollisionShape(level, pos).isEmpty(), "Shell blocked movement");
            var drops = net.minecraft.world.level.block.Block.getDrops(state, level, pos, null);
            test.assertTrue(drops.size() == 1 && drops.getFirst().is(item) && drops.getFirst().getCount() == 1, "Wrong shell drops");
        }
        test.setBlock(beam, Blocks.AIR);
        for (var face : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            test.assertTrue(level.isEmptyBlock(test.absolutePos(beam.relative(face))), "Shell floated without beam");
        }
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(test.absolutePos(beam)).inflate(2), e -> e.getItem().is(shell.asItem()));
        test.assertTrue(drops.stream().mapToInt(e -> e.getItem().getCount()).sum() == 4, "Lost shells when beam broke");
        test.succeed();
    }

    private static final int SIZE = 16;

    @GameTest(template = "tree_test")
    public static void findsSoilBelowHighCanopy(GameTestHelper test) {
        var ground = floor(test, 15);
        var level = test.getLevel();
        var leaves = WorkshopTrees.BANNERFIG.leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int x = 3; x <= 11; x++) {
            for (int z = 3; z <= 11; z++) {
                level.setBlock(ground.offset(x, 10, z), leaves, 2);
                level.setBlock(ground.offset(x, 11, z), leaves, 2);
                if (x <= 5) level.setBlock(ground.offset(x, 5, z), Blocks.STONE.defaultBlockState(), 2);
            }
        }
        test.assertTrue(RainUnderstory.place(level, ground.offset(7, 12, 7), RandomSource.create(932)),
                "Canopy above patch prevented all ground cover");
        int cover = 0;
        for (int x = 3; x <= 11; x++) {
            for (int z = 3; z <= 11; z++) {
                var plant = level.getBlockState(ground.offset(x, 1, z));
                if (plant.is(Blocks.FERN) || plant.is(Blocks.AZALEA) || plant.is(Blocks.LARGE_FERN)
                        || plant.is(Blocks.MOSS_CARPET) || level.getBlockState(ground.offset(x, 0, z)).is(Blocks.MOSS_BLOCK)) {
                    test.assertTrue(x > 5, "Understory passed through a solid roof");
                    cover++;
                }
            }
        }
        test.assertTrue(cover > 0, "Missing ground plants beneath high leaves");
        test.succeed();
    }

    /** The layered plants appear, and trail, water, cache and marker cells stay exactly as built. */
    @GameTest(template = "tree_test")
    public static void layersAndSafety(GameTestHelper test) {
        var ground = floor(test, 15);
        var level = test.getLevel();
        for (int z = 0; z < 15; z++) {
            for (int x = 5; x <= 6; x++) {
                level.setBlock(ground.offset(x, 0, z), Blocks.COARSE_DIRT.defaultBlockState(), 2);
                level.setBlock(ground.offset(x, 1, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        for (int z = 4; z <= 10; z++) {
            level.setBlock(ground.offset(9, 0, z), Blocks.ROOTED_DIRT.defaultBlockState(), 2);
            level.setBlock(ground.offset(9, 1, z), Blocks.AIR.defaultBlockState(), 2);
        }
        for (int x = 11; x <= 12; x++) {
            for (int z = 2; z <= 3; z++) {
                level.setBlock(ground.offset(x, 0, z), Blocks.DIRT.defaultBlockState(), 2);
                level.setBlock(ground.offset(x, 1, z), Blocks.WATER.defaultBlockState(), 2);
            }
        }
        var chest = ground.offset(12, 1, 12);
        var cache = BuiltInRegistries.BLOCK.getOptional(Pyrion.id("rain_cache")).orElse(Blocks.CHEST);
        level.setBlock(chest, cache.defaultBlockState(), 2);
        var marker = ground.offset(2, 1, 12);
        level.setBlock(marker, Pyrion.TRAIL_POST.get().defaultBlockState(), 2);

        var leaf = WorkshopTrees.BANNERFIG.leaves.get().defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
        for (int x = 0; x < 15; x++) {
            for (int z = 0; z < 15; z++) {
                level.setBlock(ground.offset(x, 8, z), leaf, 2);
                if ((x + z) % 2 == 0) level.setBlock(ground.offset(x, 7, z), leaf, 2);
            }
        }
        level.setBlock(ground.offset(5, 8, 4), WorkshopTrees.BANNERFIG.log.get().defaultBlockState(), 2);

        RainUnderstory.place(level, ground.offset(4, 1, 4), RandomSource.create(101));
        RainUnderstory.place(level, ground.offset(10, 1, 10), RandomSource.create(303));
        RainUnderstory.place(level, ground.offset(7, 1, 7), RandomSource.create(505));

        test.assertTrue(count(level, ground, Blocks.MOSS_BLOCK, 0, 0) > 0, "Moss ground");
        test.assertTrue(count(level, ground, Blocks.MOSS_CARPET, 1, 1) > 0, "Moss carpet");
        test.assertTrue(count(level, ground, Blocks.FERN, 1, 1) > 0, "Fern");
        test.assertTrue(count(level, ground, Blocks.LARGE_FERN, 1, 1) > 0, "Large fern");
        test.assertTrue(count(level, ground, Blocks.AZALEA, 1, 1) > 0, "Green azalea");
        test.assertTrue(count(level, ground, Blocks.FLOWERING_AZALEA, 1, 1) > 0, "Flowering azalea");

        for (int z = 0; z < 15; z++) {
            for (int x = 5; x <= 6; x++) {
                test.assertTrue(level.getBlockState(ground.offset(x, 0, z)).is(Blocks.COARSE_DIRT), "Trail paved at " + x + "," + z);
                test.assertTrue(level.getBlockState(ground.offset(x, 1, z)).isAir(), "Trail shoulder at " + x + "," + z);
            }
        }
        for (int z = 4; z <= 10; z++) {
            test.assertTrue(level.getBlockState(ground.offset(9, 0, z)).is(Blocks.ROOTED_DIRT), "Root trail paved");
            test.assertTrue(level.getBlockState(ground.offset(9, 1, z)).isAir(), "Root trail shoulder");
        }
        for (int x = 11; x <= 12; x++) {
            for (int z = 2; z <= 3; z++) {
                test.assertTrue(level.getBlockState(ground.offset(x, 1, z)).is(Blocks.WATER), "Water kept");
                test.assertTrue(level.getBlockState(ground.offset(x, 2, z)).isAir(), "No plant over water");
            }
        }
        test.assertTrue(level.getBlockState(chest).is(cache), "Cache kept");
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                test.assertTrue(level.getBlockState(chest.offset(dx, 0, dz)).isAir(), "Cache ring clear");
                test.assertTrue(level.getBlockState(chest.offset(dx, -1, dz)).is(Blocks.GRASS_BLOCK), "Cache ring ground");
            }
        }
        test.assertTrue(level.getBlockState(marker).is(Pyrion.TRAIL_POST.get()), "Marker kept");
        test.assertTrue(level.getBlockState(marker.above()).isAir(), "Marker headroom");
        assertVines(test, ground, 15);
        test.succeed();
    }

    /**
     * Measures the generated ground cover on a fresh 16x16 plot. Three calls per chunk are what
     * the placed feature asks for; the left half has a bannerfig canopy and the right half is open.
     */
    @GameTest(template = "tree_test")
    public static void coverageAndShade(GameTestHelper test) {
        var ground = floor(test, SIZE);
        var level = test.getLevel();
        var leaf = WorkshopTrees.BANNERFIG.leaves.get().defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < SIZE; z++) level.setBlock(ground.offset(x, 8, z), leaf, 2);
        }
        RainUnderstory.place(level, ground.offset(4, 1, 4), RandomSource.create(815));
        RainUnderstory.place(level, ground.offset(11, 1, 11), RandomSource.create(9173));
        RainUnderstory.place(level, ground.offset(8, 1, 8), RandomSource.create(12345));

        int shade = 0;
        int open = 0;
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                boolean covered = level.getBlockState(ground.offset(x, 0, z)).is(Blocks.MOSS_BLOCK)
                        || cover(level.getBlockState(ground.offset(x, 1, z)));
                if (!covered) continue;
                if (x < 8) shade++;
                else open++;
            }
        }
        int total = shade + open;
        System.out.println("RAIN_UNDERSTORY coverage=" + total + "/" + (SIZE * SIZE)
                + " shade=" + shade + " open=" + open);
        test.assertTrue(total >= 40 && total <= 88, "About one quarter of the floor, measured " + total);
        test.assertTrue(shade > open, "Shade must be denser than open ground");
        test.succeed();
    }

    /** Direct checks for both legal vine heads: leaf-facing vines and branch-hung cave vines. */
    @GameTest(template = "tree_test")
    public static void vinesStaySupported(GameTestHelper test) {
        var ground = floor(test, 15);
        var level = test.getLevel();
        var leaf = WorkshopTrees.BANNERFIG.leaves.get().defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);

        var leafAnchor = ground.offset(4, 8, 4);
        level.setBlock(leafAnchor, leaf, 2);
        level.setBlock(ground.offset(5, 7, 4), leaf, 2);
        test.assertTrue(RainUnderstory.hangVine(level, leafAnchor, ground.getY(), RandomSource.create(7)),
                "A leaf-anchored vine must hang");
        assertVineColumn(test, ground, 4, 4);

        var logAnchor = ground.offset(10, 8, 4);
        level.setBlock(logAnchor, WorkshopTrees.BANNERFIG.log.get().defaultBlockState(), 2);
        test.assertTrue(RainUnderstory.hangCaveVine(level, logAnchor, ground.getY(), RandomSource.create(9)),
                "A branch-anchored cave vine must hang");
        assertVineColumn(test, ground, 10, 4);

        var blockedLeaf = ground.offset(4, 8, 10);
        level.setBlock(blockedLeaf, leaf, 2);
        level.setBlock(blockedLeaf.below(), Blocks.STONE.defaultBlockState(), 2);
        test.assertTrue(!RainUnderstory.hangVine(level, blockedLeaf, ground.getY(), RandomSource.create(11)),
                "No vine through stone");
        var blockedLog = ground.offset(10, 8, 10);
        level.setBlock(blockedLog, WorkshopTrees.BANNERFIG.log.get().defaultBlockState(), 2);
        level.setBlock(blockedLog.below(), Blocks.STONE.defaultBlockState(), 2);
        test.assertTrue(!RainUnderstory.hangCaveVine(level, blockedLog, ground.getY(), RandomSource.create(13)),
                "No cave vine through stone");
        test.succeed();
    }

    private static BlockPos floor(GameTestHelper test, int size) {
        var level = test.getLevel();
        var ground = test.absolutePos(new BlockPos(1, 1, 1));
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                level.setBlock(ground.offset(x, 0, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = 1; y <= 14; y++) {
                    level.setBlock(ground.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        return ground;
    }

    private static boolean cover(BlockState state) {
        return state.is(Blocks.MOSS_CARPET) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)
                || state.is(Blocks.AZALEA) || state.is(Blocks.FLOWERING_AZALEA);
    }

    private static boolean vine(BlockState state) {
        return state.is(Blocks.VINE) || state.is(Blocks.CAVE_VINES) || state.is(Blocks.CAVE_VINES_PLANT);
    }

    private static int count(net.minecraft.server.level.ServerLevel level, BlockPos ground, Block block, int y0, int y1) {
        int count = 0;
        for (int x = 0; x < 15; x++) {
            for (int z = 0; z < 15; z++) {
                for (int y = y0; y <= y1; y++) {
                    if (level.getBlockState(ground.offset(x, y, z)).is(block)) count++;
                }
            }
        }
        return count;
    }

    private static void assertVineColumn(GameTestHelper test, BlockPos ground, int x, int z) {
        var level = test.getLevel();
        int lower = Integer.MAX_VALUE;
        int upper = Integer.MIN_VALUE;
        for (int y = 0; y <= 14; y++) {
            var pos = new BlockPos(ground.getX() + x, ground.getY() + y, ground.getZ() + z);
            var state = level.getBlockState(pos);
            if (!vine(state)) continue;
            test.assertTrue(state.canSurvive(level, pos), "Floating vine block at " + pos);
            if (state.is(Blocks.CAVE_VINES_PLANT)) test.assertTrue(!state.getValue(CaveVines.BERRIES), "Berries on a cave vine body");
            lower = Math.min(lower, pos.getY());
            upper = Math.max(upper, pos.getY());
        }
        test.assertTrue(lower != Integer.MAX_VALUE, "No vine at " + x + "," + z);
        test.assertTrue(lower >= ground.getY() + 4, "Vine entered the three-block headroom");
        test.assertTrue(upper - lower + 1 <= 4, "Vine longer than four blocks");
        for (int y = lower; y <= upper; y++) {
            var state = level.getBlockState(new BlockPos(ground.getX() + x, y, ground.getZ() + z));
            if (state.is(Blocks.CAVE_VINES) && state.getValue(CaveVines.BERRIES)) {
                test.assertTrue(y == lower, "Berries must sit on the tip");
            }
        }
        var support = level.getBlockState(new BlockPos(ground.getX() + x, upper + 1, ground.getZ() + z));
        test.assertTrue(support.is(WorkshopTrees.BANNERFIG.leaves.get()) || support.is(WorkshopTrees.BANNERFIG.log.get()),
                "Vine top has no bannerfig support");
        var top = level.getBlockState(new BlockPos(ground.getX() + x, upper, ground.getZ() + z));
        if (top.is(Blocks.VINE)) test.assertTrue(top.getValue(VineBlock.UP), "Vine head is not attached upward");
    }

    private static void assertVines(GameTestHelper test, BlockPos ground, int size) {
        var level = test.getLevel();
        int count = 0;
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                int lower = Integer.MAX_VALUE;
                int upper = Integer.MIN_VALUE;
                for (int y = 1; y <= 14; y++) {
                    var pos = new BlockPos(ground.getX() + x, ground.getY() + y, ground.getZ() + z);
                    var state = level.getBlockState(pos);
                    if (!vine(state)) continue;
                    count++;
                    test.assertTrue(state.canSurvive(level, pos), "Floating vine block at " + pos);
                    lower = Math.min(lower, pos.getY());
                    upper = Math.max(upper, pos.getY());
                }
                if (lower == Integer.MAX_VALUE) continue;
                test.assertTrue(lower >= ground.getY() + 4, "Vine entered the three-block headroom");
                test.assertTrue(upper - lower + 1 <= 4, "Vine longer than four blocks");
                var support = level.getBlockState(new BlockPos(ground.getX() + x, upper + 1, ground.getZ() + z));
                test.assertTrue(support.is(WorkshopTrees.BANNERFIG.leaves.get()) || support.is(WorkshopTrees.BANNERFIG.log.get()),
                        "Vine top has no bannerfig support");
                var top = level.getBlockState(new BlockPos(ground.getX() + x, upper, ground.getZ() + z));
                if (top.is(Blocks.VINE)) test.assertTrue(top.getValue(VineBlock.UP), "Vine head is not attached upward");
            }
        }
        test.assertTrue(count > 0, "Expected at least one hanging vine");
    }
}

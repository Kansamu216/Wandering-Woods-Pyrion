package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RootWalkGameTest {
    @GameTest(template = "root_walk_test")
    public static void ferryBeaconStaysInItsOwnChunk(GameTestHelper test) {
        var world = test.getLevel();
        var foot = test.absolutePos(new BlockPos(12, 8, 12));
        var chunk = new net.minecraft.world.level.ChunkPos(foot);
        var neighbor = new net.minecraft.world.level.ChunkPos(chunk.x + 1, chunk.z);
        for (int i = -6; i <= 2; i++) world.setBlockAndUpdate(foot.above(i), Blocks.AIR.defaultBlockState());
        test.assertTrue(!FerryTrail.placeBeacon(world, chunk, foot, true), "Floating trail marker");
        world.setBlockAndUpdate(foot.below(), Blocks.STONE.defaultBlockState());
        test.assertTrue(!FerryTrail.placeBeacon(world, neighbor, foot, true), "Neighbor wrote across chunk border");
        world.setBlockAndUpdate(foot.above(), Blocks.CHEST.defaultBlockState());
        test.assertTrue(!FerryTrail.placeBeacon(world, chunk, foot, true) && world.isEmptyBlock(foot)
                && world.getBlockState(foot.above()).is(Blocks.CHEST), "Partial post at protected block");
        world.removeBlock(foot.above(), false);
        test.assertTrue(FerryTrail.placeBeacon(world, chunk, foot, false)
                && world.getBlockState(foot).is(Blocks.MOSSY_COBBLESTONE)
                && world.isEmptyBlock(foot.above()), "Fork should have one unlit stone");
        test.assertTrue(!FerryTrail.placeBeacon(world, chunk, foot, true), "Replaced fork stone");
        world.removeBlock(foot, false);
        test.assertTrue(FerryTrail.placeBeacon(world, chunk, foot, true)
                && world.getBlockState(foot.below()).is(Blocks.STONE)
                && world.getBlockState(foot).is(WorkshopTrees.BANNERFIG.log.get())
                && world.getBlockState(foot.above()).is(Blocks.LANTERN)
                && world.isEmptyBlock(foot.above(2)), "Missing low ferry light");
        test.assertTrue(!FerryTrail.placeBeacon(world, chunk, foot, true), "Duplicate pass rewrote marker");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void archAndFork(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(15, 3, 15));
        for (var ground : BlockPos.betweenClosed(center.offset(-13, -1, -13), center.offset(13, -1, 13))) {
            world.setBlock(ground, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        var obstacle = center.offset(0, 1, 7);
        world.setBlockAndUpdate(obstacle, Blocks.GLASS.defaultBlockState());
        test.assertTrue(!RootWalk.build(world, center, RandomSource.create(31)), "Blocked path should reject the whole plot");
        test.assertTrue(world.isEmptyBlock(center.above(5)), "No partial tree");
        world.removeBlock(obstacle, false);
        test.assertTrue(RootWalk.build(world, center, RandomSource.create(31)), "The fork must fit flat ground");
        for (int z = -13; z <= 13; z++) {
            for (int x = 0; x <= 1; x++) {
                var road = center.offset(x, 0, z);
                test.assertTrue(world.isEmptyBlock(road) && world.isEmptyBlock(road.above()), "Walkable route at " + road);
                test.assertTrue(world.isEmptyBlock(road.above(2)), "Sight line at " + road);
            }
        }
        test.assertTrue(world.getBlockState(center.above(6)).is(WorkshopTrees.BANNERFIG.log.get()), "Root arch");
        for (var p : BlockPos.betweenClosed(center.offset(-2,0,10), center.offset(3,6,10))) {
            var state = world.getBlockState(p);
            test.assertTrue(!state.is(Blocks.CALCITE) && !state.is(Blocks.MOSSY_STONE_BRICKS)
                    && !state.is(Blocks.TERRACOTTA) && !state.is(Blocks.RED_TERRACOTTA), "Freestanding gate at " + p);
        }
        int banks = 0;
        for (int x : new int[]{-4, 5}) {
            var p = center.offset(x, 0, 10);
            if (world.getBlockState(p).is(Blocks.TUFF) && world.getBlockState(p.above()).is(Blocks.MOSS_BLOCK)) banks++;
        }
        test.assertTrue(banks == 1, "One grounded moss bank at the fork");
        test.assertTrue(world.getBlockState(center.offset(-2, 0, -10)).is(Pyrion.TRAIL_POST.get()), "Entrance marker");
        int seams = 0;
        for (int side : new int[]{-1, 1}) {
            for (int reach : new int[]{8, 9}) {
                int x = side * (reach + 1);
                if (!world.getBlockState(center.offset(x, 0, 1)).is(Pyrion.SPUR_POST.get())) continue;
                seams++;
                var foot = center.offset(x, 0, 0);
                var top = foot.above();
                test.assertTrue(world.getBlockState(foot).is(Pyrion.RING_ORE.get())
                        && world.getBlockState(top).is(Pyrion.RING_ORE.get()), "Thin soil stacks both ores");
                test.assertTrue(world.getBlockState(foot.below()).is(Blocks.GRASS_BLOCK), "Stack rests on the ground");
                test.assertTrue(world.isEmptyBlock(top.above()), "No cap hangs over the seam");
                var tuff = center.offset(x, 0, -1);
                test.assertTrue(world.getBlockState(tuff).is(Blocks.TUFF)
                        && world.getBlockState(tuff.below()).is(Blocks.GRASS_BLOCK)
                        && world.getBlockState(tuff.above()).is(Blocks.CALCITE), "Pale cap is grounded on the tuff");
            }
        }
        test.assertTrue(seams == 1, "Exactly one seam");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void uphillForkAndDryFeet(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(15, 5, 15));
        for (int x = -13; x <= 13; x++) {
            for (int z = -13; z <= 13; z++) {
                int height = z < -8 ? -1 : z > 6 ? 1 : 0;
                for (int y = -3; y < height; y++) world.setBlock(center.offset(x, y, z), Blocks.DIRT.defaultBlockState(), 2);
            }
        }
        var blocked = center.offset(0, 1, 11);
        world.setBlock(blocked, Blocks.WATER.defaultBlockState(), 2);
        test.assertTrue(!RootWalk.build(world, center, RandomSource.create(91)), "Water must veto placement");
        test.assertTrue(world.isEmptyBlock(center.above(4)), "No partial tree on veto");
        world.setBlock(blocked, Blocks.AIR.defaultBlockState(), 2);
        test.assertTrue(RootWalk.build(world, center, RandomSource.create(91)), "Slope must support landmark");
        int markers = 0;
        for (int side : new int[]{-1, 1}) {
            for (int reach : new int[]{8, 9}) {
                if (!world.getBlockState(center.offset(side * (reach + 1), 0, 1)).is(Pyrion.SPUR_POST.get())) continue;
                markers++;
                var seam = center.offset(side * (reach + 1), 0, 0);
                var buried = seam.below();
                for (var pos : new BlockPos[]{seam, buried}) {
                    var state = world.getBlockState(pos);
                    var pick = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE_PICKAXE);
                    test.assertTrue(state.is(Pyrion.RING_ORE.get()) && pick.isCorrectToolForDrops(state), "Mineable seam beside the spur");
                    var drops = net.minecraft.world.level.block.Block.getDrops(state, world, pos, null, null, pick);
                    test.assertTrue(drops.size() == 1 && drops.getFirst().is(Pyrion.RAW_RING.get())
                            && drops.getFirst().getCount() == 1, "One raw ring iron per ore");
                    var input = new net.minecraft.world.item.crafting.SingleRecipeInput(drops.getFirst());
                    var manager = world.getRecipeManager();
                    var furnace = manager.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING, input, world).orElseThrow();
                    var blast = manager.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.BLASTING, input, world).orElseThrow();
                    test.assertTrue(furnace.value().assemble(input, world.registryAccess()).is(Pyrion.RING_INGOT.get())
                            && blast.value().assemble(input, world.registryAccess()).is(Pyrion.RING_INGOT.get()), "Both furnaces yield ring iron");
                }
                var support = world.getBlockState(buried.below());
                test.assertTrue(support.is(Blocks.DIRT) || support.is(Blocks.STONE), "Buried seam has dry support");
                var cap = center.offset(side * (reach + 1), 0, -1);
                test.assertTrue(world.getBlockState(cap).is(Blocks.TUFF)
                        && world.getBlockState(cap.above()).is(Blocks.CALCITE), "Pale cap rests on the tuff");
                test.assertTrue(world.isEmptyBlock(seam.above()), "No cover stone over the seam");
                for (int z = -10; z <= 9; z++) {
                    int start = RootWalk.bend(z, reach), end = RootWalk.bend(z + 1, reach);
                    for (int x = Math.min(start, end); x <= Math.max(start, end); x++) {
                        int y = z < -8 ? -1 : z > 6 ? 1 : 0;
                        var feet = center.offset(x * side, y, z);
                        test.assertTrue(GroveTravel.safe(world, feet), "Unsafe spur at " + feet);
                        var floor = world.getBlockState(feet.below());
                        test.assertTrue(floor.is(Blocks.COARSE_DIRT) || floor.is(Blocks.ROOTED_DIRT), "Spur gap at " + feet);
                    }
                }
            }
        }
        test.assertTrue(markers == 1, "Exactly one bypass");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void resinAndLanding(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(15, 4, 15));
        for (var ground : BlockPos.betweenClosed(center.offset(-13, -1, -13), center.offset(13, -1, 13))) {
            world.setBlock(ground, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        test.assertTrue(RootWalk.build(world, center, RandomSource.create(815)), "Root walk must fit");
        var pos = center.offset(-1, 1, -3);
        test.assertTrue(world.getBlockState(pos).is(Pyrion.SAP_KNOT.get()), "Visible resin on left arch");
        test.assertTrue(world.getBlockState(center.offset(2, 1, -2)).is(Pyrion.SAP_KNOT.get()), "Second resin pocket");
        test.assertTrue(SapKnot.harvest(world, pos), "First harvest");
        test.assertTrue(!SapKnot.harvest(world, pos), "No double harvest");
        test.assertTrue(world.getBlockTicks().hasScheduledTick(pos, Pyrion.SAP_KNOT.get()), "Regrowth scheduled");
        Pyrion.SAP_KNOT.get().tick(world.getBlockState(pos), world, pos, world.random);
        test.assertTrue(SapKnot.harvest(world, pos), "Regrown sap");
        world.removeBlock(pos.south(), false);
        test.assertTrue(world.isEmptyBlock(pos), "No floating resin");
        var entrance = center.offset(0, 0, -13);
        test.assertTrue(entrance.equals(GroveTravel.nearbyTrail(world, entrance)), "Approach faces tree");
        world.setBlockAndUpdate(entrance.above(), Blocks.STONE.defaultBlockState());
        test.assertTrue(!entrance.equals(GroveTravel.nearbyTrail(world, entrance)), "Blocked landing excluded");
        test.succeed();
    }

    private static final long ARCH_SEED = 918273645L;

    /** The pure gate: patches, diagonals, negative chunks, seed repeat and seed drift. */
    @GameTest(template = "root_walk_test")
    public static void sparseArchSites(GameTestHelper test) {
        for (int patchX = -6; patchX <= 6; patchX++) {
            for (int patchZ = -6; patchZ <= 6; patchZ++) {
                int sites = 0;
                int firstX = 0, firstZ = 0, secondX = 0, secondZ = 0;
                for (int localX = 0; localX < 4; localX++) {
                    for (int localZ = 0; localZ < 4; localZ++) {
                        int chunkX = patchX * 4 + localX;
                        int chunkZ = patchZ * 4 + localZ;
                        if (!RootWalk.completeArch(ARCH_SEED, chunkX, chunkZ)) continue;
                        sites++;
                        test.assertTrue(localX >= 1 && localX <= 2 && localZ >= 1 && localZ <= 2,
                                "Only the middle 2x2 may keep the arch: " + chunkX + "," + chunkZ);
                        if (sites == 1) {
                            firstX = localX;
                            firstZ = localZ;
                        } else {
                            secondX = localX;
                            secondZ = localZ;
                        }
                    }
                }
                test.assertTrue(sites == 2, "One site and one backup in patch " + patchX + "," + patchZ);
                test.assertTrue(Math.abs(firstX - secondX) == 1 && Math.abs(firstZ - secondZ) == 1,
                        "Backup sits diagonally opposite in patch " + patchX + "," + patchZ);
            }
        }
        // Negative chunk coordinates obey the same rule.
        test.assertTrue(!RootWalk.completeArch(ARCH_SEED, -1, -1), "A patch corner never keeps the arch");
        test.assertTrue(RootWalk.completeArch(ARCH_SEED, -2, -3) && RootWalk.completeArch(ARCH_SEED, -3, -2)
                        && !RootWalk.completeArch(ARCH_SEED, -2, -2) && !RootWalk.completeArch(ARCH_SEED, -3, -3),
                "A negative patch keeps its diagonal pair");
        // The same seed repeats the sites; another seed moves them.
        test.assertTrue(sweep(ARCH_SEED) == sweep(ARCH_SEED), "The same seed repeats the sites");
        test.assertTrue(sweep(ARCH_SEED) != sweep(ARCH_SEED + 1), "A neighbouring seed moves the sites");
        test.assertTrue(sweep(ARCH_SEED) != sweep(ARCH_SEED ^ 0x5DEECE66DL), "An unrelated seed moves them again");
        test.succeed();
    }

    private static long sweep(long seed) {
        long sum = 0;
        for (int chunkX = -80; chunkX < 80; chunkX++) {
            for (int chunkZ = -80; chunkZ < 80; chunkZ++) {
                if (RootWalk.completeArch(seed, chunkX, chunkZ)) sum = sum * 31 + chunkX * 100_000L + chunkZ;
            }
        }
        return sum;
    }

    /** An ordinary fork: entrance, clear walk, ore and burls stay, the pale arch does not. */
    @GameTest(template = "root_walk_test")
    public static void plainForkKeepsEntrance(GameTestHelper test) {
        var world = test.getLevel();
        var center = test.absolutePos(new BlockPos(15, 3, 15));
        for (var ground : BlockPos.betweenClosed(center.offset(-13, -1, -13), center.offset(13, -1, 13))) {
            world.setBlock(ground, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        test.assertTrue(RootWalk.build(world, center, RandomSource.create(31), false),
                "A plain fork must still fit flat ground");
        // The two banded posts remain, so travel still finds the landing.
        var entrance = center.offset(0, 0, -13);
        test.assertTrue(entrance.equals(GroveTravel.nearbyTrail(world, entrance)),
                "A plain fork still exposes an entrance");
        test.assertTrue(world.getBlockState(center.above(6)).is(WorkshopTrees.BANNERFIG.log.get()),
                "The hollow fig still frames the glade");
        // Nothing blocks the walk or the eye line through the tree hole.
        for (int z = -13; z <= 13; z++) {
            for (int x = 0; x <= 1; x++) {
                var road = center.offset(x, 0, z);
                test.assertTrue(world.isEmptyBlock(road) && world.isEmptyBlock(road.above()),
                        "Walkable route at " + road);
                test.assertTrue(world.isEmptyBlock(road.above(2)), "Sight line at " + road);
            }
        }
        // No pale arch: the far end of the glade carries no arch stone at all.
        for (int x = -3; x <= 4; x++) {
            for (int z = 9; z <= 11; z++) {
                for (int y = -2; y <= 8; y++) {
                    var pos = center.offset(x, y, z);
                    var state = world.getBlockState(pos);
                    test.assertTrue(!state.is(Blocks.CALCITE) && !state.is(Blocks.MOSSY_STONE_BRICKS)
                                    && !state.is(Blocks.TERRACOTTA) && !state.is(Blocks.RED_TERRACOTTA),
                            "No arch stone at " + pos);
                }
            }
        }
        // Both banded posts, the one single-band spur, its ore and both burls are untouched.
        test.assertTrue(world.getBlockState(center.offset(-2, 0, -10)).is(Pyrion.TRAIL_POST.get()),
                "Entrance marker kept");
        test.assertTrue(world.getBlockState(center.offset(3, 0, 8)).is(Pyrion.TRAIL_POST.get()),
                "Far marker kept");
        int seams = 0;
        for (int side : new int[]{-1, 1}) {
            for (int reach : new int[]{8, 9}) {
                int x = side * (reach + 1);
                if (!world.getBlockState(center.offset(x, 0, 1)).is(Pyrion.SPUR_POST.get())) continue;
                seams++;
                var foot = center.offset(x, 0, 0);
                test.assertTrue(world.getBlockState(foot).is(Pyrion.RING_ORE.get())
                        && world.getBlockState(foot.above()).is(Pyrion.RING_ORE.get()), "Both ores kept");
                var tuff = center.offset(x, 0, -1);
                test.assertTrue(world.getBlockState(tuff).is(Blocks.TUFF)
                        && world.getBlockState(tuff.above()).is(Blocks.CALCITE), "Pale cap kept");
            }
        }
        test.assertTrue(seams == 1, "Exactly one single-band spur");
        test.assertTrue(world.getBlockState(center.offset(-1, 1, -3)).is(Pyrion.SAP_KNOT.get())
                && world.getBlockState(center.offset(2, 1, -2)).is(Pyrion.SAP_KNOT.get()), "Both burls kept");
        test.succeed();
    }
}

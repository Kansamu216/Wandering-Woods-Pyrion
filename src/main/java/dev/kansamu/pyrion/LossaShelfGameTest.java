package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class LossaShelfGameTest {
    @GameTest(template = "tree_test")
    public static void veilNeedsOpenWaterAndNaturalShelf(GameTestHelper test) {
        test.assertTrue(LossaShelf.veilPatch(729123L, 351, 1282)
                && LossaShelf.veilPatch(729123L, 352, 1282), "Split the shallow drift at a chunk edge");
        var world = test.getLevel();
        var bed = test.absolutePos(new BlockPos(6, 3, 6));
        var water = Blocks.WATER.defaultBlockState();
        world.setBlock(bed.below(), Pyrion.SHELLSTONE.get().defaultBlockState(), 2);
        world.setBlock(bed.above(), water, 2);
        world.setBlock(bed.above(2), water, 2);
        for (var protectedBlock : new net.minecraft.world.level.block.Block[]{
                Pyrion.PEARL_REEF.get(), HorizonMaterials.SHELL_BRICKS.get(), Blocks.OAK_PLANKS}) {
            world.setBlock(bed, protectedBlock.defaultBlockState(), 2);
            test.assertFalse(LossaShelf.plantVeil(world, bed), "Grew on a resource or platform");
        }
        world.setBlock(bed, Pyrion.SHELL_LIMESTONE.get().defaultBlockState(), 2);
        world.setBlock(bed.above(), Blocks.SEA_PICKLE.defaultBlockState(), 2);
        test.assertFalse(LossaShelf.plantVeil(world, bed), "Replaced a pickle");
        world.setBlock(bed.above(), water, 2);
        world.setBlock(bed.above(2), Blocks.AIR.defaultBlockState(), 2);
        test.assertFalse(LossaShelf.plantVeil(world, bed), "Planted in surface water");
        world.setBlock(bed.above(2), water, 2);
        test.assertTrue(LossaShelf.plantVeil(world, bed)
                && world.getBlockState(bed.above()).is(HorizonMaterials.TIDE_VEIL.get())
                && world.getBlockState(bed.above()).getFluidState().isSource(), "Dry or missing veil");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void shelfLeavesBayAndSwimmingLanesOpen(GameTestHelper test) {
        for (var trial : LossaTrials.SITES) {
            var center = trial.center;
            for (int dx = -trial.radius - 8; dx <= trial.radius + 8; dx += 4) {
                for (int dz = -trial.radius - 8; dz <= trial.radius + 8; dz += 4) {
                    test.assertTrue(LossaShelf.weight(center.getX() + dx, center.getZ() + dz, 200) == 0,
                            "Trial shoulder exposed to reef");
                }
            }
        }
        test.assertTrue(LossaShelf.weight(Lossa.X + 10, Lossa.Z - 91, 80) == 0
                && LossaShelf.weight((int) Horizons.trenchX(1450), 1450, 300) == 0
                && LossaShelf.weight(240, 830, 5) == 0, "Shoal, channel or boundary changed");
        int tall = 0, open = 0, crossing = 0;
        for (int x = 200; x < 296; x++) {
            for (int z = 850; z < 946; z++) {
                double weight = LossaShelf.weight(x, z, RegionMap.shore(x, z));
                var reef = LossaShelf.profile(729123L, x, 25, z, weight);
                int low = LossaShelf.profile(729123L, x, 55, z, weight).rise();
                test.assertTrue(low <= 1 && low <= reef.rise() && reef.rise() <= 9, "Lost headroom");
                if (reef.rise() >= 5) tall++;
                if (reef.rise() == 0) open++;
                if ((x & 15) == 15 && reef.rise() >= 2
                        && LossaShelf.profile(729123L, x + 1, 25, z, weight).rise() >= 2) crossing++;
            }
        }
        test.assertTrue(tall > 0 && open > 4608 && crossing > 0, "No ridges, gaps or seam crossings");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void limestoneRequiresAnIntactWaterColumn(GameTestHelper test) {
        var world = test.getLevel();
        var bed = test.absolutePos(new BlockPos(8, 3, 8));
        var rib = new LossaShelf.Profile(3, 1, -.3);
        world.setBlock(bed.below(), Blocks.STONE.defaultBlockState(), 2);
        world.setBlock(bed, Pyrion.PEARL_REEF.get().defaultBlockState(), 2);
        for (int i = 1; i <= 5; i++) world.setBlock(bed.above(i), Blocks.WATER.defaultBlockState(), 2);
        test.assertFalse(LossaShelf.build(world, bed, rib, 0, false, false), "Buried pearl reef");
        world.setBlock(bed, Pyrion.SHELLSTONE.get().defaultBlockState(), 2);
        for (var obstacle : new net.minecraft.world.level.block.Block[]{Blocks.AIR, Blocks.KELP, Blocks.CHEST}) {
            world.setBlock(bed.above(3), obstacle.defaultBlockState(), 2);
            test.assertTrue(!LossaShelf.build(world, bed, rib, 0, false, false)
                    && world.getBlockState(bed).is(Pyrion.SHELLSTONE.get())
                    && world.getBlockState(bed.above(3)).is(obstacle)
                    && Tidewillow.water(world.getBlockState(bed.above())), "Partial or destructive reef");
        }
        world.setBlock(bed.above(3), Blocks.WATER.defaultBlockState(), 2);
        world.setBlock(bed.below(), Blocks.AIR.defaultBlockState(), 2);
        test.assertFalse(LossaShelf.build(world, bed, rib, 0, false, false), "Floating rib");
        world.setBlock(bed.below(), Blocks.STONE.defaultBlockState(), 2);
        test.assertTrue(LossaShelf.build(world, bed, rib, 0, false, false)
                && world.getBlockState(bed.above(3)).is(Pyrion.SHELL_LIMESTONE.get())
                && Tidewillow.water(world.getBlockState(bed.above(4))), "Missing cap or blocked water");
        for (int i = 0; i <= 3; i++) {
            var at = bed.above(i);
            test.assertTrue(world.getBlockState(at).isCollisionShapeFullBlock(world, at), "Hollow support");
        }
        test.succeed();
    }
}

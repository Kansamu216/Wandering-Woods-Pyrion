package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BaseCoralPlantBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class KitchenGardenGameTest {
    @GameTest(template = "tree_test")
    public static void survivalHarvestReplantAndFeed(GameTestHelper test) {
        grow(test, ForestFlora.HONEY_CAP.block.get(), Pyrion.LEAF_MOULD.get());
        grow(test, HorizonMaterials.TIDE_VEIL.get(), Pyrion.SHELL_LIMESTONE.get());
        grow(test, HorizonMaterials.CLOUD_BLOOM.get(), Pyrion.WIND_TUFF.get());
        grow(test, HorizonMaterials.FROSTBERRY.get(), Blocks.SNOW_BLOCK);
        grow(test, HorizonMaterials.ASH_ROSETTE.get(), HorizonMaterials.RED_SHALE.get());
        test.succeed();
    }

    private static void grow(GameTestHelper test, Block plant, Block floor) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var wild = test.absolutePos(new BlockPos(3, 3, 3));
        var bed = automaticBed(test);
        var state = plant.defaultBlockState();
        level.setBlock(wild.below(), floor.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(wild, state, Block.UPDATE_CLIENTS);
        test.assertTrue(state.canSurvive(level, wild) && !state.isRandomlyTicking(), "Wild plant " + plant);
        test.assertTrue(player.getMainHandItem().isEmpty() && player.hasCorrectToolForDrops(state, level, wild),
                "Cannot gather by hand " + plant);
        level.removeBlock(wild, false);
        plant.playerDestroy(level, player, wild, state, null, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, takeDrop(test, wild, plant));

        level.setBlock(bed, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(bed.below(), floor.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (plant == HorizonMaterials.TIDE_VEIL.get()) {
            level.setBlock(bed, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(bed), Direction.UP, bed.below(), false);
        var result = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        var mother = state.setValue(KitchenGarden.CULTIVATED, true);
        test.assertTrue(result.consumesAction() && player.getMainHandItem().isEmpty()
                && level.getBlockState(bed) == mother && mother.isRandomlyTicking(), "Replant " + plant);
        var meal = new ItemStack(Items.BONE_MEAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, meal);
        test.assertTrue(BoneMealItem.applyBonemeal(meal, level, bed, player) && meal.isEmpty()
                && level.getBlockState(bed) == mother, "Feed " + plant);
        takeDrop(test, bed, plant);

        var lane = bed.east();
        irrigate(test, bed);
        level.setBlockAndUpdate(lane.below(), floor.defaultBlockState());
        var space = state.getFluidState().createLegacyBlock();
        level.setBlockAndUpdate(lane, space);
        tickBed(test, bed);
        test.assertTrue(level.getBlockState(lane) == state && level.getBlockState(bed) == mother,
                "Expected a non-spreading daughter " + plant);
        test.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(bed).inflate(2)).isEmpty(),
                "Growth dropped items " + plant);
        test.assertTrue(level.destroyBlock(lane, true) && level.getBlockState(lane) == space,
                "Harvest should restore the lane " + plant);
        takeDrop(test, lane, plant);
        tickBed(test, bed);
        test.assertTrue(level.getBlockState(lane) == state, "No second harvest " + plant);
        level.setBlockAndUpdate(lane.below(2), Blocks.HOPPER.defaultBlockState());
        var hopper = (HopperBlockEntity) level.getBlockEntity(lane.below(2));
        growthRoll(test, bed);
        test.assertTrue(hopper.isEmpty() && level.getBlockState(lane) == state, "Retroactive harvest " + plant);
        level.removeBlock(lane, false);
        growthRoll(test, bed);
        test.assertTrue(level.getBlockState(lane) == state && hopper.isEmpty(), "Premature harvest " + plant);
        growthRoll(test, bed);
        test.assertTrue(level.getBlockState(lane) == space && level.getBlockState(bed) == mother
                && hopper.getItem(0).is(plant.asItem()) && hopper.getItem(0).getCount() == 1
                && level.getEntitiesOfClass(ItemEntity.class, new AABB(lane).inflate(2)).isEmpty(),
                "Automatic harvest " + plant);
        hopper.clearContent();
        level.removeBlock(lane.below(2), false);
    }

    private static BlockPos automaticBed(GameTestHelper test) {
        var pos = test.absolutePos(new BlockPos(6, 3, 3));
        return switch (pos.getX() & 15) {
            case 0 -> pos.east();
            case 15 -> pos.west();
            default -> pos;
        };
    }

    @GameTest(template = "root_walk_test")
    public static void hopperWorksAcrossChunkEdges(GameTestHelper test) {
        var level = test.getLevel();
        var center = test.absolutePos(new BlockPos(15, 4, 15));
        int edge = (center.getX() + 8) & ~15;
        for (int offset : new int[]{-1, 0}) {
            // Check both layouts: the harvest lane or the composter is across the seam.
            var bed = new BlockPos(edge + offset, center.getY(), center.getZ() + 3 * offset);
            var lane = bed.east();
            var mother = ForestFlora.HONEY_CAP.block.get().defaultBlockState().setValue(KitchenGarden.CULTIVATED, true);
            level.setBlockAndUpdate(bed.below(), Pyrion.LEAF_MOULD.get().defaultBlockState());
            level.setBlockAndUpdate(lane.below(), Pyrion.LEAF_MOULD.get().defaultBlockState());
            level.setBlockAndUpdate(lane.below(2), Blocks.HOPPER.defaultBlockState());
            level.setBlockAndUpdate(lane, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(bed, mother);
            irrigate(test, bed);
            var hopper = (HopperBlockEntity) level.getBlockEntity(lane.below(2));
            growthRoll(test, bed);
            test.assertTrue(level.getBlockState(lane).is(mother.getBlock()) && hopper.isEmpty(),
                    "No child at seam " + offset);
            growthRoll(test, bed);
            test.assertTrue(level.isEmptyBlock(lane) && level.getBlockState(bed) == mother
                    && hopper.countItem(mother.getBlock().asItem()) == 1, "Cross-border harvest " + offset);
        }
        test.succeed();
    }

    private static void growthRoll(GameTestHelper test, BlockPos bed) {
        var level = test.getLevel();
        level.getBlockState(bed).randomTick(level, bed, new LegacyRandomSource(42L) {
            @Override public int nextInt(int bound) {
                test.assertTrue(bound == 8, "Garden growth odds changed");
                return 0;
            }
        });
    }

    @GameTest(template = "tree_test")
    public static void harvestWaitsForEmptyUnlockedHopper(GameTestHelper test) {
        var level = test.getLevel();
        var bed = automaticBed(test);
        var lane = bed.east();
        var intake = lane.below(2);
        var floor = Pyrion.LEAF_MOULD.get().defaultBlockState();
        var child = ForestFlora.HONEY_CAP.block.get().defaultBlockState();
        var mother = child.setValue(KitchenGarden.CULTIVATED, true);
        irrigate(test, bed);
        level.setBlockAndUpdate(bed.below(), floor);
        level.setBlockAndUpdate(lane.below(), floor);
        level.setBlockAndUpdate(bed, mother);
        level.setBlockAndUpdate(lane, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(intake, Blocks.HOPPER.defaultBlockState());
        var hopper = (HopperBlockEntity) level.getBlockEntity(intake);
        growthRoll(test, bed);
        for (int i = 0; i < hopper.getContainerSize(); i++) hopper.setItem(i, new ItemStack(Items.STONE, 64));
        growthRoll(test, bed);
        test.assertTrue(level.getBlockState(lane) == child && hopper.countItem(Items.STONE) == 320, "Full hopper");
        hopper.clearContent();
        hopper.setItem(4, new ItemStack(Items.STONE));
        growthRoll(test, bed);
        test.assertTrue(level.getBlockState(lane) == child && hopper.getItem(0).isEmpty()
                && hopper.getItem(4).is(Items.STONE), "Busy hopper");
        hopper.clearContent();
        level.setBlockAndUpdate(intake.south(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        growthRoll(test, bed);
        test.assertTrue(!level.getBlockState(intake).getValue(HopperBlock.ENABLED)
                && hopper.isEmpty() && level.getBlockState(lane) == child, "Powered hopper");
        level.removeBlock(intake.south(), false);
        test.assertTrue(hopper.isEmpty() && level.getBlockState(lane) == child, "Harvested on unlock");
        growthRoll(test, bed);
        test.assertTrue(level.isEmptyBlock(lane) && hopper.countItem(child.getBlock().asItem()) == 1
                && level.getBlockState(bed) == mother, "Failed to resume");
        hopper.clearContent();
        growthRoll(test, bed);
        test.assertTrue(level.getBlockState(lane) == child, "No new daughter");
        level.removeBlock(lane, false);
        protect(test, bed, child);
        protect(test, bed, mother);
        protect(test, bed, Blocks.BARREL.defaultBlockState());
        test.assertTrue(hopper.isEmpty(), "Replacement inherited harvest permission");
        test.succeed();
    }

    private static void irrigate(GameTestHelper test, BlockPos bed) {
        var level = test.getLevel();
        level.setBlockAndUpdate(bed.west().below(), Blocks.STONE_SLAB.defaultBlockState()
                .setValue(SlabBlock.WATERLOGGED, true));
        level.setBlockAndUpdate(bed.west(), Blocks.COMPOSTER.defaultBlockState());
    }

    private static void tickBed(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        var random = RandomSource.create(42L);
        for (int i = 0; i < 64; i++) level.getBlockState(pos).randomTick(level, pos, random);
    }

    @GameTest(template = "tree_test")
    public static void gardenRequiresTransplantIrrigationAndMatchingFloor(GameTestHelper test) {
        var level = test.getLevel();
        var bed = test.absolutePos(new BlockPos(4, 3, 4));
        var lane = bed.east();
        var floor = Pyrion.LEAF_MOULD.get().defaultBlockState();
        var wild = ForestFlora.HONEY_CAP.block.get().defaultBlockState();
        level.setBlockAndUpdate(bed.below(), floor);
        level.setBlockAndUpdate(lane.below(), floor);
        level.setBlockAndUpdate(lane, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(bed, wild);
        irrigate(test, bed);
        tickBed(test, bed);
        test.assertTrue(level.isEmptyBlock(lane), "Wild plants spread near a garden");
        level.setBlockAndUpdate(bed, wild.setValue(KitchenGarden.CULTIVATED, true));
        level.setBlockAndUpdate(bed.west(), Blocks.AIR.defaultBlockState());
        tickBed(test, bed);
        test.assertTrue(level.isEmptyBlock(lane), "Missing composter");
        irrigate(test, bed);
        level.setBlockAndUpdate(bed.west().below(), Blocks.STONE_SLAB.defaultBlockState());
        tickBed(test, bed);
        test.assertTrue(level.isEmptyBlock(lane), "Dry slab");
        irrigate(test, bed);
        level.setBlockAndUpdate(lane.below(), Blocks.DIRT.defaultBlockState());
        tickBed(test, bed);
        test.assertTrue(level.isEmptyBlock(lane), "Different soil");
        level.setBlockAndUpdate(lane.below(), floor);
        tickBed(test, bed);
        test.assertTrue(level.getBlockState(lane) == wild, "Restored bed did not grow");
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void gardenPreservesOccupiedHarvestLane(GameTestHelper test) {
        var level = test.getLevel();
        var bed = test.absolutePos(new BlockPos(4, 3, 4));
        irrigate(test, bed);
        var soil = Pyrion.LEAF_MOULD.get().defaultBlockState();
        level.setBlockAndUpdate(bed.below(), soil);
        level.setBlockAndUpdate(bed.east().below(), soil);
        level.setBlockAndUpdate(bed, ForestFlora.HONEY_CAP.block.get().defaultBlockState()
                .setValue(KitchenGarden.CULTIVATED, true));
        protect(test, bed, Blocks.SHORT_GRASS.defaultBlockState());
        protect(test, bed, Blocks.BARREL.defaultBlockState());
        protect(test, bed, Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(bed, Blocks.AIR.defaultBlockState());
        var rock = Pyrion.SHELL_LIMESTONE.get().defaultBlockState();
        level.setBlockAndUpdate(bed.below(), rock);
        level.setBlockAndUpdate(bed.east().below(), rock);
        level.setBlockAndUpdate(bed, HorizonMaterials.TIDE_VEIL.get().defaultBlockState()
                .setValue(KitchenGarden.CULTIVATED, true));
        protect(test, bed, Blocks.AIR.defaultBlockState());
        protect(test, bed, Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 1));
        protect(test, bed, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true));
        protect(test, bed, Blocks.SEAGRASS.defaultBlockState());
        test.succeed();
    }

    private static void protect(GameTestHelper test, BlockPos bed, BlockState occupied) {
        var level = test.getLevel();
        level.setBlockAndUpdate(bed.east(), occupied);
        tickBed(test, bed);
        test.assertTrue(level.getBlockState(bed.east()) == occupied, "Overwrote " + occupied);
    }

    private static ItemStack takeDrop(GameTestHelper test, BlockPos pos, Block plant) {
        var drops = test.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(.5));
        test.assertTrue(drops.size() == 1, "Expected one drop at " + pos + " for " + plant);
        var drop = drops.getFirst();
        var stack = drop.getItem().copy();
        test.assertTrue(stack.is(plant.asItem()) && stack.getCount() == 1, "Wrong harvest " + plant);
        drop.discard();
        return stack;
    }

    @GameTest(template = "tree_test")
    public static void dryCoralAndUnrelatedPlantsRejectMeal(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(4, 3, 4));
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var meal = new ItemStack(Items.BONE_MEAL);
        level.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
        for (var state : java.util.List.of(
                HorizonMaterials.TIDE_VEIL.get().defaultBlockState().setValue(BaseCoralPlantBlock.WATERLOGGED, false),
                ForestFlora.SUN_FAN.block.get().defaultBlockState(), HorizonMaterials.DEW_FERN.get().defaultBlockState())) {
            level.setBlockAndUpdate(pos, state);
            test.assertTrue(!state.isRandomlyTicking()
                    && !BoneMealItem.applyBonemeal(meal, level, pos, player) && meal.getCount() == 1,
                    "Unexpected fertilization " + state);
        }
        test.succeed();
    }
}

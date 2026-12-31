package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class ElanOrchardGameTest {
    private static BlockPos orchard(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(3, 1, 3));
        level.setBlockAndUpdate(pos.above(), WorkshopTrees.CLOUDCROWN.log.get().defaultBlockState());
        level.setBlockAndUpdate(pos, Pyrion.DRIFTFRUIT.get().defaultBlockState());
        for (int i = 0; i < 4; i++) level.removeBlock(pos.east().above(i), false);
        level.setBlockAndUpdate(pos.above(4), Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(pos.east().above(4), Blocks.HOPPER.defaultBlockState()
                .setValue(HopperBlock.FACING, Direction.WEST));
        return pos;
    }

    // The flat GameTest world supplies the blocks and tick queue. Only climate and region are supplied here.
    private static void advanceCluster(GameTestHelper test, BlockPos pos, boolean rain) {
        var level = test.getLevel();
        var fruit = Pyrion.DRIFTFRUIT.get();
        var ticks = level.getBlockTicks();
        test.assertTrue(ticks.hasScheduledTick(pos, fruit), "Missing fruit update");
        ticks.clearArea(new net.minecraft.world.level.levelgen.structure.BoundingBox(pos));
        fruit.updateCluster(level.getBlockState(pos), level, pos, level.random, rain,
                ElanOrchard.inElan(GroveTravel.WOODS, new BlockPos(-568, 140, 40)));
    }

    @GameTest(template = "root_walk_test")
    public static void orchardWeatherCycle(GameTestHelper test) {
        var level = test.getLevel();
        var pos = orchard(test);
        var barrel = (BarrelBlockEntity) level.getBlockEntity(pos.above(4));
        var fruit = Pyrion.DRIFTFRUIT.get();
        var ripe = fruit.defaultBlockState();
        var folded = ripe.setValue(Driftfruit.STAGE, Driftfruit.FOLDED);
        var stem = ripe.setValue(Driftfruit.STAGE, Driftfruit.STEM);

        advanceCluster(test, pos, true);
        advanceCluster(test, pos, true);
        test.assertTrue(level.getBlockState(pos) == folded && barrel.isEmpty(), "Rain consumed the cluster");
        advanceCluster(test, pos, false);
        test.assertTrue(level.getBlockState(pos) == stem, "First dry update did not leave a stem");
        test.assertTrue(barrel.countItem(fruit.asItem()) == 1, "First dry update did not store exactly one fruit");
        test.assertTrue(!level.getBlockTicks().hasScheduledTick(pos, fruit), "Reopening scheduled a stale stem tick");

        var random = RandomSource.create(42);
        for (int i = 0; i < 100 && level.getBlockState(pos) == stem; i++)
            fruit.randomTick(stem, level, pos, random);
        test.assertTrue(level.getBlockState(pos) == ripe || level.getBlockState(pos) == folded, "No second crop");
        advanceCluster(test, pos, true);
        int capacity = new ItemStack(fruit).getMaxStackSize();
        for (int i = 0; i < barrel.getContainerSize(); i++) barrel.setItem(i, new ItemStack(fruit, capacity));
        int full = capacity * barrel.getContainerSize();
        advanceCluster(test, pos, false);
        advanceCluster(test, pos, false);
        test.assertTrue(level.getBlockState(pos) == ripe && barrel.countItem(fruit.asItem()) == full,
                "Full barrel lost the reopened cluster");
        barrel.setItem(0, new ItemStack(fruit, capacity - 1));
        advanceCluster(test, pos, false);
        test.assertTrue(level.getBlockState(pos) == stem, "Retry did not leave a stem");
        test.assertTrue(barrel.countItem(fruit.asItem()) == full, "Retry failed to fill the last space");
        test.assertTrue(!level.getBlockTicks().hasScheduledTick(pos, fruit), "Retry left a stale stem tick");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void orchardHarvestAndRegrowth(GameTestHelper test) {
        var level = test.getLevel();
        var pos = orchard(test);
        var barrel = (BarrelBlockEntity) level.getBlockEntity(pos.above(4));
        var fruit = Pyrion.DRIFTFRUIT.get();
        var loose = new ItemEntity(level, pos.getX() + 1.5, pos.getY(), pos.getZ() + .5, new ItemStack(fruit, 3));
        level.addFreshEntity(loose);
        test.assertTrue(ElanOrchard.collect(level, pos) && !ElanOrchard.collect(level, pos)
                && level.getBlockState(pos).getValue(Driftfruit.STAGE) == Driftfruit.STEM
                && barrel.countItem(fruit.asItem()) == 1, "One cluster must leave one stem and one fruit");
        test.assertTrue(loose.isAlive() && loose.getItem().getCount() == 3, "Loose fruit was collected");
        loose.discard();

        var random = RandomSource.create(42);
        for (int i = 0; i < 100 && level.getBlockState(pos).getValue(Driftfruit.STAGE) == Driftfruit.STEM; i++)
            fruit.randomTick(level.getBlockState(pos), level, pos, random);
        test.assertTrue(level.getBlockState(pos).getValue(Driftfruit.STAGE) != Driftfruit.STEM, "No regrowth");
        if (level.isRaining()) level.setBlockAndUpdate(pos, fruit.defaultBlockState());
        test.assertTrue(ElanOrchard.collect(level, pos) && barrel.countItem(fruit.asItem()) == 2,
                "Second crop failed to stack");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void orchardBackpressure(GameTestHelper test) {
        var level = test.getLevel();
        var pos = orchard(test);
        var barrel = (BarrelBlockEntity) level.getBlockEntity(pos.above(4));
        var hopper = (HopperBlockEntity) level.getBlockEntity(pos.east().above(4));
        var ripe = level.getBlockState(pos);
        for (int i = 0; i < barrel.getContainerSize(); i++) barrel.setItem(i, new ItemStack(Items.STONE, 64));
        test.assertTrue(!ElanOrchard.collect(level, pos) && level.getBlockState(pos) == ripe
                && hopper.isEmpty() && barrel.countItem(Items.STONE) == 64 * barrel.getContainerSize(),
                "Full barrel consumed fruit or changed inventory");
        barrel.setItem(0, ItemStack.EMPTY);
        var lane = pos.east().above(2);
        level.setBlockAndUpdate(lane, Blocks.GLASS.defaultBlockState());
        test.assertTrue(!ElanOrchard.collect(level, pos), "Fruit passed through glass");
        level.removeBlock(lane, false);
        var intake = pos.east().above(4);
        var ready = level.getBlockState(intake);
        level.setBlockAndUpdate(intake, ready.setValue(HopperBlock.FACING, Direction.DOWN));
        test.assertTrue(!ElanOrchard.collect(level, pos), "Disconnected hopper harvested");
        level.setBlockAndUpdate(intake, ready);
        level.setBlockAndUpdate(intake.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        test.assertTrue(!ElanOrchard.collect(level, pos) && level.getBlockState(pos) == ripe, "Powered hopper harvested");
        level.removeBlock(intake.above(), false);
        test.assertTrue(ElanOrchard.collect(level, pos) && barrel.countItem(ripe.getBlock().asItem()) == 1,
                "Cleared intake failed to resume");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void orchardRegionAndHost(GameTestHelper test) {
        var island = new BlockPos(-568, 140, 40);
        test.assertTrue(ElanOrchard.inElan(GroveTravel.WOODS, island)
                && !ElanOrchard.inElan(Level.OVERWORLD, island)
                && !ElanOrchard.inElan(GroveTravel.WOODS, BlockPos.ZERO), "Wrong orchard region");
        var level = test.getLevel();
        var pos = orchard(test);
        var ripe = level.getBlockState(pos);
        level.setBlockAndUpdate(pos, ripe.setValue(Driftfruit.STAGE, Driftfruit.FOLDED));
        test.assertTrue(!ElanOrchard.collect(level, pos), "Folded fruit harvested");
        level.setBlockAndUpdate(pos, ripe);
        level.setBlockAndUpdate(pos.above(), Blocks.OAK_LOG.defaultBlockState());
        test.assertTrue(!ElanOrchard.collect(level, pos) && level.getBlockState(pos) == ripe,
                "Decorative cluster harvested");
        test.succeed();
    }
}

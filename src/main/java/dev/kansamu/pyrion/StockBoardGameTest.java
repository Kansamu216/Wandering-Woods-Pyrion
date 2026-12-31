package dev.kansamu.pyrion;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class StockBoardGameTest {
    private static StockBoard.Stock garden(long plates, long resin, long pearls, long fuel) {
        return new StockBoard.Stock(Map.of(Pyrion.STEEL_PLATE.get(), plates,
                Pyrion.RING_RESIN.get(), resin, Pyrion.TIDE_PEARL.get(), pearls), fuel);
    }

    private static BlockPos place(GameTestHelper test) {
        BlockPos pos = test.absolutePos(new BlockPos(6, 3, 6));
        test.getLevel().setBlockAndUpdate(pos, Pyrion.STOCK_BOARD.get().defaultBlockState());
        test.assertTrue(test.getLevel().getBlockEntity(pos) == null, "Board must not own storage");
        return pos;
    }

    private static Tank tank(GameTestHelper test, BlockPos pos, int amount) {
        var level = test.getLevel();
        level.setBlockAndUpdate(pos, Pyrion.TANK.get().defaultBlockState());
        Tank tank = (Tank) level.getBlockEntity(pos);
        test.assertTrue(tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), amount), FluidAction.EXECUTE) == amount,
                "Could not fill test tank");
        return tank;
    }

    private static void check(GameTestHelper test, BlockPos pos, int target, int power) {
        var level = test.getLevel();
        var state = level.getBlockState(pos);
        test.assertTrue(state.getValue(StockBoard.TARGET).count == target, "Expected target " + target);
        for (Direction side : Direction.values()) {
            test.assertTrue(state.getSignal(level, pos, side) == power, "Expected signal " + power + " on " + side);
        }
    }

    @GameTest(template = "root_walk_test")
    public static void boardReadsDoubleChestAndCyclesTargets(GameTestHelper test) {
        var level = test.getLevel();
        var pos = place(test);
        var chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        level.setBlockAndUpdate(pos.north(), chest);
        level.setBlockAndUpdate(pos.north().east(), chest.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        Container left = (Container) level.getBlockEntity(pos.north());
        Container right = (Container) level.getBlockEntity(pos.north().east());
        left.setItem(0, new ItemStack(Pyrion.STEEL_PLATE.get(), 3));
        right.setItem(0, new ItemStack(Pyrion.STEEL_PLATE.get(), 5));
        right.setItem(1, new ItemStack(Pyrion.RING_RESIN.get(), 4));
        right.setItem(2, new ItemStack(Pyrion.TIDE_PEARL.get(), 4));
        var tank = tank(test, pos.below(), 1000);
        var stock = StockBoard.inspect(level, pos, level.getBlockState(pos)).available();
        test.assertTrue(stock.equals(garden(8, 4, 4, 1000)), "Count each slot exactly once");
        test.assertTrue(StockBoard.Batch.GARDEN.required(level, StockBoard.Target.SIXTEEN).missing(stock).equals(garden(24, 12, 12, 3000)),
                "Wrong sixteen-plant bill");
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        Runnable read = () -> level.getBlockState(pos).useWithoutItem(level, player, hit);
        read.run();
        check(test, pos, 1, 0);
        player.setShiftKeyDown(true);
        read.run();
        check(test, pos, 4, 0);
        read.run();
        check(test, pos, 16, 15);
        read.run();
        check(test, pos, 1, 0);
        test.assertTrue(stock.equals(StockBoard.inspect(level, pos, level.getBlockState(pos)).available()) && tank.stored().getAmount() == 1000,
                "Reads consumed supplies");
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 80)
    public static void boardRespectsReserveAndRefreshesWithoutClicks(GameTestHelper test) {
        var level = test.getLevel();
        var pos = place(test);
        level.setBlockAndUpdate(pos.above(), Blocks.BARREL.defaultBlockState());
        Container barrel = (Container) level.getBlockEntity(pos.above());
        barrel.setItem(0, new ItemStack(Pyrion.STEEL_PLATE.get(), 2));
        barrel.setItem(1, new ItemStack(Pyrion.RING_RESIN.get()));
        barrel.setItem(2, new ItemStack(Pyrion.TIDE_PEARL.get()));
        var tank = tank(test, pos.west(), FieldFlask.CAPACITY + 249);
        tank.toggleReserve();
        level.setBlockAndUpdate(pos.east(), Pyrion.PIPE.get().defaultBlockState());
        var distant = tank(test, pos.east(2), 4000);
        test.assertTrue(StockBoard.inspect(level, pos, level.getBlockState(pos)).missing()
                .equals(garden(0, 0, 0, 1)), "Counted reserve or remote pipe source");
        test.runAfterDelay(5, () -> {
            check(test, pos, 1, 15);
            tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), 1), FluidAction.EXECUTE);
        });
        test.runAfterDelay(30, () -> {
            check(test, pos, 1, 0);
            barrel.removeItem(0, 1);
        });
        test.runAfterDelay(55, () -> {
            check(test, pos, 1, 15);
            test.assertTrue(tank.stored().getAmount() == FieldFlask.CAPACITY + 250
                    && distant.stored().getAmount() == 4000, "Monitoring drained a tank");
            test.succeed();
        });
    }

    private static void select(GameTestHelper test, BlockPos pos, Player player, StockBoard.Batch expected) {
        var level = test.getLevel();
        var sample = new ItemStack(expected.product());
        player.setItemInHand(InteractionHand.MAIN_HAND, sample);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        level.getBlockState(pos).useItemOn(sample, level, player, InteractionHand.MAIN_HAND, hit);
        test.assertTrue(level.getBlockState(pos).getValue(StockBoard.BATCH) == expected, "Expected " + expected);
        test.assertTrue(player.getMainHandItem().is(expected.product()) && sample.getCount() == 1, "Consumed sample");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    @GameTest(template = "root_walk_test")
    public static void boardSwitchesBillsAtFullStorage(GameTestHelper test) {
        var level = test.getLevel();
        var pos = place(test);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        level.setBlockAndUpdate(pos.above(), Blocks.BARREL.defaultBlockState());
        Container barrel = (Container) level.getBlockEntity(pos.above());
        for (int i = 0; i < barrel.getContainerSize(); i++) {
            barrel.setItem(i, new ItemStack(Pyrion.FOCUS.get(), 64));
        }
        barrel.setItem(0, new ItemStack(Pyrion.CRYSTAL.get(), 64));
        barrel.setItem(1, new ItemStack(WorkshopMaterials.SAND.get(), 64));
        var tank = tank(test, pos.west(), 1000);
        select(test, pos, player, StockBoard.Batch.FOCUS);
        check(test, pos, 1, 0);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        player.setShiftKeyDown(true);
        level.getBlockState(pos).useWithoutItem(level, player, hit);
        player.setShiftKeyDown(false);
        check(test, pos, 4, 0);
        select(test, pos, player, StockBoard.Batch.TIDAL);
        check(test, pos, 4, 15);
        var gaps = StockBoard.inspect(level, pos, level.getBlockState(pos)).missing();
        test.assertTrue(gaps.equals(new StockBoard.Stock(Map.of(Pyrion.TIDE_PEARL.get(), 2L,
                Pyrion.WIND_FLOSS.get(), 2L, Pyrion.FROST_RESIN.get(), 2L, HorizonMaterials.SULFUR.get(), 2L), 0)),
                "Four tidal focuses require two full runs");
        select(test, pos, player, StockBoard.Batch.FOCUS);
        check(test, pos, 4, 0);
        select(test, pos, player, StockBoard.Batch.GARDEN);
        check(test, pos, 4, 15);
        for (int i = 0; i < barrel.getContainerSize(); i++) {
            test.assertTrue(barrel.getItem(i).getCount() == 64, "Changed full slot " + i);
        }
        test.assertTrue(tank.stored().getAmount() == 1000, "Selection drained fuel");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void boardKeepsSharedInputsSeparateAcrossRecipes(GameTestHelper test) {
        var level = test.getLevel();
        var pos = place(test);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false);
        player.setShiftKeyDown(true);
        level.getBlockState(pos).useWithoutItem(level, player, hit);
        player.setShiftKeyDown(false);
        var tank = tank(test, pos.west(), 750);
        level.setBlockAndUpdate(pos.above(), Blocks.BARREL.defaultBlockState());
        Container barrel = (Container) level.getBlockEntity(pos.above());
        barrel.setItem(0, new ItemStack(Pyrion.WIND_FLOSS.get()));
        barrel.setItem(1, new ItemStack(Pyrion.FROST_RESIN.get()));
        barrel.setItem(2, new ItemStack(HorizonMaterials.SULFUR.get()));
        barrel.setItem(3, new ItemStack(Pyrion.TIDE_PEARL.get()));
        barrel.setItem(4, new ItemStack(Pyrion.RAW_RING.get()));
        barrel.setItem(5, new ItemStack(Pyrion.FRUIT_HUSK.get()));
        barrel.setItem(6, new ItemStack(WorkshopMaterials.SAND.get(), 2));
        barrel.setItem(7, new ItemStack(Pyrion.RING_INGOT.get(), 2));
        barrel.setItem(8, new ItemStack(Pyrion.PRECISION_TRANSMISSION.get()));
        barrel.setItem(9, new ItemStack(RegionalCraft.STEEL.get()));
        barrel.setItem(10, new ItemStack(Pyrion.REED_SPRING.get(), 64));

        select(test, pos, player, StockBoard.Batch.FOCUS);
        check(test, pos, 4, 15);
        select(test, pos, player, StockBoard.Batch.TIDAL);
        check(test, pos, 4, 15);
        var tidal = StockBoard.inspect(level, pos, level.getBlockState(pos));
        test.assertTrue(tidal.missing().equals(new StockBoard.Stock(Map.of(Pyrion.TIDE_PEARL.get(), 1L,
                Pyrion.WIND_FLOSS.get(), 1L, Pyrion.FROST_RESIN.get(), 1L, HorizonMaterials.SULFUR.get(), 1L), 250)),
                "Tidal inputs must cover two runs independently of the spring recipes");

        select(test, pos, player, StockBoard.Batch.SPRING);
        check(test, pos, 4, 15);
        var regular = StockBoard.inspect(level, pos, level.getBlockState(pos));
        test.assertTrue(regular.missing().equals(new StockBoard.Stock(Map.of(Pyrion.FRUIT_HUSK.get().asItem(), 1L,
                WorkshopMaterials.SAND.get(), 0L, Pyrion.RING_INGOT.get(), 0L), 0)),
                "Finished springs or alternate inputs offset a missing husk");
        select(test, pos, player, StockBoard.Batch.HORIZON);
        check(test, pos, 4, 0);
        test.assertTrue(StockBoard.inspect(level, pos, level.getBlockState(pos)).available().equals(
                new StockBoard.Stock(Map.of(Pyrion.RAW_RING.get(), 1L, Pyrion.WIND_FLOSS.get(), 1L,
                        Pyrion.FROST_RESIN.get(), 1L, HorizonMaterials.SULFUR.get(), 1L), 750)),
                "Horizon bill included unrelated stock");
        select(test, pos, player, StockBoard.Batch.WOODLAND);
        check(test, pos, 4, 0);
        barrel.removeItem(6, 1);
        level.getBlockState(pos).useWithoutItem(level, player, hit);
        check(test, pos, 4, 15);
        var woodland = StockBoard.inspect(level, pos, level.getBlockState(pos));
        test.assertTrue(woodland.missing().equals(new StockBoard.Stock(Map.of(Pyrion.PRECISION_TRANSMISSION.get(), 0L,
                WorkshopMaterials.SAND.get(), 1L, Pyrion.RING_INGOT.get(), 0L, RegionalCraft.STEEL.get(), 0L), 0)),
                "A partial woodland run was counted as sufficient");
        select(test, pos, player, StockBoard.Batch.SPRING);
        check(test, pos, 4, 15);
        select(test, pos, player, StockBoard.Batch.HORIZON);
        check(test, pos, 4, 0);
        select(test, pos, player, StockBoard.Batch.FOCUS);
        check(test, pos, 4, 15);
        select(test, pos, player, StockBoard.Batch.TIDAL);
        test.assertTrue(tidal.equals(StockBoard.inspect(level, pos, level.getBlockState(pos)))
                && tank.stored().getAmount() == 750 && barrel.getItem(10).getCount() == 64,
                "Switching recipes changed shared inventory or fuel");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void boardTracksRollingAndCoreAssembly(GameTestHelper test) {
        var level = test.getLevel();
        var pos = place(test);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        level.setBlockAndUpdate(pos.above(), Blocks.BARREL.defaultBlockState());
        Container barrel = (Container) level.getBlockEntity(pos.above());
        barrel.setItem(0, new ItemStack(SteelGear.INGOT.get()));
        barrel.setItem(1, new ItemStack(Pyrion.STEEL_PLATE.get(), 4));
        select(test, pos, player, StockBoard.Batch.PLATE);
        check(test, pos, 1, 15);
        barrel.setItem(0, new ItemStack(SteelGear.INGOT.get(), 2));
        select(test, pos, player, StockBoard.Batch.PLATE);
        check(test, pos, 1, 0);

        barrel.setItem(2, new ItemStack(Pyrion.FOCUS.get(), 2));
        barrel.setItem(3, new ItemStack(Pyrion.RING_INGOT.get(), 2));
        barrel.setItem(4, new ItemStack(Pyrion.RING_RESIN.get()));
        var tank = tank(test, pos.west(), 999);
        select(test, pos, player, StockBoard.Batch.CORE);
        check(test, pos, 1, 15);
        test.assertTrue(StockBoard.inspect(level, pos, level.getBlockState(pos)).missing().fuel() == 1,
                "Core assembly must include the last mB");
        tank.port().fill(new FluidStack(Pyrion.SOURCE.get(), 1), FluidAction.EXECUTE);
        select(test, pos, player, StockBoard.Batch.CORE);
        check(test, pos, 1, 0);
        select(test, pos, player, StockBoard.Batch.FOCUS);
        select(test, pos, player, StockBoard.Batch.TIDAL);
        check(test, pos, 1, 15);
        select(test, pos, player, StockBoard.Batch.CORE);
        check(test, pos, 1, 0);
        test.assertTrue(tank.stored().getAmount() == 1000 && barrel.getItem(0).getCount() == 2,
                "Board consumed rolling or assembly supplies");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void boardRoundsRegionalVialsToWholeRuns(GameTestHelper test) {
        var level = test.getLevel();
        var pos = place(test);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(StockBoard.TARGET, StockBoard.Target.SIXTEEN));
        var batches = Map.of(Infusion.ECHO, StockBoard.Batch.ECHO_VIAL, Infusion.TIDE, StockBoard.Batch.TIDE_VIAL,
                Infusion.DRIFT, StockBoard.Batch.DRIFT_VIAL, Infusion.RIME, StockBoard.Batch.RIME_VIAL,
                Infusion.CINDER, StockBoard.Batch.CINDER_VIAL);
        for (var entry : batches.entrySet()) {
            var region = entry.getKey();
            test.assertTrue(entry.getValue().product() == region.vial.get(), "Wrong sample for " + region);
            select(test, pos, player, entry.getValue());
            check(test, pos, 16, 15);
            long runs = region == Infusion.ECHO || region == Infusion.TIDE ? 4 : 3;
            long bottles = region == Infusion.ECHO ? 12 : region == Infusion.TIDE ? 16 : 15;
            var missing = StockBoard.inspect(level, pos, level.getBlockState(pos)).missing();
            test.assertTrue(missing.equals(new StockBoard.Stock(Map.of(region.plate.get(), runs,
                    region.essence().vial.get(), runs, Pyrion.GLOW_AMBER.get().asItem(), runs, Pyrion.VIAL.get(), bottles),
                    runs * 250)), "Wrong whole-run bill for " + region);
        }
        test.succeed();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 80)
    public static void boardRestoresBatchFromChunkPaletteAndResumesChecks(GameTestHelper test) {
        var level = test.getLevel();
        var pos = place(test);
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var tank = tank(test, pos.west(), 250);
        level.setBlockAndUpdate(pos.above(), Blocks.BARREL.defaultBlockState());
        Container barrel = (Container) level.getBlockEntity(pos.above());
        barrel.setItem(0, new ItemStack(Pyrion.FRUIT_HUSK.get()));
        barrel.setItem(1, new ItemStack(WorkshopMaterials.SAND.get()));
        barrel.setItem(2, new ItemStack(Pyrion.RING_INGOT.get()));
        select(test, pos, player, StockBoard.Batch.SPRING);
        check(test, pos, 1, 0);
        select(test, pos, player, StockBoard.Batch.HORIZON);
        check(test, pos, 1, 15);
        test.assertTrue(StockBoard.Batch.HORIZON.required(level, StockBoard.Target.ONE).fuel() == 500,
                "One spring still needs a whole four-output run");
        select(test, pos, player, StockBoard.Batch.WOODLAND);
        var bill = StockBoard.Batch.WOODLAND.required(level, StockBoard.Target.SIXTEEN);
        test.assertTrue(bill.fuel() == 1500 && bill.items().get(WorkshopMaterials.SAND.get()) == 4L
                && bill.items().get(Pyrion.RING_INGOT.get()) == 4L, "Lost multi-count inputs");
        select(test, pos, player, StockBoard.Batch.SPRING);
        var state = level.getBlockState(pos);
        var tag = (CompoundTag) BlockState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        var restored = BlockState.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        test.assertTrue(restored == state, "Chunk palette lost selected recipe or signal");
        tag.getCompound("Properties").remove("batch");
        var legacy = BlockState.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        test.assertTrue(legacy == state.setValue(StockBoard.BATCH, StockBoard.Batch.GARDEN), "Legacy board changed");
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        barrel.removeItem(1, 1);
        level.setBlockAndUpdate(pos, restored);
        test.runAfterDelay(25, () -> {
            check(test, pos, 1, 15);
            barrel.setItem(1, new ItemStack(WorkshopMaterials.SAND.get()));
        });
        test.runAfterDelay(50, () -> {
            check(test, pos, 1, 0);
            test.assertTrue(tank.stored().getAmount() == 250 && barrel.getItem(1).getCount() == 1,
                    "Restored monitor consumed stock");
            test.succeed();
        });
    }
}

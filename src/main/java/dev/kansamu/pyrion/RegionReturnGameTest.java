package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class RegionReturnGameTest {
    // Roll the ordinary block loot, then pass that exact stack to the workshop.
    private static ItemStack sample(GameTestHelper test, BlockPos pos, Block source, Item expected) {
        var level = test.getLevel();
        level.setBlockAndUpdate(pos, source.defaultBlockState());
        var state = level.getBlockState(pos);
        var tool = new ItemStack(Items.IRON_PICKAXE);
        test.assertTrue(state.is(source) && state.canSurvive(level, pos)
                && (!state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state)),
                "Cannot sample " + source + " with an ordinary iron pick");
        var drops = Block.getDrops(state, level, pos, null, null, tool);
        level.removeBlock(pos, false);
        test.assertTrue(drops.size() == 1 && drops.getFirst().is(expected) && drops.getFirst().getCount() == 1,
                "Unexpected field drop for " + source + " " + drops);
        return drops.getFirst();
    }

    private static void feed(GameTestHelper test, ForgingTable table, int slot, ItemStack drop) {
        test.assertTrue(table.automation.insertItem(slot, drop, false).isEmpty(), "Forge rejected " + drop);
    }

    private static void run(ForgingTable table, int ticks) {
        for (int i = 0; i < ticks; i++) {
            ForgingTable.tick(table.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
    }

    @GameTest(template = "kiln_test")
    public static void fiveRegionDropsNeedFreshFlossForSecondBatch(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var samplePos = pos.above();
        level.setBlockAndUpdate(pos, Pyrion.GOLDEN_SOD.get().defaultBlockState());
        var iron = sample(test, samplePos, Pyrion.RING_ORE.get(), Pyrion.RAW_RING.get());
        var pearl = sample(test, samplePos, Pyrion.PEARL_REEF.get(), Pyrion.TIDE_PEARL.get());
        var floss = sample(test, samplePos, Pyrion.WIND_FLAX.get(), Pyrion.WIND_FLOSS.get());
        var resin = sample(test, samplePos, Pyrion.RESIN_ICE.get(), Pyrion.FROST_RESIN.get());
        var sulfur = sample(test, samplePos, HorizonMaterials.SULFUR_CRUST.get(), HorizonMaterials.SULFUR.get());
        var moreResin = sample(test, samplePos, Pyrion.RESIN_ICE.get(), Pyrion.FROST_RESIN.get());
        var moreSulfur = sample(test, samplePos, HorizonMaterials.SULFUR_CRUST.get(), HorizonMaterials.SULFUR.get());
        var moreFloss = sample(test, samplePos, Pyrion.WIND_FLAX.get(), Pyrion.WIND_FLOSS.get());

        var frame = Pyrion.FORGING_TABLE.get();
        level.setBlockAndUpdate(pos, frame.defaultBlockState());
        frame.setPlacedBy(level, pos, frame.defaultBlockState(), null, ItemStack.EMPTY);
        DriveGameTest.crank(level, pos.west(2));
        var table = (ForgingTable) level.getBlockEntity(pos);
        test.assertTrue(table.inlet.fill(new FluidStack(Pyrion.SOURCE.get(), 1000), FluidAction.EXECUTE) == 1000,
                "Missing fuel for two batches");
        feed(test, table, 0, iron);
        feed(test, table, 1, floss);
        feed(test, table, 2, resin);
        feed(test, table, 3, sulfur);
        run(table, 150);
        var springs = table.automation.extractItem(ForgingTable.OUTPUT, 64, false);
        test.assertTrue(ItemStack.matches(springs, new ItemStack(Pyrion.REED_SPRING.get(), 4))
                && table.inventory.isEmpty() && table.data.get(0) == 500, "Wrong spring yield or fuel balance");

        feed(test, table, 0, pearl);
        feed(test, table, 2, moreResin);
        feed(test, table, 3, moreSulfur);
        run(table, 140);
        test.assertTrue(table.data.get(0) == 500 && table.data.get(1) == 0
                && table.inventory.getItem(0).is(Pyrion.TIDE_PEARL.get())
                && table.inventory.getItem(1).isEmpty() && table.inventory.getItem(2).is(Pyrion.FROST_RESIN.get())
                && table.inventory.getItem(3).is(HorizonMaterials.SULFUR.get())
                && table.inventory.getItem(ForgingTable.OUTPUT).isEmpty(), "Missing floss must leave the batch intact");
        feed(test, table, 1, moreFloss);
        run(table, 140);
        var focus = table.automation.extractItem(ForgingTable.OUTPUT, 64, false);
        test.assertTrue(ItemStack.matches(focus, new ItemStack(Pyrion.FOCUS.get(), 2))
                && table.inventory.isEmpty() && table.data.get(0) == 0, "Wrong focus yield or leftover supplies");
        test.succeed();
    }
}

package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class GardenFreightGameTest {
    @GameTest(template = "kiln_test", timeoutTicks = 160)
    public static void framedGardenFreight(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var out = pos.above(2);
        var lock = pos.below().east();
        level.setBlockAndUpdate(pos.below(), Blocks.HOPPER.defaultBlockState());
        level.setBlockAndUpdate(out, Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(pos.above(), Blocks.WATER.defaultBlockState());
        var branch = Pyrion.BREATH_GARDEN.get();
        level.setBlockAndUpdate(pos, branch.defaultBlockState().setValue(GardenLift.LIFT, true));
        var hopper = (HopperBlockEntity) level.getBlockEntity(pos.below());
        var barrel = (BarrelBlockEntity) level.getBlockEntity(out);
        var fish = new ItemStack(Items.COD, 24);
        fish.set(DataComponents.CUSTOM_NAME, Component.literal("Catch"));
        hopper.setItem(0, new ItemStack(Items.COD, 12));
        hopper.setItem(1, fish.copy());
        hopper.setItem(2, new ItemStack(Items.KELP, 24));
        var east = new ItemFrame(level, out.east(), Direction.EAST);
        var south = new GlowItemFrame(level, out.south(), Direction.SOUTH);
        east.setItem(fish.copy());
        south.setItem(new ItemStack(Items.KELP));
        test.assertTrue(level.addFreshEntity(east) && level.addFreshEntity(south), "Missing outlet frames");
        level.setBlockAndUpdate(lock, Blocks.REDSTONE_BLOCK.defaultBlockState());
        int period = GardenLift.PERIOD;
        level.scheduleTick(pos, branch, period);
        test.runAfterDelay(period + 2, () -> {
            test.assertTrue(barrel.isEmpty(), "Locked intake moved cargo");
            level.removeBlock(lock, false);
            barrel.setItem(0, fish.copyWithCount(63));
        });
        test.runAfterDelay(2 * period + 2, () -> {
            test.assertTrue(hopper.getItem(0).getCount() == 12 && hopper.getItem(1).getCount() == 16
                    && barrel.getItem(0).getCount() == 64 && barrel.getItem(1).getCount() == 7
                    && ItemStack.isSameItemSameComponents(barrel.getItem(1), fish), "Component or split mismatch");
        });
        test.runAfterDelay(3 * period + 2, () -> {
            test.assertTrue(barrel.countItem(Items.KELP) == 8 && barrel.countItem(Items.COD) == 71,
                    "Second sample starved or exceeded pulse limit");
            for (int i = 0; i < barrel.getContainerSize(); i++) barrel.setItem(i, new ItemStack(Items.STONE, 64));
        });
        test.runAfterDelay(4 * period + 2, () -> {
            test.assertTrue(hopper.countItem(Items.COD) == 28 && hopper.countItem(Items.KELP) == 16,
                    "Full outlet consumed cargo");
            barrel.setItem(0, new ItemStack(Items.KELP, 61));
        });
        test.runAfterDelay(5 * period + 2, () -> {
            test.assertTrue(barrel.countItem(Items.KELP) == 64 && hopper.countItem(Items.KELP) == 13,
                    "Blocked sample prevented partial delivery");
            east.setItem(ItemStack.EMPTY);
            south.setItem(ItemStack.EMPTY);
            barrel.clearContent();
        });
        test.runAfterDelay(6 * period + 2, () -> {
            test.assertTrue(hopper.getItem(0).getCount() == 4 && barrel.countItem(Items.COD) == 8
                    && !barrel.getItem(0).has(DataComponents.CUSTOM_NAME), "Empty frames changed legacy order");
            test.succeed();
        });
    }
}

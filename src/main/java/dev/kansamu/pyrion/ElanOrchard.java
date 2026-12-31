package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class ElanOrchard {
    private ElanOrchard() {}

    static boolean inElan(ResourceKey<Level> dimension, BlockPos pos) {
        return dimension == GroveTravel.WOODS && RegionMap.at(pos.getX(), pos.getZ()) == RegionMap.Region.ELAN;
    }

    // The barrel is directly over the host. Only its side intake needs a clear flight path.
    static boolean collect(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        var fruit = level.getBlockState(pos);
        if (!fruit.is(Pyrion.DRIFTFRUIT.get()) || fruit.getValue(Driftfruit.STAGE) != Driftfruit.OPEN
                || !Driftfruit.host(level.getBlockState(pos.above()))) return false;

        for (int height = 4; height <= 16; height++) {
            var target = pos.above(height);
            if (!level.getBlockState(target).is(Blocks.BARREL)
                    || !(level.getBlockEntity(target) instanceof BarrelBlockEntity barrel)) continue;
            if (barrel.getLootTable() != null) return false;
            for (var side : Direction.Plane.HORIZONTAL) {
                var lane = pos.relative(side);
                if (!openIntake(level, lane, height, side.getOpposite())) continue;
                return store(level, pos, fruit, barrel, lane, height);
            }
            return false;
        }
        return false;
    }

    private static boolean store(ServerLevel level, BlockPos pos, BlockState fruit, BarrelBlockEntity barrel,
                                 BlockPos lane, int height) {
        var harvest = new ItemStack(Pyrion.DRIFTFRUIT.get());
        for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
            var stack = barrel.getItem(slot);
            if (!stack.isEmpty() && (!ItemStack.isSameItemSameComponents(stack, harvest)
                    || stack.getCount() >= stack.getMaxStackSize())) continue;

            // Commit once on the server. The travelling fruit is visual only.
            if (level.getBlockState(pos) != fruit || !level.setBlock(pos,
                    fruit.setValue(Driftfruit.STAGE, Driftfruit.STEM), Block.UPDATE_CLIENTS)) return false;
            barrel.setItem(slot, harvest.copyWithCount(stack.getCount() + 1));
            barrel.setChanged();
            level.sendParticles(Pyrion.RISING_FRUIT.get(), lane.getX() + .5, lane.getY() + .38,
                    lane.getZ() + .5, 0, 0, height - .9, 0, 1);
            return true;
        }
        return false;
    }

    private static boolean openIntake(ServerLevel level, BlockPos lane, int height, Direction outlet) {
        if (!level.isLoaded(lane)) return false;
        var top = lane.above(height);
        var state = level.getBlockState(top);
        if (!state.is(Blocks.HOPPER) || !state.getValue(HopperBlock.ENABLED)
                || state.getValue(HopperBlock.FACING) != outlet
                || !(level.getBlockEntity(top) instanceof HopperBlockEntity hopper)
                || hopper.getLootTable() != null || !hopper.isEmpty()) return false;
        for (int i = 0; i < height; i++) {
            if (!level.isEmptyBlock(lane.above(i))) return false;
        }
        return true;
    }
}

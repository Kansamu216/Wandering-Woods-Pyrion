package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

final class SovaIcehouse {
    private SovaIcehouse() {}

    // The button notifies all four flowers through its support. Each claims only its own sample.
    static void release(ServerLevel level, BlockPos pos, BlockState bloom, Block source, BlockPos core,
                        RegionalCraft.Gem gem) {
        if (!(source instanceof ButtonBlock) || core.getY() != pos.getY() || pos.distManhattan(core) != 1
                || !level.hasChunkAt(core) || !level.getBlockState(core).is(Pyrion.RESIN_ICE.get())) return;
        var button = level.getBlockState(core.above());
        if (!button.is(source) || button.getValue(ButtonBlock.FACE) != AttachFace.FLOOR
                || !button.getValue(ButtonBlock.POWERED)) return;
        if (!(level.getBlockEntity(core.below()) instanceof BarrelBlockEntity barrel)
                || barrel.getLootTable() != null) return;

        var output = new ItemStack(gem.item.get());
        int slot = findSlot(barrel, output);
        if (slot < 0 || level.getBlockState(pos) != bloom
                || !level.setBlockAndUpdate(pos, bloom.getBlock().defaultBlockState())) return;
        var stack = barrel.getItem(slot);
        if (stack.isEmpty()) barrel.setItem(slot, output);
        else stack.grow(1);
        barrel.setChanged();
    }

    private static int findSlot(BarrelBlockEntity barrel, ItemStack output) {
        int empty = -1;
        for (int i = 0; i < barrel.getContainerSize(); i++) {
            var stack = barrel.getItem(i);
            if (stack.isEmpty()) {
                if (empty < 0) empty = i;
            } else if (ItemStack.isSameItemSameComponents(stack, output)
                    && stack.getCount() < barrel.getMaxStackSize(stack)) {
                return i;
            }
        }
        return empty;
    }
}

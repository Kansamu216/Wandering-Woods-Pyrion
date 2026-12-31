package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Daughters look identical to wild plants. Only the hopper present at growth may collect one. */
final class KitchenHarvest {
    private static final String MOTHER = Pyrion.ID + ":kitchen_mother";

    private KitchenHarvest() {}

    private static HopperBlockEntity hopperAt(ServerLevel level, BlockPos lane) {
        var pos = lane.below(2);
        if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos)
                || !level.getBlockState(pos).is(Blocks.HOPPER)
                || !(level.getBlockEntity(pos) instanceof HopperBlockEntity hopper)
                || hopper.getLootTable() != null) return null;
        return hopper;
    }

    static void forget(ServerLevel level, BlockPos lane) {
        var hopper = hopperAt(level, lane);
        if (hopper != null && hopper.getPersistentData().contains(MOTHER)) {
            hopper.getPersistentData().remove(MOTHER);
            hopper.setChanged();
        }
    }

    // The daughter and its hopper are in one vertical column, so both writes
    // are saved together. Neighbouring read-only columns must already be ticking.
    static boolean ready(ServerLevel level, BlockPos mother, BlockPos other) {
        if (ChunkPos.asLong(mother) == ChunkPos.asLong(other)) return true;
        var chunk = level.getChunkSource().getChunkNow(other.getX() >> 4, other.getZ() >> 4);
        return chunk != null && chunk.getFullStatus().isOrAfter(net.minecraft.server.level.FullChunkStatus.BLOCK_TICKING)
                && level.shouldTickBlocksAt(other);
    }

    static void remember(ServerLevel level, BlockPos mother, BlockPos lane) {
        var hopper = hopperAt(level, lane);
        if (hopper == null) return;
        hopper.getPersistentData().putLong(MOTHER, mother.asLong());
        hopper.setChanged();
    }

    static boolean collect(ServerLevel level, BlockPos mother, BlockPos lane, BlockState child) {
        var hopper = hopperAt(level, lane);
        if (hopper == null || !hopper.getPersistentData().contains(MOTHER, Tag.TAG_LONG)
                || hopper.getPersistentData().getLong(MOTHER) != mother.asLong()
                || !hopper.getBlockState().getValue(HopperBlock.ENABLED) || !hopper.isEmpty()
                || level.getBlockState(lane) != child || !child.canSurvive(level, lane)) return false;

        var crop = new ItemStack(child.getBlock());
        if (crop.isEmpty() || !level.setBlockAndUpdate(lane, child.getFluidState().createLegacyBlock())) return false;
        hopper.getPersistentData().remove(MOTHER);
        hopper.setItem(0, crop);
        hopper.setChanged();
        return true;
    }
}

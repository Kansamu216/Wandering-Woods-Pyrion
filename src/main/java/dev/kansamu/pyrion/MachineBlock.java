package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** All parts of a machine share the controller's stored fluids. */
abstract class MachineBlock extends BaseEntityBlock {
    MachineBlock(Properties properties) { super(properties); }

    BlockPos origin(BlockPos pos, BlockState state) {
        return SteelFurnaceBlock.controller(pos, state);
    }

    // Survival usually detaches the controller before computing loot. Keep it accessible
    // through the struck cell, just as Level.destroyBlock does for automated harvesting.
    @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                                  boolean harvest, FluidState fluid) {
        if (harvest && !level.isClientSide) return level.getBlockState(pos) == state;
        return super.onDestroyedByPlayer(state, level, pos, player, harvest, fluid);
    }

    @Override public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state,
                                        BlockEntity entity, ItemStack tool) {
        if (level.getBlockState(pos) != state || entity != null && entity != level.getBlockEntity(pos)) return;
        super.playerDestroy(level, player, pos, state, entity, tool);
        if (level.getBlockState(pos) == state) level.removeBlock(pos, false);
    }

    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        var center = params.getOptionalParameter(LootContextParams.ORIGIN);
        if (center == null) return List.of();
        var pos = BlockPos.containing(center);
        var level = params.getLevel();
        if (level.getBlockState(pos) != state) return List.of();
        var root = origin(pos, state);
        var core = level.getBlockState(root);
        var facing = BlockStateProperties.HORIZONTAL_FACING;
        if (!core.is(this) || core.getValue(facing) != state.getValue(facing) || !origin(root, core).equals(root)
                || !(level.getBlockEntity(root) instanceof WorkshopMachine device) || device.isRemoved()) return List.of();
        // A cached port from a previous installation must never read the replacement's fluid.
        var source = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (source != null && source != device && source != level.getBlockEntity(pos)) return List.of();

        var drops = super.getDrops(state, params);
        for (var item : drops) {
            if (!item.is(asItem()) || item.getCount() != 1) continue;
            if (device instanceof ForgingTable table) table.packFluid(item);
            if (device instanceof AssemblyTable table) table.packFluid(item);
            if (device instanceof SteelFurnace furnace) furnace.packFluid(item);
            if (device instanceof Kiln kiln) kiln.packFluid(item);
            if (device instanceof Apothecary.Contents pot) {
                var tag = new CompoundTag();
                if (pot.water > 0) tag.putInt("Water", pot.water);
                if (pot.pyrion > 0) tag.putInt("Pyrion", pot.pyrion);
                BlockItem.setBlockEntityData(item, pot.getType(), tag);
            }
            break;
        }
        return drops;
    }
}

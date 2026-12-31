package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A single-column lift. The flag belongs to the installed branch, never to its harvested item. */
final class GardenLift {
    static final BooleanProperty LIFT = BooleanProperty.create("lift");
    static final int PERIOD = 24;
    private static final int HEIGHT = 24;

    private GardenLift() {}

    static ItemInteractionResult fit(ServerPlayer player, BlockPos pos, ItemStack plate) {
        var level = player.serverLevel();
        var state = level.getBlockState(pos);
        if (!state.is(Pyrion.BREATH_GARDEN.get()) || state.getValue(LIFT)
                || !plate.is(Infusion.DRIFT.plate.get()) || !player.mayBuild() || player.isSpectator()
                || !level.mayInteract(player, pos) || !FiveVictories.complete(player)
                || intake(level, pos) == null) return ItemInteractionResult.FAIL;
        var barrel = outlet(level, pos);
        if (barrel == null || !level.mayInteract(player, pos.below()) || !level.mayInteract(player, barrel.getBlockPos())
                || !level.setBlock(pos, state.setValue(LIFT, true), Block.UPDATE_CLIENTS)) return ItemInteractionResult.FAIL;
        if (!player.hasInfiniteMaterials()) plate.shrink(1);
        level.scheduleTick(pos, state.getBlock(), PERIOD);
        bubbles(level, pos, barrel.getBlockPos());
        return ItemInteractionResult.SUCCESS;
    }

    static boolean intakeInArena(ResourceKey<Level> dimension, BlockPos pos) {
        return BreathGarden.inArena(dimension, pos) || BreathGarden.inArena(dimension, pos.below());
    }

    private static HopperBlockEntity intake(ServerLevel level, BlockPos pos) {
        if (intakeInArena(level.dimension(), pos)) return null;
        var below = pos.below();
        var state = level.getBlockState(below);
        return state.is(Blocks.HOPPER) && state.getValue(HopperBlock.FACING) == Direction.DOWN
                && level.getBlockEntity(below) instanceof HopperBlockEntity hopper
                && hopper.getLootTable() == null ? hopper : null;
    }

    private static BarrelBlockEntity outlet(ServerLevel level, BlockPos pos) {
        // Only full water blocks count. Do not cross glass, waterlogged walls or unopened loot.
        for (int height = 1; height <= HEIGHT; height++) {
            var next = pos.above(height);
            if (level.isOutsideBuildHeight(next) || BreathGarden.inArena(level.dimension(), next)) break;
            var state = level.getBlockState(next);
            if (Tidewillow.water(state)) continue;
            return height >= 2 && state.is(Blocks.BARREL)
                    && level.getBlockEntity(next) instanceof BarrelBlockEntity barrel
                    && barrel.getLootTable() == null ? barrel : null;
        }
        return null;
    }

    static void pulse(ServerLevel level, BlockPos pos) {
        var hopper = intake(level, pos);
        if (hopper == null || !hopper.getBlockState().getValue(HopperBlock.ENABLED) || hopper.isEmpty()) return;
        var barrel = outlet(level, pos);
        if (barrel == null) return;
        if (GardenFreight.transfer(level, hopper, barrel)) {
            hopper.setChanged();
            barrel.setChanged();
            bubbles(level, pos, barrel.getBlockPos());
        }
    }

    private static void bubbles(ServerLevel level, BlockPos start, BlockPos end) {
        for (int y = start.getY(); y < end.getY(); y += 2) {
            level.sendParticles(ParticleTypes.BUBBLE, start.getX() + .5, y + .6, start.getZ() + .5,
                    4, .12, .18, .12, .04);
        }
    }
}

package dev.kansamu.pyrion;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;

/** A horizontal turn around the existing controller. The controller never changes position. */
final class MachineTurn {
    enum Result {
        OK(""), BLOCKED("wrench.pyrion.blocked"), INCOMPLETE("wrench.pyrion.incomplete"),
        DENIED("wrench.pyrion.denied");

        final String message;
        Result(String message) { this.message = message; }
    }

    private MachineTurn() {}

    static boolean supports(Block block) {
        return block instanceof WorkshopFrame || block instanceof SteelFurnaceBlock
                || block == Pyrion.CORE.get();
    }

    static Result apply(Level level, BlockPos clicked, Player player, Rotation rotation) {
        if (level.isClientSide || !level.isLoaded(clicked)) return Result.INCOMPLETE;
        var hit = level.getBlockState(clicked);
        if (!supports(hit.getBlock())) return Result.INCOMPLETE;
        var front = hit.getValue(BlockStateProperties.HORIZONTAL_FACING);
        var parts = new LinkedHashMap<BlockPos, BlockState>();
        BlockPos root;
        if (hit.getBlock() instanceof WorkshopFrame frame) {
            if (hit.getValue(frame.cellProperty()) >= frame.count()) return Result.INCOMPLETE;
            root = frame.origin(clicked, hit);
            for (int i = 0; i < frame.count(); i++) {
                parts.put(frame.location(root, front, i), hit.setValue(frame.cellProperty(), i));
            }
        } else {
            root = SteelFurnaceBlock.controller(clicked, hit);
            for (int i = 0; i < SteelFurnaceBlock.CELLS; i++) {
                parts.put(SteelFurnaceBlock.location(root, front, i), hit.setValue(SteelFurnaceBlock.CELL, i));
            }
        }

        // The furnace lights only selected cells. Carry each cell's actual state with it.
        for (var part : parts.entrySet()) {
            BlockPos pos = part.getKey();
            if (!level.isLoaded(pos)) return Result.INCOMPLETE;
            BlockState state = level.getBlockState(pos);
            if (!state.is(part.getValue().getBlock()) || state.setValue(BlockStateProperties.LIT, false)
                    != part.getValue().setValue(BlockStateProperties.LIT, false)) return Result.INCOMPLETE;
            part.setValue(state);
        }
        if (!(level.getBlockEntity(root) instanceof WorkshopMachine)) return Result.INCOMPLETE;
        var before = new LinkedHashMap<>(parts);
        var after = new LinkedHashMap<BlockPos, BlockState>();
        for (var part : parts.entrySet()) {
            BlockPos target = root.offset(part.getKey().subtract(root).rotate(rotation));
            if (!level.isLoaded(target) || level.isOutsideBuildHeight(target)
                    || !level.getWorldBorder().isWithinBounds(target)) return Result.BLOCKED;
            BlockState existing = level.getBlockState(target);
            if (!parts.containsKey(target) && !existing.isAir()) return Result.BLOCKED;
            BlockState turned = part.getValue().setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(front));
            if (!level.isUnobstructed(turned, target, CollisionContext.empty())) return Result.BLOCKED;
            before.putIfAbsent(target, existing);
            after.put(target, turned);
        }
        for (BlockPos pos : before.keySet()) {
            if (!level.mayInteract(player, pos)) return Result.DENIED;
            after.putIfAbsent(pos, Blocks.AIR.defaultBlockState());
        }
        if (!install(level, root, after)) {
            install(level, root, before);
            return Result.BLOCKED;
        }
        for (BlockPos pos : after.keySet()) level.invalidateCapabilities(pos);
        for (var entry : after.entrySet()) {
            var pos = entry.getKey();
            var previous = before.get(pos);
            level.blockUpdated(pos, previous.getBlock());
            previous.updateIndirectNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
            entry.getValue().updateNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
            entry.getValue().updateIndirectNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
        }
        return Result.OK;
    }

    private static boolean install(Level level, BlockPos root, Map<BlockPos, BlockState> states) {
        // Turn the controller first. Removing a shell with its old facing can then never dismantle it.
        if (!put(level, root, states.get(root))) return false;
        for (var part : states.entrySet()) {
            if (!part.getKey().equals(root) && !put(level, part.getKey(), part.getValue())) return false;
        }
        return true;
    }

    private static boolean put(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos) == state) return true;
        // A rotated shell may reuse a position with a different role while keeping the same block ID.
        if (level.getBlockEntity(pos) instanceof WorkshopPort) level.removeBlockEntity(pos);
        if (Pyrion.withCreate()) CreateDrive.beforeTurn(level, pos, state);
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        return level.getBlockState(pos) == state;
    }
}

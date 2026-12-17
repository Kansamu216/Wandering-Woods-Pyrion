package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Front row first, then rear row, then the next floor. Only the anchor ticks. */
abstract class WorkshopFrame extends BaseEntityBlock {
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final BooleanProperty LIT = BlockStateProperties.LIT;
    static final int MAX_CELLS = 3 * 2 * 3;
    static final IntegerProperty CELL = IntegerProperty.create("cell", 0, MAX_CELLS - 1);
    final int depth;
    final int width;
    final int height;
    final int anchor;

    static Properties settings() {
        return Properties.of().strength(3).sound(PyrionSounds.BRONZE).noOcclusion().pushReaction(PushReaction.BLOCK)
                .lightLevel(state -> state.getValue(LIT) ? 9 : 0);
    }

    WorkshopFrame(Properties properties, int width, int depth, int height) {
        super(properties);
        this.width = width;
        this.depth = depth;
        this.height = height;
        anchor = (width - 1) / 2;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(cellProperty(), anchor).setValue(LIT, false));
    }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, cellProperty());
    }
    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    // Block calls this while building its state definition, before the frame dimensions are assigned.
    IntegerProperty cellProperty() { return CELL; }

    int backPort() { return anchor + width * (depth - 1); }
    int count() { return width * depth * height; }
    BlockPos location(BlockPos root, Direction front, int cell) {
        return root.relative(front.getClockWise(), cell % width - anchor)
                .relative(front.getOpposite(), cell / width % depth).above(cell / (depth * width));
    }
    BlockPos origin(BlockPos pos, BlockState state) {
        return pos.subtract(location(BlockPos.ZERO, state.getValue(FACING), state.getValue(cellProperty())));
    }
    // Active transfer must pass through the same physical outlet that pipes discover.
    static BlockPos rearNeighbor(WorkshopMachine controller) {
        var state = controller.getBlockState();
        var frame = (WorkshopFrame) state.getBlock();
        return portNeighbor(controller, frame.backPort(), state.getValue(FACING).getOpposite());
    }

    static BlockPos portNeighbor(WorkshopMachine controller, int cell, Direction side) {
        var level = controller.getLevel();
        if (level == null || controller.isRemoved()) return null;
        var state = controller.getBlockState();
        var frame = (WorkshopFrame) state.getBlock();
        var front = state.getValue(FACING);
        var port = frame.location(controller.getBlockPos(), front, cell);
        if (!level.isLoaded(port)) return null;
        var shell = level.getBlockState(port);
        if (!shell.is(frame) || shell.getValue(frame.cellProperty()) != cell || shell.getValue(FACING) != front
                || !(level.getBlockEntity(port) instanceof WorkshopPort) || machine(level, port) != controller) return null;
        var next = port.relative(side);
        return level.isLoaded(next) ? next : null;
    }

    static BlockEntity machine(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof WorkshopFrame frame) || state.getValue(frame.cellProperty()) >= frame.count()) return null;
        BlockPos root = frame.origin(pos, state);
        if (!level.isLoaded(root)) return null;
        var core = level.getBlockState(root);
        if (!core.is(frame) || core.getValue(frame.cellProperty()) != frame.anchor || core.getValue(FACING) != state.getValue(FACING)) return null;
        return level.getBlockEntity(root);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction front = context.getHorizontalDirection().getOpposite();
        Level level = context.getLevel();
        BlockState core = defaultBlockState().setValue(FACING, front);
        for (int i = 0; i < count(); i++) {
            BlockPos part = location(context.getClickedPos(), front, i);
            if (!level.isLoaded(part) || level.isOutsideBuildHeight(part) || !level.getWorldBorder().isWithinBounds(part)
                    || !level.getBlockState(part).canBeReplaced(context)
                    || !level.isUnobstructed(core.setValue(cellProperty(), i), part, CollisionContext.empty())) return null;
        }
        return core;
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level.isClientSide || state.getValue(cellProperty()) != anchor) return;
        for (int i = 0; i < count(); i++) {
            if (i == anchor) continue;
            var part = location(pos, state.getValue(FACING), i);
            level.setBlock(part, state.setValue(cellProperty(), i), Block.UPDATE_ALL);
        }
    }

    static void light(Level level, BlockPos pos, BlockState state, boolean active) {
        WorkshopFrame frame = (WorkshopFrame) state.getBlock();
        Direction front = state.getValue(FACING);
        for (int i = 0; i < frame.count(); i++) {
            var part = frame.location(pos, front, i);
            if (!level.isLoaded(part)) continue;
            var other = level.getBlockState(part);
            if (other.is(frame) && other.getValue(frame.cellProperty()) == i && other.getValue(FACING) == front) {
                level.setBlock(part, other.setValue(LIT, active), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return WorkshopShapes.get(state.getValue(cellProperty()), state.getValue(FACING));
    }

    // Keep the controller available until playerDestroy has evaluated the loot table for the struck part.
    @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                                  boolean harvest, FluidState fluid) {
        if (harvest && !level.isClientSide && state.getValue(cellProperty()) != anchor) {
            playerWillDestroy(level, pos, state, player);
            return true;
        }
        return super.onDestroyedByPlayer(state, level, pos, player, harvest, fluid);
    }

    @Override public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, BlockEntity entity, ItemStack tool) {
        if (state.getValue(cellProperty()) == anchor) {
            super.playerDestroy(level, player, pos, state, entity, tool);
            return;
        }
        var controller = machine(level, pos);
        if (controller != null) super.playerDestroy(level, player, pos, state, controller, tool);
        if (level.getBlockState(pos).is(this)) level.removeBlock(pos, false);
    }

    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        BlockEntity device = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (!(device instanceof WorkshopMachine)) {
            var center = params.getOptionalParameter(LootContextParams.ORIGIN);
            if (center != null) device = machine(params.getLevel(), BlockPos.containing(center));
        }
        if (device == null) return List.of();
        var drops = super.getDrops(state, params);
        for (var item : drops) {
            if (!item.is(asItem()) || item.getCount() != 1) continue;
            if (device instanceof ForgingTable table) table.packFluid(item);
            if (device instanceof AssemblyTable table) table.packFluid(item);
            break;
        }
        return drops;
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        // A mover transfers the frame and inventory together. Dismantling here would duplicate the cargo.
        if (!moving && !level.isClientSide && !state.is(next.getBlock())) {
            var root = origin(pos, state);
            Direction front = state.getValue(FACING);
            if (pos.equals(root)) {
                var device = level.getBlockEntity(pos);
                if (device instanceof ForgingTable table) Containers.dropContents(level, pos, table.inventory);
                if (device instanceof AssemblyTable table) table.dropContents();
                if (device instanceof Apothecary.Contents pot) Containers.dropContents(level, pos, pot.items);
                for (int i = 0; i < count(); i++) {
                    if (i == anchor) continue;
                    var part = location(root, front, i);
                    var other = level.getBlockState(part);
                    if (other.is(this) && other.getValue(cellProperty()) == i && other.getValue(FACING) == front) level.removeBlock(part, false);
                }
            } else {
                var core = level.getBlockState(root);
                if (core.is(this) && core.getValue(cellProperty()) == anchor && core.getValue(FACING) == front) level.removeBlock(root, false);
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }
}

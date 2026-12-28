package dev.kansamu.pyrion.forge.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Only the mainline blast furnace uses the steel shell and its physical ports. */
public abstract class WorkshopFrame extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    protected WorkshopFrame(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(FACING, Direction.NORTH)
                .setValue(LIT, false));
    }

    protected abstract BlockEntityType<? extends WorkshopMachine> machineType();

    protected BlockEntityType<? extends WorkshopMachine> machineType(BlockState state) {
        return machineType();
    }

    protected abstract WorkshopMachine createMachine(BlockPos pos, BlockState state);

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (SteelFurnaceBlock.framed(state)) {
            int cell = state.getValue(SteelFurnaceBlock.CELL);
            if (cell == FurnacePorts.HATCH || cell == SteelFurnaceBlock.PORT) {
                return new SteelFurnaceBlockEntity(pos, state);
            }
        }
        return createMachine(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (SteelFurnaceBlock.framed(defaultBlockState())) {
            return SteelFurnaceBlock.placement(defaultBlockState(), context);
        }
        return defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level,
            BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        if (SteelFurnaceBlock.framed(state)) {
            if (state.getValue(SteelFurnaceBlock.CELL) != SteelFurnaceBlock.CORE) return null;
            return createTickerHelper(type,
                    dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE_BLOCK_ENTITY,
                    SteelFurnaceBlockEntity::tick);
        }
        return createTickerHelper(type, machineType(state), WorkshopMachine::serverTick);
    }

    @Override
    public InteractionResult use(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (SteelFurnaceBlock.framed(state)) {
            if (!level.isClientSide) {
                var furnace = SteelFurnaceBlock.machine(level, pos, state);
                if (furnace == null) return InteractionResult.PASS;
                if (FluidUtil.getFluidHandler(player.getItemInHand(hand)).isPresent()) {
                    var inlet = furnace.inlet();
                    if (inlet != null) FluidUtil.interactWithFluidHandler(player, hand, inlet);
                } else {
                    WorkshopMachineMenu.open(player, furnace, getName());
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof WorkshopMachine machine)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (!player.getMainHandItem().isEmpty() && machine.insertFromPlayer(player)) {
            return InteractionResult.CONSUME;
        }
        WorkshopMachineMenu.open(player, machine, state.getBlock().getName());
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(
            BlockState state,
            Level level,
            BlockPos pos,
            BlockState nextState,
            boolean moving) {
        if (!state.is(nextState.getBlock()) && !level.isClientSide) {
            boolean steel = SteelFurnaceBlock.framed(state);
            if (steel && !moving) SteelFurnaceBlock.removeFrame(level, pos, state);
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if ((!steel || !moving && state.getValue(SteelFurnaceBlock.CELL) == SteelFurnaceBlock.CORE)
                    && blockEntity instanceof WorkshopMachine machine) {
                machine.dropContents();
            }
        }
        super.onRemove(state, level, pos, nextState, moving);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack item) {
        super.setPlacedBy(level, pos, state, placer, item);
        if (SteelFurnaceBlock.framed(state)) SteelFurnaceBlock.placeShell(level, pos, state);
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return SteelFurnaceBlock.framed(state) ? PushReaction.BLOCK : super.getPistonPushReaction(state);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return SteelFurnaceBlock.framed(state)
                ? SteelFurnaceShapes.shape(state.getValue(SteelFurnaceBlock.CELL), state.getValue(FACING))
                : super.getShape(state, world, pos, context);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!SteelFurnaceBlock.framed(state) || !state.getValue(LIT)
                || state.getValue(SteelFurnaceBlock.CELL) != SteelFurnaceBlock.CORE) return;
        var rear = state.getValue(FACING).getOpposite();
        level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                pos.getX() + .5 + rear.getStepX() * .5, pos.getY() + 1.05,
                pos.getZ() + .5 + rear.getStepZ() * .5, 0, .025, 0);
    }

    // Survival usually detaches the controller before computing loot. Keep it accessible
    // through the struck cell, just as Level.destroyBlock does for automated harvesting.
    @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                                  boolean harvest, FluidState fluid) {
        if (SteelFurnaceBlock.framed(state) && harvest && !level.isClientSide) return level.getBlockState(pos) == state;
        return super.onDestroyedByPlayer(state, level, pos, player, harvest, fluid);
    }

    @Override public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state,
                                        BlockEntity entity, ItemStack tool) {
        if (!SteelFurnaceBlock.framed(state)) {
            super.playerDestroy(level, player, pos, state, entity, tool);
            return;
        }
        if (level.getBlockState(pos) != state || entity != null && entity != level.getBlockEntity(pos)) return;
        super.playerDestroy(level, player, pos, state, entity, tool);
        if (level.getBlockState(pos) == state) level.removeBlock(pos, false);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (!SteelFurnaceBlock.framed(state)) return super.getDrops(state, params);
        var center = params.getOptionalParameter(LootContextParams.ORIGIN);
        if (center == null) return List.of();
        var pos = BlockPos.containing(center);
        var level = params.getLevel();
        var source = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (level.getBlockState(pos) != state || source != null && source != level.getBlockEntity(pos)) return List.of();
        var furnace = SteelFurnaceBlock.machine(level, pos, state);
        if (furnace == null) return List.of();
        var drops = super.getDrops(state, params);
        for (var drop : drops) {
            if (drop.is(asItem()) && drop.getCount() == 1) {
                furnace.packFluid(drop);
                break;
            }
        }
        return drops;
    }
}

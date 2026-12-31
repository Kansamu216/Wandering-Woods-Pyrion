package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidUtil;

final class TankBlock extends BaseEntityBlock {
    static final MapCodec<TankBlock> CODEC = simpleCodec(properties -> new TankBlock());
    static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    static final BooleanProperty WEST = BlockStateProperties.WEST;
    static final BooleanProperty EAST = BlockStateProperties.EAST;

    static final BooleanProperty ABOVE = BlockStateProperties.UP;
    static final BooleanProperty BELOW = BlockStateProperties.DOWN;
    static final BooleanProperty GAUGE_X = BooleanProperty.create("gauge_x");
    static final BooleanProperty GAUGE_Z = BooleanProperty.create("gauge_z");

    TankBlock() {
        super(Properties.of().strength(2f).noOcclusion().sound(PyrionSounds.CLAY));
        registerDefaultState(defaultBlockState().setValue(NORTH, false).setValue(SOUTH, false)
                .setValue(WEST, false).setValue(EAST, false).setValue(GAUGE_X, true).setValue(GAUGE_Z, true)
                .setValue(ABOVE, false).setValue(BELOW, false));
    }

    @Override protected MapCodec<TankBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Tank(pos, state); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, WEST, EAST, ABOVE, BELOW, GAUGE_X, GAUGE_Z);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Pyrion.TANK_BE.get(), TankBlock::updateConnections);
    }

    private static void updateConnections(Level level, BlockPos pos, BlockState state, Tank tank) {
        if (level.getGameTime() % 5 != 0) return;
        var group = Tank.members(tank);
        if (group.getFirst() == tank) Tank.settle(group);
        var corner = group.getFirst().getBlockPos();
        int layerSize = 0;
        for (Tank member : group) {
            if (member.getBlockPos().getY() == corner.getY()) layerSize++;
        }
        int center = layerSize == 9 ? 1 : 0;
        BlockState next = state.setValue(GAUGE_X, layerSize == 4 || pos.getX() == corner.getX() + center)
                .setValue(GAUGE_Z, layerSize == 4 || pos.getZ() == corner.getZ() + center)
                .setValue(ABOVE, hasMember(group, pos.above()))
                .setValue(BELOW, hasMember(group, pos.below()))
                .setValue(NORTH, hasMember(group, pos.north()))
                .setValue(SOUTH, hasMember(group, pos.south()))
                .setValue(WEST, hasMember(group, pos.west()))
                .setValue(EAST, hasMember(group, pos.east()));
        if (next != state) level.setBlock(pos, next, Block.UPDATE_CLIENTS);
    }

    private static boolean hasMember(List<Tank> group, BlockPos pos) {
        for (Tank member : group) {
            if (member.getBlockPos().equals(pos)) return true;
        }
        return false;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()
                || FluidUtil.getFluidHandler(player.getOffhandItem()).isPresent()) return InteractionResult.PASS;
        if (player.isShiftKeyDown() && player.getOffhandItem().isEmpty()) {
            if (!player.mayBuild() || player.isSpectator() || player.isFakePlayer() || !level.mayInteract(player, pos)) {
                return InteractionResult.FAIL;
            }
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof Tank tank) {
                tank.toggleReserve();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Tank tank) {
            player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                    (id, inventory, owner) -> new TankMenu(id, tank), getName()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static void useContainerOnTank(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (!level.getBlockState(event.getPos()).is(Pyrion.TANK.get())) return;
        if (event.getItemStack().is(Pyrion.FIELD_FLASK.get())) {
            if (!level.isClientSide && level.getBlockEntity(event.getPos()) instanceof Tank tank) {
                FieldFlask.transfer(event.getEntity(), event.getItemStack(), tank.playerPort(event.getEntity()));
            }
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            event.setCanceled(true);
            return;
        }
        if (GearCharge.accepts(event.getItemStack())) {
            if (!level.isClientSide && level.getBlockEntity(event.getPos()) instanceof Tank tank) {
                if (FieldFlask.service(event.getEntity(), event.getItemStack(), tank)) {
                    level.playSound(null, event.getPos(), PyrionSounds.GEAR_REFILL.get(),
                            net.minecraft.sounds.SoundSource.BLOCKS, .73f, 1);
                }
            }
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            event.setCanceled(true);
            return;
        }
        if (FluidUtil.getFluidHandler(event.getItemStack()).isEmpty()) return;

        // Stop a bucket from pouring into the world if the tank rejects a transfer.
        if (!level.isClientSide && level.getBlockEntity(event.getPos()) instanceof Tank tank) {
            FluidUtil.interactWithFluidHandler(event.getEntity(), event.getHand(), tank.playerPort(event.getEntity()));
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state,
            net.minecraft.world.entity.player.Player player) {
        // Survival harvest computes loot after detaching the block entity.
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Tank tank) {
            Tank.settle(Tank.members(tank));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected List<net.minecraft.world.item.ItemStack> getDrops(BlockState state,
            net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        var drops = super.getDrops(state, params);
        var entity = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
        if (entity instanceof Tank tank && !tank.isRemoved() && tank.getLevel() != null
                && tank.getLevel().getBlockEntity(tank.getBlockPos()) == tank) {
            Tank.settle(Tank.members(tank));
        }
        if (entity instanceof Tank tank && !tank.stored().isEmpty()) {
            for (var drop : drops) {
                if (drop.is(asItem()) && drop.getCount() == 1) {
                    tank.saveToItem(drop, tank.getLevel().registryAccess());
                    break;
                }
            }
        }
        return drops;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (!oldState.is(state.getBlock())) Tank.invalidateLayout();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!state.is(next.getBlock())) Tank.invalidateLayout();
    }
}

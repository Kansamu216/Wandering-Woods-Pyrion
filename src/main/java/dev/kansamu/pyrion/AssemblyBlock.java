package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

class AssemblyBlock extends WorkshopFrame {
    private static final MapCodec<AssemblyBlock> CODEC = simpleCodec(AssemblyBlock::new);

    private static final int WIDTH = 4, DEPTH = 2, HEIGHT = 3;
    private static final IntegerProperty SECTION = IntegerProperty.create("cell", 0, WIDTH * DEPTH * HEIGHT - 1);

    @Override IntegerProperty cellProperty() { return SECTION; }

    AssemblyBlock() { this(settings()); }

    private AssemblyBlock(Properties properties) { super(properties, WIDTH, DEPTH, HEIGHT); }

    @Override protected MapCodec<AssemblyBlock> codec() { return CODEC; }

    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
            net.minecraft.world.level.BlockGetter world, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        return AssemblyShapes.shape(state.getValue(SECTION), state.getValue(FACING));
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(SECTION) == anchor ? new AssemblyTable(pos, state) : WorkshopPort.create(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Pyrion.ASSEMBLY_BE.get(), AssemblyTable::tick);
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AssemblyTable table) {
            table.restoreFluid(stack);
        }
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        var offhand = player.getOffhandItem();
        if (player.getMainHandItem().isEmpty() && (offhand.is(Pyrion.BUCKET.get())
                || player.isShiftKeyDown() && offhand.is(Pyrion.FIELD_FLASK.get()))) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && machine(level, pos) instanceof AssemblyTable table) {
            player.openMenu(new SimpleMenuProvider((id, inv, owner) ->
                    new AssemblyMenu(id, inv, table.inventory, table.data, table::start), getName()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static void pull(AssemblyTable table, int required) {
        var level = table.getLevel();
        if (level == null || level.isClientSide) return;
        int missing = required - table.inlet.getFluidInTank(0).getAmount();
        if (missing <= 0) return;
        var next = rearNeighbor(table);
        if (next == null) return;
        var state = level.getBlockState(next);
        if (!state.is(Pyrion.TANK.get()) && !state.is(Pyrion.PIPE.get())) return;
        var source = level.getCapability(Capabilities.FluidHandler.BLOCK, next, table.getBlockState().getValue(FACING));
        if (source != null) {
            FluidUtil.tryFluidTransfer(table.inlet, source, new FluidStack(Pyrion.SOURCE.get(), missing), true);
        }
    }

    static void fillBucket(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        var stack = event.getItemStack();
        boolean flask = stack.is(Pyrion.FIELD_FLASK.get()) && player.isShiftKeyDown();
        if (!flask && !stack.is(Pyrion.BUCKET.get())) return;
        var level = event.getLevel();
        var pos = event.getPos();
        if (!level.getBlockState(pos).is(Pyrion.ASSEMBLY_TABLE.get())) return;

        // Consume the interaction even if a full bucket won't fit, to prevent pouring onto the floor.
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
        if (level.isClientSide || player.isSpectator() || !(machine(level, pos) instanceof AssemblyTable table)) return;
        if (flask) {
            FieldFlask.transfer(player, stack, table.inlet);
            return;
        }

        var bucket = new FluidStack(Pyrion.SOURCE.get(), FluidType.BUCKET_VOLUME);
        if (table.inlet.fill(bucket, FluidAction.SIMULATE) != bucket.getAmount()
                || !FluidUtil.interactWithFluidHandler(player, event.getHand(), table.inlet)) {
            WorkshopReading.note(player, Pyrion.WRENCH.get(), event.getPos(), Component.translatable("screen.pyrion.buffer",
                    table.inlet.getFluidInTank(0).getAmount(), table.inlet.getTankCapacity(0)));
        }
    }
}

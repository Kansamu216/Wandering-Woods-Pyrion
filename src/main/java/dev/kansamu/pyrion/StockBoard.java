package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** Read-only tally of the supplies automation can take from the six adjoining faces. */
final class StockBoard extends HorizontalDirectionalBlock {
    enum Target implements StringRepresentable {
        ONE(1), FOUR(4), SIXTEEN(16);

        final int count;

        Target(int count) { this.count = count; }
        @Override public String getSerializedName() { return Integer.toString(count); }
    }

    enum Batch implements StringRepresentable {
        GARDEN("breath_garden"), FOCUS("focus"), TIDAL("tidal_focus"),
        SPRING("ring_spring"), HORIZON("horizon_springs"), WOODLAND("woodland_spare_springs"),
        PLATE("plate"), CORE("core"),
        ECHO_VIAL("horizon_echo_batch"), TIDE_VIAL("horizon_tide_batch"), DRIFT_VIAL("horizon_drift_batch"),
        RIME_VIAL("horizon_rime_batch"), CINDER_VIAL("horizon_cinder_batch");

        private final String recipe;

        Batch(String recipe) { this.recipe = recipe; }
        @Override public String getSerializedName() { return recipe; }

        Item product() {
            return switch (this) {
                case GARDEN -> Pyrion.BREATH_GARDEN.get().asItem();
                case FOCUS, TIDAL -> Pyrion.FOCUS.get();
                case SPRING, HORIZON, WOODLAND -> Pyrion.REED_SPRING.get();
                case PLATE -> Pyrion.STEEL_PLATE.get();
                case CORE -> Pyrion.DRIVE_CORE.get();
                case ECHO_VIAL -> Infusion.ECHO.vial.get();
                case TIDE_VIAL -> Infusion.TIDE.vial.get();
                case DRIFT_VIAL -> Infusion.DRIFT.vial.get();
                case RIME_VIAL -> Infusion.RIME.vial.get();
                case CINDER_VIAL -> Infusion.CINDER.vial.get();
            };
        }

        Batch select(ItemStack stack) {
            // Start at the first recipe for a new sample, cycle in declaration order on repeat.
            Batch first = null;
            boolean advance = false;
            for (Batch batch : values()) {
                if (!stack.is(batch.product())) continue;
                if (advance) return batch;
                if (first == null) first = batch;
                advance = batch == this;
            }
            return first;
        }

        Stock required(ServerLevel level, Target target) {
            var holder = level.getRecipeManager().byKey(Pyrion.id("forging/" + recipe)).orElse(null);
            if (holder == null || !(holder.value() instanceof ForgingPlan plan) || plan.upgrade) return null;
            var output = plan.result();
            if (output.isEmpty() || !output.is(product())) return null;
            int runs = Math.ceilDiv(target.count, output.getCount());
            Map<Item, Long> needs = new LinkedHashMap<>();
            for (var material : plan.inputs) {
                // Only exact, item-only bills can be tallied without allocating shared alternatives twice.
                var choices = material.ingredient().getItems();
                if (!material.ingredient().isSimple() || choices.length != 1 || choices[0].isEmpty()
                        || material.count() > choices[0].getMaxStackSize()) return null;
                needs.merge(choices[0].getItem(), (long) runs * material.count(), Long::sum);
            }
            return new Stock(needs, (long) runs * plan.cost);
        }
    }

    static final EnumProperty<Batch> BATCH = EnumProperty.create("batch", Batch.class);
    static final EnumProperty<Target> TARGET = EnumProperty.create("target", Target.class);
    static final BooleanProperty SHORTAGE = BooleanProperty.create("shortage");
    private static final MapCodec<StockBoard> CODEC = simpleCodec(properties -> new StockBoard());
    private static final VoxelShape NS = Shapes.or(box(0, 0, 3, 16, 3, 13), box(0, 3, 5, 16, 16, 11));
    private static final VoxelShape EW = Shapes.or(box(3, 0, 0, 13, 3, 16), box(5, 3, 0, 11, 16, 16));

    StockBoard() {
        super(Properties.of().strength(1.5F).sound(PyrionSounds.WOOD).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)
                .setValue(BATCH, Batch.GARDEN).setValue(TARGET, Target.ONE).setValue(SHORTAGE, true));
    }

    @Override protected MapCodec<StockBoard> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TARGET, SHORTAGE, BATCH);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        if (context.getLevel() instanceof ServerLevel level) {
            return state.setValue(SHORTAGE, inspect(level, context.getClickedPos(), state).shortage());
        }
        return state;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? NS : EW;
    }

    @Override protected boolean isSignalSource(BlockState state) { return true; }

    @Override protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return state.getValue(SHORTAGE) ? 15 : 0;
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        if (!level.isClientSide && !previous.is(this)) level.scheduleTick(pos, this, 1);
    }

    // Inventory and reserve changes need not send neighbor updates.
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean shortfall = inspect(level, pos, state).shortage();
        if (shortfall != state.getValue(SHORTAGE)) level.setBlockAndUpdate(pos, state.setValue(SHORTAGE, shortfall));
        level.scheduleTick(pos, this, 20);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        Batch selected = state.getValue(BATCH).select(stack);
        if (hand != InteractionHand.MAIN_HAND || selected == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel server && !player.isSpectator()) {
            refresh(server, pos, state, state.setValue(BATCH, selected));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && !player.isSpectator()) {
            BlockState next = player.isShiftKeyDown() ? state.cycle(TARGET) : state;
            display(player, next, refresh(server, pos, state, next));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static Report refresh(ServerLevel server, BlockPos pos, BlockState state, BlockState next) {
        var report = inspect(server, pos, next);
        next = next.setValue(SHORTAGE, report.shortage());
        if (next != state) server.setBlockAndUpdate(pos, next);
        return report;
    }

    private static void display(Player player, BlockState next, Report report) {
        Batch batch = next.getValue(BATCH);
        int count = next.getValue(TARGET).count;
        var title = batch == Batch.GARDEN ? Component.translatable("message.pyrion.stock_board.target", count)
                : batch.product().getDescription().copy().append(" × " + count);
        title.withStyle(report.shortage() ? ChatFormatting.GOLD : ChatFormatting.GREEN);
        if (report.available != null) {
            title.append("\n").append(report.available.line("message.pyrion.stock_board.available", ChatFormatting.WHITE))
                    .append("\n").append(report.shortage()
                            ? report.missing.line("message.pyrion.stock_board.missing", ChatFormatting.RED)
                            : Component.translatable("message.pyrion.stock_board.ready").withStyle(ChatFormatting.GREEN));
        }
        player.displayClientMessage(title, false);
    }

    @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
            TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.pyrion.stock_board.use").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.pyrion.stock_board.range").withStyle(ChatFormatting.GRAY));
    }

    record Stock(Map<Item, Long> items, long fuel) {
        Stock missing(Stock available) {
            Map<Item, Long> gaps = new LinkedHashMap<>();
            items.forEach((item, n) -> gaps.put(item, Math.max(0, n - available.items.getOrDefault(item, 0L))));
            return new Stock(gaps, Math.max(0, fuel - available.fuel));
        }

        private Component line(String key, ChatFormatting color) {
            if (items.keySet().equals(Set.of(Pyrion.STEEL_PLATE.get(), Pyrion.RING_RESIN.get(), Pyrion.TIDE_PEARL.get()))) {
                return Component.translatable(key, items.get(Pyrion.STEEL_PLATE.get()), items.get(Pyrion.RING_RESIN.get()),
                        items.get(Pyrion.TIDE_PEARL.get()), fuel).withStyle(color);
            }
            var line = Component.empty().withStyle(color);
            items.forEach((item, n) -> line.append(item.getDescription()).append(" × " + n + " · "));
            return line.append(fuel + " mB");
        }
    }

    record Report(Stock available, Stock missing) {
        boolean shortage() {
            return missing == null || missing.fuel > 0 || missing.items.values().stream().anyMatch(n -> n > 0);
        }
    }

    static Report inspect(ServerLevel level, BlockPos pos, BlockState boardState) {
        Stock required = boardState.getValue(BATCH).required(level, boardState.getValue(TARGET));
        if (required == null) return new Report(null, null);
        Map<Item, Long> counts = new LinkedHashMap<>();
        for (Item item : required.items.keySet()) counts.put(item, 0L);
        long fuel = 0;
        Set<IItemHandler> items = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<IFluidHandler> fluids = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next)) continue;
            BlockState state = level.getBlockState(next);
            // Simulating a pipe pull would search the entire network.
            if (state.isAir() || state.is(Pyrion.PIPE.get())) continue;
            BlockEntity entity = level.getBlockEntity(next);
            if (unopened(entity)) continue;
            // NeoForge already exposes both halves as one handler. Never probe an unloaded or sealed half.
            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                BlockPos other = next.relative(ChestBlock.getConnectedDirection(state));
                if (!level.isLoaded(other) || unopened(level.getBlockEntity(other))) continue;
            }

            Direction face = side.getOpposite();
            var inventory = level.getCapability(Capabilities.ItemHandler.BLOCK, next, state, entity, face);
            if (inventory != null && items.add(inventory)) {
                for (int slot = 0; slot < inventory.getSlots(); slot++) {
                    ItemStack stack = inventory.extractItem(slot, Integer.MAX_VALUE, true);
                    if (!stack.isEmpty() && counts.containsKey(stack.getItem())) {
                        counts.merge(stack.getItem(), (long) stack.getCount(), Long::sum);
                    }
                }
            }

            var port = level.getCapability(Capabilities.FluidHandler.BLOCK, next, state, entity, face);
            if (port == null) continue;
            if (entity instanceof Tank tank) {
                var group = Tank.members(tank);
                if (group.stream().anyMatch(part -> !level.isLoaded(part.getBlockPos()))) continue;
                if (!fluids.add(group.getFirst().port())) continue;
            } else if (!fluids.add(port)) continue;
            // Use the adjacent port's extraction policy, including its reserve, never the gauge total.
            FluidStack draw = port.drain(new FluidStack(Pyrion.SOURCE.get(), Integer.MAX_VALUE),
                    IFluidHandler.FluidAction.SIMULATE);
            if (Tank.isPyrion(draw)) fuel += draw.getAmount();
        }
        Stock available = new Stock(counts, fuel);
        return new Report(available, required.missing(available));
    }

    private static boolean unopened(BlockEntity entity) {
        return entity instanceof RandomizableContainer container && container.getLootTable() != null;
    }
}

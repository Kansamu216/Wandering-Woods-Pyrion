package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = Pyrion.ID)
class DriveBlock extends BaseEntityBlock {
    enum Kind implements StringRepresentable {
        SHAFT, CRANK, WHEEL, GEARBOX;
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    private static final MapCodec<DriveBlock> CODEC = StringRepresentable.fromEnum(Kind::values)
            .fieldOf("kind").xmap(DriveBlock::of, block -> block.kind);
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    final Kind kind;

    static DriveBlock of(Kind kind) {
        return kind == Kind.SHAFT ? new Shaft() : new DriveBlock(kind);
    }

    private static final class Shaft extends DriveBlock {
        static final BooleanProperty VERTICAL = BooleanProperty.create("vertical");

        Shaft() {
            super(Kind.SHAFT);
            registerDefaultState(defaultBlockState().setValue(VERTICAL, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(VERTICAL);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            if (context.getClickedFace().getAxis() == Direction.Axis.Y) {
                var neighbor = context.getClickedPos().relative(context.getClickedFace().getOpposite());
                var support = context.getLevel().getBlockState(neighbor);
                if (context.isSecondaryUseActive() || support.is(Pyrion.GEARBOX.get())
                        || support.is(this) && axis(support) == Direction.Axis.Y) return verticalShaft();
            }
            return super.getStateForPlacement(context);
        }
    }

    static BlockState verticalShaft() {
        return Pyrion.SHAFT.get().defaultBlockState().setValue(Shaft.VERTICAL, true);
    }

    static Direction.Axis axis(BlockState state) {
        return state.getBlock() instanceof Shaft && state.getValue(Shaft.VERTICAL)
                ? Direction.Axis.Y : state.getValue(FACING).getAxis();
    }

    static boolean connects(BlockState state, Direction.Axis axis) {
        return state.getBlock() instanceof DriveBlock drive && (drive.kind == Kind.GEARBOX || axis(state) == axis);
    }

    // Existing horizontal lines also have side bearings for adjacent machines.
    static boolean feeds(BlockState state, Direction.Axis axis) {
        return connects(state, axis) || state.is(Pyrion.SHAFT.get()) && axis(state).isHorizontal() && axis.isHorizontal();
    }

    DriveBlock(Kind kind) {
        super(Properties.of().strength(2).sound(PyrionSounds.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.EAST));
    }

    @Override protected MapCodec<DriveBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new DriveUnit(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Pyrion.DRIVE_BE.get(), DriveUnit::tick);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var face = context.getClickedFace();
        if (!face.getAxis().isHorizontal()) face = context.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, face);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (kind == Kind.GEARBOX) return Block.box(0, 0, 0, 16, 16, 16);
        if (axis(state) == Direction.Axis.Y) return Block.box(4, 0, 4, 12, 16, 12);
        int edge = kind == Kind.SHAFT ? 4 : 1;
        return state.getValue(FACING).getAxis() == Direction.Axis.X
                ? Block.box(0, edge, edge, 16, 16-edge, 16-edge) : Block.box(edge, edge, 0, 16-edge, 16-edge, 16);
    }
    static void inspect(Level level, BlockPos pos, Player player) {
        var line = MechanicalDrive.scan(level, pos);
        WorkshopReading.note(player, Pyrion.WRENCH.get(), pos, Component.translatable("drive.pyrion." + line.status(), line.load(), line.supply()));
        PyrionSounds.gauge(player, line.running() ? 1.15f : line.overloaded() ? .75f : .94f);
    }

    private static boolean crankMaterial(ItemStack held) {
        return held.is(Items.IRON_INGOT) || held.is(Items.COAL)
                || held.is(Pyrion.CRYSTAL.get()) || held.is(SteelGear.INGOT.get());
    }

    // Sneaking normally skips block use if either hand holds an item, letting the offhand place it.
    @SubscribeEvent
    static void reverseCrank(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getUseBlock().isDefault()
                || !player.isSecondaryUseActive() || player.isSpectator()) return;
        var held = player.getMainHandItem();
        var offhand = player.getOffhandItem();
        if (held.isEmpty() && offhand.isEmpty()) return;
        if (!held.isEmpty() && !crankMaterial(held)) return;
        if (!offhand.isEmpty() && !offhand.is(WorkshopTrees.TASSEL.get().asItem())) return;
        if (event.getLevel().getBlockState(event.getPos()).is(Pyrion.CRANK.get())) event.setUseBlock(TriState.TRUE);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        var held = player.getMainHandItem();
        if (!held.isEmpty() && (kind != Kind.CRANK || !crankMaterial(held))) return InteractionResult.PASS;
        if (!level.isClientSide) {
            if (kind == Kind.CRANK && !player.isSpectator() && level.getBlockEntity(pos) instanceof DriveUnit unit) {
                unit.turn(player.isShiftKeyDown());
                player.causeFoodExhaustion(.32f);
                if (PyrionSounds.ready(player, PyrionSounds.WORKSHOP_CRANK.get(), 17)) {
                    level.playSound(null, pos, PyrionSounds.WORKSHOP_CRANK.get(), SoundSource.BLOCKS, .5f, .8f);
                }
            } else {
                inspect(level, pos, player);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

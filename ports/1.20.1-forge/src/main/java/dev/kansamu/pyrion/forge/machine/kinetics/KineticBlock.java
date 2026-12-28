package dev.kansamu.pyrion.forge.machine.kinetics;

import dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Workshop transmission and source blocks. SailHub supplies its own state definition. */
public class KineticBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty VERTICAL = BooleanProperty.create("vertical");
    public enum Kind {
        DRIVE_SHAFT,
        GEARBOX,
        WATER_WHEEL,
        HAND_CRANK,
        SAIL_HUB
    }

    private final Kind kind;

    public KineticBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        if (kind != Kind.SAIL_HUB) {
            registerDefaultState(defaultBlockState().setValue(FACING, Direction.EAST).setValue(VERTICAL, false));
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, VERTICAL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (face.getAxis() == Direction.Axis.Y) {
            if (kind == Kind.DRIVE_SHAFT) {
                var support = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
                if (context.isSecondaryUseActive() || support.is(PyrionForgeMachineRegistries.GEARBOX)
                        || support.is(this) && support.getValue(VERTICAL)) {
                    return defaultBlockState().setValue(VERTICAL, true);
                }
            }
            face = context.getHorizontalDirection().getOpposite();
        }
        return defaultBlockState().setValue(FACING, face);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        var facing = kind == Kind.SAIL_HUB ? BlockStateProperties.FACING : FACING;
        return state.setValue(facing, rotation.rotate(state.getValue(facing)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        var facing = kind == Kind.SAIL_HUB ? BlockStateProperties.FACING : FACING;
        return rotate(state, mirror.getRotation(state.getValue(facing)));
    }

    static Direction.Axis axis(BlockState state) {
        var kind = ((KineticBlock) state.getBlock()).kind;
        if (kind == Kind.SAIL_HUB) return state.getValue(BlockStateProperties.FACING).getAxis();
        return kind == Kind.DRIVE_SHAFT && state.getValue(VERTICAL) ? Direction.Axis.Y : state.getValue(FACING).getAxis();
    }

    static boolean connects(BlockState state, Direction.Axis side) {
        var kind = ((KineticBlock) state.getBlock()).kind;
        return kind == Kind.GEARBOX || kind != Kind.SAIL_HUB && axis(state) == side;
    }

    static boolean feeds(BlockState state, Direction.Axis side) {
        return connects(state, side) || ((KineticBlock) state.getBlock()).kind == Kind.DRIVE_SHAFT
                && axis(state).isHorizontal() && side.isHorizontal();
    }

    public Kind kind() {
        return kind;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new KineticBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide
                ? null
                : createTickerHelper(type, PyrionForgeMachineRegistries.KINETIC_BLOCK_ENTITY,
                        KineticBlockEntity::serverTick);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (kind) {
            case DRIVE_SHAFT -> switch (axis(state)) {
                case X -> Block.box(0, 4, 4, 16, 12, 12);
                case Y -> Block.box(4, 0, 4, 12, 16, 12);
                case Z -> Block.box(4, 4, 0, 12, 12, 16);
            };
            case HAND_CRANK, WATER_WHEEL -> axis(state) == Direction.Axis.X
                    ? Block.box(0, 1, 1, 16, 15, 15) : Block.box(1, 1, 0, 15, 15, 16);
            default -> Block.box(0, 0, 0, 16, 16, 16);
        };
    }

    @Override
    public InteractionResult use(
            BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof KineticBlockEntity kinetic)) {
            return InteractionResult.PASS;
        }
        var held = player.getItemInHand(hand);
        if (!held.isEmpty() && !(kind == Kind.HAND_CRANK && (held.is(Items.IRON_INGOT) || held.is(Items.COAL)
                || held.is(PyrionForgeRegistries.PYRION_CRYSTAL.get())
                || held.is(PyrionForgeEquipmentRegistries.PYRION_STEEL_INGOT)))) return InteractionResult.PASS;
        if (kind == Kind.HAND_CRANK && !player.isSpectator()) {
            if (!level.isClientSide) {
                kinetic.crank(player.isShiftKeyDown());
                player.causeFoodExhaustion(.32F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            var line = KineticNetwork.scan(level, pos);
            String fallback = switch (line.status()) {
                case "running" -> "Running · Load %1$s / %2$s";
                case "overload" -> "Overloaded · Load %1$s / %2$s";
                case "blocked" -> "Wheel blocked · Check all eight rim cells";
                case "conflict" -> "Opposing drives · Check flow or reverse the crank";
                case "length" -> "Drive network exceeds 64 blocks";
                default -> "No drive · Load %1$s";
            };
            player.displayClientMessage(Component.translatableWithFallback("drive.pyrion." + line.status(),
                    fallback, line.load(), line.supply()), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

}

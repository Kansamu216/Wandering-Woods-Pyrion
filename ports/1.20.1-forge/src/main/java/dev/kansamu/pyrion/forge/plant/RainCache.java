package dev.kansamu.pyrion.forge.plant;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A worldgen-only cache. Stage 0 is a resin-sealed puzzle, stage 1 is openable and stage 2 is
 * empty. {@code rich} keeps the puzzle identity after the seal is broken and selects the loot
 * table. There is deliberately no block entity and no item form.
 */
class RainCache extends Block {
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);
    static final BooleanProperty RICH = BooleanProperty.create("rich");

    private static final VoxelShape NORTH_SOUTH = box(1, 0, 2, 15, 12, 14);
    private static final VoxelShape EAST_WEST = box(2, 0, 1, 14, 12, 15);
    private static final Object LOCK = new Object();

    private static final String SEALED = "pyrion.rain_cache.sealed";
    private static final String EMPTY_HAND = "pyrion.rain_cache.empty_hand";
    private static final String OVERFLOW = "pyrion.rain_cache.overflow";
    private static final String EMPTY = "pyrion.rain_cache.empty";

    RainCache() {
        this(Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.5F)
                .sound(SoundType.WOOD)
                .noOcclusion()
                .pushReaction(PushReaction.BLOCK));
    }

    RainCache(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(FACING, Direction.NORTH)
                .setValue(STAGE, 0)
                .setValue(RICH, true));
    }

    @Override
    public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STAGE, RICH);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                   CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case EAST, WEST -> EAST_WEST;
            default -> NORTH_SOUTH;
        };
    }

    /** Breaking the cache never produces a block item or any stored contents. */
    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of();
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        int stage = state.getValue(STAGE);
        if (stage == 0) {
            if (level instanceof ServerLevel server && unlock(server, pos, player, player.getItemInHand(hand))) {
                return InteractionResult.CONSUME;
            }
            hint(player, SEALED);
            return InteractionResult.CONSUME;
        }
        if (stage == 2) {
            hint(player, EMPTY);
            return InteractionResult.CONSUME;
        }
        if (!player.getMainHandItem().isEmpty()) {
            hint(player, EMPTY_HAND);
            return InteractionResult.CONSUME;
        }
        if (level instanceof ServerLevel server && open(server, pos, player)) {
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    private static boolean unlock(ServerLevel level, BlockPos pos, Player player, ItemStack stack) {
        synchronized (LOCK) {
            var current = level.getBlockState(pos);
            if (!current.is(PyrionForgeContentCoverageRegistries.RAIN_CACHE.get()) || current.getValue(STAGE) != 0 || !stack.is(PyrionForgeRegistries.RING_RESIN.get())) {
                return false;
            }
            var next = current.setValue(STAGE, 1);
            if (!level.setBlockAndUpdate(pos, next)) return false;
            if (!player.isCreative()) stack.shrink(1);
            level.sendParticles(ParticleTypes.FALLING_HONEY,
                    pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5,
                    10, 0.3, 0.2, 0.3, 0.0);
            level.sendParticles(ParticleTypes.WAX_ON,
                    pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5,
                    8, 0.35, 0.25, 0.35, 0.0);
            level.playSound(null, pos, PlantBlocks.sound("grove.seal"), SoundSource.BLOCKS, 0.75F, 1.2F);
            return true;
        }
    }

    static boolean open(ServerLevel level, BlockPos pos, Player player) {
        synchronized (LOCK) {
            var current = level.getBlockState(pos);
            if (!(current.getBlock() instanceof RainCache) || current.getValue(STAGE) != 1) return false;
            var loot = PlantBlocks.id(current.getValue(RICH) ? "chests/knot_cache" : "chests/rain_cache");
            // Flip the state before generating loot: the state is the single source of truth.
            if (!level.setBlockAndUpdate(pos, current.setValue(STAGE, 2))) return false;

            var params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                    .withOptionalParameter(LootContextParams.THIS_ENTITY, player)
                    .create(LootContextParamSets.CHEST);
            var table = level.getServer().getLootData()
                    .getLootTable(loot);
            boolean overflow = false;
            for (ItemStack stack : table.getRandomItems(params)) {
                if (stack.isEmpty()) continue;
                if (give(player, stack)) overflow = true;
            }

            level.playSound(null, pos, PlantBlocks.sound("grove.cache"), SoundSource.BLOCKS, 0.55F, 1.0F);
            level.sendParticles(current.getFluidState().isEmpty() ? ParticleTypes.FLAME : ParticleTypes.BUBBLE,
                    pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                    12, 0.35, 0.2, 0.35, 0.01);
            level.sendParticles(ParticleTypes.WAX_ON,
                    pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                    8, 0.3, 0.2, 0.3, 0.0);
            if (overflow) hint(player, OVERFLOW);
            return true;
        }
    }

    /**
     * Hands one loot roll to the player. {@code addItem} mutates the stack and can leave a
     * remainder after a partial merge, so the remainder is always checked. A creative
     * inventory also clears an overflow that never fit, so compare how many items actually
     * entered the inventory and drop the missing ones instead of losing them.
     *
     * @return {@code true} when something had to be dropped
     */
    private static boolean give(Player player, ItemStack stack) {
        if (stack.isEmpty()) return false;
        boolean creative = player.isCreative();
        ItemStack offered = creative ? stack.copy() : ItemStack.EMPTY;
        int before = creative ? matchingCount(player, offered) : 0;
        player.addItem(stack);
        if (!stack.isEmpty()) {
            player.drop(stack, false);
            return true;
        }
        if (!creative) return false;
        int missing = offered.getCount() - (matchingCount(player, offered) - before);
        if (missing <= 0) return false;
        ItemStack overflow = offered.copy();
        overflow.setCount(missing);
        player.drop(overflow, false);
        return true;
    }

    private static int matchingCount(Player player, ItemStack wanted) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (ItemStack.isSameItemSameTags(stack, wanted)) count += stack.getCount();
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (ItemStack.isSameItemSameTags(stack, wanted)) count += stack.getCount();
        }
        return count;
    }

    private static void hint(Player player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }
}

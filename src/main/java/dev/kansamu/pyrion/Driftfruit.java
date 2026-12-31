package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** A cut raceme regrows only on its host. Harvested clusters can be hung on workshop beams. */
final class Driftfruit extends Block {
    static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);
    static final int STEM = 0, FOLDED = 1, OPEN = 2;
    private static final VoxelShape CLUSTER = box(1, 1, 1, 15, 16, 15);
    private static final VoxelShape STALK = box(6, 9, 6, 10, 16, 10);

    Driftfruit() {
        super(Properties.ofFullCopy(Blocks.HANGING_ROOTS).randomTicks().noCollission().noOcclusion()
                .lightLevel(s -> s.getValue(STAGE) == OPEN ? 9 : 0));
        registerDefaultState(defaultBlockState().setValue(STAGE, OPEN));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return state.getValue(STAGE) == STEM ? STALK : CLUSTER;
    }

    static boolean host(BlockState state) {
        return state.is(WorkshopTrees.CLOUDCROWN_WOOD.get()) || state.is(WorkshopTrees.CLOUDCROWN.log.get())
                || state.is(WorkshopTrees.CLOUDCROWN.leaves.get());
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos support = pos.above();
        var anchor = level.getBlockState(support);
        return host(anchor) || anchor.isFaceSturdy(level, support, Direction.DOWN);
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos changed) {
        return side == Direction.UP && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(STAGE, ctx.getLevel().isRaining() ? FOLDED : OPEN);
    }

    @Override protected boolean isRandomlyTicking(BlockState state) { return state.getValue(STAGE) == STEM; }

    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (host(level.getBlockState(pos.above())) && random.nextInt(200) < PyrionConcentration.at(level, pos)) {
            int next = level.isRaining() ? FOLDED : OPEN;
            if (level.setBlockAndUpdate(pos, state.setValue(STAGE, next)) && next == OPEN
                    && level.dimension() == GroveTravel.WOODS) {
                level.playSound(null, pos, AudioBank.get("grow.unfurl"), SoundSource.BLOCKS, .38f, 1f);
            }
            level.scheduleTick(pos, this, 40 + random.nextInt(40));
        }
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        // Weather transitions also call onPlace. updateCluster owns their retry after checking the barrel.
        if (!level.isClientSide && state.getValue(STAGE) != STEM && (!old.is(this) || old.getValue(STAGE) == STEM)) {
            level.scheduleTick(pos, this, 20 + level.random.nextInt(30));
        }
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        updateCluster(state, level, pos, random, level.isRaining(), ElanOrchard.inElan(level.dimension(), pos));
    }

    void updateCluster(BlockState state, ServerLevel level, BlockPos pos, RandomSource random,
                       boolean raining, boolean inElan) {
        if (state.getValue(STAGE) == STEM) return;
        int next = raining ? FOLDED : OPEN;
        boolean changed = next != state.getValue(STAGE);
        if (changed) level.setBlockAndUpdate(pos, state.setValue(STAGE, next));
        if (next == OPEN) {
            if (inElan && ElanOrchard.collect(level, pos)) return;
            if (changed) {
                release(level, pos);
                tryAscent(level, pos);
            }
        }
        level.scheduleTick(pos, this, 40 + random.nextInt(40));
    }

    private static final java.util.Map<ServerLevel, java.util.Map<Long, Long>> WINDOWS = new java.util.WeakHashMap<>();

    private static void tryAscent(ServerLevel world, BlockPos pos) {
        if (world.dimension() != GroveTravel.WOODS || !host(world.getBlockState(pos.above()))
                || !world.hasNearbyAlivePlayer(pos.getX(), pos.getY(), pos.getZ(), 30)
                || world.random.nextInt(400) >= PyrionConcentration.at(world, pos)) return;
        long now = world.getGameTime();
        long patch = ChunkPos.asLong(pos.getX() >> 5, pos.getZ() >> 5);
        var windows = WINDOWS.computeIfAbsent(world, ignored -> new java.util.HashMap<>());
        if (windows.getOrDefault(patch, 0L) > now) return;
        for (var dir : Direction.Plane.HORIZONTAL) {
            for (int d = 1; d <= 5; d++) {
                var gap = pos.relative(dir, d);
                if (!world.isLoaded(gap) || !world.isEmptyBlock(gap)) break;
                if (!world.canSeeSky(gap)) continue;
                windows.values().removeIf(until -> until <= now);
                windows.put(patch, now + 2400);
                ascend(world, gap);
                return;
            }
        }
    }

    static void ascend(ServerLevel world, BlockPos gap) {
        for (int i = 0; i < 15; i++) {
            double angle = i * 2.4;
            world.sendParticles(Pyrion.ASCENT.get(), gap.getX()+.5 + .42*Math.cos(angle),
                    gap.getY()+.1 + .13*i, gap.getZ()+.5 + .42*Math.sin(angle), 0, i, 0, 0, 1);
        }
    }

    private static void release(ServerLevel world, BlockPos pos) {
        world.sendParticles(Pyrion.DRIFT_SEED.get(), pos.getX() + .5, pos.getY() + .28, pos.getZ() + .5, 4, .42, .15, .42, .02);
    }

    @Override public void animateTick(BlockState state, Level world, BlockPos pos, RandomSource random) {
        if (state.getValue(STAGE) == OPEN && !world.isRaining() && random.nextInt(4) == 0) {
            world.addParticle(Pyrion.DRIFT_SEED.get(), pos.getX() + random.nextDouble(), pos.getY() + .2,
                    pos.getZ() + random.nextDouble(), 0, 0, 0);
        }
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.SHEARS) || state.getValue(STAGE) == STEM || !player.mayBuild())
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel server) {
            if (level.getBlockState(pos) != state) return ItemInteractionResult.FAIL;
            boolean attached = host(level.getBlockState(pos.above()));
            if (!level.setBlockAndUpdate(pos, attached ? state.setValue(STAGE, STEM) : Blocks.AIR.defaultBlockState()))
                return ItemInteractionResult.FAIL;
            // The last cut can free the only inventory slot for the cluster.
            stack.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
            var inventory = player.getInventory();
            var fruit = new ItemStack(this);
            if (inventory.getFreeSlot() < 0 && inventory.getSlotWithRemainingSpace(fruit) < 0) {
                RainCache.dropFor(player, fruit);
            } else {
                inventory.placeItemBackInInventory(fruit);
            }
            release(server, pos);
            var sound = level.dimension() == GroveTravel.WOODS ? AudioBank.get("grow.fruit") : PyrionSounds.GROVE_FRUIT.get();
            level.playSound(null, pos, sound, SoundSource.BLOCKS, .65f, 1.25f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    // Only the four sides of the stationary shaft or the controller accept a hanging cluster.
    static int rate(ServerLevel world, BlockPos core, int base) {
        if (world.isRaining()) return base;
        for (var dir : Direction.Plane.HORIZONTAL) {
            var pos = core.relative(dir, 2).above();
            if (!world.isLoaded(pos)) continue;
            var state = world.getBlockState(pos);
            if (state.is(Pyrion.DRIFTFRUIT.get()) && state.getValue(STAGE) == OPEN) return base + (base + 2) / 4;
        }
        return base;
    }
}

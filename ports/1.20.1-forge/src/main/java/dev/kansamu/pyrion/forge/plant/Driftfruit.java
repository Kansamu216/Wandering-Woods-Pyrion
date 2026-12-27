package dev.kansamu.pyrion.forge.plant;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.client.PyrionForgeParticleRegistries;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.Block;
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
        super(Properties.copy(Blocks.HANGING_ROOTS).randomTicks().noCollission().noOcclusion()
                .lightLevel(s -> s.getValue(STAGE) == OPEN ? 9 : 0));
        registerDefaultState(defaultBlockState().setValue(STAGE, OPEN));
    }

    @Override public void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return state.getValue(STAGE) == STEM ? STALK : CLUSTER;
    }

    static boolean host(BlockState state) {
        return state.is(PyrionForgeContentCoverageRegistries.CLOUDCROWN_WOOD.get()) || state.is(PyrionForgeContentCoverageRegistries.CLOUDCROWN_LOG.get())
                || state.is(PyrionForgeContentCoverageRegistries.CLOUDCROWN_LEAVES.get());
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos support = pos.above();
        var anchor = level.getBlockState(support);
        return host(anchor) || anchor.isFaceSturdy(level, support, Direction.DOWN);
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos changed) {
        return side == Direction.UP && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(STAGE, ctx.getLevel().isRaining() ? FOLDED : OPEN);
    }

    @Override public boolean isRandomlyTicking(BlockState state) { return state.getValue(STAGE) == STEM; }

    @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (host(level.getBlockState(pos.above())) && random.nextInt(200) < PyrionConcentration.at(level, pos)) {
            int next = level.isRaining() ? FOLDED : OPEN;
            if (level.setBlockAndUpdate(pos, state.setValue(STAGE, next)) && next == OPEN
                    && level.dimension() == PlantBlocks.WOODS) {
                level.playSound(null, pos, PlantBlocks.sound("grow.unfurl"), SoundSource.BLOCKS, .38f, 1f);
            }
            level.scheduleTick(pos, this, 40 + random.nextInt(40));
        }
    }

    @Override public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!level.isClientSide && state.getValue(STAGE) != STEM) level.scheduleTick(pos, this, 20 + level.random.nextInt(30));
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(STAGE) == STEM) return;
        int next = level.isRaining() ? FOLDED : OPEN;
        if (next != state.getValue(STAGE)) {
            level.setBlockAndUpdate(pos, state.setValue(STAGE, next));
            if (next == OPEN) {
                release(level, pos);
                tryAscent(level, pos);
            }
        }
        level.scheduleTick(pos, this, 40 + random.nextInt(40));
    }

    private static final java.util.Map<ServerLevel, java.util.Map<Long, Long>> WINDOWS = new java.util.WeakHashMap<>();

    private static void tryAscent(ServerLevel world, BlockPos pos) {
        if (world.dimension() != PlantBlocks.WOODS || !host(world.getBlockState(pos.above()))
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
            world.sendParticles(PyrionForgeParticleRegistries.FRUIT_ASCENT, gap.getX()+.5 + .42*Math.cos(angle),
                    gap.getY()+.1 + .13*i, gap.getZ()+.5 + .42*Math.sin(angle), 0, i, 0, 0, 1);
        }
    }

    private static void release(ServerLevel world, BlockPos pos) {
        world.sendParticles(PyrionForgeParticleRegistries.DRIFT_SEED, pos.getX() + .5, pos.getY() + .28, pos.getZ() + .5, 4, .42, .15, .42, .02);
    }

    @Override public void animateTick(BlockState state, Level world, BlockPos pos, RandomSource random) {
        if (state.getValue(STAGE) == OPEN && !world.isRaining() && random.nextInt(4) == 0) {
            world.addParticle(PyrionForgeParticleRegistries.DRIFT_SEED, pos.getX() + random.nextDouble(), pos.getY() + .2,
                    pos.getZ() + random.nextDouble(), 0, 0, 0);
        }
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(Items.SHEARS) || state.getValue(STAGE) == STEM || !player.mayBuild())
            return InteractionResult.PASS;
        if (level instanceof ServerLevel server && level.getBlockState(pos) == state) {
            boolean attached = host(level.getBlockState(pos.above()));
            if (!level.setBlockAndUpdate(pos, attached ? state.setValue(STAGE, STEM) : Blocks.AIR.defaultBlockState()))
                return InteractionResult.FAIL;
            player.getInventory().placeItemBackInInventory(new ItemStack(this));
            stack.hurtAndBreak(1, player, owner -> owner.broadcastBreakEvent(hand));
            release(server, pos);
            var sound = level.dimension() == PlantBlocks.WOODS ? PlantBlocks.sound("grow.fruit") : PlantBlocks.sound("grove.fruit");
            level.playSound(null, pos, sound, SoundSource.BLOCKS, .65f, 1.25f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static final class PyrionConcentration {
        /** 可返回的最低浓度。 */
        static final int MIN = 50;
        /** 可返回的最高浓度。 */
        static final int MAX = 150;
        /** 对应基准产速的浓度。 */
        static final int BASELINE = 100;
        /** 插值网格的边长，单位为区块。 */
        static final int GRID_STEP = 4;

        /** 每单位浓度的定点刻度，使插值只用整数运算。 */
        private static final int SCALE = 1000;
        /** 定点结果向上取整所需的半格。 */
        private static final long ROUND_HALF = (long) SCALE * SCALE / 2;

        private static final long SEED_SALT = 0x9E3779B97F4A7C15L;
        private static final long DIMENSION_SALT = 0xE7037ED1A0B428DBL;
        private static final long X_SALT = 0xD6E8FEB86659FD93L;
        private static final long Z_SALT = 0xA0761D6478BD642FL;

        private static final long FNV_OFFSET = 0xCBF29CE484222325L;
        private static final long FNV_PRIME = 0x100000001B3L;

        private PyrionConcentration() {
        }

        /**
         * 返回该方块所在区块的空气燃素浓度。
         *
         * <p>只使用世界种子、维度名和区块坐标，绝不访问或加载区块。
         */
        static int at(ServerLevel level, BlockPos pos) {
            Objects.requireNonNull(level, "level");
            Objects.requireNonNull(pos, "pos");
            return sample(level.getSeed(), level.dimension().location().toString(),
                    pos.getX() >> 4, pos.getZ() >> 4);
        }

        /**
         * 按种子、维度名和区块坐标返回浓度，结果位于 {@link #MIN} 到 {@link #MAX} 之间。
         */
        static int sample(long worldSeed, String dimensionId, int chunkX, int chunkZ) {
            Objects.requireNonNull(dimensionId, "dimensionId");
            long dimensionHash = hashDimension(dimensionId);

            // 负数区块也落在正确的网格单元里；局部位置用 floorMod 取 0..GRID_STEP-1。
            int gridX = Math.floorDiv(chunkX, GRID_STEP);
            int gridZ = Math.floorDiv(chunkZ, GRID_STEP);
            int localX = Math.floorMod(chunkX, GRID_STEP);
            int localZ = Math.floorMod(chunkZ, GRID_STEP);

            long baseX = (long) gridX * GRID_STEP;
            long baseZ = (long) gridZ * GRID_STEP;

            // 四角各自做独立的 64 位坐标混合，互不共享随机序列。
            int cornerNW = corner(worldSeed, dimensionHash, baseX, baseZ);
            int cornerNE = corner(worldSeed, dimensionHash, baseX + GRID_STEP, baseZ);
            int cornerSW = corner(worldSeed, dimensionHash, baseX, baseZ + GRID_STEP);
            int cornerSE = corner(worldSeed, dimensionHash, baseX + GRID_STEP, baseZ + GRID_STEP);

            int weightX = localX * SCALE / GRID_STEP;
            int weightZ = localZ * SCALE / GRID_STEP;

            long north = (long) (SCALE - weightX) * cornerNW + (long) weightX * cornerNE;
            long south = (long) (SCALE - weightX) * cornerSW + (long) weightX * cornerSE;
            long blended = (long) (SCALE - weightZ) * north + (long) weightZ * south;

            // blended 的单位是 SCALE * SCALE 分之一浓度，四舍五入后落在 MIN..MAX 内。
            long units = SCALE * (long) SCALE;
            int value = (int) ((blended + ROUND_HALF) / units);
            return Math.max(MIN, Math.min(MAX, value));
        }

        /** 网格角点的浓度：种子 + 维度 + 角点区块坐标的独立 64 位混合。 */
        private static int corner(long worldSeed, long dimensionHash, long chunkX, long chunkZ) {
            long h = mix64(worldSeed + SEED_SALT);
            h = mix64(h ^ dimensionHash);
            h = mix64(h ^ (chunkX * X_SALT));
            h = mix64(h ^ (chunkZ * Z_SALT));
            return MIN + (int) Math.floorMod(h, (long) (MAX - MIN + 1));
        }

        /** 维度名的稳定哈希，跨进程与 JVM 一致。 */
        private static long hashDimension(String dimensionId) {
            long h = FNV_OFFSET;
            for (int i = 0; i < dimensionId.length(); i++) {
                h ^= dimensionId.charAt(i);
                h *= FNV_PRIME;
            }
            return mix64(h ^ DIMENSION_SALT);
        }

        /** 64 位雪崩混合，保证坐标或种子的微小变化也会扩散到全部比特。 */
        private static long mix64(long value) {
            long h = value;
            h = (h ^ (h >>> 33)) * 0xFF51AFD7ED558CCDL;
            h = (h ^ (h >>> 33)) * 0xC4CEB9FE1A85EC53L;
            return h ^ (h >>> 33);
        }
    }

}

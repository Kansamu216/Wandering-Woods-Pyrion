package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredBlock;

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

    private static final ResourceKey<LootTable> NORMAL_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, Pyrion.id("chests/rain_cache"));
    private static final ResourceKey<LootTable> RICH_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, Pyrion.id("chests/knot_cache"));

    private static final String SEALED = "pyrion.rain_cache.sealed";
    private static final String EMPTY_HAND = "pyrion.rain_cache.empty_hand";
    private static final String OVERFLOW = "pyrion.rain_cache.overflow";
    private static final String EMPTY = "pyrion.rain_cache.empty";

    private static final long NORMAL_SALT = 0x6A09E667F3BCC909L;
    private static final long RICH_SALT = 0xBB67AE8584CAA73BL;

    private static DeferredBlock<RainCache> block;

    private RainCache() {
        this(Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(1.5F)
                .sound(PyrionSounds.WOOD)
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

    /** Called by the mod constructor before {@code BLOCKS.register(bus)}. */
    static void register(IEventBus bus) {
        // No item is registered on purpose: the cache exists only as worldgen.
        block = Pyrion.BLOCKS.register("rain_cache", () -> new RainCache());
    }

    static RainCache get() {
        return block.get();
    }

    static BlockState state(Direction facing, int stage, boolean rich) {
        return get().defaultBlockState().setValue(FACING, facing)
                .setValue(STAGE, stage).setValue(RICH, rich);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STAGE, RICH);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                   CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case EAST, WEST -> EAST_WEST;
            default -> NORTH_SOUTH;
        };
    }

    /** Breaking the cache never produces a block item or any stored contents. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        int stage = state.getValue(STAGE);
        if (stage == 0) {
            hint(player, sealedHint());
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

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(STAGE) == 2 && stack.is(Items.MAP) && level.dimension() == GroveTravel.WOODS) {
            var route = CacheCharts.route(pos, state);
            if (route != null) {
                if (level instanceof ServerLevel server && !player.isSpectator() && level.getBlockState(pos) == state
                        && player.getItemInHand(hand) == stack && level.mayInteract(player, pos)) {
                    copyChart(player, hand, CacheCharts.chart(server, route));
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        if (state.getValue(STAGE) != 0) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!stack.is(Pyrion.RING_RESIN.get())) {
            hint(player, SEALED);
            return ItemInteractionResult.CONSUME;
        }
        if (level instanceof ServerLevel server && unlock(server, pos, player, stack)) {
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    static boolean copyChart(Player player, InteractionHand hand, ItemStack chart) {
        ItemStack blank = player.getItemInHand(hand);
        if (!blank.is(Items.MAP) || chart.isEmpty() || player.isSpectator()) return false;
        // One blank can turn into the chart in place. A stack needs room for
        // the result; otherwise vanilla throws the copy into the current.
        var inventory = player.getInventory();
        if ((blank.getCount() > 1 || player.hasInfiniteMaterials())
                && inventory.getFreeSlot() < 0 && inventory.getSlotWithRemainingSpace(chart) < 0) return false;
        player.setItemInHand(hand, ItemUtils.createFilledResult(blank, player, chart));
        return true;
    }

    private static boolean unlock(ServerLevel level, BlockPos pos, Player player, ItemStack stack) {
        synchronized (LOCK) {
            var current = level.getBlockState(pos);
            if (!current.is(get()) || current.getValue(STAGE) != 0 || !stack.is(Pyrion.RING_RESIN.get())) {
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
            level.playSound(null, pos, PyrionSounds.GROVE_SEAL.get(), SoundSource.BLOCKS, 0.75F, 1.2F);
            return true;
        }
    }

    String sealedHint() { return SEALED; }

    ResourceKey<LootTable> lootAt(BlockPos pos, boolean rich) {
        if (rich) return RICH_LOOT;
        for (var site : HorizonOutposts.Cache.values()) if (site.pos.equals(pos)) return site.loot;
        return NORMAL_LOOT;
    }

    /** Package-private so a game test can exercise the real payout with a non-empty hand. */
    static boolean open(ServerLevel level, BlockPos pos, Player player) {
        synchronized (LOCK) {
            var current = level.getBlockState(pos);
            if (!(current.getBlock() instanceof RainCache cache) || current.getValue(STAGE) != 1) return false;
            var loot = cache.lootAt(pos, current.getValue(RICH));
            if (loot == null) return false;
            // A missing registry entry resolves to EMPTY. Leave the claim intact for a data reload.
            var table = level.getServer().reloadableRegistries().getLootTable(loot);
            if (table == LootTable.EMPTY) return false;
            // Flip the state before generating loot: the state is the single source of truth.
            if (!level.setBlockAndUpdate(pos, current.setValue(STAGE, 2))) return false;

            var params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                    .withOptionalParameter(LootContextParams.THIS_ENTITY, player)
                    .create(LootContextParamSets.CHEST);
            boolean overflow = false;
            for (ItemStack stack : table.getRandomItems(params)) {
                if (stack.isEmpty()) continue;
                if (give(player, stack)) overflow = true;
            }

            var chart = CacheCharts.chart(level, CacheCharts.route(pos, current));
            if (!chart.isEmpty() && matchingCount(player, chart) == 0 && give(player, chart)) overflow = true;
            level.playSound(null, pos, PyrionSounds.GROVE_CACHE.get(), SoundSource.BLOCKS, 0.55F, 1.0F);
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
    static boolean give(Player player, ItemStack stack) {
        if (stack.isEmpty()) return false;
        boolean creative = player.hasInfiniteMaterials();
        ItemStack offered = creative ? stack.copy() : ItemStack.EMPTY;
        int before = creative ? matchingCount(player, offered) : 0;
        player.addItem(stack);
        if (!stack.isEmpty()) {
            dropFor(player, stack);
            return true;
        }
        if (!creative) return false;
        int missing = offered.getCount() - (matchingCount(player, offered) - before);
        if (missing <= 0) return false;
        ItemStack overflow = offered.copy();
        overflow.setCount(missing);
        dropFor(player, overflow);
        return true;
    }

    static void dropFor(Player player, ItemStack stack) {
        var feet = dropPosition(player);
        var item = new ItemEntity(player.level(), feet.x, feet.y, feet.z, stack, 0, 0, 0);
        item.setThrower(player);
        item.setTarget(player.getUUID());
        // This stack never entered the inventory. A veto on voluntary player tosses
        // would delete it after the cache or personal reward has already settled.
        item.setPickUpDelay(40);
        player.level().addFreshEntity(item);
    }

    private static Vec3 dropPosition(Player player) {
        // A player can stand farther over a ledge than the narrower item can.
        var body = player.getBoundingBox();
        var sole = new AABB(body.minX, body.minY - 1.0E-6, body.minZ, body.maxX, body.minY, body.maxZ);
        var center = sole.getCenter();
        var feet = player.position();
        for (var shape : player.level().getBlockCollisions(player, sole)) {
            for (var box : shape.toAabbs()) {
                if (box.contains(center)) return player.position();
                if (box.intersects(sole)) {
                    feet = box.intersect(sole).getCenter().with(Direction.Axis.Y, player.getY());
                }
            }
        }
        return feet;
    }

    private static int matchingCount(Player player, ItemStack wanted) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (ItemStack.isSameItemSameComponents(stack, wanted)) count += stack.getCount();
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (ItemStack.isSameItemSameComponents(stack, wanted)) count += stack.getCount();
        }
        return count;
    }

    private static void hint(Player player, String key) {
        WorkshopReading.note(player, Component.translatable(key));
    }

    /**
     * Best-effort decoration beside the side branch. A pure seed/coordinate hash decides the
     * site and the candidate order, so the generation random sequence is never consumed.
     * A failure here never fails the landmark.
     */
    static boolean placeNear(WorldGenLevel world, BlockPos center, int side, int reach,
                             boolean arch, BlockPos plumFoot) {
        // No catch here: every read is gated by readable(...) or ensureCanWrite(...), and every
        // failure returns false, so a cache that cannot be placed never blocks the trail.
        if (side != 1 && side != -1) return false;
        if (reach < 1) return false;
        if (!readable(world, center)) return false;
        if (!arch && !normalSite(world.getSeed(), center)) return false;
        if (plumFoot == null) plumFoot = center.offset(6 * side, 0, -6);
        var candidates = candidates(center, side, reach, plumFoot);
        if (candidates.isEmpty()) return false;
        long hash = siteHash(world.getSeed(), center, arch ? RICH_SALT : NORMAL_SALT);
        int start = (int) Math.floorMod(hash, (long) candidates.size());
        for (int i = 0; i < candidates.size(); i++) {
            var candidate = candidates.get((start + i) % candidates.size());
            var foot = findFoot(world, candidate.column());
            if (foot == null || !canPlace(world, center, foot, candidate.facing(), side, reach)) continue;
            var state = state(candidate.facing(), arch ? 0 : 1, arch);
            if (world.setBlock(foot, state, 2)) return true;
        }
        return false;
    }

    /** One third of ordinary forks, decided only by seed and the landmark position. */
    static boolean normalSite(long seed, BlockPos center) {
        return Math.floorMod(siteHash(seed, center, NORMAL_SALT), 3L) == 0;
    }

    /** The side path footprint, so a cache never replaces the walk or its turning spur. */
    static boolean onRoute(int x, int z, int side, int reach) {
        if (x == 0 || x == 1) return true;
        if (z < -10 || z > 9) return false;
        int here = RootWalk.bend(z, reach) * side;
        int next = RootWalk.bend(z + 1, reach) * side;
        return x >= Math.min(here, next) && x <= Math.max(here, next);
    }

    /** A block read is only safe inside the build height and the worldgen region's radius. */
    private static boolean readable(WorldGenLevel world, BlockPos pos) {
        return !world.isOutsideBuildHeight(pos) && world.hasChunkAt(pos);
    }

    private static List<Candidate> candidates(BlockPos center, int side, int reach, BlockPos plumFoot) {
        var list = new ArrayList<Candidate>();
        var seen = new HashSet<BlockPos>();
        Direction facing = side > 0 ? Direction.WEST : Direction.EAST;
        int spurX = side * (reach + 1);
        for (int dx : new int[]{1, 2, 3}) {
            for (int dz : new int[]{2, 3, 4, -2, -3, 0}) {
                int x = spurX + side * dx;
                if (onRoute(x, dz, side, reach)) continue;
                add(list, seen, center.offset(x, 0, dz), facing);
            }
        }
        int plumX = plumFoot.getX() - center.getX();
        int plumZ = plumFoot.getZ() - center.getZ();
        for (int dx : new int[]{3, 4, 5, 2}) {
            for (int dz : new int[]{0, -1, 1, -2, 2}) {
                int x = plumX + side * dx;
                int z = plumZ + dz;
                if (Math.abs(x) <= reach || onRoute(x, z, side, reach)) continue;
                add(list, seen, center.offset(x, 0, z), facing);
            }
        }
        return list;
    }

    private static void add(List<Candidate> list, Set<BlockPos> seen, BlockPos column, Direction facing) {
        if (seen.add(column)) list.add(new Candidate(column, facing));
    }

    private static BlockPos findFoot(WorldGenLevel world, BlockPos column) {
        if (!readable(world, column) || !world.ensureCanWrite(column)) return null;
        if (TrailGrade.clear(world, column)) {
            for (int dy = 0; dy >= -3; dy--) {
                var ground = column.above(dy - 1);
                if (safeGround(world, ground)) {
                    var foot = ground.above();
                    return clearColumn(world, foot) ? foot : null;
                }
                if (!readable(world, ground) || !TrailGrade.clear(world, ground)) return null;
            }
            return null;
        }
        for (int dy = 0; dy < 3; dy++) {
            var ground = column.above(dy);
            if (!safeGround(world, ground)) return null;
            var foot = ground.above();
            if (clearColumn(world, foot)) return foot;
        }
        return null;
    }

    private static boolean clearColumn(WorldGenLevel world, BlockPos foot) {
        if (!readable(world, foot) || !readable(world, foot.above())) return false;
        if (!world.ensureCanWrite(foot)) return false;
        return TrailGrade.clear(world, foot) && TrailGrade.clear(world, foot.above());
    }

    private static boolean safeGround(WorldGenLevel world, BlockPos ground) {
        if (!readable(world, ground)) return false;
        if (!TrailGrade.soil(world, ground)) return false;
        var state = world.getBlockState(ground);
        if (!state.getFluidState().isEmpty() || state.hasBlockEntity()) return false;
        if (!state.isCollisionShapeFullBlock(world, ground)) return false;
        return !blocked(world, ground);
    }

    private static boolean canPlace(WorldGenLevel world, BlockPos center, BlockPos foot,
                                    Direction facing, int side, int reach) {
        if (!clearColumn(world, foot)) return false;
        int x = foot.getX() - center.getX();
        int z = foot.getZ() - center.getZ();
        if (onRoute(x, z, side, reach)) return false;
        if (blocked(world, foot) || blocked(world, foot.above())) return false;
        if (!world.getBlockState(foot).getFluidState().isEmpty()
                || !world.getBlockState(foot.above()).getFluidState().isEmpty()) return false;
        if (!safeGround(world, foot.below())) return false;
        var front = foot.relative(facing);
        if (!readable(world, front)) return false;
        return TrailGrade.clear(world, front) && world.getBlockState(front).getFluidState().isEmpty();
    }

    private static boolean blocked(WorldGenLevel world, BlockPos pos) {
        if (!readable(world, pos)) return true;
        var state = world.getBlockState(pos);
        return state.hasBlockEntity()
                || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)
                || state.is(Tags.Blocks.ORES) || state.is(Pyrion.RING_ORE.get())
                || state.is(Pyrion.SAP_KNOT.get())
                || state.is(Pyrion.TRAIL_POST.get()) || state.is(Pyrion.SPUR_POST.get());
    }

    private static long siteHash(long seed, BlockPos center, long salt) {
        long hash = seed ^ salt;
        hash ^= (long) center.getX() * 0x9E3779B97F4A7C15L;
        hash ^= (long) center.getY() * 0xC2B2AE3D27D4EB4FL;
        hash ^= (long) center.getZ() * 0x165667B19E3779F9L;
        return mix(hash);
    }

    private static long mix(long value) {
        long z = value + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private record Candidate(BlockPos column, Direction facing) {}
}

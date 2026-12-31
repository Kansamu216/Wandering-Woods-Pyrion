package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;

@EventBusSubscriber(modid = Pyrion.ID)
public final class BreathGarden extends Block {
    private static final VoxelShape BUD = box(4, 0, 4, 12, 10, 12);
    private static final VoxelShape BRANCH = box(1, 0, 1, 15, 15, 15);
    private static final String READY = "pyrion:breath_garden_ready";
    private static final int COOLDOWN = 80;
    private static final int OPEN_TICKS = 24;
    private static final int STEP = 14;
    private static final int LIMIT = 8;
    private static final Map<Player, Route> CALLS = new WeakHashMap<>();

    BreathGarden() {
        super(Properties.of().strength(.5f).noCollission().noOcclusion().sound(SoundType.CORAL_BLOCK)
                .pushReaction(PushReaction.BLOCK).lightLevel(state -> state.getValue(OPEN) ? 15 : 9));
        registerDefaultState(defaultBlockState().setValue(OPEN, false).setValue(GardenLift.LIFT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, GardenLift.LIFT);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                        Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Infusion.DRIFT.plate.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return player instanceof ServerPlayer server ? GardenLift.fit(server, pos, stack) : ItemInteractionResult.SUCCESS;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return Tidewillow.water(context.getLevel().getBlockState(context.getClickedPos())) ? defaultBlockState() : null;
    }

    @Override protected FluidState getFluidState(BlockState state) {
        return Fluids.WATER.getSource(false);
    }

    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour,
                                                LevelAccessor level, BlockPos pos, BlockPos adjacent) {
        level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return state;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? BRANCH : BUD;
    }

    @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("pyrion.breath_garden.place"));
        lines.add(Component.translatable("pyrion.breath_garden.air"));
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(OPEN) || random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.BUBBLE, pos.getX() + .25 + random.nextDouble() * .5,
                    pos.getY() + .6, pos.getZ() + .25 + random.nextDouble() * .5, 0, .04, 0);
        }
    }

    private static void bloom(ServerLevel level, BlockPos pos, boolean guide) {
        var state = level.getBlockState(pos);
        if (!state.getValue(OPEN)) {
            level.setBlock(pos, state.setValue(OPEN, true), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
            level.scheduleTick(pos, state.getBlock(), OPEN_TICKS);
        }
        level.sendParticles(ParticleTypes.BUBBLE, pos.getX() + .5, pos.getY() + .75, pos.getZ() + .5,
                12, .25, .2, .25, .04);
        if (guide) level.sendParticles(ParticleTypes.GLOW, pos.getX() + .5, pos.getY() + .9, pos.getZ() + .5,
                14, .36, .45, .36, .02);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(OPEN)) level.setBlock(pos, state.setValue(OPEN, false), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        if (state.getValue(GardenLift.LIFT)) {
            GardenLift.pulse(level, pos);
            level.scheduleTick(pos, this, GardenLift.PERIOD);
        }
    }

    static boolean inArena(ResourceKey<Level> dimension, BlockPos pos) {
        return dimension == GroveTravel.WOODS && ArenaBoundary.contains(pos);
    }

    @SubscribeEvent
    public static void swim(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.serverLevel();
        long now = level.getGameTime();
        var route = CALLS.get(player);
        if (route != null && (level.dimension() != route.dimension || !player.isAlive() || player.isSpectator()
                || now >= route.next && !route.advance(level))) CALLS.remove(player);

        // A closed or already glowing branch can serve a second diver immediately.
        if ((player.tickCount + player.getId()) % 5 != 0 || !player.isAlive() || player.isSpectator()
                || !player.isUnderWater() || player.getAirSupply() >= player.getMaxAirSupply()
                || player.getPersistentData().getLong(READY) > now || ArenaBoundary.protectedPlayer(player)) return;
        var pos = nearest(level, player.getEyePosition(), 2.5, null);
        if (pos == null) return;
        player.setAirSupply(player.getMaxAirSupply());
        player.getPersistentData().putLong(READY, now + COOLDOWN);
        bloom(level, pos, false);
    }

    static void guide(ServerLevel level, Player caller) {
        if (ArenaBoundary.protectedPlayer(caller)) return;
        var route = new Route(level, caller.getLookAngle());
        var start = nearest(level, caller.getEyePosition(), 8, route);
        if (start == null) start = nearest(level, caller.blockPosition().getCenter(), 8, route);
        if (start == null) return;
        route.visited.add(start);
        bloom(level, start, true);
        CALLS.put(caller, route);
    }

    // One short, transient path per caller. Recheck the previous branch before taking each step.
    private static final class Route {
        final ResourceKey<Level> dimension;
        final List<BlockPos> visited = new ArrayList<>(LIMIT);
        Vec3 heading;
        long next;

        Route(ServerLevel level, Vec3 heading) {
            dimension = level.dimension();
            this.heading = heading;
            next = level.getGameTime() + STEP;
        }

        boolean advance(ServerLevel level) {
            var last = visited.getLast();
            var chunk = level.getChunkSource().getChunkNow(last.getX() >> 4, last.getZ() >> 4);
            if (chunk == null || !chunk.getBlockState(last).is(Pyrion.BREATH_GARDEN.get())) return false;
            var pos = nearest(level, last.getCenter(), 8, this);
            if (pos == null) return false;
            // The same unobstructed segment used by the route, visible to divers following behind.
            var from = last.getCenter();
            if (!clearWater(level, from, pos.getCenter())) from = from.add(0, 1, 0);
            var delta = pos.getCenter().subtract(last.getCenter());
            int steps = (int) Math.ceil(delta.length() * 1.5);
            for (int i = 1; i < steps; i++) {
                var point = from.add(delta.scale((double) i / steps));
                level.sendParticles(ParticleTypes.BUBBLE, point.x, point.y, point.z, 1, .04, .03, .04, .01);
            }
            bloom(level, pos, true);
            visited.add(pos);
            heading = pos.getCenter().subtract(last.getCenter()).normalize();
            next = level.getGameTime() + STEP;
            return visited.size() < LIMIT;
        }
    }

    // Skip absent chunks and empty palettes before looking at individual blocks.
    private static BlockPos nearest(ServerLevel level, Vec3 origin, double radius, Route route) {
        var garden = Pyrion.BREATH_GARDEN.get();
        var min = BlockPos.containing(origin.add(-radius, -radius, -radius));
        var max = BlockPos.containing(origin.add(radius, radius, radius));
        var low = SectionPos.of(min);
        var high = SectionPos.of(max);
        BlockPos best = null;
        double score = Double.POSITIVE_INFINITY;
        for (var section : BlockPos.betweenClosed(low.x(), low.y(), low.z(), high.x(), high.y(), high.z())) {
            int y = SectionPos.sectionToBlockCoord(section.getY());
            if (level.isOutsideBuildHeight(y)) continue;
            var chunk = level.getChunkSource().getChunkNow(section.getX(), section.getZ());
            if (chunk == null || !chunk.getSection(level.getSectionIndex(y)).maybeHas(state -> state.is(garden))) continue;
            int x = chunk.getPos().getMinBlockX(), z = chunk.getPos().getMinBlockZ();
            for (var pos : BlockPos.betweenClosed(Math.max(min.getX(), x), Math.max(min.getY(), y), Math.max(min.getZ(), z),
                    Math.min(max.getX(), x + 15), Math.min(max.getY(), y + 15), Math.min(max.getZ(), z + 15))) {
                if (!chunk.getBlockState(pos).is(garden)) continue;
                var delta = pos.getCenter().subtract(origin);
                double distance = delta.lengthSqr();
                if (distance > radius * radius || inArena(level.dimension(), pos)) continue;
                if (route != null) {
                    if (route.visited.contains(pos)) continue;
                    // Don't light the incoming lane again just because its branches are closer.
                    double alignment = route.heading.dot(delta.normalize());
                    if (alignment < -0.8660254) continue; // within 30 degrees of a U-turn
                    distance *= 1.5 - alignment;
                }
                if (distance >= score) continue;
                var end = pos.getCenter();
                if (!clearWater(level, origin, end)) {
                    if (route == null || route.visited.isEmpty()) continue;
                    // A one-block rise keeps the signal above coral on a stepped reef.
                    var up = origin.add(0, 1, 0);
                    var down = end.add(0, 1, 0);
                    if (!clearWater(level, origin, up) || !clearWater(level, up, down)
                            || !clearWater(level, down, end)) continue;
                }
                best = pos.immutable();
                score = distance;
            }
        }
        return best;
    }

    private static boolean clearWater(ServerLevel level, Vec3 from, Vec3 to) {
        return BlockGetter.traverseBlocks(from, to, level, (world, pos) -> {
            var chunk = world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null || inArena(world.dimension(), pos)) return false;
            var state = chunk.getBlockState(pos);
            // Resolve collision against the loaded chunk only, even for waterlogged shapes.
            return state.getFluidState().is(FluidTags.WATER) && state.getCollisionShape(chunk, pos).isEmpty()
                    ? null : Boolean.FALSE;
        }, world -> true);
    }
}

package dev.kansamu.pyrion;

import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The quill borrows a specimen's shape. Only a successful release spends the page. */
final class SpellPage extends Item {
    static final int SEEK_RADIUS = 8;
    private final BiPredicate<ServerLevel, UseOnContext> spell;

    SpellPage(BiPredicate<ServerLevel, UseOnContext> spell) {
        super(new Properties().stacksTo(16));
        this.spell = spell;
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        var pos = context.getClickedPos();
        if (player == null || !player.mayBuild() || !context.getLevel().mayInteract(player, pos)
                || player.getCooldowns().isOnCooldown(this)) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (!spell.test(level, context)) return InteractionResult.FAIL;
        context.getItemInHand().consume(1, player);
        player.getCooldowns().addCooldown(this, 20);
        level.playSound(null, pos, PyrionSounds.UNFOLD.get(), SoundSource.PLAYERS, .66f, 1.12f);
        return InteractionResult.CONSUME;
    }

    static boolean grow(ServerLevel level, UseOnContext context) {
        var base = context.getClickedPos().above();
        if (context.getClickedFace() != Direction.UP || !level.isEmptyBlock(base)
                || !WorkshopTrees.JADEVEIN.sapling.get().defaultBlockState().canSurvive(level, base)) return false;
        var tree = new GroveFeature.Plan(WorkshopTrees.JADEVEIN, base, context.getHorizontalDirection().getClockWise());
        tree.lanterns(4);
        var player = context.getPlayer();
        if (!tree.canPlant(pos -> level.isLoaded(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.mayInteract(player, pos) && player.mayUseItemAt(pos, Direction.UP, context.getItemInHand()))) {
            return false;
        }
        if (!tree.place(level)) return false;
        var start = base.getCenter();
        for (var side : Direction.Plane.HORIZONTAL) {
            var end = start.relative(side, 2.5).add(0, 3.4, 0);
            moth(level, start.relative(side, .85), end);
        }
        return true;
    }

    static boolean seek(ServerLevel level, UseOnContext context) {
        return seek(level, context, false);
    }

    static boolean seek(ServerLevel level, UseOnContext context, boolean includePyrion) {
        var ore = nearest(level, context.getClickedPos(), (pos, state) -> seekable(state, includePyrion));
        if (ore == null) return false;
        var start = context.getPlayer().getEyePosition().lerp(context.getClickLocation(), .4);
        var target = ore.getCenter();
        for (int i = -1; i <= 1; i++) moth(level, start.add(.24 * i, -.18 * Math.abs(i), .16 * i), target);
        return true;
    }

    private static boolean seekable(BlockState state, boolean includePyrion) {
        return state.is(Pyrion.RING_ORE.get()) || includePyrion && (state.is(Pyrion.ORE.get()) || state.is(Pyrion.RICH.get()));
    }

    static boolean followOre(ServerLevel level, ServerPlayer player, BlockPos center, BlockState mined) {
        if (!seekable(mined, true) || !player.mayBuild() || !level.mayInteract(player, center)
                || !level.isLoaded(center) || level.getBlockState(center).is(mined.getBlock())) return false;
        var ore = nearest(level, center, (pos, state) -> state.is(mined.getBlock()) && level.mayInteract(player, pos));
        if (ore == null) return false;
        var start = player.getEyePosition().lerp(center.getCenter(), .4);
        var delta = ore.getCenter().subtract(start);
        return level.sendParticles(player, Pyrion.MOTH.get(), false, start.x, start.y, start.z,
                0, delta.x, delta.y, delta.z, 1);
    }

    private static BlockPos nearest(ServerLevel level, BlockPos center, BiPredicate<BlockPos, BlockState> matches) {
        BlockPos ore = null;
        double best = SEEK_RADIUS * SEEK_RADIUS + 1;
        for (var pos : BlockPos.withinManhattan(center, SEEK_RADIUS, SEEK_RADIUS, SEEK_RADIUS)) {
            double distance = pos.distSqr(center);
            if (distance >= best || !level.isLoaded(pos) || !matches.test(pos, level.getBlockState(pos))) continue;
            ore = pos.immutable();
            best = distance;
        }
        return ore;
    }

    private static void moth(ServerLevel level, Vec3 start, Vec3 end) {
        var delta = end.subtract(start);
        level.sendParticles(Pyrion.MOTH.get(), start.x, start.y, start.z, 0, delta.x, delta.y, delta.z, 1);
    }
}

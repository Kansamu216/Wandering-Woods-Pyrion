package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class TotemTrace {
    private static final String LAST_TRACE = "pyrion:last_trace";

    static Block resource(BlockState clue) {
        if (clue.is(WorkshopTrees.BANNERFIG.log.get()) || clue.is(Pyrion.CICADA_SHELL.get())
                || clue.is(Pyrion.FIG_CICADA.get()) || clue.is(ForestFlora.FIG_ORCHID.block.get())) return Pyrion.SAP_KNOT.get();
        if (clue.is(ForestFlora.HONEY_CAP.block.get())) return Pyrion.APRICOT_BRACKET.get();
        if (clue.is(Pyrion.BENT_REED.get())) return Pyrion.STRANDED_FRUIT.get();
        if (clue.is(Pyrion.LANTERN_BED.get())) return Pyrion.GLOW_AMBER.get();
        if (clue.is(Pyrion.CHIME_STONE.get())) return Pyrion.RING_BLOOM.get();
        return null;
    }

    // Look along open paths from the inspected surface. Never request an unloaded chunk.
    static Vec3 trace(ServerLevel world, BlockPos clue, Vec3 start, Block target) {
        Vec3 best = null;
        double nearest = 37;
        for (var pos : BlockPos.withinManhattan(clue, 6, 3, 6)) {
            double distance = pos.distSqr(clue);
            if (distance >= nearest || !world.isLoaded(pos)) continue;
            var state = world.getBlockState(pos);
            if (!state.is(target) || state.is(Pyrion.SAP_KNOT.get()) && !state.getValue(SapKnot.RIPE)) continue;
            var end = pos.getCenter();
            if (state.is(Pyrion.GLOW_AMBER.get())) {
                var above = pos.above();
                if (!world.isLoaded(above) || world.getBlockState(above).isSolidRender(world, above)) continue;
                end = end.add(0, .72, 0);
            }
            if (!VeilMoths.clear(world, start, end)) continue;
            best = end;
            nearest = distance;
        }
        return best;
    }

    private static boolean observe(ServerLevel level, ServerPlayer player, UseOnContext ctx, Block target) {
        var start = ctx.getClickLocation().relative(ctx.getClickedFace(), .1);
        var end = trace(level, ctx.getClickedPos(), start, target);
        if (end == null) {
            WorkshopReading.note(player, Pyrion.TOTEM.get(), ctx.getClickedPos(), Component.translatable("pyrion.lens.absent", target.getName()));
            return false;
        }
        var delta = end.subtract(start);
        level.sendParticles(player, Pyrion.MOTH.get(), false, start.x, start.y, start.z,
                0, delta.x, delta.y, delta.z, 1);
        return true;
    }

    static void inspect(ServerPlayer player, UseOnContext ctx, FieldStudy study) {
        var world = player.serverLevel();
        var pos = ctx.getClickedPos();
        var state = world.getBlockState(pos);
        FieldJournal.observe(player, study);
        long time = world.getGameTime();
        var data = player.getPersistentData();
        long elapsed = time - data.getLong(LAST_TRACE);
        if (data.contains(LAST_TRACE) && elapsed >= 0 && elapsed < 12) return;
        data.putLong(LAST_TRACE, time);
        Block target = resource(state);
        boolean found = true;
        if (target != null) {
            found = observe(world, player, ctx, target);
        } else if (state.is(Pyrion.CAVE_LAMP.get())) {
            found = VeilMoths.guide(world, pos, 10);
            if (!found) WorkshopReading.note(player, Pyrion.TOTEM.get(), ctx.getClickedPos(), Component.translatable("pyrion.lens.quiet"));
        } else if (state.is(Pyrion.DRIFTFRUIT.get()) || Driftfruit.host(state)) {
            WorkshopReading.note(player, Pyrion.TOTEM.get(), ctx.getClickedPos(), Component.translatable("pyrion.lens.air", PyrionConcentration.at(world, pos)));
        }
        var sound = found ? PyrionSounds.GEAR_LENS : PyrionSounds.GEAR_LENS_MISS;
        player.playNotifySound(sound.get(), SoundSource.PLAYERS, .4f, 1);
    }
}

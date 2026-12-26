package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.VanillaGameEvent;

/** Each colony uses an exposed surface as its home. No persistent entities or inventory. */
final class VeilMoths {
    static void rest(Level world, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) != 0 || !world.isEmptyBlock(pos.above())) return;
        for (int i = 0; i < 3; i++) {
            world.addParticle(Pyrion.MOTH.get(), pos.getX()+.24+i*.25, pos.getY()+1.07,
                    pos.getZ()+.5+.24*Math.cos(i*3.1), 0, 0, 0);
        }
    }

    static void mined(VanillaGameEvent event) {
        if (!event.getVanillaEvent().is(net.minecraft.world.level.gameevent.GameEvent.BLOCK_DESTROY)
                || !(event.getLevel() instanceof ServerLevel world) || world.dimension() != GroveTravel.WOODS
                || !(event.getCause() instanceof net.minecraft.world.entity.player.Player player)) return;
        var origin = BlockPos.containing(event.getEventPosition());
        if (!world.isLoaded(origin) || world.canSeeSky(origin)) return;
        var home = find(world, origin, 4, false);
        if (home == null) return;
        var light = find(world, home, 4, true);
        flight(world, home, light == null ? origin : light);
    }

    static boolean guide(ServerLevel world, BlockPos lamp, int range) {
        var target = find(world, lamp, range, false);
        if (target == null) return false;
        flight(world, target, lamp);
        return true;
    }

    private static boolean mineral(BlockState state) {
        return state.is(Pyrion.RING_ORE.get()) || state.is(Pyrion.RING_BLOOM.get()) || state.is(Pyrion.CHIME_STONE.get());
    }

    private static BlockPos find(ServerLevel world, BlockPos center, int radius, boolean light) {
        BlockPos best = null;
        double score = Double.MAX_VALUE;
        for (var pos : BlockPos.withinManhattan(center, radius, Math.min(5,radius), radius)) {
            double distance = pos.distSqr(center);
            if (distance > radius*radius || distance >= score || !world.isLoaded(pos)) continue;
            var state = world.getBlockState(pos);
            if (light ? state.getLightEmission(world,pos) < 10 : !mineral(state) && !state.is(Pyrion.ROOT_BLOOM.get())) continue;
            if (!light && state.is(Pyrion.ROOT_BLOOM.get()) && world.getBlockState(center).is(Pyrion.CAVE_LAMP.get())) continue;
            double cost = distance;
            if (!light && !state.is(Pyrion.RING_ORE.get())) cost += radius*radius;
            if (cost >= score) continue;
            for (var dir : Direction.values()) {
                var face = pos.relative(dir);
                if (!world.isLoaded(face) || !world.isEmptyBlock(face) || !clear(world, center, face)) continue;
                score = cost;
                best = face;
                break;
            }
        }
        return best;
    }

    private static boolean clear(ServerLevel world, BlockPos from, BlockPos to) {
        return clear(world, from.getCenter(), to.getCenter());
    }

    static boolean clear(ServerLevel world, Vec3 start, Vec3 end) {
        var delta = end.subtract(start);
        int steps = (int)Math.ceil(delta.length()*3);
        for (int i = 1; i < steps; i++) {
            var sample = BlockPos.containing(start.add(delta.scale(i/(double)steps)));
            if (!world.isLoaded(sample) || world.getBlockState(sample).isSolidRender(world, sample)) return false;
        }
        return true;
    }

    private static void flight(ServerLevel world, BlockPos home, BlockPos target) {
        for (int i = 0; i < 6; i++) {
            double a = 2.4*i;
            var start = Vec3.atCenterOf(home).add(.28*Math.cos(a), .075*(i-2), .28*Math.sin(a));
            var d = Vec3.atCenterOf(target).subtract(start);
            world.sendParticles(Pyrion.MOTH.get(), start.x, start.y, start.z, 0, d.x, d.y, d.z, 1);
        }
    }
}

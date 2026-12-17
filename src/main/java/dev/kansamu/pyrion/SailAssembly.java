package dev.kansamu.pyrion;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

record SailAssembly(Map<BlockPos,BlockState> parts, int sails) {
    SailAssembly {
        var joined = new LinkedHashMap<>(parts);
        for (var entry : parts.entrySet()) {
            if (entry.getValue().is(Pyrion.CANVAS.get())) {
                joined.put(entry.getKey(), SailCloth.joined(entry.getValue(), entry.getKey(), parts::get));
            } else {
                joined.put(entry.getKey(), SailLink.fit(entry.getValue(), entry.getKey(), parts::get, true));
            }
        }
        parts = Map.copyOf(joined);
    }
    int load() { return 1 + Math.ceilDiv(sails, 8); }

    static SailAssembly example(Direction axis) {
        var parts = new LinkedHashMap<BlockPos, BlockState>();
        var spar = Pyrion.SPAR.get().defaultBlockState();
        boolean tower = axis.getAxis().isVertical();
        for (int depth = 1; depth <= (tower ? 3 : 1); depth++) {
            var center = BlockPos.ZERO.relative(axis, depth);
            parts.put(center, spar);
            for (Direction arm : Direction.values()) {
                if (arm.getAxis() == axis.getAxis()) continue;
                parts.put(center.relative(arm), spar);
                var normal = tower ? arm.getAxis() : axis.getAxis();
                var cloth = Pyrion.CANVAS.get().defaultBlockState().setValue(SailCloth.AXIS, normal);
                var tip = center.relative(arm, 2);
                parts.put(tip, cloth);
                if (!tower) parts.put(tip.offset(axis.getNormal().cross(arm.getNormal())), cloth);
            }
        }
        return new SailAssembly(Map.copyOf(parts), tower ? 12 : 8);
    }

    static SailAssembly scan(Level level, BlockPos hub, Direction axis) {
        var start = hub.relative(axis);
        if (!level.isLoaded(start) || !level.getBlockState(start).is(Pyrion.SPAR.get())) return null;
        var queue = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        var parts = new LinkedHashMap<BlockPos,BlockState>();
        int sails = 0;
        queue.add(start);
        while (!queue.isEmpty()) {
            var pos = queue.remove();
            if (!seen.add(pos)) continue;
            if (!level.isLoaded(pos)) return null;
            var state = level.getBlockState(pos);
            if (!state.is(Pyrion.SPAR.get()) && !state.is(Pyrion.CANVAS.get())) continue;
            var offset = pos.subtract(hub);
            int depth = offset.get(axis.getAxis()) * axis.getAxisDirection().getStep();
            if (depth < 1 || depth > 12 || offset.distSqr(BlockPos.ZERO) - depth * depth > 64 || parts.size() >= 192) return null;
            if (state.is(Pyrion.CANVAS.get())) sails++;
            parts.put(offset,state);
            for (var side : Direction.values()) queue.add(pos.relative(side));
        }
        return sails > 0 ? new SailAssembly(Map.copyOf(parts),sails) : null;
    }
}

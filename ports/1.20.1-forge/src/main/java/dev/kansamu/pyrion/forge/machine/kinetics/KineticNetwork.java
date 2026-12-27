package dev.kansamu.pyrion.forge.machine.kinetics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Small deterministic propagation graph for the first Forge workshop line.
 * It intentionally supports only adjacent kinetic blocks, which makes the
 * behavior predictable and leaves room for a later Flywheel/Create adapter.
 */
final class KineticNetwork {
    private KineticNetwork() {
    }

    static void tick(Level level, BlockPos origin) {
        if (level.isClientSide || !(level instanceof ServerLevel)) {
            return;
        }
        Map<BlockPos, Integer> motion = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();

        for (BlockPos pos : component(level, origin)) {
            KineticBlockEntity kinetic = entity(level, pos);
            if (kinetic == null) {
                continue;
            }
            if (kinetic.blockKind() == KineticBlock.Kind.HAND_CRANK && kinetic.manualTicks() > 0) {
                motion.put(pos, 32);
                queue.add(pos);
            } else if (kinetic.blockKind() == KineticBlock.Kind.WATER_WHEEL && hasWater(level, pos)) {
                motion.put(pos, 32);
                queue.add(pos);
            }
        }

        while (!queue.isEmpty()) {
            BlockPos current = queue.removeFirst();
            if (!visited.add(current)) {
                continue;
            }
            int currentSpeed = motion.getOrDefault(current, 0);
            for (Direction direction : Direction.values()) {
                BlockPos next = current.relative(direction);
                KineticBlockEntity kinetic = entity(level, next);
                if (kinetic == null || visited.contains(next)) {
                    continue;
                }
                int nextSpeed = kinetic.blockKind() == KineticBlock.Kind.GEARBOX
                        ? -currentSpeed : currentSpeed;
                if (Math.abs(nextSpeed) > Math.abs(motion.getOrDefault(next, 0))) {
                    motion.put(next, nextSpeed);
                    queue.addLast(next);
                }
            }
        }

        for (BlockPos pos : component(level, origin)) {
            KineticBlockEntity kinetic = entity(level, pos);
            if (kinetic == null) {
                continue;
            }
            int speed = motion.getOrDefault(pos, 0);
            kinetic.applyMotion(speed, speed != 0);
        }
    }

    private static Set<BlockPos> component(Level level, BlockPos origin) {
        Set<BlockPos> result = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(origin);
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            if (!result.add(pos)) {
                continue;
            }
            if (result.size() > 128) {
                break;
            }
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (entity(level, next) != null && !result.contains(next)) {
                    queue.addLast(next);
                }
            }
        }
        return result;
    }

    private static KineticBlockEntity entity(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof KineticBlockEntity kinetic ? kinetic : null;
    }

    private static boolean hasWater(Level level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (!level.getFluidState(pos.relative(direction)).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}

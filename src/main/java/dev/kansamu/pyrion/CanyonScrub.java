package dev.kansamu.pyrion;

import java.util.HashMap;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Patchy lee-side thickets and low flowers lodged against the next riser. */
final class CanyonScrub {
    private CanyonScrub() {}

    static boolean safe(int x, int z, int h) {
        if (h < 66 || h > 122) return false;
        double creek = ThermalCanyon.creek(z);
        if (Math.abs(x - creek) < 22) return false;
        if (x >= -881 && x <= -849 && Math.abs(z - 1896) <= 9) return false;
        if (Math.abs(x + 824) <= 18 && Math.abs(z - 1976) <= 18) return false;
        if (!CanyonWeathering.open(x, z) || ThermalCanyon.bankMoisture(x, z, h) != 0) return false;
        var cut = CanyonValleys.section(x, z, creek);
        return cut == null || cut.edge() > 2;
    }

    static void decorate(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos, int[] heights) {
        long seed = world.getSeed();
        for (int i = 0; i < 256; i++) {
            int h = heights[i];
            int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
            if (h < 66 || h > 122 || !world.isEmptyBlock(pos.set(x, h + 1, z))) continue;
            var floor = world.getBlockState(pos.set(x, h, z));
            if (!substrate(floor)) continue;
            int rise = uphill(heights, i);
            boolean scree = floor.is(Pyrion.CINDER_BRECCIA.get());
            if (!bloom(seed, x, z, rise, scree) || !safe(x, z, h)) continue;
            CanyonWeathering.sprout(world, pos.set(x, h + 1, z), HorizonMaterials.ASH_ROSETTE.get());
        }

        // The seed field crosses chunk edges. Each tree, including its windward tip, fits inside one chunk.
        int planted = 0;
        for (int n = 0; n < 10 && planted < 3; n++) {
            long key = RootWalk.siteKey(seed ^ (0x65ab1L + n), chunk.x, chunk.z);
            int u = 2 + Math.floorMod(key >>> 12, 12), v = 2 + Math.floorMod(key >>> 32, 12);
            int x = chunk.getBlockX(u), z = chunk.getBlockZ(v), i = u + 16 * v, h = heights[i];
            if (h > 112 || CanyonWeathering.drop(heights, i) > 1 || uphill(heights, i) > 2) continue;
            double cover = ForestFloor.noise(seed ^ 0x380aL, x, z, 19)
                    + .46 * ForestFloor.noise(seed ^ 0x1205L, x, z, 6);
            if (cover < .08 || !safe(x, z, h) || !substrate(world.getBlockState(pos.set(x, h, z)))) continue;
            if (!room(world, pos, heights, i, x, z)) continue;
            if (grow(world, new BlockPos(x, h + 1, z), key, cover < .29 && (key & 1) == 0)) planted++;
        }
    }

    private static boolean substrate(BlockState floor) {
        return floor.is(HorizonMaterials.RED_SHALE.get()) || floor.is(Pyrion.CINDER_BRECCIA.get())
                || floor.is(BlockTags.TERRACOTTA) || floor.is(BlockTags.DIRT) || floor.is(HorizonMaterials.SINTER.get());
    }

    static boolean bloom(long seed, int x, int z, int rise, boolean scree) {
        double drift = ForestFloor.noise(seed ^ 0x71caL, x, z, 16);
        double pocket = ForestFloor.noise(seed ^ 0xba97L, x + 3 * drift, z, 3.4);
        double shelter = .13 * Math.min(2, rise) + (scree ? .12 : 0);
        return pocket + .41 * drift + shelter > .91
                && (RootWalk.siteKey(seed ^ 0xaa59L, x, z) & 255) < 120;
    }

    private static int uphill(int[] heights, int i) {
        int high = heights[i];
        if ((i & 15) > 0) high = Math.max(high, heights[i - 1]);
        if ((i & 15) < 15) high = Math.max(high, heights[i + 1]);
        if (i >= 16) high = Math.max(high, heights[i - 16]);
        if (i < 240) high = Math.max(high, heights[i + 16]);
        return high - heights[i];
    }

    // Use the pre-decoration heights to detect existing trunks, pillars and the keeper.
    private static boolean room(WorldGenLevel world, BlockPos.MutableBlockPos pos, int[] heights, int i, int x, int z) {
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
            int h = heights[i + dx + 16 * dz];
            if (!safe(x + dx, z + dz, h)) return false;
            var ground = world.getBlockState(pos.set(x + dx, h, z + dz));
            if (ground.is(HorizonMaterials.SULFUR_CRUST.get()) || ground.is(HorizonMaterials.STEAM_VENT.get())
                    || ground.is(HorizonMaterials.STONEWOOD.get())) return false;
            var above = world.getBlockState(pos.set(x + dx, h + 1, z + dz));
            if (above.is(HorizonMaterials.ASH_ROSETTE.get()) || !above.getCollisionShape(world, pos).isEmpty()) return false;
        }
        return true;
    }

    static boolean grow(WorldGenLevel world, BlockPos root, long key, boolean snag) {
        var base = world.getBlockState(root.below());
        if (!substrate(base) || !base.isFaceSturdy(world, root.below(), Direction.UP)) return false;
        var tree = HorizonTrees.Species.EMBERTHORN;
        var parts = new HashMap<BlockPos, BlockState>();
        var crown = new HashSet<BlockPos>();
        var wood = tree.log.get().defaultBlockState();
        var wind = Direction.from2DDataValue((int) (key >>> 2 & 3));
        var fork = (key & 16) == 0 ? wind.getClockWise() : wind.getCounterClockWise();
        int bend = 1 + (int) (key >>> 5 & 1);
        for (int y = 0; y <= bend; y++) parts.put(root.above(y), wood);
        var elbow = root.above(bend);
        var tip = elbow.relative(wind);
        parts.put(tip, wood.setValue(RotatedPillarBlock.AXIS, wind.getAxis()));
        parts.put(tip.above(), wood);
        parts.put(elbow.relative(fork), wood.setValue(RotatedPillarBlock.AXIS, fork.getAxis()));
        if (snag) {
            parts.put(tip.above().relative(wind), wood.setValue(RotatedPillarBlock.AXIS, wind.getAxis()));
            if ((key & 64) != 0) parts.put(elbow.relative(fork).above(), wood);
        } else {
            for (var center : new BlockPos[]{tip.above(), elbow.relative(fork), elbow.above()}) {
                crown.add(center.above());
                for (var dir : Direction.Plane.HORIZONTAL) crown.add(center.relative(dir));
            }
            if ((key & 64) != 0) {
                crown.add(tip.relative(wind));
                crown.add(tip.relative(wind).above().relative(fork));
            }
            crown.removeAll(parts.keySet());
        }
        for (var p : parts.keySet()) {
            if (!world.ensureCanWrite(p) || !world.isEmptyBlock(p)) return false;
        }
        if (!snag) {
            int logs = parts.size();
            HorizonTrees.attachLeaves(world, parts, crown, tree.leaves.get().defaultBlockState(), BlockState::isAir);
            if (parts.size() < logs + 8) return false;
        }
        parts.forEach((p, state) -> world.setBlock(p, state, Block.UPDATE_CLIENTS));
        return true;
    }
}

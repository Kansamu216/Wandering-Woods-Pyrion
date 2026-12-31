package dev.kansamu.pyrion;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import static dev.kansamu.pyrion.HorizonTrees.Species.SNOWCEDAR;

/** High clear boles above young cedars. Exposed shoulders open into glades. */
final class SovaCedars {
    private SovaCedars() {}

    static void stand(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos, RandomSource random) {
        int cx = chunk.getMiddleBlockX(), cz = chunk.getMiddleBlockZ();
        int height = SovaUplands.ground(world, pos, cx, cz);
        long seed = world.getSeed();
        double lee = SovaUplands.shelter(seed, cx, height, cz);
        double cover = lee + .52 * ForestFloor.noise(seed ^ 0x9d4fL, cx, cz, 26);
        int count = Math.clamp((int) (2 + 4 * cover + random.nextDouble()), 0, 5);
        int planted = 0;
        var roots = new BlockPos[count];
        for (int i = 0; i < count * 4 && planted < count; i++) {
            boolean tall = planted == 0 && cover > .12 || planted == 1 && cover > .61;
            int margin = tall ? 4 : 3;
            int x = chunk.getBlockX(margin + random.nextInt(16 - 2 * margin));
            int z = chunk.getBlockZ(margin + random.nextInt(16 - 2 * margin));
            int y = SovaUplands.ground(world, pos, x, z);
            if (y > 126 || y < 66 || crowded(roots, planted, x, z)) continue;
            var soil = world.getBlockState(pos.set(x, y, z));
            if (!soil.is(Blocks.SNOW_BLOCK) && !soil.is(Blocks.PODZOL) && !soil.is(Blocks.MOSS_BLOCK)) continue;
            var foot = new BlockPos(x, y + 1, z);
            if (!open(world.getBlockState(foot))) continue;
            boolean grew = tall ? veteran(world, foot, random)
                    : HorizonTrees.grow(world, foot, SNOWCEDAR, RootWalk.siteKey(seed, x, z));
            if (grew) roots[planted++] = foot;
        }

        if (height <= 128 && random.nextInt(6) == 0) orchid(world, chunk, pos, random);
        // Dress only successful stands, after the original tree and orchid rolls.
        for (int i = 0; i < planted; i++) understory(world, roots[i], seed);
    }

    private static void orchid(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos, RandomSource random) {
        for (int i = 0; i < 6; i++) {
            int x = chunk.getBlockX(random.nextInt(16)), z = chunk.getBlockZ(random.nextInt(16));
            int y = SovaUplands.ground(world, pos, x, z);
            if (!world.getBlockState(pos.set(x, y, z)).is(Blocks.SNOW_BLOCK)) continue;
            if (!open(world.getBlockState(pos.set(x, y + 1, z)))) continue;
            Horizons.put(world, pos, x, y + 1, z, RegionalCraft.ORCHID.get());
            break;
        }
    }

    private static void understory(WorldGenLevel world, BlockPos foot, long seed) {
        int x = foot.getX(), z = foot.getZ();
        double lee = SovaUplands.shelter(seed, x, foot.getY(), z);
        if (lee < -.12 || Math.abs(x + 1976) < 32 && Math.abs(z - 2072) < 12) return;
        // The smallest crown already reserves three cells on every side.
        for (int dx = -2; dx <= 3; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (dx == 0 && dz == 0) continue;
            double pocket = ForestFloor.noise(seed ^ 0x612bL, x + dx, z + dz, 3.2) + .46 * lee;
            if (Math.hypot(.75 * (dx - .7), dz + .35 * dx) > 1.25 + pocket) continue;
            for (int dy = 1; dy >= -1; dy--) {
                var p = foot.offset(dx, dy, dz);
                var floor = p.below();
                var soil = world.getBlockState(floor);
                if (!soil.is(Blocks.SNOW_BLOCK) && !soil.is(Blocks.MOSS_BLOCK) && !soil.is(Blocks.PODZOL)) continue;
                var cover = world.getBlockState(p);
                if (!cover.isAir() && cover != Blocks.SNOW.defaultBlockState()) break;
                if (!world.isEmptyBlock(p.above()) || !world.ensureCanWrite(p) || !world.ensureCanWrite(floor)) break;
                if (soil.is(Blocks.SNOW_BLOCK)) {
                    if (!world.getBlockState(floor.below()).is(Pyrion.FROST_GNEISS.get())) break;
                    var humus = pocket > .56 ? Blocks.MOSS_BLOCK : Blocks.PODZOL;
                    world.setBlock(floor, humus.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                long key = RootWalk.siteKey(seed ^ 0xa6b3L, p.getX(), p.getZ());
                if ((key & 7) < 5) {
                    var plant = (pocket > .38 && (key & 8) == 0 ? Blocks.FERN : Blocks.MOSS_CARPET).defaultBlockState();
                    if (plant.canSurvive(world, p)) world.setBlock(p, plant, Block.UPDATE_CLIENTS);
                }
                break;
            }
        }
    }

    private static boolean crowded(BlockPos[] roots, int count, int x, int z) {
        // Leave a gap between the tarn and the fossil chamber.
        if (x >= -1982 && x <= -1968 && Math.abs(z - 2072) < 4) return true;
        for (int i = 0; i < count; i++) {
            int dx = roots[i].getX() - x, dz = roots[i].getZ() - z;
            if (dx * dx + dz * dz < 23) return true;
        }
        return false;
    }

    private static boolean open(BlockState state) {
        return state.isAir() || state.is(Blocks.SNOW) || state.is(Blocks.FERN) || state.is(Blocks.MOSS_CARPET);
    }

    private static boolean veteran(WorldGenLevel world, BlockPos foot, RandomSource random) {
        int height = random.nextIntBetweenInclusive(15, 22);
        var parts = new LinkedHashMap<BlockPos, BlockState>();
        var needles = new LinkedHashSet<BlockPos>();
        for (int h = 0; h < height; h++) {
            var trunk = foot.above(h);
            if (!open(world.getBlockState(trunk))) return false;
            parts.put(trunk, SNOWCEDAR.log.get().defaultBlockState());
        }
        int skirt = 5 + random.nextInt(3);
        for (int h = height - 1; h >= skirt; h -= 2 + random.nextInt(2)) {
            int radius = Math.min(4, 1 + (height - h) / 3);
            double wind = .25 + random.nextDouble() * .55 + .38 * (h - skirt) / (height - skirt);
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double distance = Math.hypot(dx - wind, dz + .38 * wind);
                    if (distance > radius + random.nextDouble() * .65) continue;
                    needles.add(foot.offset(dx, h, dz));
                    if (distance < radius - .85) needles.add(foot.offset(dx, h + 1, dz));
                }
            }
        }
        needles.add(foot.above(height));
        needles.add(foot.above(height + 1));
        needles.removeAll(parts.keySet());
        int minimum = height + needles.size() / 2;
        HorizonTrees.attachLeaves(world, parts, needles, SNOWCEDAR.leaves.get().defaultBlockState(), SovaCedars::open);
        if (parts.size() < minimum) return false;
        parts.forEach((p, state) -> world.setBlock(p, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        var pos = new BlockPos.MutableBlockPos();
        for (var p : parts.keySet()) {
            if (p.getY() <= foot.getY() + skirt || parts.containsKey(p.above()) || !world.isEmptyBlock(p.above())) continue;
            int side = p.getX() - foot.getX();
            if (side <= 0 || p.getY() >= foot.getY() + height) {
                SovaUplands.snow(world, pos, p.getX(), p.getY(), p.getZ(), 1 + random.nextInt(3));
            }
        }
        return true;
    }
}

package dev.kansamu.pyrion;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

import static dev.kansamu.pyrion.Horizons.put;

/** The scoured west shoulder and the flowering lee share the same eastbound grain. */
final class ElanGale {
    private ElanGale() {}

    static boolean turf(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int y, int z,
                        double u, double drift, double noise, double weight, long hash) {
        double grain = ForestFloor.noise(world.getSeed() ^ 0xb50dL, .53 * x, z - .18 * x + 5 * drift, 10);
        double gust = weight * (grain + .28 * noise - .49 * u);
        if (gust > .31) {
            Block rock = gust > .77 ? Blocks.ANDESITE : drift < .16 ? Pyrion.LICHEN_TUFF.get() : Blocks.TUFF;
            put(world, pos, x, y, z, rock);
            return true;
        }
        if (gust >= -.13) return false;
        put(world, pos, x, y, z, gust < -.51 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
        if ((hash & 7) < 4) {
            Block flower = gust < -.65 ? ForestFlora.PEACH_BELL.block.get()
                    : noise > .19 ? ForestFlora.CREAM_STAR.block.get() : Blocks.FERN;
            if (world.isEmptyBlock(pos.set(x, y + 1, z)) && flower.defaultBlockState().canSurvive(world, pos)) {
                put(world, pos, x, y + 1, z, flower);
            }
        }
        return true;
    }

    static void decorate(WorldGenLevel world, SkyIslands.Island island, int west, int north) {
        landmarks(world, island, west, north);
        // The southeast column is still being built. Resolve the other columns
        // after both kinds of plum and the harvest ledge have claimed their space.
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 255; i++) {
            int x = west + (i & 15), z = north + (i >> 4);
            double u = (x - island.x()) / (double)island.width();
            double v = (z - island.z()) / (double)island.depth();
            if (Math.abs(u) > 1.35 || Math.abs(v) > 1.2 || ElanEcology.interior(x, z) < .8) continue;
            if (island.falls() && Math.hypot(x - island.fallX(), z - island.z()) < 16) continue;
            double noise = ForestFloor.noise(world.getSeed() ^ 0x7f4eL, x, z, 8);
            int top = island.top(x, z, noise);
            if (top == 0 || !world.isEmptyBlock(pos.set(x, top + 1, z))) continue;
            // Leave a broken strip of open turf along the east-west saddle.
            double lane = Math.abs(v - .09 * u + .05 * noise);
            if (lane < .09) continue;
            double edge = WoodlandAtlas.fade(lane, .09, .24);
            ElanEcology.tassels(world, pos, x, top, z, noise, edge, false);
        }
    }

    private static void landmarks(WorldGenLevel world, SkyIslands.Island island, int west, int north) {
        if (island.width() < 40 || island.depth() < 30) return;
        long seed = world.getSeed();
        long key = RootWalk.siteKey(seed ^ 0x71a3L, west, north);
        double u = (west + 8 - island.x()) / (double)island.width();
        double v = (north + 8 - island.z()) / (double)island.depth();
        if (Math.hypot(u, v) > .89 || Math.abs(v) < .19) return;
        boolean rock = u < -.12;
        if (rock ? (key & 3) != 0 : (key & 3) == 0) return;
        if (island.falls() && Math.hypot(west + 8 - island.fallX(), north + 8 - island.z()) < 26) return;
        // Require a whole interior chunk. The trail, loft and biome margins have zero weight.
        for (int dx : new int[]{0, 15}) for (int dz : new int[]{0, 15}) {
            if (ElanEcology.interior(west + dx, north + dz) < 1) return;
        }
        if (!rock && (key >>> 4 & 7) == 0 && ElanWindplum.stand(world, island, west, north, key)) return;
        BlockPos first = null;
        for (int i = 0; i < 20; i++) {
            long k = RootWalk.siteKey(key, i, 19);
            int x = west + 3 + (int)(k & 3), z = north + 4 + (int)(k >>> 8 & 7);
            double noise = ForestFloor.noise(seed ^ 0x7f4eL, x, z, 8);
            int y = island.top(x, z, noise);
            if (y == 0) continue;
            var foot = new BlockPos(x, y, z);
            var floor = world.getBlockState(foot);
            if (!world.isEmptyBlock(foot.above())) continue;
            if (rock) {
                if (!floor.is(Pyrion.LICHEN_TUFF.get()) && !floor.is(Blocks.TUFF)
                        && !floor.is(Blocks.ANDESITE) && !floor.is(Pyrion.WIND_TUFF.get())) continue;
                if (hood(world, foot, k)) return;
            } else if (floor.is(Blocks.MOSS_BLOCK) || floor.is(Blocks.GRASS_BLOCK)) {
                if (first != null && Math.abs(first.getZ() - z) < 5) continue;
                if (!plum(world, foot, k)) continue;
                if (first != null || (key & 8) == 0) return;
                first = foot;
            }
        }
    }

    // A broad, low fork blows east. Leaves propagate only from connected wood.
    private static boolean plum(WorldGenLevel world, BlockPos foot, long key) {
        var species = HorizonTrees.Species.WINDPLUM;
        var trunk = species.log.get().defaultBlockState();
        var limb = trunk.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        var parts = new LinkedHashMap<BlockPos, BlockState>();
        var crown = new LinkedHashSet<BlockPos>();
        int bend = 3 + (int)(key >>> 12 & 1);
        int side = (key & 16) == 0 ? 1 : -1;
        for (int h = 1; h <= bend; h++) parts.put(foot.above(h), trunk);
        for (int i = 1; i <= 4; i++) {
            var branch = foot.offset(i, bend + (i > 2 ? 1 : 0), 0);
            parts.put(branch, limb);
            if (i == 2) {
                parts.put(branch.above(), trunk);
                parts.put(branch.offset(0, 0, side), trunk.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            }
            for (int dz = -2; dz <= 2; dz++) {
                int lift = Math.abs(dz) == 2 ? 0 : 1;
                crown.add(branch.offset(0, lift, dz));
                if (lift > 0) crown.add(branch.offset(1, 0, dz));
                if (dz == side || dz == 0) {
                    crown.add(branch.offset(1, 1, dz));
                    crown.add(branch.offset(1, 2, dz));
                }
                if (i == 3 && dz == side) crown.add(branch.offset(0, 1, 2 * side));
            }
        }
        for (var p : parts.keySet()) if (!world.isEmptyBlock(p)) return false;
        crown.removeAll(parts.keySet());
        HorizonTrees.attachLeaves(world, parts, crown, species.leaves.get().defaultBlockState(), BlockState::isAir);
        if (parts.size() < 26) return false;
        parts.forEach((p, state) -> world.setBlock(p, state, Block.UPDATE_CLIENTS));
        return true;
    }

    // Wind has eaten the softer underside. The overhang grows out from a pair
    // of grounded ribs. Reject the entire plan if a shoot or resource occupies it.
    private static boolean hood(WorldGenLevel world, BlockPos foot, long key) {
        int side = (key & 16) == 0 ? 1 : -1;
        int height = 5 + (int)(key >>> 12 & 1);
        int reach = 4 + (int)(key >>> 13 & 1);
        var plan = new LinkedHashMap<BlockPos, Block>();
        Block stone = Pyrion.WIND_TUFF.get(), green = Pyrion.LICHEN_TUFF.get();
        for (int dz : new int[]{0, side}) {
            var base = foot.offset(0, 0, dz);
            if (world.isEmptyBlock(base)) base = base.below();
            else if (!world.isEmptyBlock(base.above())) base = base.above();
            var floor = world.getBlockState(base);
            if (!floor.is(Blocks.TUFF) && !floor.is(Blocks.ANDESITE) && !floor.is(green)
                    && !floor.is(stone) && !floor.is(Pyrion.GOLDEN_SOD.get())) return false;
            for (int y = base.getY() + 1; y < foot.getY() + height; y++) {
                plan.put(new BlockPos(base.getX(), y, base.getZ()), y <= base.getY() + 2 ? green : stone);
            }
        }
        for (int dx = -1; dx <= reach; dx++) {
            int width = dx == reach ? 0 : dx < 2 ? 2 : 1;
            for (int dz = -width; dz <= width; dz++) {
                if (dz != 0 && Math.abs(dz) == width && (key >>> (20 + 2 * dx + (dz > 0 ? 1 : 0)) & 1) == 0) continue;
                var p = foot.offset(dx, height, dz * side);
                plan.put(p, dz < 0 ? Blocks.TUFF : stone);
                if (dx < reach - 1 && Math.abs(dz) < width) plan.put(p.above(), dx < 1 ? Blocks.ANDESITE : green);
                if (dx <= 1 && Math.abs(dz) <= 1) plan.put(p.below(), stone);
                if (dx == 0 && dz == side) plan.put(p.above(2), Blocks.TUFF);
            }
        }
        var anchor = foot.offset(3, height - 1, 0);
        plan.put(anchor, WorkshopTrees.CLOUDCROWN_WOOD.get());
        var fruit = anchor.below();
        var landing = fruit.below(3);
        var ground = world.getBlockState(landing);
        if (!ground.isFaceSturdy(world, landing, Direction.UP) || ground.getBlock() instanceof LeavesBlock) return false;
        for (int i = 0; i < 3; i++) if (!world.isEmptyBlock(fruit.below(i))) return false;
        for (var p : plan.keySet()) if (!world.isEmptyBlock(p)) return false;
        plan.forEach((p, block) -> world.setBlock(p, block.defaultBlockState(), Block.UPDATE_CLIENTS));
        HorizonGroves.hangFruit(world, fruit, RandomSource.create(key));
        return true;
    }
}

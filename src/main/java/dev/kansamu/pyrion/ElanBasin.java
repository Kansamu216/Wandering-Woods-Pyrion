package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluids;

import static dev.kansamu.pyrion.Horizons.put;

/** A plunge pool cut into a smaller, wind-shaped tooth below each spring. */
final class ElanBasin {
    private ElanBasin() {}

    private static int surface(SkyIslands.Island island, boolean low) {
        return low ? 104 : Math.min(134, 110 + (island.y() - 157) * 2 / 5);
    }

    // The wet outline uses only absolute coordinates, even across chunk seams.
    private static double radius(int dx, int dz, int phase) {
        return Math.hypot(dx - .7, 1.28 * (dz + .4 - .10 * dx))
                + .52 * Math.sin(.57 * dx + .41 * dz + phase);
    }

    static void column(WorldGenLevel world, BlockPos.MutableBlockPos pos, SkyIslands.Island island,
                       boolean low, int x, int z, int top, double noise, long hash) {
        int dx = x - island.fallX(), dz = z - island.z();
        if (Math.abs(dx) > 10 || Math.abs(dz) > 9) return;
        // Leave the orchard forks to the west and the old plum's roots to the southeast.
        if (low && (dx < -3 || dz > 3 || dx > 5)) return;
        int pool = surface(island, low);
        double shore = low ? 2.65 : 4.6;
        double r = radius(dx, dz, island.x());
        // A cardinal step changes radius by at most 1.28 + .52 * .57.
        // Reserve that entire band before roughening the outside of the lip.
        double edge = shore + 1.65 + 1.35 * WoodlandAtlas.fade(noise + .45 * Math.cos(dz + island.z()), -.6, .8);
        if (r > edge) return;

        if (Math.abs(dx) + Math.abs(dz) == 1) {
            // Match the source column's top, never a neighbouring chunk's current blocks.
            double center = ForestFloor.noise(world.getSeed() ^ 0x7f4eL, island.fallX(), island.z(), 8);
            int spring = island.top(island.fallX(), island.z(), center) - 5;
            if (!world.getBlockState(pos.set(x, spring, z)).isCollisionShapeFullBlock(world, pos)) {
                put(world, pos, x, spring, z, Pyrion.WIND_TUFF.get());
            }
        }

        boolean wet = r <= shore;
        double tooth = .55 * Math.sin(.91 * dx + island.z()) + .45 * Math.cos(1.14 * dz + island.x());
        // Keep a stone backing below both layers, thinning to ledges outside the retaining wall.
        int depth = (int)((1 - r / edge) * (8 + 3 * tooth + noise));
        depth = Math.max(r <= shore + 1.65 ? 3 : 1, depth);
        int cap = wet ? pool - 2 : pool + 1 + (tooth + noise > .83 ? 1 : 0);
        for (int y = pool - depth; y <= cap; y++) {
            Block rock = (y + (int)(noise * 5)) % 5 == 0 ? Blocks.TUFF : Pyrion.WIND_TUFF.get();
            // Colour the splash line on the existing dry wall only. Keep its solid
            // cross-section, the two submerged layers and the low orchard unchanged.
            if (!low && !wet && y >= pool - 1 && y <= pool && noise + .36 * tooth < .22) {
                rock = Pyrion.LICHEN_TUFF.get();
            }
            if (y == cap) {
                if (wet) rock = tooth > .3 ? Blocks.CLAY : Blocks.ANDESITE;
                else if (tooth + noise < .42) rock = Blocks.MOSS_BLOCK;
            }
            put(world, pos, x, y, z, rock);
        }
        if (!wet) {
            ElanEcology.bank(world, pos, x, z, cap, pool - depth, hash);
            return;
        }

        // Two layers of still water, backed by full blocks and one extra block of freeboard.
        put(world, pos, x, pool - 1, z, Blocks.WATER);
        put(world, pos, x, pool, z, Blocks.WATER);
        if (dx != 0 || dz != 0) return;
        int source = top - 5;
        put(world, pos, x, source, z, Blocks.WATER);
        var falling = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);
        for (int y = source - 1; y > pool; y--) {
            world.setBlock(pos.set(x, y, z), falling, Block.UPDATE_CLIENTS);
        }
        world.scheduleTick(new BlockPos(x, pool + 1, z), Fluids.WATER, 5);
    }
}

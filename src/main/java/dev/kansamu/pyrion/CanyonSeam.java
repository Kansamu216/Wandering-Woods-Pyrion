package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;

import static dev.kansamu.pyrion.Horizons.put;

/** A spring has split around a fossil. Follow the steaming arm and mine the thin yellow plug. */
final class CanyonSeam {
    private CanyonSeam() {}

    private static final int MOUTH = -692, SPRING = 2373, RIM = 66;

    // West to east. Spaces preserve the bank, # is shale, . is open, V is a vent.
    // F fossil, S sulfur, A amber, L emberthorn log. Both arms mirror together.
    private static final String[] PLAN = {
            "   #######   ",
            "  ##...#.### ",
            " ##..V.S..A##",
            ".....###...L#",
            "....FF##.V.A#",
            "....FF###..##",
            " #...FF##### ",
            " ##...F#     ",
            "  #####      "
    };

    static boolean near(int x, int z) {
        return x >= MOUTH - 24 && x <= MOUTH + 15 && Math.abs(z - SPRING) <= 7;
    }

    static boolean place(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int h, double noise) {
        int dx = x - MOUTH, dz = z - SPRING;
        if (dx < -21 || dx >= PLAN[0].length() || Math.abs(dz) > 4) return false;
        if ((RootWalk.siteKey(world.getSeed(), MOUTH, SPRING) & 1) != 0) dz = -dz;

        if (dx < 0) {
            int step = dx + 21;
            int top = step >= 15 ? RIM : Math.min(65, 62 + (step + 2) / 4);
            int side = Math.abs(dz);
            // Keep a dry notch below the pool surface. The outer lip holds back both lobes.
            boolean lip = side == 2 && dx >= -13 && dx <= -7;
            if (!lip && (side > 1 || (step < 5 && dz > 0))) return false;
            if (lip) top = RIM;
            floor(world, pos, x, z, h, top);
            for (int y = top + 1; y <= Math.max(h, top + 3); y++) put(world, pos, x, y, z, Blocks.AIR);
            if (dz == 0 || (!lip && noise + .14 * dz > .2)) {
                put(world, pos, x, top, z, HorizonMaterials.RED_SHALE.get());
            }
            if ((dx == -16 && dz == 0) || (dx == -2 && dz == -1)) {
                put(world, pos, x, top, z, HorizonMaterials.STEAM_VENT.get());
            } else if (dz == -1 && (dx == -3 || dx == -1)) {
                put(world, pos, x, top, z, HorizonMaterials.SULFUR_CRUST.get());
            }
            return true;
        }

        char cell = PLAN[dz + 4].charAt(dx);
        if (cell == ' ') return false;
        floor(world, pos, x, z, h, RIM);
        if (dx < 4 && dz == 0) put(world, pos, x, RIM, z, HorizonMaterials.RED_SHALE.get());
        // Recess the roof on the creek side so the white lip stays visible from below.
        if (cell == '.' && dx < 2) {
            for (int y = RIM + 1; y <= Math.max(h, RIM + 3); y++) put(world, pos, x, y, z, Blocks.AIR);
            return true;
        }
        int roof = RIM + 4 + Math.min(3, dx / 3) + (int) Math.round(noise * 2);
        for (int y = RIM + 1; y <= Math.max(roof, RIM + 4); y++) {
            var block = y == RIM + 3 + (int) Math.round(noise) ? Blocks.ORANGE_TERRACOTTA : HorizonMaterials.RED_SHALE.get();
            if (y <= RIM + 3) {
                block = switch (cell) {
                    case 'F' -> HorizonMaterials.STONEWOOD.get();
                    case 'L' -> HorizonTrees.Species.EMBERTHORN.log.get();
                    case 'A' -> y == RIM + 2 ? Pyrion.GLOW_AMBER.get() : HorizonMaterials.SINTER.get();
                    case 'S' -> y <= RIM + 2 ? HorizonMaterials.SULFUR_CRUST.get() : Blocks.AIR;
                    case '.', 'V' -> Blocks.AIR;
                    default -> block;
                };
            }
            put(world, pos, x, y, z, block);
        }
        // From the creek the amber is above the last riser. The seam descends toward the hot fork.
        if (dx == 4 && dz == 0) {
            put(world, pos, x, RIM + 3, z, Pyrion.GLOW_AMBER.get());
            put(world, pos, x, RIM + 2, z, HorizonMaterials.SULFUR_CRUST.get());
        } else if (dx == 5 && dz == -1) {
            put(world, pos, x, RIM + 1, z, HorizonMaterials.SULFUR_CRUST.get());
        }
        if (cell == 'V') put(world, pos, x, RIM, z, HorizonMaterials.STEAM_VENT.get());
        return true;
    }

    // Broken ribs frame the pool from opposite banks. Leave the creek and the approach open.
    static void bank(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int h, double noise, long hash) {
        int dz = z - SPRING;
        if (Math.abs(dz) < 9) return;
        int along = dz < 0 ? dz + 17 : dz - 20;
        double across = x - (dz < 0 ? -696 : -736) + .42 * along;
        if (Math.abs(across) > 9 || Math.abs(along) > 14) return;
        double fold = ForestFloor.noise(world.getSeed() ^ 0x361aL, x, z, 5);
        double mass = 1 - Math.hypot(across / 6, along / 10.0) + .24 * fold + .16 * noise;
        if (mass <= 0) return;
        int height = (int) (mass * (dz < 0 ? 5 : 4));
        for (int y = 1; y <= height; y++) {
            var rock = y == 2 ? Blocks.ORANGE_TERRACOTTA : HorizonMaterials.RED_SHALE.get();
            if (y == height && mass > .62) rock = Blocks.BASALT;
            put(world, pos, x, h + y, z, rock);
        }
        if (mass < .62 && (hash & 7) < 2) {
            var spike = HorizonMaterials.SUN_SPIKE.get().defaultBlockState();
            pos.set(x, h + height + 1, z);
            if (world.isEmptyBlock(pos) && spike.canSurvive(world, pos)) {
                put(world, pos, x, h + height + 1, z, HorizonMaterials.SUN_SPIKE.get());
            }
        }
    }

    private static void floor(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int h, int top) {
        for (int y = Math.min(h, top - 2); y <= top; y++) {
            put(world, pos, x, y, z, HorizonMaterials.SINTER.get());
        }
    }
}

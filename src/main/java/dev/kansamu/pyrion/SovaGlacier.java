package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;

import static dev.kansamu.pyrion.Horizons.put;
import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** The two arms share a scoured blue channel, broken pressure ridges and sheltered snow pockets. */
final class SovaGlacier {
    private SovaGlacier() {}

    static double interior(int x, int z) {
        double edge = Math.min(RegionMap.outer(x, z), RegionMap.forestWest(z) - x);
        edge = Math.min(edge, Math.min(-RegionMap.shore(x, z), -RegionMap.thermal(x, z)));
        return fade(Math.min(edge, z - RegionMap.snowline(x)), 64, 112);
    }

    static boolean exposed(WorldGenLevel world, int x, int z, int y, double drift) {
        double weight = interior(x, z);
        boolean crag = y > 107 && drift < -.16;
        if (weight == 0) return crag;
        double lee = ForestFloor.noise(world.getSeed() ^ 0x5f18L, x, z, 39);
        double wind = fade(y, 77, 141) - .36 * lee - .42 * drift;
        double original = crag ? .2 : -.2;
        return (1 - weight) * original + weight * (wind - .78) > 0;
    }

    static void margin(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int y,
                       double river, double drift, long key, double weight) {
        double lee = ForestFloor.noise(world.getSeed() ^ 0x5f18L, x, z, 39);
        double seam = river + 4 * drift - 6 * lee;
        if (river < 13) {
            if (seam < 5 + 2 * lee - 18 * (1 - weight)) put(world, pos, x, y, z, Blocks.BLUE_ICE);
            return;
        }

        // Thrust sheets rise in groups. Their broken tips leave gaps to the cedar banks.
        double pressure = fade(lee + .55 * drift, .05, .84) * fade(river, 15, 20);
        double ridge = Math.max(0, 1 - Math.abs(seam - 19) / 5);
        // A quiet pool preserves the older submerged tree and the approach to the cleft.
        double pool = weight * fade(Math.hypot(x + 1240, z - 1560), 12, 29);
        int rise = (int) (pressure * ridge * pool * (10 + (key & 3)));
        boolean amber = drift > .18 && (key & 7) == 0;
        if (rise > 0) {
            for (int dy = 1; dy <= rise; dy++) {
                var layer = (dy + (int) (4 * drift)) % 4 == 0 ? Pyrion.BANDED_ICE.get() : Blocks.BLUE_ICE;
                put(world, pos, x, y + dy, z, layer);
            }
            if (rise >= 3 && drift > -.1) put(world, pos, x, y + rise + 1, z, Blocks.SNOW_BLOCK);
        }
        if (amber) {
            put(world, pos, x, y + Math.min(1, rise), z, Pyrion.RESIN_ICE.get());
        } else if (rise == 0 && river > 22 && y < 97) {
            // The same snow islands that take bells also accept the existing cedar stands.
            double shelter = lee + .65 * drift + .05 * (river - 32) - .02 * (y - 68);
            if (shelter * pool > .16) {
                put(world, pos, x, y, z, Blocks.SNOW_BLOCK);
                if (shelter > .48 && (key & 7) == 2) {
                    put(world, pos, x, y + 1, z, HorizonMaterials.RIME_BELL.get());
                }
            } else if (shelter * pool < -.7 && river > 28) {
                put(world, pos, x, y, z, Pyrion.FROST_GNEISS.get());
            }
        }
    }
}

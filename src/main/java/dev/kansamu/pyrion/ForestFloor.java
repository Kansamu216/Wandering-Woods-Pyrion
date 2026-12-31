package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Continuous across chunk boundaries. Never queries terrain in a neighbouring chunk. */
final class ForestFloor {
    private ForestFloor() {}

    private static double corner(long seed, int x, int z) {
        return (RootWalk.siteKey(seed, x, z) >>> 11) * 0x1.0p-52 - 1;
    }

    static double noise(long seed, double x, double z, double scale) {
        double u = (x * .8 + z * .6) / scale;
        double v = (z * .8 - x * .6) / scale;
        int i = Mth.floor(u), j = Mth.floor(v);
        double a = Mth.smoothstep(u - i), b = Mth.smoothstep(v - j);
        return Mth.lerp(b, Mth.lerp(a, corner(seed, i, j), corner(seed, i + 1, j)),
                Mth.lerp(a, corner(seed, i, j + 1), corner(seed, i + 1, j + 1)));
    }

    static double drift(long seed, int x, int z) {
        double wet = noise(seed ^ 0x5af44L, x, z, 15);
        double pocket = noise(seed ^ 0x80bbL, x + 3 * wet, z - 2 * wet, 4.6);
        return .55 * wet + .85 * pocket + .27 * noise(seed ^ 0xf44L, x, z, 2.1);
    }

    // The low layer continues through the gaps between flowering drifts. Its wider
    // patches run from dry grass through fern beds to cushions of moss.
    static double bed(long seed, int x, int z) {
        return noise(seed ^ 0xe79abL, x, z, 7.6);
    }

    static double canopy(long seed, int x, int z) {
        double margin = WoodlandAtlas.fade(RegionMap.interior(x, z), 6, 32) * VeyraRelief.openness(x, z);
        double patch = noise(seed ^ 0x9217L, x, z, 39) + .48 * noise(seed ^ 0x49a2L, x, z, 16);
        double density = WoodlandAtlas.fade(patch, -.60, .19);
        if (density >= .7 || margin == 0) return margin * density;
        // Let tree lines continue over the shoulders beyond the riverbank stands. Keep meadow
        // and lookout clearings, and leave the very driest pockets open between ridges.
        double edge = WoodlandAtlas.sample(x, z, 0).toWater();
        double shoulder = WoodlandAtlas.fade(edge, 43, 76) * (1 - WoodlandAtlas.fade(edge, 108, 158));
        double fill = .7 * shoulder * WoodlandAtlas.fade(patch, -1.03, -.18);
        return margin * Math.max(density, fill);
    }

    static boolean grows(long seed, int x, int z, WorkshopTrees tree) {
        double density = canopy(seed, x, z);
        double group = noise(seed ^ 0x742aL, x, z, 51);
        if (tree == WorkshopTrees.COPPERPINE || tree == WorkshopTrees.INKPLUME) density *= .7 + group * .45;
        if (tree == WorkshopTrees.HONEYPLUM || tree == WorkshopTrees.BANNERFIG) density *= .8 - group * .36;
        return (RootWalk.siteKey(seed ^ 0xa92L, x,z) >>> 11) * 0x1.0p-53 < density;
    }

    static double bloomChance(double drift) {
        return .17 * WoodlandAtlas.fade(drift, .28, .80);
    }

    // A dry clearing has an open middle and a narrow band of russet fronds.
    // The wet edge keeps the original upper bound on plants per column.
    static double pocketDensity(double moisture, double density) {
        double fill = WoodlandAtlas.fade(moisture, .05, .65);
        return density * (.32 + .68 * fill);
    }

    static Block pocketCover(double bed, double moisture, long key) {
        int fleck = (int) (key >>> 32) & 7;
        if (moisture < .26) return bed < -.3 && fleck < 2
                ? ForestFlora.RUST_FROND.block.get() : Blocks.SHORT_GRASS;
        if (moisture > .75 && bed > .18 && fleck < 3) return WorkshopTrees.FAN_FERN.get();
        return groundCover(bed, key, false);
    }

    static Block groundCover(double bed, long key, boolean soft) {
        // Both plants pass TrailGrade.clear if the neighbouring fig is laid out later.
        if (soft) return bed < .06 ? Blocks.SHORT_GRASS : Blocks.FERN;
        int fleck = (int) (key >>> 24) & 7;
        if (bed > .33) return fleck < 6 ? Blocks.MOSS_CARPET : Blocks.FERN;
        if (bed > -.18) return fleck < 2 ? WorkshopTrees.FAN_FERN.get() : Blocks.FERN;
        return fleck == 0 ? Blocks.FERN : Blocks.SHORT_GRASS;
    }

    static void cover(WorldGenLevel world, BlockPos pos, Block accent, double density) {
        if (!world.isEmptyBlock(pos)) return;
        long seed = world.getSeed();
        int x = pos.getX(), z = pos.getZ();
        double patch = drift(seed, x, z);
        long key = RootWalk.siteKey(seed ^ 0x6715L, x, z);
        double roll = (key >>> 11) * 0x1.0p-53;
        if (roll >= density * (.23 + .13 * patch)) return;
        Block plant = roll < density * bloomChance(patch) ? accent : groundCover(bed(seed, x, z), key, false);
        var state = plant.defaultBlockState();
        if (state.canSurvive(world, pos)) world.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }
}

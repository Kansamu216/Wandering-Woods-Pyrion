package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.DensityFunction;

import static dev.kansamu.pyrion.Horizons.put;
import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** The pale, winding scree below the hanging orchard. Only the central tread is graded. */
final class ElanTrail {
    static final int WINDOW = -504;
    private ElanTrail() {}

    static int z(int x) {
        double d = x - ElanRootway.X;
        return ElanRootway.ENTRY_Z + (int)Math.round(3 * Math.sin(d / 9) + 2 * Math.sin(d / 5));
    }

    // Sample the same four-block density lattice as ForestRelief. Limit the change
    // between successive saddles without consulting a partially decorated neighbour.
    static int floor(ServerLevel world, int x) {
        var density = world.getChunkSource().randomState().router().finalDensity();
        int prior = 0;
        for (int px = ElanRootway.X; px <= WINDOW; px += 16) {
            int pz = (z(px) + 2) & ~3;
            var sample = new DensityFunction.SinglePointContext(px, 0, pz);
            int terrain = Mth.clamp(Mth.floor(8 * density.compute(sample)), 64, 116);
            if (px == ElanRootway.X) {
                prior = terrain;
                continue;
            }
            int next = Mth.clamp(terrain, prior - 16, prior + 16);
            if (x <= px) return prior + Math.round((next - prior) * (x - px + 16) / 16f);
            prior = next;
        }
        return prior;
    }

    // The second landing sits inside the west tooth in some seeds. Recess its
    // underside towards the spring, keeping the pool and spring roof intact.
    static int gallery(ServerLevel world, int x, int z, int bottom, int top, double drift, double noise) {
        if (x < -590 || x > -556 || z < 24 || z > 50) return bottom;
        double axis = 38 - 2 * fade(x, -583, -574) + 1.2 * drift;
        double bank = 1 - fade(Math.abs(z - axis), 3.4, 9 + noise);
        double depth = bank * fade(x, -590, -582) * (1 - fade(x, -570, -556));
        if (depth <= 0) return bottom;
        int foot = floor(world, ElanRootway.X);
        int deck = foot + 2 * (151 - foot) / 3;
        int arch = Math.min(top - 8, deck + 12 + (int)(3 * noise + 2 * drift));
        return Math.max(bottom, (int)Math.round(Mth.lerp(depth, bottom, arch)));
    }

    // Follow the underside of each tooth rather than hanging a level curtain.
    // Leave the fall itself and the old windplum's pendant roots in open air.
    static void overhang(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int bottom,
                         double noise, long hash) {
        double radius = Math.hypot(x + 574, z - 36);
        if (radius < 2 || radius > 25 || Math.hypot(x + 568, z - 40) < 5) return;
        double seam = ForestFloor.noise(world.getSeed() ^ 0xf73aL, x, z, 4);
        double wet = 1 - fade(radius, 4, 25) + .48 * seam + .23 * noise;
        if (wet < .65) return;
        put(world, pos, x, bottom, z, Blocks.MOSS_BLOCK);
        double crack = seam + .34 * Math.sin(.86 * z + .31 * x + 2 * noise);
        if (wet > .94 && crack > .22) {
            int length = 1 + (int)(4 * fade(wet, .94, 1.55));
            for (int i = 1; i <= length; i++) put(world, pos, x, bottom - i, z, HorizonMaterials.SKY_ROOT.get());
            bottom -= length;
        }
        if ((hash & 3) == 0 && world.isEmptyBlock(pos.set(x, bottom - 1, z))) {
            put(world, pos, x, bottom - 1, z, Blocks.HANGING_ROOTS);
        }
    }

    static int grade(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int pz, int h, double noise, long hash) {
        int sampleX = Mth.clamp(x, ElanRootway.X, WINDOW);
        double distance = Math.hypot(x - sampleX, pz - z(sampleX));
        double spray = Math.hypot(.8 * (x + 574), pz - 36);
        if (distance > 23 && spray > 31) return h;

        double blend = fade(distance, 1, 5.5 + 1.5 * noise);
        if (blend < 1) {
            int y = (int)Math.round(Mth.lerp(blend, floor(world.getLevel(), sampleX), h));
            for (int level = h + 1; level < y; level++) put(world, pos, x, level, pz, Pyrion.WIND_TUFF.get());
            for (int level = y + 1; level <= Math.max(h, 62); level++) put(world, pos, x, level, pz, Blocks.AIR);
            h = y;
            put(world, pos, x, h, pz, (hash & 3) == 0 ? Blocks.TUFF : Pyrion.WIND_TUFF.get());
        }
        if (distance <= 1 || h < 63 || spray < 1 || !world.isEmptyBlock(pos.set(x, h + 1, pz))) return h;

        // The spray fan spreads along the hollow. Higher banks retain scattered turf
        // and then give way to exposed tuff, with breaks along the prevailing wind.
        double hollow = ForestFloor.noise(world.getSeed() ^ 0x19ebL, x, pz, 15);
        double tuft = ForestFloor.noise(world.getSeed() ^ 0xa348L, x * .78, pz, 3.7);
        double basin = 1 - fade(spray, 4, 26 + 5 * hollow);
        double bank = 1 - fade(distance, 4, 18 + 5 * noise);
        double shelter = Math.max(basin, bank) * (1 - fade(x, WINDOW, WINDOW + 7));
        double moisture = shelter * (.61 + .44 * basin + .23 * hollow + .26 * noise + .24 * tuft)
                - .36 * fade(h, 73, 98);
        double roll = (hash >>> 11) * 0x1.0p-53;
        if (moisture < .12 + .16 * roll) {
            if (distance > 4 && shelter > .18 && tuft < -.5) {
                put(world, pos, x, h, pz, noise > 0 ? Blocks.TUFF : Blocks.ANDESITE);
            }
            return h;
        }

        Block soil = moisture > .69 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
        if (tuft < -.38 && moisture > .42) soil = Blocks.ROOTED_DIRT;
        put(world, pos, x, h, pz, soil);

        // Low spots carry the taller clumps. Keep both the winding tread and the
        // direct view from the forest to the pennant and waterfall open.
        double lane = 44 + .04 * (x + 584);
        double waterline = 36 + .16 * (x + 574);
        boolean open = distance <= 3 || Math.abs(pz - lane) < 2 || Math.abs(pz - waterline) < 2;
        double crown = tuft + .55 * moisture + .14 * noise;
        if (!open && crown > .65 && spray > 3) {
            var leaves = moisture > .62 ? WorkshopTrees.CLOUDCROWN.leaves.get() : HorizonTrees.Species.WINDPLUM.leaves.get();
            var state = leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            int height = 1 + (int)(2.8 * fade(crown, .72, 1.39));
            for (int dy = 1; dy <= height; dy++) {
                if (!world.isEmptyBlock(pos.set(x, h + dy, pz))) break;
                world.setBlock(pos, state, Block.UPDATE_CLIENTS);
            }
        } else if (roll < .76 * fade(moisture, .19, .81)) {
            Block plant = moisture > .65 ? WorkshopTrees.FAN_FERN.get() : Blocks.SHORT_GRASS;
            if (basin > .36 && tuft < -.14) plant = ForestFlora.RAIN_CUP.block.get();
            if (basin < .36 && tuft > .29 && (hash & 3) == 0) plant = ForestFlora.CREAM_STAR.block.get();
            if (plant.defaultBlockState().canSurvive(world, pos.set(x, h + 1, pz))) put(world, pos, x, h + 1, pz, plant);
        }
        return h;
    }
}

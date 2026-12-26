package dev.kansamu.pyrion;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/** Chunk-local sampling of the same seeded rock field on both sides of every seam. */
final class CavernRelief {
    private static final double CORE = .68;
    private final UndergroveFeature.Slice slice;
    private final SimplexNoise erosion;
    private final BlockState slate = Pyrion.DUSK_SLATE.get().defaultBlockState();
    private final BlockState stone = Pyrion.CREEKSTONE.get().defaultBlockState();
    private final BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();
    private final BlockState crystal = Pyrion.RING_BLOOM.get().defaultBlockState();

    CavernRelief(UndergroveFeature.Slice slice) {
        this.slice = slice;
        erosion = new SimplexNoise(RandomSource.create(slice.world.getSeed() ^ 0xB4531L));
    }

    // A folded seam can reappear on the other side of the chamber at the same elevation.
    BlockState stratum(int y, double tilt) {
        double band = y + tilt;
        double seam = band - 23 * Math.floor(band / 23);
        if (seam < 3.5) return stone;
        return seam < 8 ? Blocks.TUFF.defaultBlockState() : slate;
    }

    double tilt(int x, int z) {
        return .13 * x - .08 * z + 5 * erosion.getValue(x * .024, z * .024);
    }

    private double strength(int x, int z, Underwood.Column cave) {
        if (cave.roof() - cave.floor() < 12 || Math.hypot(x - Underwood.TREE_X, z - Underwood.TREE_Z) < 11
                || Math.hypot(x - Underwood.SINK_X, z - Underwood.SINK_Z) < 10
                || x >= 68 && Math.abs(z - 205) < 6 || Math.hypot(x + 104, z - 232) < 23
                || Underwood.faultDistanceSq(x, z) <= 9) return -1;
        double swell = erosion.getValue(x * .032 + 61, z * .032);
        double chip = erosion.getValue(x * .115, z * .115);
        double buttress = .81 * cave.wall() + swell * .76 + chip * .12;
        // Leave the channel navigable and keep the crossing clear even at low ceilings.
        if (cave.floor() < Underwood.WATER + 1) buttress -= .56;
        if (x >= -169 && x <= 82 && Math.abs(z - Underwood.bridgeZ(x)) <= 6) buttress -= .58;
        // Pull the buttresses back from each alcove but retain a broken rim.
        buttress -= .94 * LuminousFungi.clearing(x, z);
        buttress -= DeepWonders.clearance(x, z);
        return buttress;
    }

    // Check the mathematical neighbour, never a partially generated adjacent chunk.
    private boolean besideCore(int x, int z) {
        for (Direction face : Direction.Plane.HORIZONTAL) {
            int px = x + face.getStepX(), pz = z + face.getStepZ();
            if (strength(px, pz, slice.column(px, pz)) >= CORE) return true;
        }
        return false;
    }

    private boolean outcrop(int x, int y, int z, int floor, int roof, double buttress, double tilt) {
        if (buttress >= CORE) return true;
        int toe = y - floor, cap = roof - y;
        double end = Math.max(0, 1 - Math.min(toe / 15.0, cap / 24.0));
        double foot = Math.max(0, 1 - Math.min(toe, cap) / 5.0);
        double mass = buttress + .39 * end * end + .34 * foot;
        if (mass < .33) return false;
        double rough = erosion.getValue(x * .071, y * .057, z * .071);
        double lip = erosion.getValue(x * .04, (y + tilt) * .22, z * .04);
        return mass + .26 * rough + .10 * lip > .69;
    }

    void shape(int x, int z, Underwood.Column cave, boolean wet, RandomSource random) {
        int floor = cave.floor(), roof = cave.roof();
        double buttress = strength(x, z, cave);
        if (buttress < -.18) return;
        double tilt = tilt(x, z);
        double chip = erosion.getValue(x * .115, z * .115);
        boolean mineral = Underwood.rockFace(x, z);
        boolean lateral = buttress >= CORE || buttress > .22 && besideCore(x, z);
        // The lower shoulder spreads out into benches at the feet of tall crags. Leave
        // the waterline open, and taper the height down towards the central floor.
        int bench = floor;
        if (buttress > .22 && floor > Underwood.WATER + 2 && roof - floor > 36) {
            double rise = Math.min((roof - floor) * .38, wet ? 19 : 31);
            bench += (int) ((rise + 3 * chip) * WoodlandAtlas.fade(buttress, .22, CORE));
        }
        // In free space only the continuous runs growing down and up from the shell survive.
        int ceiling = roof;
        while (!lateral && ceiling > floor + 1 && outcrop(x, ceiling - 1, z, floor, roof, buttress, tilt)) ceiling--;
        int solidTop = floor;
        for (int y = floor + 1; y < roof; y++) {
            if (!lateral && y > solidTop + 1 && y < ceiling) y = ceiling;
            if (y >= roof) break;
            boolean rock = y <= bench || y >= ceiling || outcrop(x, y, z, floor, roof, buttress, tilt);
            if (rock) {
                if (y - solidTop > 4 && y > Underwood.WATER + 3) {
                    if (mineral && chip > .56 && random.nextInt(6) == 0) {
                        slice.set(x, y - 1, z, crystal.setValue(AmethystClusterBlock.FACING, Direction.DOWN));
                    } else if (!mineral && chip > .1 && random.nextInt(wet ? 3 : 7) == 0) {
                        slice.drape(x, y, z, Math.min(y - solidTop - 3, 2 + random.nextInt(9)), chip > .52);
                    }
                }
                var rockState = stratum(y, tilt);
                if (mineral && rockState == stone && erosion.getValue(x * .071, y * .057, z * .071) > .48) {
                    rockState = Blocks.CALCITE.defaultBlockState();
                }
                slice.set(x, y, z, rockState);
                solidTop = y;
            } else if (solidTop == y - 1 && solidTop > floor && y > Underwood.WATER && roof - y > 1) {
                double mat = chip * .35 + erosion.getValue(x * .071, y * .057, z * .071);
                if (mineral && mat > .62 && random.nextInt(5) == 0) {
                    slice.set(x, y, z, crystal.setValue(AmethystClusterBlock.FACING, Direction.UP));
                } else if (!mineral && mat > (wet ? -.35 : .1)) {
                    slice.set(x, y - 1, z, moss);
                    if (random.nextFloat() < .16 + .51 * mat)
                        slice.set(x, y, z, understory(x, y - 1, z, wet, cave.shore(), mat, random));
                }
            }
        }
    }

    BlockState understory(int x, int y, int z, boolean wet, boolean shore, double cover, RandomSource random) {
        // Species changes more slowly than coverage. Only the hearts of beds carry bright growth.
        double colony = erosion.getValue(x * .045 + 21, z * .045 - y * .021);
        if (wet && colony > .16 && cover > .36 && random.nextInt(3) == 0) {
            int age = cover > .72 ? 2 : cover > .54 ? 1 : 0;
            return Pyrion.LANTERN_BED.get().defaultBlockState().setValue(GroveCutting.AGE, age);
        }
        if (shore && y < -44) {
            // Warm patches on the upper ledges give way to pale light at the waterline.
            if (y <= Underwood.WATER + 7 && colony < -.28 && cover > .3 && random.nextInt(3) == 0)
                return ForestFlora.MOON_CORAL.block.get().defaultBlockState();
            if (colony > -.18) return Pyrion.CUPLEAF.get().defaultBlockState();
        } else if (colony < -.32) {
            if (cover > .55 && random.nextInt(4) == 0) return Pyrion.ROOT_BLOOM.get().defaultBlockState();
            return Pyrion.CUPLEAF.get().defaultBlockState();
        }
        return WorkshopTrees.FAN_FERN.get().defaultBlockState();
    }

    double patch(int x, int z) {
        return erosion.getValue(z * .065, -x * .065) + .38 * erosion.getValue(x * .18, z * .18);
    }
}

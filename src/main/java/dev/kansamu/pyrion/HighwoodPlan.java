package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

/** Fixed story sites and their terrain envelopes, in world blocks except for the structure start. */
final class HighwoodPlan {
    static final BlockPos ARRIVAL = new BlockPos(0, 76, 0);
    static final ChunkPos CREEK = new ChunkPos(2, 21);
    static final int CREEK_X = CREEK.getMiddleBlockX();
    static final int CREEK_Z = CREEK.getMiddleBlockZ();
    static final int TRAIL_END = 316;
    static final int INLET_Z = CREEK_Z;
    static final int FIRST_BEND = 389;

    private HighwoodPlan() {}

    static boolean conflictsWithPit(int x, int z) {
        return RegionMap.interior(x, z) < 32 || Math.hypot(x - FigSite.ARCH.getX(), z - FigSite.ARCH.getZ()) < 54
                || ForestSanctuary.near(x,z,38) || WoodlandAtlas.headwater(x, z, 36, 49) > .1
                || onRoad(x, z, 48) || CrownStone.within(x, z, 58);
    }

    static int roadX(int z) {
        double t = Mth.clamp((z - ARRIVAL.getZ()) / (TRAIL_END - ARRIVAL.getZ() - 20.0), 0, 1);
        double axis = Mth.lerp(t * t * (3 - 2 * t), (double) ARRIVAL.getX(), CREEK_X);
        return (int) Math.round(axis + 24 * Math.sin(t * Math.PI * 3) * Math.sin(t * Math.PI));
    }

    static boolean onRoad(int x, int z, int margin) {
        return z >= ARRIVAL.getZ() - margin && z <= TRAIL_END + margin && Math.abs(x - roadX(z)) <= margin;
    }

    /** The terrain corridor is independent of local noise along its centre. */
    static int pathY(int z) {
        return (int) Math.ceil(grade(roadX(z), z, ARRIVAL.getY()));
    }

    static double grade(int x, int z, double natural) {
        if (z < ARRIVAL.getZ() - 60 || z > TRAIL_END + 60) return natural;
        double distance = Math.hypot(x - roadX(z), Math.max(0, Math.max(ARRIVAL.getZ() - z, z - TRAIL_END)));
        if (distance >= 60) return QuarryTrail.grade(x, z, natural);
        if (z >= ResinBend.START && z <= ResinBend.END) {
            double sideDistance = Math.abs(x - ResinBend.x(z));
            double influence = (1 - WoodlandAtlas.fade(sideDistance, 7, 22))
                    * WoodlandAtlas.fade(z, ResinBend.START, ResinBend.START + 5)
                    * (1 - WoodlandAtlas.fade(z, ResinBend.END - 5, ResinBend.END));
            distance = Mth.lerp(influence, distance, Math.min(distance, 7));
        }
        double along = z - ARRIVAL.getZ();
        double start = ARRIVAL.getY() - 0.5;
        double gate = 70.5;
        double track = Mth.lerp(along / (TRAIL_END - ARRIVAL.getZ()), start, gate)
                + 3 * Math.sin(along / 26) + 2 * Math.sin(along / 14);
        // Keep the two resin pockets and the mineral outcrop on a common forest shelf.
        double shelf = WoodlandAtlas.fade(z, ResinBend.MID - 12, ResinBend.MID - 5)
                * (1 - WoodlandAtlas.fade(z, ResinBend.MID + 5, ResinBend.MID + 12));
        track = Mth.lerp(shelf, track, ARRIVAL.getY() - 0.5);
        // Keep the walk level while letting the forest rise close to its sides.
        double hillside = WoodlandAtlas.fade(z, -36, 12) * (1 - WoodlandAtlas.fade(z, 212, 286));
        double shoulder = Mth.lerp(hillside, 60, 30 + 6 * Math.sin(z / 21.0));
        double surface = Mth.lerp(WoodlandAtlas.fade(distance, 7, shoulder), track, natural);
        // Keep the walk and its markers stable, but break the parallel contour steps on both sides.
        // Fade at both ends of the bank, and keep its offset small next to pre-existing terrain.
        if (distance > 5 && distance < shoulder && z < TRAIL_END) {
            double mask = WoodlandAtlas.fade(distance, 5, 12)
                    * (1 - WoodlandAtlas.fade(distance, shoulder * .63, shoulder));
            if (z >= ResinBend.START - 5 && z <= ResinBend.END + 5) {
                mask *= WoodlandAtlas.fade(Math.abs(x - ResinBend.x(z)), 7, 14);
            }
            mask *= 1 - WoodlandAtlas.fade(z, TRAIL_END - 20, TRAIL_END);
            double undulation = 1.7 * ForestFloor.noise(0x183fL, x, z, 9)
                    + .65 * ForestFloor.noise(0x77a1L, x, z, 4.6);
            surface += mask * Mth.clamp(undulation + (natural - track) * .035, -1.8, 1.8);
        }
        double clearing = Math.hypot(x - ARRIVAL.getX(), along);
        surface = Mth.lerp(WoodlandAtlas.fade(clearing, 11, 32), start, surface);
        if (clearing > 9 && clearing < 29 && distance > 6) {
            double skirt = WoodlandAtlas.fade(clearing, 9, 17) * (1 - WoodlandAtlas.fade(clearing, 17, 29));
            surface += skirt * WoodlandAtlas.fade(distance, 6, 12)
                    * (.62 + 1.1 * ForestFloor.noise(0x4248L, x, z, 6.8));
        }
        return QuarryTrail.grade(x, z, Mth.lerp(WoodlandAtlas.fade(z, TRAIL_END, TRAIL_END + 24), surface, natural));
    }
}

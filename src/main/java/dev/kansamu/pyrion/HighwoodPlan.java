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
        double clearing = Math.hypot(x - ARRIVAL.getX(), along);
        surface = Mth.lerp(WoodlandAtlas.fade(clearing, 11, 32), start, surface);
        return QuarryTrail.grade(x, z, Mth.lerp(WoodlandAtlas.fade(z, TRAIL_END, TRAIL_END + 24), surface, natural));
    }
}

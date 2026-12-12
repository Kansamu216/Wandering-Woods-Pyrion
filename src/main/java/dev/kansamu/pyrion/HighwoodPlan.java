package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

/** Fixed story sites and their terrain envelopes, in world blocks except for the structure start. */
final class HighwoodPlan {
    static final BlockPos ARRIVAL = new BlockPos(0, 76, 0);
    static final ChunkPos YARD = new ChunkPos(2, 21);
    static final int YARD_X = YARD.getMiddleBlockX();
    static final int YARD_Z = YARD.getMiddleBlockZ();
    static final int HALF_WIDTH = (BoatyardLayout.MAX_X + 1) / 2;
    static final int HALF_DEPTH = (BoatyardLayout.MAX_Z + 1) / 2;
    static final int NORTH = YARD_Z - HALF_DEPTH;
    static final int INLET_Z = YARD_Z + HALF_DEPTH + 17;
    static final int FLOOR = 64;
    static final int ENTRY_OFFSET = BoatyardLayout.ENTRY_Z - HALF_DEPTH;
    static final int ENTRY_HEIGHT = FLOOR + BoatyardLayout.ENTRY_Y;
    static final int FIRST_STEP = ENTRY_HEIGHT - BoatyardLayout.ENTRY_Z;

    static BlockPos arenaCenter() {
        return new BlockPos(YARD_X - HALF_WIDTH + BoatyardLayout.CENTER_X,
                FLOOR + BoatyardLayout.CENTER_Y, NORTH + BoatyardLayout.CENTER_Z);
    }

    private HighwoodPlan() {}

    static boolean secondaryYardAllowed(int x, int z) {
        long east = x - ARRIVAL.getX(), south = z - ARRIVAL.getZ();
        return east * east + south * south >= 576L * 576L;
    }

    static boolean conflictsWithPit(int x, int z) {
        return onRoad(x, z, 48) || (Math.abs(x - YARD_X) < HALF_WIDTH + 26
                && Math.abs(z - YARD_Z) < HALF_DEPTH + 26);
    }

    static int roadX(int z) {
        double t = Mth.clamp((z - ARRIVAL.getZ()) / (NORTH - ARRIVAL.getZ() - 20.0), 0, 1);
        double axis = Mth.lerp(t * t * (3 - 2 * t), (double) ARRIVAL.getX(), YARD_X);
        return (int) Math.round(axis + 24 * Math.sin(t * Math.PI * 3) * Math.sin(t * Math.PI));
    }

    static boolean onRoad(int x, int z, int margin) {
        return z >= ARRIVAL.getZ() - margin && z <= NORTH + margin && Math.abs(x - roadX(z)) <= margin;
    }

    /** The terrain corridor is independent of local noise along its centre. */
    static int pathY(int z) {
        return (int) Math.ceil(grade(roadX(z), z, ARRIVAL.getY()));
    }

    static double grade(int x, int z, double natural) {
        if (z < ARRIVAL.getZ() - 60 || z > YARD_Z + HALF_DEPTH + 32) return natural;
        int dz = z - YARD_Z;
        double edge = Math.max(Math.abs(x - YARD_X) - HALF_WIDTH - 2, Math.abs(dz) - HALF_DEPTH);
        double distance = Math.hypot(x - roadX(z), Math.max(0, Math.max(ARRIVAL.getZ() - z, z - NORTH)));
        if (distance >= 60 && edge >= 30) return QuarryTrail.grade(x, z, natural);
        if (z >= ResinBend.START && z <= ResinBend.END) {
            double sideDistance = Math.abs(x - ResinBend.x(z));
            double influence = (1 - WoodlandAtlas.fade(sideDistance, 7, 22))
                    * WoodlandAtlas.fade(z, ResinBend.START, ResinBend.START + 5)
                    * (1 - WoodlandAtlas.fade(z, ResinBend.END - 5, ResinBend.END));
            distance = Mth.lerp(influence, distance, Math.min(distance, 7));
        }
        double along = z - ARRIVAL.getZ();
        double start = ARRIVAL.getY() - 0.5;
        double gate = ENTRY_HEIGHT - 0.5;
        double track = Mth.lerp(along / (NORTH - ARRIVAL.getZ()), start, gate)
                + 3 * Math.sin(along / 26) + 2 * Math.sin(along / 14);
        // Keep the two resin pockets and the mineral outcrop on a common forest shelf.
        double shelf = WoodlandAtlas.fade(z, ResinBend.MID - 12, ResinBend.MID - 5)
                * (1 - WoodlandAtlas.fade(z, ResinBend.MID + 5, ResinBend.MID + 12));
        track = Mth.lerp(shelf, track, ARRIVAL.getY() - 0.5);
        double surface = Mth.lerp(WoodlandAtlas.fade(distance, 7, 60), track, natural);
        double clearing = Math.hypot(x - ARRIVAL.getX(), along);
        surface = Mth.lerp(WoodlandAtlas.fade(clearing, 14, 46), start, surface);
        double slip = Mth.lerp(WoodlandAtlas.fade(dz, -HALF_DEPTH + 4, HALF_DEPTH - 7), gate, FLOOR + 0.5);
        double apron = Mth.lerp(WoodlandAtlas.fade(dz, 0, HALF_DEPTH), 30.0, 15.0);
        double graded = Mth.lerp(WoodlandAtlas.fade(edge, 2, apron), slip, surface);
        // Noise cells are four blocks wide. Ease down into the first wooden step, then
        // restore the gate height at its inner landing. Keep the side walls intact.
        double centre = 1 - WoodlandAtlas.fade(Math.abs(x - YARD_X), 4, 12);
        double dip = WoodlandAtlas.fade(z, NORTH - 16, NORTH - 4)
                * (1 - WoodlandAtlas.fade(z, NORTH - 4, NORTH + 4));
        return QuarryTrail.grade(x, z, graded - centre * dip * (gate - FIRST_STEP));
    }
}

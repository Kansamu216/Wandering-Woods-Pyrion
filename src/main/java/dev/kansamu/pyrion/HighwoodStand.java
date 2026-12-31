package dev.kansamu.pyrion;

/** Seeded at block coordinates so both sides of a chunk edge sample the same stand. */
record HighwoodStand(double rise, double evergreen) {
    static final HighwoodStand ORIGINAL = new HighwoodStand(0, 0);

    static HighwoodStand at(long seed, int x, int z) {
        if (RegionMap.interior(x, z) < 20 || HighwoodPlan.onRoad(x, z, 16)
                || QuarryTrail.near(x, z, 16) || ResinBend.near(x, z, 16)
                || CrownStone.within(x, z, 40) || ForestSanctuary.near(x, z, 18)
                || Math.abs(x - WoodlandArch.X) <= 24 && Math.abs(z - WoodlandArch.Z) <= 24
                || Math.abs(x - FigSite.ARCH.getX()) <= 32 && Math.abs(z - FigSite.ARCH.getZ()) <= 32
                || WoodlandBrook.corridor(x, z)) return ORIGINAL;

        double shoulder = ForestFloor.noise(seed ^ 0x29bc1L, x, z, 34)
                + .38 * ForestFloor.noise(seed ^ 0xe5a7L, x, z, 13);
        double mix = ForestFloor.noise(seed ^ 0x742aL, x, z, 51)
                + .48 * ForestFloor.noise(seed ^ 0x139dL, x, z, 21);
        return new HighwoodStand(2 * WoodlandAtlas.fade(shoulder, -.84, .84) - 1,
                2 * WoodlandAtlas.fade(mix, -.81, .81) - 1);
    }

    // Preserve the original random spread within each cohort. Low skirts retain headroom under the limbs.
    int height(int original, int minimum, int amplitude) {
        return Math.max(minimum, original + (int) Math.round(amplitude * rise));
    }

    double cover() {
        return 1 + (rise < 0 ? .24 : .10) * rise;
    }

    boolean grows(long seed, int x, int z, WorkshopTrees tree) {
        boolean original = ForestFloor.grows(seed, x, z, tree);
        if (tree == WorkshopTrees.BANNERFIG) {
            // Eight fig attempts precede the two pine and two inkplume attempts in highwood.
            double thin = Math.max(0, evergreen) * .28 + Math.max(0, -rise) * .10;
            return original && roll(seed, x, z) >= thin;
        }
        if (tree == WorkshopTrees.COPPERPINE || tree == WorkshopTrees.INKPLUME) {
            if (original) return roll(seed, x, z) >= Math.max(0, -evergreen) * .20;
            // Only recover rejected candidates within the existing forest envelope.
            return evergreen > 0 && roll(seed, x, z) < .65 * evergreen * ForestFloor.canopy(seed, x, z);
        }
        return original;
    }

    private static double roll(long seed, int x, int z) {
        return (RootWalk.siteKey(seed ^ 0xebb1L, x, z) >>> 11) * 0x1.0p-53;
    }
}

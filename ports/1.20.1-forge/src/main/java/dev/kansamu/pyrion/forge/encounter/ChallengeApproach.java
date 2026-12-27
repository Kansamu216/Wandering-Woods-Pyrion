package dev.kansamu.pyrion.forge.encounter;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Each column is independent, even where the glade and court share a chunk. */
final class ChallengeApproach {
    private static final int SHAFT_Z = 32;
    private static final int RAMP_END = 44;

    private ChallengeApproach() {}

    interface Column {
        void set(int y, Block block);

        default void fill(int low, int high, Block block) {
            for (int y = low; y <= high; y++) set(y, block);
        }
    }

    static int reach(ChallengeSite site) {
        return switch (site) {
            case STAG -> RAMP_END;
            case GOLEM -> SHAFT_Z + 5;
            default -> site.radius + 5;
        };
    }

    static void place(ChallengeSite site, int x, int z, int surface, int sea, Column out) {
        int r2 = x * x + z * z;
        boolean inside = r2 <= site.radius * site.radius;
        int floor = site.center.getY() - 1;
        if (site.water()) {
            if (r2 <= reach(site) * reach(site)) bay(site, x, z, r2, inside, surface, sea, out);
        } else if (site == ChallengeSite.STAG) {
            boolean east = x > 0 && x <= RAMP_END && Math.abs(z) <= 2;
            boolean south = z > 0 && z <= 26 && Math.abs(x) <= 2;
            // Cut an uphill exit into a tall western bank only where there is terrain.
            boolean west = x < -site.radius && x >= -RAMP_END && Math.abs(z) <= 2 && surface > floor + 1;
            if (!inside && !east && !south && !west) return;
            // CrownGlade opens the canopy. Meet sea level on the low side of the clearing.
            if (east) floor -= Math.max(0, x - site.radius);
            if (west) floor = Math.min(surface - 1, floor - x - site.radius);
            out.fill(Math.max(sea - 2, Math.min(surface, floor - 1)), floor - 1, Blocks.DIRT);
            Block ground = Blocks.MOSS_BLOCK;
            if (z == 0 && x != 0 || south && x == 0) {
                ground = (x + z) % 6 == 0 ? PyrionForgeRegistries.GLOW_AMBER.get()
                        : PyrionForgeRegistries.CREEKSTONE.get();
            }
            out.set(floor, ground);
            if (r2 == 0) out.set(floor + 1, site.block());
            out.fill(floor + (r2 == 0 ? 2 : 1), Math.max(surface - 1, floor + 6), Blocks.AIR);
        } else if (inside || z == 26 && Math.abs(x) <= 1) {
            // ForgeCourt's south copper spoke leads directly to the offset seal.
            Block tile = PyrionForgeRegistries.DUSK_SLATE.get();
            if (x == 0 && z > 0) tile = z % 6 == 0 ? PyrionForgeRegistries.GLOW_AMBER.get()
                    : Blocks.WAXED_EXPOSED_CUT_COPPER;
            out.set(floor, tile);
            boolean seal = x == 0 && z == site.seal.getZ() - site.center.getZ();
            if (seal) out.set(floor + 1, site.block());
            out.fill(floor + (seal ? 2 : 1), floor + 10, Blocks.AIR);
        } else {
            stair(x, z - SHAFT_Z, floor, surface, out);
        }
    }

    // Undergrove's winding shelf, enclosed against Forge aquifers. Ten turns put both
    // landings on the north face. Leave four blocks clear so every step works uphill too.
    private static void stair(int x, int z, int bottom, int surface, Column out) {
        int ring = Math.max(Math.abs(x), Math.abs(z));
        if (ring > 5 || ring < 2) return;
        int top = ChallengeSite.STAG.center.getY() - 1;
        boolean door = z == -5 && Math.abs(x) <= 1;
        int phase = Math.floorMod((int)Math.round(Math.atan2(x, -z) * 6 / Math.PI), 12);
        Block rock = PyrionForgeRegistries.CREEKSTONE.get();
        for (int y = bottom; y <= top + 5; y++) {
            Block block = rock;
            if (door) {
                if (y == top || y == bottom) block = PyrionForgeRegistries.GLOW_AMBER.get();
                else if (y > top || y <= bottom + 4) block = Blocks.AIR;
            } else if (ring == 3 || ring == 4) {
                int rise = Math.floorMod(y - top + phase, 12);
                int step = y - rise;
                if (step >= bottom && step <= top) {
                    if (rise == 0) block = phase % 3 == 0 ? PyrionForgeRegistries.GLOW_AMBER.get()
                            : Blocks.WAXED_EXPOSED_CUT_COPPER;
                    else if (rise <= 4) block = Blocks.AIR;
                }
            }
            out.set(y, block);
        }
        if (door) out.fill(top + 6, surface - 1, Blocks.AIR);
    }

    private static void bay(ChallengeSite site, int x, int z, int r2, boolean inside,
                            int surface, int sea, Column out) {
        // Preserve LossaArena's approach bearings and leave a direct dive over the cache.
        boolean entry = switch (site) {
            case GUARD -> x < 0 && Math.abs(z + .21 * x) <= 4;
            case EEL -> z < 0 && Math.abs(x) <= 5;
            case DUET -> z < 0 && Math.abs(x) <= 4 || x > 0 && Math.abs(z) <= 4;
            default -> false;
        };
        if (!inside && !entry) return;
        int bed = inside ? site.bottom - 1 : site.center.getY() - 6;
        boolean open = entry || r2 <= 12 * 12 || site == ChallengeSite.DUET;
        int roof = open ? sea - 1 : Math.min(sea - 1, site.top);
        int dz = z + site.center.getZ() - site.seal.getZ();
        double distance = Math.hypot(x, 1.25 * dz);
        Block stone = PyrionForgeRegistries.TIDE_STONE.get();
        if (distance < 4.4) {
            int drop = (int)Math.max(0, distance - 1.1);
            int pedestal = Math.max(bed, site.seal.getY() - 1 - drop * (drop + 1));
            out.fill(bed, pedestal - 1, site == ChallengeSite.EEL ? Blocks.BASALT : stone);
            bed = pedestal;
            stone = distance == 0 ? PyrionForgeContentCoverageRegistries.LOSSA_TILE.get()
                    : distance == 1 ? Blocks.SEA_LANTERN : PyrionForgeRegistries.SHELLSTONE.get();
        }
        out.set(bed, stone);
        if (distance == 0) out.set(++bed, site.block());
        // Forge's pearl lamp is unlit. Mark the descent above the combat volume.
        if (Math.abs(x) == 4 && dz == 0) {
            roof = Math.min(site.top, sea - 2);
            for (int y = sea - 1; y > roof; y--) {
                out.set(y, (sea - 1 - y) % 7 == 0 ? Blocks.SEA_LANTERN : stone);
            }
        }
        out.fill(bed + 1, roof, Blocks.WATER);
        if (!open) return;
        // On landlocked shores, climb out along one edge of the channel. Keep the
        // centreline entirely open to swimmers and leave natural open sea alone.
        int bank = site == ChallengeSite.GUARD ? -x : -z;
        // Use the inner edge on the diagonal west channel so the last step stays in the bay.
        int side = site == ChallengeSite.GUARD ? (int)Math.round(.21 * bank) - z : x;
        int lip = sea - 1;
        if (entry && bank >= 6 && side >= 2 && side <= 3 && surface > sea) {
            lip = Math.min(surface - 1, sea + bank - 6);
            out.set(lip, bank % 5 == 1 ? Blocks.SEA_LANTERN : PyrionForgeRegistries.SHELLSTONE.get());
        }
        out.fill(lip + 1, surface - 1, Blocks.AIR);
    }
}

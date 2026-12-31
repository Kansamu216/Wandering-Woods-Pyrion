package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import static dev.kansamu.pyrion.Horizons.put;

/** A dry gallery in the north wall of the furnace wash leading to (-352, 2456). */
final class CanyonKilns {
    private CanyonKilns() {}

    // Floor blocks, west to east. Both tails run out onto the Y80 bench before the lane.
    private record Bend(int x, int y, int z, double radius) {}

    private static final Bend[] GALLERY = {
            new Bend(-562, 80, 2461, 1.7), new Bend(-561, 81, 2454, 3.7),
            new Bend(-557, 84, 2446, 2.6), new Bend(-549, 87, 2442, 5.7),
            new Bend(-543, 88, 2444, 3.6), new Bend(-537, 85, 2448, 2.7),
            new Bend(-531, 83, 2446, 3.9), new Bend(-525, 85, 2439, 2.5),
            new Bend(-519, 86, 2437, 4.2), new Bend(-513, 83, 2441, 3.0),
            new Bend(-511, 80, 2449, 1.55)
    };

    static void place(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        if (chunk.getMaxBlockX() < -570 || chunk.getMinBlockX() > -503
                || chunk.getMaxBlockZ() < 2429 || chunk.getMinBlockZ() > 2469) return;
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                column(world, pos, x, z);
            }
        }
    }

    private static void column(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z) {
        // Project once per column. Overlapping bends share a floor even across chunk borders.
        double nearest = 64, width = 0;
        int bed = 0;
        for (int i = 1; i < GALLERY.length; i++) {
            Bend a = GALLERY[i - 1], b = GALLERY[i];
            int dx = b.x - a.x, dz = b.z - a.z;
            int u = x - a.x, v = z - a.z;
            double t = Mth.clamp((u * dx + v * dz) / (double) (dx * dx + dz * dz), 0, 1);
            double distance = Mth.square(u - t * dx) + Mth.square(v - t * dz);
            if (distance >= nearest) continue;
            nearest = distance;
            bed = (int) Math.round(Mth.lerp(t, a.y, b.y));
            width = Mth.lerp(t, a.radius, b.radius);
        }
        if (width == 0) return;
        double chip = ForestFloor.noise(0xd35aL, x, z, 3.4);
        double radius = width + .72 * chip;
        double edge = radius - Math.sqrt(nearest);
        if (edge < -1.6 || !CanyonWeathering.open(x, z)) return;

        // Leave a load-bearing rib in the upper chamber. The vault drops on both sides of it.
        double rib = Math.hypot(x + 549, (z - 2440) * 1.1) - 1.48 - .46 * chip;
        double gap = Math.min(edge, rib);
        double seam = bed + 2 + 1.65 * Math.sin((x + 549) * .38 + (z - 2441) * .33) + 1.3 * chip;
        if (gap <= 0) {
            // Stain only buried rock. Keep the existing cliff and open sky at both mouths.
            for (int y = bed; y <= bed + 9; y++) {
                if (world.getBlockState(pos.set(x, y, z)).is(Blocks.STONE)) {
                    put(world, pos, x, y, z, rock(y - seam, chip));
                }
            }
            outcrop(world, pos, x, z);
            return;
        }

        int shelf = gap < .85 && width > 2.4 ? 1 : 0;
        int floor = bed + shelf;
        double arch = 1.35 * Math.sqrt(gap * (2 * radius - gap)) + ForestFloor.noise(0x5603L, x, z, 2.8);
        int roof = floor + 1 + Math.max(2, (int) Math.round(1.7 + arch - shelf));
        put(world, pos, x, floor - 2, z, HorizonMaterials.RED_SHALE.get());
        if ((x == -563 && z == 2457) || (x == -530 && z == 2448) || (x == -510 && z == 2447)) {
            put(world, pos, x, floor - 1, z, HorizonMaterials.SINTER.get());
            put(world, pos, x, floor, z, HorizonMaterials.STEAM_VENT.get());
        } else {
            put(world, pos, x, floor - 1, z, Blocks.BASALT);
            put(world, pos, x, floor, z, rock(floor - seam, chip));
        }
        for (int y = floor + 1; y < roof; y++) put(world, pos, x, y, z, Blocks.AIR);
        if (world.getBlockState(pos.set(x, roof, z)).is(Blocks.STONE)) {
            put(world, pos, x, roof, z, rock(roof - seam, chip));
        }
    }

    private static Block rock(double offset, double chip) {
        if (Math.abs(offset) < .55) return chip > .12 ? HorizonMaterials.SINTER.get() : Blocks.YELLOW_TERRACOTTA;
        if (Math.abs(offset) < 1.3) return chip < -.25 ? Blocks.BASALT : Blocks.ORANGE_TERRACOTTA;
        if (offset < 0 && chip < -.16) return Pyrion.CINDER_BRECCIA.get();
        return chip > .44 ? Blocks.RED_TERRACOTTA : HorizonMaterials.RED_SHALE.get();
    }

    // Exposed faces only. Mining the seams never removes a step or opens the route.
    private static void outcrop(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z) {
        if (z == 2441 && (x == -550 || x == -549)) {
            put(world, pos, x, 89, z, HorizonMaterials.SULFUR_CRUST.get());
            if (x == -549) put(world, pos, x, 90, z, HorizonMaterials.SULFUR_CRUST.get());
        } else if (z == 2450 && (x == -532 || x == -531)) {
            // The warm seam behind the lower vent rewards looking back off the main line.
            put(world, pos, x, x == -532 ? 84 : 85, z, HorizonMaterials.SULFUR_CRUST.get());
        } else if (z == 2432 && (x == -519 || x == -518)) {
            put(world, pos, x, 89, z, HorizonMaterials.SULFUR_CRUST.get());
        }
        if (x == -557 && z == 2453) put(world, pos, x, 85, z, Pyrion.GLOW_AMBER.get());
        if (x == -558 && z == 2443) put(world, pos, x, 87, z, Pyrion.GLOW_AMBER.get());
        if (x == -549 && z == 2441) put(world, pos, x, 91, z, Pyrion.GLOW_AMBER.get());
        if (x == -537 && z == 2444) put(world, pos, x, 89, z, Pyrion.GLOW_AMBER.get());
        if (x == -531 && z == 2450) put(world, pos, x, 86, z, Pyrion.GLOW_AMBER.get());
        if (x == -529 && z == 2444) put(world, pos, x, 84, z, Pyrion.GLOW_AMBER.get());
        if (x == -524 && z == 2435) put(world, pos, x, 88, z, Pyrion.GLOW_AMBER.get());
        if (x == -510 && z == 2441) put(world, pos, x, 86, z, Pyrion.GLOW_AMBER.get());
    }
}

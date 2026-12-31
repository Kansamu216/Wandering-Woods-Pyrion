package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.kansamu.pyrion.Horizons.put;

/** Under the east stack. A submerged throat rises into a tidal pool and a dry notch facing the beach. */
final class LossaPearlCove {
    private LossaPearlCove() {}

    // Pearl shelves lie away from the mouths where the floor blends into the terrain.
    static int shelf(int x, double basin) {
        return Math.min(63, 56 + (int) Math.max(0, 1.18 * basin + .55 * (x - 21)));
    }

    static double basin(int x, int z, double grain) {
        return Math.hypot((x - 22) * 1.12, z - 876) + .65 * grain;
    }

    static void place(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        if (chunk.getMaxBlockX() < 10 || chunk.getMinBlockX() > 31 || chunk.z != (876 >> 4)) return;
        for (int x = Math.max(10, chunk.getMinBlockX()); x <= Math.min(31, chunk.getMaxBlockX()); x++) {
            for (int z = 870; z <= 882; z++) {
                double grain = ForestFloor.noise(world.getSeed() ^ 0x5f3a7L, x, z, 3);
                double basin = basin(x, z, grain);
                double throat = Math.abs(z - 875 + Math.sin((x - 11) * .39)) + .36 * grain;
                double lip = Math.abs(z - 878 + .7 * Math.sin(x - 25)) + .42 * grain;
                boolean inlet = x <= 21 && throat < 2.45;
                boolean outlet = x >= 23 && lip < 1.93;
                if (!inlet && !outlet && basin > 4.9) {
                    boolean reef = x <= 20 && throat < 4.3;
                    if (reef || basin < 6 || (x >= 24 && x < 30 && lip < 3.2)) {
                        for (int y = reef ? 56 : 60; y <= (reef ? 63 : 66); y++) {
                            var material = world.getBlockState(pos.set(x, y, z));
                            if (material.is(Blocks.STONE) || material.is(Blocks.DIRT)) {
                                put(world, pos, x, y, z, grain + .32 * Math.sin(y + x * .46) > .05
                                        ? Pyrion.SHELLSTONE.get() : Pyrion.TIDE_STONE.get());
                            }
                        }
                    }
                    continue;
                }
                long key = RootWalk.siteKey(world.getSeed(), x, z);
                int ground = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
                int bed = 56 + (int) Math.max(0, throat - .6);
                int vault = 60 + (int) Math.round(.95 - .6 * throat + grain);
                if (basin < 4.9) {
                    int shelf = shelf(x, basin);
                    bed = inlet ? Math.min(bed, shelf) : shelf;
                    vault = 69 - (int) (.21 * basin * basin - grain);
                }
                if (outlet && x >= 24) {
                    bed = x == 24 ? 61 : x == 25 ? 62 : x < 28 ? 63 : 64;
                    vault = Math.max(vault, bed + (lip < 1.1 ? 4 : 3));
                }
                if (x < 14) bed = Math.min(ground, bed + (14 - x) / 2);
                if (inlet && x < 16) vault = Math.max(vault, Lossa.SEA - 1);
                if (x >= 28) {
                    // Feather the last treads into the moving sand line, including short grass above it.
                    if (ground <= bed && x >= 30) continue;
                    bed = Math.min(ground, bed);
                    vault = Math.max(vault, ground + 1);
                }
                Block rock = grain < -.23 ? Blocks.CALCITE : Pyrion.SHELLSTONE.get();
                Block base = bed < 60 && (key & 3) == 0 ? Pyrion.TIDE_STONE.get() : rock;
                boolean pearl = (x == 21 && z == 872) || (x == 24 && z == 874) || (x == 20 && z == 879);
                boolean glow = (x == 14 && z == 876) || (x == 18 && z == 877) || (x == 23 && z == 873);
                put(world, pos, x, bed, z, pearl ? Pyrion.PEARL_REEF.get()
                        : glow ? HorizonMaterials.SUN_SPONGE.get() : base);
                for (int y = bed + 1; y <= vault; y++) {
                    put(world, pos, x, y, z, y < Lossa.SEA ? Blocks.WATER : Blocks.AIR);
                }
                if (vault < ground && world.getBlockState(pos.set(x, vault + 1, z)).isSolidRender(world, pos)) {
                    put(world, pos, x, vault + 1, z, (x == 17 && z == 874) || (x == 22 && z == 879)
                            ? HorizonMaterials.SUN_SPONGE.get() : rock);
                }
                if (inlet && x <= 19) {
                    for (int y = vault + 2; y < ground && y <= 64; y++) {
                        if (world.getBlockState(pos.set(x, y, z)).is(Blocks.DIRT)) {
                            put(world, pos, x, y, z, rock);
                        }
                    }
                }
                if (vault == ground && world.getBlockState(pos.set(x, vault + 1, z)).is(BlockTags.REPLACEABLE)) {
                    put(world, pos, x, vault + 1, z, vault + 1 < Lossa.SEA ? Blocks.WATER : Blocks.AIR);
                }
                if (bed < 61 && !pearl && !glow && ((key & 7) == 1 && (throat > 1 || basin < 4)
                        || x == 16 && z == 876 || x == 22 && z == 874)) {
                    put(world, pos, x, bed + 1, z, HorizonMaterials.MOON_FAN.get());
                }
            }
        }
    }
}

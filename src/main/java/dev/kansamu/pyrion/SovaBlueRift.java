package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static dev.kansamu.pyrion.Horizons.put;

/** Downstream of the cleft, a split in the ice rejoins behind a buried cedar. */
final class SovaBlueRift {
    private static final int X = -1192, Z = 1786, ICE = 62;
    private static final int HALF_LENGTH = 24, BASIN = 8;
    private static final int BED = ICE - (HALF_LENGTH - BASIN) / 2;

    private SovaBlueRift() {}

    static void place(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        // The entire bend fits between x = -1200 and -1185, inside the flat river core.
        if (chunk.x != (X >> 4) || chunk.getMaxBlockZ() < Z - HALF_LENGTH
                || chunk.getMinBlockZ() > Z + HALF_LENGTH) return;

        long seed = world.getSeed() ^ 0x3b41L;
        int last = Math.min(chunk.getMaxBlockZ(), Z + HALF_LENGTH);
        for (int z = Math.max(chunk.getMinBlockZ(), Z - HALF_LENGTH); z <= last; z++) {
            int v = z - Z, end = Math.abs(v);
            double split = end >= 11 ? 0 : .5 + .5 * Math.cos(Math.PI * v / 11);
            double west = -1.5 + .98 * Math.sin(.29 * v) - 1.9 * split;
            double east = west + 6.9 * split;
            double width = 2.05 + .35 * Math.cos(.56 * v);
            int rise = Math.max(0, end - BASIN);
            int floor = BED + rise / 2;
            for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
                int u = x - X;
                double grain = ForestFloor.noise(seed, x, z, 3.5);
                double lane = Math.max(width - Math.abs(u - west), 1.82 - Math.abs(u - east));
                double pocket = 2.25 - Math.hypot(u - 3.45, .72 * (v + .5));
                double drift = 2.2 - Math.hypot(u + 4.6, .76 * v);
                double depth = Math.max(Math.max(lane, pocket), drift) + .25 * grain;
                if (u == -7 && end <= 2) {
                    wall(world, pos, u, v, floor, grain);
                    if (v == 0) put(world, pos, x, BED + 2, z, Pyrion.RESIN_ICE.get());
                    continue;
                }
                if (depth <= 0) {
                    if (depth > -2.1) wall(world, pos, u, v, floor, grain);
                    if (end >= 12) lip(world, pos, u, v, grain);
                    continue;
                }

                // Half steps keep both icy approaches walkable with auto-jump off.
                boolean open = end > 13 + .45 * (u - west) + grain;
                int vault = Math.clamp((int) (3.9 + depth + 1.3 * grain), 4, 7);
                int roof = open ? ICE + 1 : Math.min(ICE, floor + vault);
                // Carry clear ice all the way through the opaque blue shell.
                double seam = Math.min(Math.abs(u - west + .6 * Math.sin(v * .47)), Math.abs(u - east - .4));
                boolean clear = seam < 1.35 + .45 * grain || (v >= -3 && v <= 1 && u >= 2 && u <= 5);
                boolean sprig = u == -6 && end == 1 || u == -4 && v == -4;
                boolean snow = sprig || u <= -5 && end <= 2;
                if (snow || u >= 2 && u <= 4 && end <= 2) {
                    roof = ICE;
                    clear = true;
                }
                Block bed = grain > .25 ? Blocks.ANDESITE : Pyrion.FROST_GNEISS.get();
                if (snow) bed = Blocks.SNOW_BLOCK;
                if (end < HALF_LENGTH || depth > 1) put(world, pos, x, floor, z, bed);
                for (int y = floor + 1; y <= ICE; y++) {
                    Block layer = y >= roof ? (clear ? Blocks.ICE : Blocks.BLUE_ICE) : Blocks.AIR;
                    if (y == floor + 1 && (rise & 1) != 0) layer = Blocks.ANDESITE_SLAB;
                    put(world, pos, x, y, z, layer);
                }
                if (u == 5 && v == -1 || u == -6 && v == 1) {
                    var side = u > 0 ? BlockStateProperties.EAST : BlockStateProperties.WEST;
                    var growth = Blocks.GLOW_LICHEN.defaultBlockState().setValue(side, true);
                    world.setBlock(pos.set(x, BED + 2, z), growth, Block.UPDATE_CLIENTS);
                }
                if (u == -3 && v == -3 || u == 2 && v == 1 || u == -1 && v == -6) {
                    var ceiling = Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.UP, true);
                    world.setBlock(pos.set(x, roof - 1, z), ceiling, Block.UPDATE_CLIENTS);
                }
                if (sprig) {
                    put(world, pos, x, floor + 1, z, HorizonMaterials.FROSTBERRY.get());
                } else if (end <= BASIN && (v == -6 || v == -2 || v == 3 || v == 7)
                        && (u == Math.round(east) || v == 3 && u == Math.round(west))) {
                    var glow = Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.DOWN, true);
                    world.setBlock(pos.set(x, floor + 1, z), glow, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static void wall(WorldGenLevel world, BlockPos.MutableBlockPos pos, int u, int v, int floor, double grain) {
        int x = X + u, z = Z + v;
        int stripe = (int) Math.floor(.32 * v - .47 * u + 2 * grain);
        // Leave the original surface over the buried walls. The lower ribs join the rock floor.
        for (int y = floor; y < ICE; y++) {
            Block layer = Math.floorMod(y + stripe, 5) == 0 ? Pyrion.BANDED_ICE.get() : Blocks.BLUE_ICE;
            if (y < BED + 2 + 1.7 * grain) layer = Pyrion.FROST_GNEISS.get();
            put(world, pos, x, y, z, layer);
        }
        if (u == 6 && v >= -2 && v <= 1) {
            var log = HorizonMaterials.FROZEN_WOOD.get().defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
            world.setBlock(pos.set(x, BED + 1, z), log, Block.UPDATE_CLIENTS);
            if (v == -2 || v == 0) put(world, pos, x, BED + 2, z, Pyrion.RESIN_ICE.get());
            if (v == 1) put(world, pos, x, BED + 2, z, HorizonMaterials.FROZEN_WOOD.get());
        }
    }

    private static void lip(WorldGenLevel world, BlockPos.MutableBlockPos pos, int u, int v, double grain) {
        int x = X + u, z = Z + v;
        double fin = v < 0 ? 4.6 - Math.hypot(2.1 * (u - 3) + .4 * (v + 18), .81 * (v + 18))
                : 3.8 - Math.hypot(2.2 * (u + 6) - .3 * (v - 17), .68 * (v - 17));
        int rise = (int) (fin + .8 * grain);
        if (rise < 1) return;
        for (int h = 1; h <= rise; h++) {
            put(world, pos, x, ICE + h, z, h == 2 ? Pyrion.BANDED_ICE.get() : Blocks.BLUE_ICE);
        }
        if (u == 3 && v == -21 || u == -6 && v == 19) {
            put(world, pos, x, ICE + rise, z, Blocks.SNOW_BLOCK);
            put(world, pos, x, ICE + rise + 1, z, HorizonMaterials.RIME_BELL.get());
        } else if (grain > -.35) {
            SovaUplands.snow(world, pos, x, ICE + rise, z, 2 + (int) (3 * grain));
        }
    }
}

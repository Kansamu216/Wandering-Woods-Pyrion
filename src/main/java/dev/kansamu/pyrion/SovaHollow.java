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
import static dev.kansamu.pyrion.SovaUplands.ground;

/** A short walk into a snow-loaded rock rib. The fossil runs across the exposed back wall. */
record SovaHollow(int cx, int cz, Direction inward, int floor, int lean, boolean fossil) {
    static SovaHollow site(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        boolean tarn = x == -1960 && z == 2072;
        long key = RootWalk.siteKey(world.getSeed() ^ 0x35dfL, chunk.x, chunk.z);
        if (!tarn && ((key & 31) != 0 || Horizons.iceDistance(x, z) < 88 || SovaGlacier.interior(x, z) < 1)) {
            return null;
        }
        if (!tarn && Math.abs(x + 1960) <= 48 && Math.abs(z - 2072) <= 48) return null;

        // Face downhill. Reject isolated summits and very steep scarps.
        int middle = ground(world, pos, x, z);
        Direction inward = Direction.EAST;
        int floor = ground(world, pos, x - 7, z);
        if (!tarn) {
            for (var side : Direction.Plane.HORIZONTAL) {
                int lip = ground(world, pos, x + 7 * side.getStepX(), z + 7 * side.getStepZ());
                if (lip < floor) {
                    inward = side.getOpposite();
                    floor = lip;
                }
            }
            if (floor < 68 || middle - floor > 6 || middle < floor - 1) return null;
        }
        return new SovaHollow(x, z, inward, floor, (key & 32) == 0 ? 1 : -1, tarn || (key & 64) == 0);
    }

    boolean column(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int y, int z) {
        int u = (z - cz) * inward.getStepX() - (x - cx) * inward.getStepZ();
        int v = (x - cx) * inward.getStepX() + (z - cz) * inward.getStepZ();
        if (Math.abs(u) > 7 || v > 7) return false;
        double grain = ForestFloor.noise(world.getSeed() ^ 0x55e8L, x, z, 3.8);
        double rim = 7.1 - Math.hypot(u - .24 * v * lean, v - .65) + .85 * grain;
        double offset = Math.abs(u + .45 * grain);
        boolean passage = v < 4 && (Math.abs(u) <= 1 || offset < 2.75 - .12 * Math.abs(v));
        if (!passage && rim < .48) return false;

        int crest = y + (int) (rim * (1.42 + .42 * grain));
        int entrance = -3 + (int) Math.round(.54 * u * lean + grain);
        boolean roof = passage && v >= entrance;
        int ceiling = floor + Math.max(4, (int) (6.8 - .62 * offset + grain - .23 * Math.abs(v)));
        // Inner arch, flanking piers and back wall overlap even on uneven ground.
        if (roof || !passage && Math.abs(u) <= 3 && v >= -3 && v <= 4) {
            crest = Math.max(crest, ceiling + 1);
        }
        int top = passage && !roof ? floor : Math.max(y, crest);
        int bottom = Math.min(y - 3, floor - 1);
        for (int h = bottom; h <= Math.max(y + 1, top); h++) {
            Block layer;
            if (h > top || passage && h > floor && h < ceiling) {
                layer = Blocks.AIR;
            } else if (passage && h == floor) {
                layer = v >= -2 && grain < .35 ? Pyrion.BANDED_ICE.get() : Pyrion.FROST_GNEISS.get();
            } else if (h == top && rim > 1 && grain > -.4) {
                layer = Blocks.SNOW_BLOCK;
            } else if (roof && h == ceiling || Math.abs(u) <= 2 && v == 4 && h <= floor + 4) {
                layer = grain > .1 ? Pyrion.BANDED_ICE.get() : Blocks.BLUE_ICE;
            } else {
                int band = Math.floorMod(h + Math.floorDiv(u * lean + v, 3), 6);
                layer = band == 0 ? Blocks.ANDESITE : Pyrion.FROST_GNEISS.get();
            }
            put(world, pos, x, h, z, layer);
        }
        if (!passage || roof) SovaUplands.snow(world, pos, x, top, z, 3 + (int) (4 * grain));
        if (roof && (v == 2 && Math.abs(u) <= 1 || v == -2 && u == 0)) {
            var light = Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.UP, true);
            world.setBlock(pos.set(x, ceiling - 1, z), light, Block.UPDATE_CLIENTS);
        }
        if (v == 4 && Math.abs(u) <= 2 && fossil) {
            var wood = HorizonMaterials.FROZEN_WOOD.get().defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, inward.getClockWise().getAxis());
            world.setBlock(pos.set(x, floor + 1, z), wood, Block.UPDATE_CLIENTS);
            if (u == lean) put(world, pos, x, floor + 2, z, HorizonMaterials.FROZEN_WOOD.get());
            if (u == 0) put(world, pos, x, floor + 2, z, Pyrion.RESIN_ICE.get());
        } else if (v == 3 && u == -lean) {
            put(world, pos, x, floor, z, Blocks.SNOW_BLOCK);
            put(world, pos, x, floor + 1, z, fossil ? HorizonMaterials.RIME_BELL.get() : RegionalCraft.ORCHID.get());
        }
        return true;
    }
}

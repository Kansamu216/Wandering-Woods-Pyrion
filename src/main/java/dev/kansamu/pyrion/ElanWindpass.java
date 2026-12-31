package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static dev.kansamu.pyrion.Horizons.put;

/** A folded walk inside the low island's north rim, entered from the existing orchard landing. */
final class ElanWindpass {
    private static final int WEST = -585, EAST = -575, FLOOR = 141;

    private ElanWindpass() {}

    static void place(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        if (chunk.getMaxBlockX() < WEST - 3 || chunk.getMinBlockX() > EAST + 3 || chunk.z != 1) return;
        for (int x = Math.max(WEST - 3, chunk.getMinBlockX()); x <= Math.min(EAST + 3, chunk.getMaxBlockX()); x++) {
            for (int z = 16; z <= 31; z++) {
                double grain = ForestFloor.noise(world.getSeed() ^ 0x4ed1L, x, z, 3.6);
                int side = Math.min(Math.abs(x - WEST), Math.abs(x - EAST));
                boolean west = x < -580;
                int bend = west ? 21 : 23;
                double axis = 22 + 1.2 * Math.sin(.49 * (x + 581));
                boolean hall = x >= WEST && x <= EAST && Math.abs(z - axis) < 2.1 + .55 * grain;
                boolean descent = z >= bend && (side < 1.6 + .72 * grain
                        || z >= 29 && (x == WEST - 2 || x == EAST + 2));
                boolean window = z < 21 && Math.abs(x + 583) <= 2;
                // Stone shows through the sod on the cut bank. Never build above a hollow edge.
                if (side >= 2 && z >= 25 && !descent) {
                    for (int y = FLOOR + z - bend; y <= 150; y++) {
                        if (world.getBlockState(pos.set(x, y, z)).is(Blocks.DIRT)) {
                            put(world, pos, x, y, z, y + grain > 148 ? Pyrion.LICHEN_TUFF.get() : Pyrion.WIND_TUFF.get());
                        }
                    }
                }
                boolean flax = z == 21 && (x == -582 || x == -581) || x == -580 && z == 22;
                if (!descent && !hall && !window && !flax) continue;
                int rise = descent ? z - bend : 0;
                int floor = FLOOR + rise;
                if (window && z < 20) {
                    // Cut into the existing cliff only. Leave a one-block sill behind the opening.
                    int top = 146 - Math.abs(x + 583);
                    for (int y = 143; y <= top; y++) put(world, pos, x, y, z, Blocks.AIR);
                    continue;
                }
                boolean tassel = x == -584 && z == 20;
                Block rock = grain > 0 || tassel ? Pyrion.LICHEN_TUFF.get() : Pyrion.WIND_TUFF.get();
                int clear = floor + (descent ? 4 : 3 + (int)Math.round(1 + grain));
                if (descent && z >= 25) clear = Math.max(clear, 155);
                for (int y = floor + 1; y <= clear; y++) put(world, pos, x, y, z, Blocks.AIR);
                put(world, pos, x, floor, z, flax ? Pyrion.GOLDEN_SOD.get() : rock);
                if (window && z == 20) {
                    // Keep a continuous lip even where the cliff recedes inside the window.
                    put(world, pos, x, floor + 1, z, rock);
                    if (tassel) put(world, pos, x, floor + 2, z, HorizonMaterials.WIND_TASSEL.get());
                } else if (descent && z >= 29 && (x == WEST - 2 || x == EAST + 2)) {
                    // A broken lip follows the descent and leaves the middle tread open.
                    int cap = floor + (z == 30 ? 2 : 1);
                    for (int y = floor + 1; y <= cap; y++) put(world, pos, x, y, z, rock);
                    if (z == 30 || x < WEST && z == 29) {
                        put(world, pos, x, cap + 1, z, HorizonMaterials.WIND_TASSEL.get());
                    }
                } else if (flax) {
                    put(world, pos, x, floor + 1, z, Pyrion.WIND_FLAX.get());
                } else if (descent && side == 0 && z < 31) {
                    var stair = Blocks.TUFF_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
                    world.setBlock(pos.set(x, floor + 1, z), stair, Block.UPDATE_CLIENTS);
                } else if (hall && (x + z) % 3 == 0 && world.getBlockState(pos.set(x, clear + 1, z)).isFaceSturdy(world, pos, Direction.DOWN)) {
                    var glow = Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.UP, true);
                    world.setBlock(pos.set(x, clear, z), glow, Block.UPDATE_CLIENTS);
                }
            }
        }
    }
}

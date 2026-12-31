package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.Heightmap;

/** The hanging orchard west of the first waterfall. All three climbs face north. */
record ElanRootway(WorldGenLevel world) {
    static final int X = -584;
    static final int ENTRY_Z = 46;
    private static final int EXIT_Z = 36;

    void place() {
        int foot = ElanTrail.floor(world.getLevel(), X);
        int meadow = world.getHeight(Heightmap.Types.OCEAN_FLOOR, X, EXIT_Z) - 1;
        int rise = meadow - foot;
        if (rise < 18) return;
        int orchard = foot + rise / 3;
        int hollow = foot + 2 * rise / 3;

        landing(foot, 43, 45, false);
        landing(orchard, 39, 45, true);
        landing(hollow, 35, 41, true);
        flaxBeds(meadow);
        climb(44, foot, orchard);
        climb(40, orchard, hollow);
        climb(EXIT_Z, hollow, meadow);
        braid(foot, orchard, 44);
        braid(orchard, hollow, 40);
        // The toe facing the falls spreads furthest. A shorter fork hooks back
        // behind the entrance, leaving a notch over the pennant and the path.
        fork(44, orchard - 3, foot, 1, -7, true);
        fork(44, foot + Math.max(7, (orchard - foot) / 2), foot, -1, 3, true);
        fork(40, hollow - 2, orchard + 4, 1, -6, false);
        bough(orchard);
        overlook(hollow);
        // A low return rail catches the southward step onto the top rung.
        // Leave the entire north approach and the six flax patches clear.
        for (int dx = -1; dx <= 1; dx++) {
            rail(dx, meadow + 1, 37, false, false, dx > -1, true);
        }
        pennant(foot, 45);
        pennant(meadow, 37);
    }

    // A bend of the root opens the second rest stop towards the waterfall.
    // The under-brace meets the existing fork. All blocks stay inside this chunk.
    private void overlook(int floor) {
        Block root = HorizonMaterials.SKY_ROOT.get();
        var deck = HorizonTrees.Species.WINDPLUM.planks.get();
        for (int dx = 2; dx <= 5; dx++) {
            int edge = dx == 5 ? 1 : 2;
            for (int offset = -edge; offset <= edge; offset++) {
                int z = 38 + offset;
                boolean rim = dx == 5 || Math.abs(offset) == edge;
                put(dx, floor, z, rim ? root : deck);
                for (int dy = 1; dy <= 3; dy++) put(dx, floor + dy, z, Blocks.AIR);
            }
        }
        rail(5, floor + 1, 38, true, true, false, false);
        for (int side : new int[]{-1, 1}) {
            rail(2, floor + 1, 38 + side * 2, side < 0, side > 0, false, true);
            rail(3, floor + 1, 38 + side * 2, false, false, true, true);
            rail(4, floor + 1, 38 + side * 2, side > 0, side < 0, true, false);
            rail(4, floor + 1, 38 + side, side < 0, side > 0, false, true);
            rail(5, floor + 1, 38 + side, side > 0, side < 0, true, false);
        }
        for (int dx = 1; dx <= 4; dx++) {
            int y = floor - (5 - dx);
            put(dx, y, 39, root);
            put(dx, y, 40, root);
            put(dx, y + 1, 39, root);
        }
        spray(4, floor - 1, 36);
    }

    private void rail(int dx, int y, int z, boolean north, boolean south, boolean west, boolean east) {
        world.setBlock(new BlockPos(X + dx, y, z), Blocks.OAK_FENCE.defaultBlockState()
                .setValue(FenceBlock.NORTH, north).setValue(FenceBlock.SOUTH, south)
                .setValue(FenceBlock.WEST, west).setValue(FenceBlock.EAST, east), Block.UPDATE_CLIENTS);
    }

    private void put(int dx, int y, int z, Block block) {
        world.setBlock(new BlockPos(X + dx, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private void landing(int y, int north, int south, boolean suspended) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int z = north; z <= south; z++) {
                boolean edge = Math.abs(dx) == 2 || z == north || z == south;
                put(dx, y, z, edge ? HorizonMaterials.SKY_ROOT.get() : HorizonTrees.Species.WINDPLUM.planks.get());
                for (int dy = 1; dy <= 3; dy++) put(dx, y + dy, z, Blocks.AIR);
                if (suspended && edge) {
                    rail(dx, y + 1, z, Math.abs(dx) == 2 && z > north, Math.abs(dx) == 2 && z < south,
                            dx > -2 && (z == north || z == south), dx < 2 && (z == north || z == south));
                }
            }
        }
    }

    // Each shaft opens only at the foot and through the hatch in the next landing.
    // Single-block windows frame the falls without a player-sized gap.
    private void climb(int z, int bottom, int top) {
        var rung = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH);
        for (int y = bottom + 1; y <= top; y++) {
            boolean window = y < top - 1 && y > bottom + 3 && y % 3 == 0;
            put(0, y, z - 1, HorizonMaterials.SKY_ROOT.get());
            put(-1, y, z, y == top - 1 ? Blocks.SHROOMLIGHT : HorizonMaterials.SKY_ROOT.get());
            put(1, y, z, window ? Blocks.AIR : HorizonMaterials.SKY_ROOT.get());
            if (y > bottom + 3) {
                put(0, y, z + 1, window ? Blocks.AIR : HorizonMaterials.SKY_ROOT.get());
            }
            world.setBlock(new BlockPos(X, y, z), rung, Block.UPDATE_CLIENTS);
        }
    }

    // Offset strands thicken the trunk at each fork. Leave the east face of the fruiting branch open.
    private void braid(int bottom, int top, int z) {
        for (int y = top - 1; y > bottom + 3; y--) {
            int depth = top - y;
            int bend = (int)Math.round(Math.sin(depth * .29 + z));
            put(-1, y, z - 1, HorizonMaterials.SKY_ROOT.get());
            put(-2, y, z + bend, HorizonMaterials.SKY_ROOT.get());
            if (depth < 7 || bend < 0) put(-2, y, z - 1, HorizonMaterials.SKY_ROOT.get());
            if (depth < 6) put(1, y, z - 1, HorizonMaterials.SKY_ROOT.get());
            if (depth < 13) put(-3, y, z + bend, HorizonMaterials.SKY_ROOT.get());
        }
    }

    private void fork(int z, int start, int end, int side, int reach, boolean grounded) {
        int lastX = side;
        int lastZ = z;
        for (int y = start; y >= end; y--) {
            double t = (double)(start - y) / (start - end);
            int dx = side * (1 + (int)Math.round(4 * Math.sin(t * 1.9)));
            int pz = z + (int)Math.round(reach * (1 - Math.cos(t * Math.PI)) * .5);
            // Fill the elbow on both axes so the taper stays face-connected.
            for (int x = Math.min(lastX, dx); x <= Math.max(lastX, dx); x++) {
                put(x, y, lastZ, HorizonMaterials.SKY_ROOT.get());
            }
            for (int row = Math.min(lastZ, pz); row <= Math.max(lastZ, pz); row++) {
                put(dx, y, row, HorizonMaterials.SKY_ROOT.get());
            }
            if (t < .68 && pz != z + reach) put(dx, y, pz + Integer.signum(reach), HorizonMaterials.SKY_ROOT.get());
            if (t < .36 && Math.abs(dx) > 1) put(dx - side, y, pz, HorizonMaterials.SKY_ROOT.get());
            if (y == start - 3 || y == end + 2) spray(dx + side, y, pz);
            lastX = dx;
            lastZ = pz;
        }
        if (grounded) {
            // Stop on the actual bank, including the low side of a saddle.
            for (int y = end - 1; y >= 62; y--) {
                var at = new BlockPos(X + lastX, y, lastZ);
                var state = world.getBlockState(at);
                if (state.isFaceSturdy(world, at, Direction.UP) && !(state.getBlock() instanceof LeavesBlock)) break;
                put(lastX, y, lastZ, HorizonMaterials.SKY_ROOT.get());
            }
        } else {
            put(lastX, end - 1, lastZ, Blocks.HANGING_ROOTS);
        }
    }

    private void spray(int dx, int y, int z) {
        var leaves = WorkshopTrees.CLOUDCROWN.leaves.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int pz = Math.max(32, z - 1); pz <= Math.min(47, z + 1); pz++) {
            int length = pz == z ? 3 : 1;
            for (int depth = 0; depth < length; depth++) {
                var at = new BlockPos(X + dx, y - depth, pz);
                if (!world.isEmptyBlock(at)) break;
                world.setBlock(at, leaves, Block.UPDATE_CLIENTS);
            }
        }
    }

    private void bough(int y) {
        var random = RandomSource.create(RootWalk.siteKey(world.getSeed(), X, 42));
        var wood = WorkshopTrees.CLOUDCROWN.log.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int dx = -3; dx <= 2; dx++) {
            var branch = new BlockPos(X + dx, y + 3, 42);
            world.setBlock(branch, wood, Block.UPDATE_CLIENTS);
            if (dx == -1 || dx == 1) HorizonGroves.hangFruit(world, branch.below(), random);
        }
    }

    private void flaxBeds(int y) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int z = 33; z <= 37; z++) {
                int surface = world.getHeight(Heightmap.Types.OCEAN_FLOOR, X + dx, z) - 1;
                for (int level = surface; level < y; level++) put(dx, level, z, Blocks.DIRT);
                for (int level = y + 1; level <= surface + 1; level++) put(dx, level, z, Blocks.AIR);
                boolean flax = dx == -2 && z <= 35 || dx == -1 && z == 33 || dx == 2 && z >= 35 && z <= 36;
                Block stone = z >= 36 && Math.abs(dx) <= 1 ? HorizonTrees.Species.WINDPLUM.planks.get() : Pyrion.WIND_TUFF.get();
                put(dx, y, z, flax ? Pyrion.GOLDEN_SOD.get() : stone);
                if (flax) put(dx, y + 1, z, Pyrion.WIND_FLAX.get());
            }
        }
    }

    private void pennant(int floor, int z) {
        for (int dy = 1; dy <= 4; dy++) {
            put(2, floor + dy, z, dy == 3 ? Blocks.SHROOMLIGHT : HorizonMaterials.SKY_ROOT.get());
        }
        for (int dx = 3; dx <= 4; dx++) {
            int y = floor + 4;
            put(dx, y, z, Blocks.YELLOW_WOOL);
            if (dx == 3) put(dx, y - 1, z, Blocks.WHITE_WOOL);
        }
    }
}

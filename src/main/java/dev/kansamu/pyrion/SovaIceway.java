package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.kansamu.pyrion.Horizons.put;

/** Follow the bend under the blue vault, or climb either bank and cross above it. */
final class SovaIceway {
    static final int X = -1182, Z = 1432, ICE = 62;
    static final int START = 1360, END = 1599;
    private static final BlockPos CEDAR = new BlockPos(-1194, ICE + 2, 1401);

    private SovaIceway() {}

    static int channel(int z) {
        if (z < 1410) return X - (1410 - z) / 5;
        return X - Math.clamp((z - 1456) * 3 / 8, 0, 42);
    }

    static boolean place(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        if (chunk.getMaxBlockZ() < START || chunk.getMinBlockZ() > END
                || chunk.getMaxBlockX() < X - 52 || chunk.getMinBlockX() > X + 22) {
            return SovaUplands.decorate(world, chunk, pos);
        }
        boolean occupied = false;
        var terrain = world.getChunk(chunk.x, chunk.z);
        if (!terrain.getBlockEntitiesPos().isEmpty()
                || terrain.getAllReferences().values().stream().anyMatch(starts -> !starts.isEmpty())) return false;
        for (int z = Math.max(START, chunk.getMinBlockZ()); z <= Math.min(END, chunk.getMaxBlockZ()); z++) {
            int bank = channel(z);
            for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
                int u = x - X, v = z - Z;
                boolean vault = Math.abs(u) <= 20 && Math.abs(v) <= 9;
                boolean siding = Math.abs(x + 1191) <= 4 && Math.abs(z - 1401) <= 6;
                boolean window = Math.abs(x + 1187) <= 7 && Math.abs(z - 1478) <= 9;
                boolean lane = Math.abs(x - bank) <= 2;
                boolean shore = !lane && u >= -22 && u <= 18 && v >= -46 && v <= 18;
                if (!vault && !siding && !window && !shore && !lane) continue;
                if (RegionMap.at(x, z) != RegionMap.Region.SOVA) continue;
                double drift = ForestFloor.noise(world.getSeed() ^ 0x6841L, x, z, 5);
                double depth = shore ? bankDepth(u, v, drift) : 0;
                double fault = shore ? faultDistance(world.getSeed(), u, v) : Double.POSITIVE_INFINITY;
                if (!vault && !siding && !window && !lane && depth <= 0 && fault > .65) continue;
                occupied = true;
                int top = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
                for (int y = ICE + 1; y <= top; y++) put(world, pos, x, y, z, Blocks.AIR);
                var cover = world.getBlockState(pos.set(x, top + 1, z));
                if (cover.is(Blocks.SNOW) || cover.is(HorizonMaterials.RIME_BELL.get())) {
                    put(world, pos, x, top + 1, z, Blocks.AIR);
                }
                if (window) roots(world, pos, x, z, drift);
                if (vault && arch(world, pos, u, v, drift)) continue;
                if (siding && siding(world, pos, x, z)) continue;
                if (fault <= .65) {
                    put(world, pos, x, ICE - 1, z, Pyrion.FROST_GNEISS.get());
                    put(world, pos, x, ICE, z, Blocks.AIR);
                } else if (depth > 0) {
                    bank(world, pos, u, v, fault < 2 ? Math.min(.5, depth) : depth, drift);
                }
            }
        }
        // A three-block crown fits inside the same chunk as the buried sleepers.
        if (occupied && chunk.equals(new ChunkPos(CEDAR))) {
            HorizonTrees.grow(world, CEDAR, HorizonTrees.Species.SNOWCEDAR,
                    RootWalk.siteKey(world.getSeed(), CEDAR.getX(), CEDAR.getZ()));
        }
        return occupied;
    }

    // A broken moraine trails from the buried siding into the west buttress.
    private static double bankDepth(int u, int v, double drift) {
        double rail = 6.5 - Math.hypot(u + 13 + .18 * (v + 31), .53 * (v + 31));
        double spine = 4 - Math.abs(u + 13 - 2.5 * Math.sin(v * .27)) - .45 * Math.max(0, Math.abs(v + 17) - 7);
        double west = 8 - Math.hypot(u + 10 - .23 * v, .6 * (v + 2));
        double east = 6.5 - Math.hypot(u - 9 + .19 * v, .54 * (v - 3));
        return Math.max(Math.max(rail, spine), Math.max(west, east)) + 1.6 * drift;
    }

    private static double faultDistance(long seed, int u, int v) {
        // Sample one centerline per row so both lips move together, including across a chunk seam.
        double center;
        if (v >= -23 && v <= -11) center = -10 - .31 * (v + 18);
        else if (v >= 10 && v <= 15) center = 8 - .38 * (v - 12);
        else return Double.POSITIVE_INFINITY;
        return Math.abs(u - center + ForestFloor.noise(seed ^ 0x6841L, X + center, Z + v, 5));
    }

    private static void bank(WorldGenLevel world, BlockPos.MutableBlockPos pos, int u, int v,
                             double depth, double drift) {
        int x = X + u, z = Z + v;
        int end = Math.abs(v);
        // The transverse approaches stay flush even where a drift crosses them.
        if (end == 9 || Math.abs(u) >= 19 && end < 9) {
            put(world, pos, x, ICE, z, depth > 2 ? Blocks.SNOW_BLOCK : Pyrion.BANDED_ICE.get());
            return;
        }

        double scree = ForestFloor.noise(world.getSeed() ^ 0x14bdL, x, z, 2.6);
        boolean stone = scree + .22 * drift > .25 || v < -12 && depth > 3.4 && drift < .12;
        int height = (int) Math.max(0, depth * (end <= 8 ? .62 : .32) + .7 * scree);
        if (end <= 10) height = Math.min(height, Math.abs(end - 9));
        if (u > -9 && Math.abs(v + 31) <= 6) height = 0;
        Block base = stone ? Pyrion.FROST_GNEISS.get() : Pyrion.BANDED_ICE.get();
        for (int y = ICE; y <= ICE + height; y++) put(world, pos, x, y, z, base);
        if (depth < .55 || stone && scree > .45) return;
        int top = ICE + height;
        if (depth > 2.2 && drift > .22 && scree < -.32) {
            put(world, pos, x, top, z, Blocks.SNOW_BLOCK);
            put(world, pos, x, top + 1, z, HorizonMaterials.RIME_BELL.get());
        } else {
            int layers = Math.clamp((int) (1.3 * depth - 2 * scree), 1, 7);
            snow(world, pos, x, top + 1, z, layers);
        }
    }

    private static void snow(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int y, int z, int layers) {
        var snow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers);
        if (snow.canSurvive(world, pos.set(x, y, z))) world.setBlock(pos, snow, Block.UPDATE_CLIENTS);
    }

    private static boolean arch(WorldGenLevel world, BlockPos.MutableBlockPos pos, int u, int v, double drift) {
        int x = X + u, z = Z + v;
        int side = Math.abs(u), end = Math.abs(v);
        int deck = Math.min(10, (20 - side) * 2 / 3);
        // Two unequal fins flank a clear saddle. The outer edges shed snow into the lee.
        double west = 15 - 3 * Math.hypot(u + 8 + .5 * (v + 4), 1.45 * (v + 4));
        double east = 10 - 2.5 * Math.hypot(u - 9, 1.3 * (v - 4));
        int fin = end <= 2 ? 0 : Math.max(0, (int) (Math.max(west, east) + 2 * drift));
        double lip = 5.5 + drift * 1.8 + .8 * Math.sin(.48 * u + .35 * v);
        if (deck <= 0 || end > lip + fin * .3) return false;
        int bottom = side <= 4 ? 8 - side * side / 4 : 1;
        if (side <= 4 && end >= 3 && drift > .18) bottom -= 1 + (int) (2 * drift);
        int taper = side > 4 && fin == 0 ? Math.max(0, end - 2) : 0;
        int top = ICE + Math.max(1, deck + fin - taper);
        for (int y = ICE + bottom; y < top; y++) {
            Block layer = (y + (int) (3 * drift) + side / 3) % 5 == 0
                    ? Pyrion.BANDED_ICE.get() : Blocks.BLUE_ICE;
            if (side >= 5 && end >= 3 && y <= ICE + 2 + 2 * drift) layer = Pyrion.FROST_GNEISS.get();
            put(world, pos, x, y, z, layer);
        }
        put(world, pos, x, top, z, end <= 2 || drift > -.2 ? Blocks.SNOW_BLOCK : Pyrion.BANDED_ICE.get());
        if (side >= 5 && end >= 3 && drift > -.55) {
            snow(world, pos, x, top + 1, z, 3 + (int) (3 * drift));
        }
        if (side == 2 && v == Integer.signum(u) * 2) {
            put(world, pos, x, top + 1, z, RegionalCraft.ORCHID.get());
        }
        if (side == 5 && end <= 2) {
            put(world, pos, x, ICE + 1, z, HorizonMaterials.FROZEN_WOOD.get());
            if (end <= 1) put(world, pos, x, ICE + (v == 0 ? 3 : 2), z, Pyrion.RESIN_ICE.get());
        }
        return true;
    }

    private static boolean siding(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z) {
        int dx = x + 1191, dz = z - 1401;
        if (dx == 0 && Math.abs(dz) <= 5) {
            var sleeper = HorizonTrees.Species.SNOWCEDAR.log.get().defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            world.setBlock(pos.set(x, ICE, z), sleeper, Block.UPDATE_CLIENTS);
            put(world, pos, x, ICE + 1, z, dz >= -1 && dz <= 1 ? Blocks.SNOW_BLOCK : Blocks.RAIL);
        } else if (dx == -1 && dz >= -4 && dz <= -2) {
            put(world, pos, x, ICE + 1, z, Blocks.BRICKS);
            put(world, pos, x, ICE + 2, z, dz == -2 ? Blocks.LANTERN : Blocks.SNOW);
        } else if (x == CEDAR.getX() && z == CEDAR.getZ()) {
            put(world, pos, x, ICE + 1, z, Blocks.SNOW_BLOCK);
        } else {
            return false;
        }
        return true;
    }

    private static void roots(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, double drift) {
        int dx = x + 1187, dz = z - 1478;
        boolean trunk = dx == 0 && Math.abs(dz) <= 6;
        boolean west = dz == -2 && dx >= -4 && dx < 0;
        boolean east = dz == 2 && dx >= 1 && dx <= 4;
        boolean spur = dx == 4 && dz >= 0 && dz < 2;
        boolean crown = dz == 5 && dx >= -2 && dx <= 2;
        if (!trunk && !west && !east && !spur && !crown) {
            double rim = Math.hypot(dx - .18 * dz, dz * .66) - drift;
            if (rim < 4.7) {
                put(world, pos, x, ICE - 1, z, Blocks.PACKED_ICE);
                put(world, pos, x, ICE, z, Blocks.ICE);
            } else if (rim < 5.6) {
                put(world, pos, x, ICE, z, Pyrion.BANDED_ICE.get());
            }
            return;
        }

        // Keep the old submerged fork. Let the wood break through in stretches so the
        // silhouette still reads through opaque ice, even at a grazing angle.
        var axis = trunk || spur ? Direction.Axis.Z : Direction.Axis.X;
        var wood = HorizonMaterials.FROZEN_WOOD.get();
        var limb = wood.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
        world.setBlock(pos.set(x, ICE - 1, z), limb, Block.UPDATE_CLIENTS);
        if ((trunk && dz >= -2 && dz <= 0) || (west && dx == -3)) {
            put(world, pos, x, ICE, z, Blocks.ICE);
        } else if ((east && dx <= 2) || (trunk && dz == 1)) {
            put(world, pos, x, ICE, z, Blocks.AIR);
        } else {
            world.setBlock(pos.set(x, ICE, z), limb, Block.UPDATE_CLIENTS);
        }

        // A torn root plate lifts sideways. The northern end and west fork stay flush with the lane.
        if (crown || trunk && dz >= 4) {
            var arm = wood.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            world.setBlock(pos.set(x, ICE + 1, z), crown ? arm : limb, Block.UPDATE_CLIENTS);
            if (dx == 2 || dx == -2 || dz == 6) put(world, pos, x, ICE + 2, z, wood);
            if (dx == 2) put(world, pos, x, ICE + 3, z, wood);
            if (dx == -2 || dz == 6) snow(world, pos, x, ICE + 3, z, 3);
        } else if (spur && dz == 0) {
            put(world, pos, x, ICE + 1, z, wood);
        }
    }
}

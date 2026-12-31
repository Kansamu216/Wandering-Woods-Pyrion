package dev.kansamu.pyrion;

import dev.kansamu.pyrion.RegionMap.Region;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;

/** Optional stops beyond the first samples. Each owns just one decoration pass. */
record HorizonOutposts(WorldGenLevel world, BlockPos origin) {
    private static final BlockPos LOFT = new BlockPos(-744, 230, 136);
    private static final BlockPos CLEFT = new BlockPos(-1224, 62, 1608);
    private static final BlockPos KILN = new BlockPos(-824, 67, 1976);

    enum Cache {
        ORCHARD(LOFT.offset(-4, 1, 0), Direction.SOUTH, "elan_loft"),
        ICE(CLEFT.offset(4, 1, 1), Direction.SOUTH, "sova_cleft"),
        FLUE(KILN.offset(-7, 1, -2), Direction.SOUTH, "canyon_kiln");

        final BlockPos pos;
        final Direction facing;
        final ResourceKey<LootTable> loot;

        Cache(BlockPos pos, Direction facing, String id) {
            this.pos = pos;
            this.facing = facing;
            loot = ResourceKey.create(Registries.LOOT_TABLE, Pyrion.id("chests/" + id));
        }

        void place(WorldGenLevel world) {
            if (world.isEmptyBlock(pos) && world.getBlockState(pos.below()).isFaceSturdy(world, pos.below(), Direction.UP))
                world.setBlock(pos, RainCache.state(facing, 1, false), Block.UPDATE_CLIENTS);
        }
    }

    static boolean place(WorldGenLevel world, ChunkPos chunk, Region region) {
        BlockPos center = switch (region) {
            case ELAN -> LOFT;
            case SOVA -> CLEFT;
            case CANYON -> KILN;
            default -> null;
        };
        if (center == null || !(world instanceof WorldGenRegion) || chunk.getMiddleBlockX() != center.getX()
                || chunk.getMiddleBlockZ() != center.getZ()) return false;
        // Decline the whole footprint before carving or introducing fluid.
        var terrain = world.getChunk(center);
        if (terrain.getAllReferences().values().stream().anyMatch(starts -> !starts.isEmpty())
                || !terrain.getBlockEntitiesPos().isEmpty()) return false;
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                if (RegionMap.at(center.getX() + x, center.getZ() + z) != region) return false;
            }
        }
        var site = new HorizonOutposts(world, center);
        switch (region) {
            case ELAN -> { site.windLoft(); Cache.ORCHARD.place(world); }
            case SOVA -> { site.iceCleft(); Cache.ICE.place(world); }
            case CANYON -> { site.sulfurKiln(); Cache.FLUE.place(world); }
        }
        return true;
    }

    private void put(int x, int y, int z, Block block) {
        world.setBlock(origin.offset(x, y, z), block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private int surface(int x, int z) {
        return world.getHeight(Heightmap.Types.OCEAN_FLOOR, origin.getX() + x, origin.getZ() + z)
                - 1 - origin.getY();
    }

    private void beam(int x, int y, int z, RotatedPillarBlock timber) {
        world.setBlock(origin.offset(x, y, z), timber.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), Block.UPDATE_CLIENTS);
    }

    // Two detached shelves above the high island. The lower landing faces the eastern approach.
    private void windLoft() {
        var random = RandomSource.create(RootWalk.siteKey(world.getSeed(), origin.getX(), origin.getZ()));
        for (int x = -7; x <= 7; x++) {
            for (int z = -5; z <= 5; z++) {
                boolean landing = x >= 3;
                double radius = landing ? Math.hypot(x - 5, .8 * z) : Math.hypot(x + 3 + .25 * z, .85 * z);
                double inset = (landing ? 2.4 : 4.3) - radius;
                if (inset < 0) continue;
                int y = landing ? -13 : 0;
                int depth = 2 + (int)(inset * 1.6) + random.nextInt(2);
                for (int dy = 1; dy <= depth; dy++) put(x, y - dy, z, Pyrion.WIND_TUFF.get());
                put(x, y, z, Pyrion.GOLDEN_SOD.get());
                if (inset < 1 && (x == 7 || random.nextBoolean())) {
                    put(x, y + 1, z, HorizonMaterials.CLOUD_BLOOM.get());
                }
                if (!landing && Math.abs(z) == 2 && x >= -5 && x <= -2) put(x, 1, z, Pyrion.WIND_FLAX.get());
            }
        }
        // Keep the working rack in sunlight beside the grafted boughs and clear of the cache.
        world.setBlock(origin.offset(-2, 1, 1), Pyrion.FRUIT_RACK.get().defaultBlockState()
                .setValue(FruitRack.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
        // A broken fruit drying rack, with living boughs grafted onto the crossbar.
        for (int y = 1; y <= 7; y++) {
            put(-5, y, 0, HorizonMaterials.SKY_ROOT.get());
            if (y <= 4) put(-1, y, 0, HorizonMaterials.SKY_ROOT.get());
        }
        for (int x = -6; x <= 0; x++) {
            beam(x, 4, 0, WorkshopTrees.CLOUDCROWN.log.get());
            if (x >= -4 && x <= -2) HorizonGroves.hangFruit(world, origin.offset(x, 3, 0), random);
        }
        for (int x = -4; x <= 0; x++) {
            int y = x < -2 ? 7 : 6;
            put(x, y, 0, Blocks.YELLOW_WOOL);
            put(x, y - 1, 0, x == 0 ? Blocks.YELLOW_WOOL : Blocks.WHITE_WOOL);
        }
    }

    // The dry shoulders at x = +/-5 stay level. Both portals climb out one block at a time.
    private void iceCleft() {
        for (int z = -6; z <= 6; z++) {
            int end = Math.abs(z);
            for (int x = -5; x <= 5; x++) {
                int side = Math.abs(x);
                int ground = surface(x, z);
                for (int y = 1; y <= ground + 1; y++) put(x, y, z, Blocks.AIR);
                if (side <= 1) {
                    int floor = Math.max(-3, end - 6);
                    put(x, floor, z, Pyrion.FROST_GNEISS.get());
                    for (int y = floor + 1; y <= 0; y++) put(x, y, z, Blocks.AIR);
                    if (end <= 3) {
                        put(x, -2, z, Blocks.POWDER_SNOW);
                        put(x, end == 3 ? 1 : 0, z, Blocks.BLUE_ICE);
                        if (end == 2) put(x, 1, z, Blocks.BLUE_ICE);
                    }
                    continue;
                }
                for (int y = -3; y <= 0; y++) put(x, y, z, Pyrion.BANDED_ICE.get());
                if (side == 2 && end <= 2) {
                    if (end == 0) {
                        put(x, -3, z, Blocks.SNOW_BLOCK);
                        put(x, -2, z, RegionalCraft.ORCHID.get());
                        put(x, -1, z, Blocks.AIR);
                    } else {
                        put(x, -1, z, Pyrion.RESIN_ICE.get());
                    }
                }
                if (side == 3 && end < 4) {
                    int crest = 2 + Math.floorMod(RootWalk.siteKey(world.getSeed(), x, z), 4);
                    for (int y = 1; y <= crest; y++) put(x, y, z, y == crest ? Blocks.SNOW_BLOCK : Blocks.BLUE_ICE);
                }
                if (side == 4 && end % 2 == 0 && !(x == 4 && z == 2))
                    put(x, 1, z, HorizonMaterials.RIME_BELL.get());
            }
        }
        for (int z : new int[]{-4, 4}) {
            for (int x = -2; x <= 2; x++) {
                if (Math.abs(x) == 2) {
                    put(x, 1, z, HorizonMaterials.FROZEN_WOOD.get());
                    put(x, 2, z, HorizonMaterials.FROZEN_WOOD.get());
                }
                beam(x, 3, z, HorizonMaterials.FROZEN_WOOD.get());
            }
            put(0, 2, z, Blocks.SEA_LANTERN);
        }
    }

    // A stone-lined pan on the west bank. Keep a permanent basalt sill under every harvestable crust.
    private void sulfurKiln() {
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                int edge = Math.max(Math.abs(x), Math.abs(z));
                int diagonal = Math.abs(x) + Math.abs(z);
                if (diagonal > 11) continue;
                int ground = surface(x, z);
                for (int y = Math.min(-2, ground); y < 0; y++) put(x, y, z, Blocks.BASALT);
                for (int y = 1; y <= ground + 1; y++) put(x, y, z, Blocks.AIR);
                if (edge <= 1) {
                    put(x, 0, z, Blocks.POLISHED_BASALT);
                    if (diagonal == 0) put(x, 1, z, HorizonMaterials.STEAM_VENT.get());
                    if (diagonal == 2) {
                        put(x, 1, z, HorizonMaterials.SULFUR_CRUST.get());
                        put(x, 2, z, HorizonMaterials.SULFUR_CRUST.get());
                    }
                } else if (x == -6 && Math.abs(z) <= 3) {
                    put(x, 0, z, HorizonMaterials.SINTER.get());
                } else if (edge < 7 && diagonal < 11) {
                    put(x, 0, z, Blocks.LAVA);
                } else {
                    put(x, 0, z, HorizonMaterials.SINTER.get());
                    if (diagonal == 9 && x != -7) put(x, 1, z, HorizonMaterials.SUN_SPIKE.get());
                }
            }
        }
        // Twin flues mark the bank even from below the terrace.
        for (int z : new int[]{-3, 3}) {
            int height = z < 0 ? 6 : 4;
            for (int y = 1; y < height; y++) put(-7, y, z, Blocks.RED_NETHER_BRICKS);
            put(-7, height, z, HorizonMaterials.STEAM_VENT.get());
        }
    }
}

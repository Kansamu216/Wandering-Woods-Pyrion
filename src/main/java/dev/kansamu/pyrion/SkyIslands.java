package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluids;
import static dev.kansamu.pyrion.Horizons.put;

/** Fixed navigational silhouettes. Each chunk draws only its slice of the island, including the falls. */
final class SkyIslands {
    private SkyIslands() {}

    private static final Map<Long,List<Island>> INDEX = build();

    static List<Island> near(int chunkX, int chunkZ) {
        return INDEX.getOrDefault(ChunkPos.asLong(chunkX, chunkZ), List.of());
    }

    private static Map<Long,List<Island>> build() {
        List<Island> islands = new ArrayList<>(List.of(
                new Island(-586, 36, 151, 36, 24, true),
                new Island(-674, -41, 178, 42, 33, false),
                new Island(-739, 141, 198, 91, 54, true),
                new Island(-881, -94, 162, 89, 62, false),
                new Island(-995, 218, 216, 65, 96, true),
                new Island(-936, 483, 176, 96, 49, false),
                new Island(-1210, 98, 194, 134, 64, false),
                new Island(-1165, 548, 225, 84, 103, true),
                new Island(-1311, 833, 177, 142, 71, false),
                new Island(-1450, 350, 157, 107, 72, true),
                new Island(-1590, -61, 227, 118, 78, false),
                new Island(-1636, 674, 202, 114, 58, true),
                new Island(-1598, 1082, 240, 107, 128, false),
                new Island(-1742, 1375, 171, 93, 54, false),
                new Island(-1789, 263, 178, 79, 123, false),
                new Island(-1946, 731, 241, 100, 97, true),
                new Island(-1986, 1110, 198, 148, 83, true),
                new Island(-2082, 1484, 225, 104, 64, false),
                new Island(-2157, -52, 188, 155, 94, true),
                new Island(-2205, 452, 206, 135, 82, false),
                new Island(-2330, 888, 187, 86, 105, false),
                new Island(-2380, 1341, 176, 93, 117, true)
        ));
        // Smaller outcrops leave an uninterrupted flight corridor around the main landings.
        for (int i = 0; i < 340; i++) {
            long seed = RootWalk.siteKey(0x2da391L, i, 17);
            int x = RegionMap.WEST + Math.floorMod(seed, 2048);
            int z = RegionMap.NORTH + Math.floorMod(seed >>> 16, 2048);
            int width = 15 + (int)(seed >>> 32 & 31);
            int depth = 11 + (int)(seed >>> 38 & 31);
            int margin = 2 * Math.max(width, depth) + 20;
            if (RegionMap.outer(x,z) < margin || RegionMap.forestWest(z) - x < margin
                    || RegionMap.snowline(x) - z < margin || RegionMap.shore(x,z) > -margin) continue;
            boolean blocked = islands.stream().anyMatch(island ->
                    Math.hypot((double)(island.x - x) / (island.width + width + 22),
                            (double)(island.z - z) / (island.depth + depth + 22)) < 1.35);
            if (!blocked) islands.add(new Island(x,z,150 + (int)(seed >>> 45 & 63),width,depth,false));
        }
        var index = new HashMap<Long,List<Island>>();
        for (var island : islands) {
            int rx = (int)Math.ceil(island.width * 1.45);
            int rz = (int)Math.ceil(island.depth * 1.22);
            for (int x = (island.x-rx) >> 4; x <= (island.x+rx) >> 4; x++) {
                for (int z = (island.z-rz) >> 4; z <= (island.z+rz) >> 4; z++) {
                    index.computeIfAbsent(ChunkPos.asLong(x,z), key -> new ArrayList<>()).add(island);
                }
            }
        }
        return index;
    }

    record Island(int x, int z, int y, int width, int depth, boolean falls) {
        int top(int px, int pz, double noise) {
            double u = (px - x) / (double)width;
            double v = (pz - z) / (double)depth;
            double warp = .29 * Math.sin(x) * v + .17 * Math.sin(4 * v + z);
            double inlet = .22 * Math.sin(6 * u + z) * Math.cos(3 * v + x);
            double r = Math.hypot(u + warp,v) + .11 * noise + Math.max(-.09, inlet);
            if (r >= 1) return 0;
            return y + (int)Math.floor(4 * noise - 5 * u + 3 * v + 2 * Math.sin(4 * v));
        }

        void place(WorldGenLevel world, BlockPos.MutableBlockPos pos, int px, int pz, int h, double noise, long hash) {
            int top = top(px,pz,noise);
            if (top == 0) return;
            double u = (px - x) / (double)width;
            double v = (pz - z) / (double)depth;
            double inset = Math.max(0, 1 - Math.hypot(u,v));
            double teeth = 9 * Math.sin(13 * v + x) + 8 * Math.cos(11 * u + z);
            int bottom = top - 4 - (int)(inset * (31 + teeth + 9 * noise));
            for (int level = Math.max(h + 1,bottom); level < top; level++) {
                Block rock = (level + (int)(noise * 6)) % 11 == 0 ? Blocks.TUFF : Pyrion.WIND_TUFF.get();
                put(world,pos,px,level,pz,level >= top - 2 ? Blocks.DIRT : rock);
            }
            put(world,pos,px,top,pz,Pyrion.GOLDEN_SOD.get());
            if (noise > .06 && (hash & 15) == 0) put(world,pos,px,top+1,pz,Pyrion.WIND_FLAX.get());
            else if (noise > -.28 && (hash & 3) == 0) put(world,pos,px,top+1,pz,Blocks.SHORT_GRASS);
            if (falls && px == x + width / 3 && pz == z) {
                int source = top - 5;
                for (int level = source; level > Math.max(h,62); level--) {
                    var water = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,level == source ? 0 : 8);
                    world.setBlock(pos.set(px,level,pz),water,Block.UPDATE_CLIENTS);
                }
                world.scheduleTick(pos.set(px, Math.max(h,62)+1,pz).immutable(),Fluids.WATER,5);
            }
        }
    }
}

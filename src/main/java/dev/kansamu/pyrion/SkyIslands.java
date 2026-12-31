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
import static dev.kansamu.pyrion.Horizons.put;

/** Fixed navigational silhouettes. Each chunk draws only its slice of the island, including the falls. */
final class SkyIslands {
    private SkyIslands() {}

    private static final Island LOW = new Island(-586, 36, 151, 36, 24, true);
    private static final Map<Long,List<Island>> INDEX = build();

    static List<Island> near(int chunkX, int chunkZ) {
        return INDEX.getOrDefault(ChunkPos.asLong(chunkX, chunkZ), List.of());
    }

    private static Map<Long,List<Island>> build() {
        List<Island> islands = new ArrayList<>(List.of(
                LOW,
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
            int east = island == LOW ? ElanTrail.WINDOW : island.x + rx;
            for (int x = (island.x-rx) >> 4; x <= east >> 4; x++) {
                for (int z = (island.z-rz) >> 4; z <= (island.z+rz) >> 4; z++) {
                    index.computeIfAbsent(ChunkPos.asLong(x,z), key -> new ArrayList<>()).add(island);
                }
            }
        }
        return index;
    }

    record Island(int x, int z, int y, int width, int depth, boolean falls) {
        int fallX() { return x + width / 3; }

        int top(int px, int pz, double noise) {
            return top(px, pz, noise, this == LOW ? 0 : ElanEcology.interior(px, pz));
        }

        private int top(int px, int pz, double noise, double weight) {
            double u = (px - x) / (double)width;
            double v = (pz - z) / (double)depth;
            double warp = .29 * Math.sin(x) * v + .17 * Math.sin(4 * v + z);
            double inlet = .22 * Math.sin(6 * u + z) * Math.cos(3 * v + x);
            double r = Math.hypot(u + warp,v) + .11 * noise + Math.max(-.09, inlet);
            if (r >= 1) return 0;
            double rise = 4 * noise - 5 * u + 3 * v + 2 * Math.sin(4 * v);
            if (this == LOW) {
                // A wind-scoured shoulder above the falls, dipping towards the forest.
                double edge = Math.max(Math.abs(pz - 34) - 2, -586 - px);
                double shelf = -.16 * (px + 584);
                rise = shelf + WoodlandAtlas.fade(edge, 0, 4) * (rise - shelf);
                double notch = WoodlandAtlas.fade(px, -555, -549) * (1 - WoodlandAtlas.fade(edge, 0, 6));
                rise -= 8 * notch;
            } else if (weight > 0) {
                double scale = Math.min(1, Math.min(width, depth) / 49.0);
                rise += weight * scale * (9 + 4 * Math.sin(z)) * ElanEcology.crest(u, v, x, noise);
            }
            return y + (int)Math.floor(rise);
        }

        void place(WorldGenLevel world, BlockPos.MutableBlockPos pos, int px, int pz, int h, double noise, long hash) {
            // Horizons visits columns in row order. All sites inside the one-block
            // border are finished before this corner, even if the corner misses the island.
            if (this != LOW && (px & 15) == 15 && (pz & 15) == 15) {
                ElanGale.decorate(world, this, px - 15, pz - 15);
            }
            if (this == LOW) {
                h = ElanTrail.grade(world, pos, px, pz, h, noise, hash);
                // Horizons visits rows north to south. The last column lies east of both root toes.
                if (px == ElanRootway.X + 7 && pz == ElanRootway.ENTRY_Z + 1) new ElanRootway(world).place();
            }
            double weight = this == LOW ? 0 : ElanEcology.interior(px, pz);
            int top = top(px, pz, noise, weight);
            if (top == 0) return;
            double u = (px - x) / (double)width;
            double v = (pz - z) / (double)depth;
            double inset = Math.max(0, 1 - Math.hypot(u,v));
            double teeth = 9 * Math.sin(13 * v + x) + 8 * Math.cos(11 * u + z);
            int bottom = top - 4 - (int)(inset * (31 + teeth + 9 * noise));
            double drift = ForestFloor.noise(world.getSeed() ^ 0x3c149L, px, pz, 23);
            double fluting = Math.sin(.51 * pz + .13 * px + 2 * drift) + .6 * noise;
            double spurs = WoodlandAtlas.fade(fluting, .44, 1.52) * WoodlandAtlas.fade(inset, .02, .24);
            bottom -= (int)(spurs * (10 + 6 * drift));
            if (this == LOW) {
                double arch = 1 - WoodlandAtlas.fade(Math.abs(pz - 43), 2, 9);
                double path = 1 - WoodlandAtlas.fade(Math.abs(pz - ElanTrail.z(px)), 1, 6);
                double clearance = WoodlandAtlas.fade(px, -593, -584) * (18 * arch + 7 * path);
                bottom = Math.max(bottom, h + (int)Math.ceil(clearance));
                bottom = ElanTrail.gallery(world.getLevel(), px, pz, bottom, top, drift, noise);
            }
            double exposure = 1 - inset + .32 * drift - .17 * noise;
            boolean bare = weight > 0 && exposure > .93 && weight + .22 * noise > .47;
            double distance = falls ? Math.hypot(px - fallX(), pz - z) : 1000;
            // Only bare rims carry fins. Leave the orchard, spring and all sod columns
            // (including the rock probed by AncientTimber) in their original positions.
            double rim = bare && distance > 14 ? weight * WoodlandAtlas.fade(exposure, .93, 1.09) : 0;
            double seam = rim > 0 ? ForestFloor.noise(world.getSeed() ^ 0x84e7L,
                    px * .55, pz - .19 * px + 3 * drift, 5.2) : 0;
            double stain = rim * (.54 - .42 * seam + .23 * u - .19 * noise);
            int band = (int)Math.floor(4 * drift + 2 * noise + .07 * (px - x));
            for (int level = Math.max(h + 1,bottom); level < top; level++) {
                Block rock = (level + (int)(noise * 6)) % 11 == 0 ? Blocks.TUFF : Pyrion.WIND_TUFF.get();
                if (bare && (level + band) % 13 < 2) rock = Blocks.ANDESITE;
                if (stain > .45 && level - bottom < 1 + 5 * (stain - .45)) rock = Pyrion.LICHEN_TUFF.get();
                put(world,pos,px,level,pz,!bare && level >= top - 2 ? Blocks.DIRT : rock);
            }
            if (this == LOW && bottom > h + 10) ElanTrail.overhang(world, pos, px, pz, bottom, noise, hash);
            if (weight > 0 && bottom > Math.max(63, h) + 18) {
                // Discontinuous gardens follow the lee of the rock teeth. Keep the shaft clear.
                double spray = 1 - WoodlandAtlas.fade(distance, 4, 24);
                double lee = WoodlandAtlas.fade(u, -.47, .42) * WoodlandAtlas.fade(inset, .04, .31);
                if (distance > 2) ElanEcology.pendant(world, pos, px, pz, bottom,
                        weight * Math.max(1.45 * spray, lee * (1.12 - .37 * spurs)), drift, noise, hash);
                if (stain > .58) ElanEcology.fringe(world, pos, px, pz, bottom, stain, hash);
            }
            boolean lookout = this == LOW && px >= -584 && Math.abs(pz - 34) <= 1.7 * (1 + noise);
            boolean landmark = this == LOW && px == -568 && pz == 40;
            if (lookout || (exposure > .93 && !landmark)) {
                Block cap = noise < -.28 ? Blocks.TUFF : Pyrion.WIND_TUFF.get();
                if (lookout && drift + noise > .35) cap = Blocks.GRASS_BLOCK;
                boolean bloom = !lookout && noise > .12 && (hash & 15) == 0;
                if (!bloom && stain > .64) cap = Pyrion.LICHEN_TUFF.get();
                put(world,pos,px,top,pz,cap);
                if (bloom) {
                    put(world,pos,px,top+1,pz,HorizonMaterials.CLOUD_BLOOM.get());
                } else if (rim > 0) {
                    double blade = WoodlandAtlas.fade(seam + .24 * noise - .17 * u, .24, .93);
                    int rise = (int)(rim * blade * (4 + 3 * spurs + 2 * drift));
                    for (int i = 1; i <= rise && world.isEmptyBlock(pos.set(px, top + i, pz)); i++) {
                        put(world, pos, px, top + i, pz, i == rise ? Blocks.TUFF : Pyrion.WIND_TUFF.get());
                    }
                }
            } else {
                put(world,pos,px,top,pz,Pyrion.GOLDEN_SOD.get());
                double cover = .57 * drift + .43 * noise + .12 * u + .002 * (y - 180);
                double roll = (hash >>> 11) * 0x1.0p-53;
                if (!landmark && roll < .25 * WoodlandAtlas.fade(cover, .06, .62)) {
                    put(world,pos,px,top+1,pz,Pyrion.WIND_FLAX.get());
                } else {
                    boolean planted = weight > 0 && ElanEcology.shoulder(world, pos, px, pz, top,
                            drift, noise, u, v, weight, distance, hash);
                    if (!planted && weight > .35 && distance > 14) {
                        planted = ElanGale.turf(world, pos, px, top, pz, u, drift, noise, weight, hash);
                    }
                    if (!planted && roll < .52 * WoodlandAtlas.fade(cover, -.5, .4)) {
                        put(world,pos,px,top+1,pz,Blocks.SHORT_GRASS);
                    }
                }
            }
            if (falls) ElanBasin.column(world, pos, this, this == LOW, px, pz, top, noise, hash);
        }
    }
}

package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Low plants grow in drifts. A small encounter occupies only the dry, unobstructed part of a drift. */
final class ForestPockets extends Feature<NoneFeatureConfiguration> {
    ForestPockets() { super(NoneFeatureConfiguration.CODEC); }
    private static final ForestFlora[] FLORA = ForestFlora.values();

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var world = context.level();
        if (world.getLevel().dimension() != GroveTravel.WOODS) return false;
        var chunk = new ChunkPos(context.origin());
        int cx = chunk.getMiddleBlockX(), cz = chunk.getMiddleBlockZ();
        if (RegionMap.interior(cx, cz) < -18) return false;
        long seed = world.getSeed();
        var forage = new SurfaceForage(world, chunk);
        var scene = Scene.candidate(seed, chunk.x, chunk.z);
        if (scene != null && RegionMap.interior(scene.x, scene.z) > 10 && scene.spaced(seed, chunk)) scene.place(world, forage);

        var cursor = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 256; i++) {
            int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
            long key = RootWalk.siteKey(seed ^ 0x1fab4L, x, z);
            double roll = (key & 65535) * 0x1.0p-16;
            // Reject most columns before sampling several octaves or looking below a canopy.
            if (roll >= .56 || RegionMap.interior(x, z) < 0) continue;
            double bed = ForestFloor.bed(seed, x, z);
            double drift = ForestFloor.drift(seed, x, z);
            // Long dry gaps separate dense fern beds. Flowers only occur in the wettest pockets.
            double moisture = WoodlandAtlas.fade(.72 * drift + .48 * bed, -.35, .65);
            double density = .07 + .04 * west(x) + .45 * moisture;
            if (roll >= density || Underwood.pit(x, z) || CrownStone.within(x, z, 27)
                    || WoodlandClearance.reserved(world, cursor.set(x, 76, z))) continue;

            boolean soft = FigSite.protectedColumn(world, x, z);
            if (soft) {
                // Leave the hollow trunk and the two possible arch orientations open.
                var fig = FigSite.at(seed, x, z);
                if (Math.abs(x - fig.x()) <= 4 && Math.abs(z - fig.z()) <= 4) continue;
            }
            int y = ground(world, cursor, x, z);
            if (y == 0) continue;
            var surface = world.getBlockState(cursor.set(x, y, z));
            if (!soft && surface.is(WorkshopTrees.BANNERFIG.log.get())) forage.fig(cursor);
            // Preserve the original log/forage sample above, including in newly opened gaps.
            if (!soft && roll >= ForestFloor.pocketDensity(moisture, density)) continue;
            if (!surface.isAir() || !world.ensureCanWrite(cursor) || RainUnderstory.resinAccess(world, cursor)) continue;
            if (!soft && roll < ForestFloor.bloomChance(drift) && moisture > .54) {
                plant(world, cursor, accent(world, cursor));
            } else if (!soft && moisture > .82 && bed > .18 && (key >>> 19 & 3) == 0) {
                plant(world, cursor, ForestFlora.WOVEN_PALM);
            } else {
                var cover = soft ? ForestFloor.groundCover(bed, key, true) : ForestFloor.pocketCover(bed, moisture, key);
                var state = cover.defaultBlockState();
                if (state.canSurvive(world, cursor)) world.setBlock(cursor, state, Block.UPDATE_CLIENTS);
            }
        }
        forage.place();
        ForestSanctuary.place(world, chunk);
        LuminousFungi.surface(world, chunk);
        return true;
    }

    private static double west(int x) {
        return 1 - WoodlandAtlas.fade(x, -144, -32);
    }

    private static ForestFlora accent(WorldGenLevel world, BlockPos at) {
        var biome = world.getBiome(at);
        int group = biome.is(Pyrion.id("banyan_grove")) ? 3 : biome.is(Pyrion.id("plum_glade")) ? 6 :
                biome.is(Pyrion.id("firefly_wood")) ? 9 :
                biome.is(Pyrion.id("flooded_valley")) || biome.is(Pyrion.id("fig_bank")) ? 12 : 0;
        double family = ForestFloor.noise(world.getSeed() ^ 0xe45L, at.getX(), at.getZ(), 16);
        int variety = family < -.28 ? 0 : family > .24 ? 2 : 1;
        return FLORA[group + variety];
    }

    private static int ground(WorldGenLevel world, BlockPos.MutableBlockPos cursor, int x, int z) {
        int top = Math.min(136, world.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z));
        for (int y = top; y >= 56; y--) {
            var state = world.getBlockState(cursor.set(x, y, z));
            if (state.is(BlockTags.DIRT)) {
                if (state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT)) break;
                return y + 1;
            }
            if (!state.getFluidState().isEmpty()) break;
            if (!open(state) && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS) && !state.canBeReplaced()) break;
        }
        return 0;
    }

    private static void plant(WorldGenLevel world, BlockPos at, ForestFlora species) {
        var state=species.block.get().defaultBlockState();
        if (state.canSurvive(world,at)) world.setBlock(at,state,Block.UPDATE_CLIENTS);
    }

    static void underground(UndergroveFeature.Slice slice) {
        var cursor=new BlockPos.MutableBlockPos();
        for (int i=0;i<256;i++) {
            int x=slice.chunk.getBlockX(i&15), z=slice.chunk.getBlockZ(i>>4);
            var column=slice.column(x,z);
            if (!column.open() || Underwood.pit(x,z) || Math.abs(z-Underwood.bridgeZ(x))<5) continue;
            long key=RootWalk.siteKey(slice.world.getSeed()^0x553aL,x,z);
            double patch = ForestFloor.drift(slice.world.getSeed() ^ 0xcad7L, x, z);
            if ((key & 63) > 4 + 10 * patch) continue;
            int y=column.floor()+1;
            if (y<=Underwood.WATER || !slice.empty(x,y,z) || !slice.empty(x,y+1,z)) continue;
            if (!slice.world.getBlockState(cursor.set(x,y-1,z)).is(Blocks.MOSS_BLOCK)) continue;
            var habitat=slice.world.getBiome(cursor);
            var plant=habitat.is(Pyrion.id("glowroot_grotto")) ? ForestFlora.VIOLET_SHELF :
                    habitat.is(Pyrion.id("underriver")) ? ForestFlora.MOON_CORAL : ForestFlora.COAL_BLOSSOM;
            plant(slice.world,cursor.set(x,y,z),plant);
        }
    }

    private enum Kind { WINDFALL, HUMMOCK, STUMP, CAPS, PALMS, FLOWERS, REED_BANK, WINDOW, BELLS, RIB, FINS, STEPS, SPLINTER }
    private static final Kind[] RELICS = {Kind.WINDOW, Kind.BELLS, Kind.RIB, Kind.FINS, Kind.STEPS, Kind.SPLINTER};

    private record Scene(int x, int z, long key) {
        // The entire seven-block footprint belongs to one chunk. Neighbours compete
        // only by seed, so an earlier decoration pass cannot claim another's space.
        static Scene candidate(long seed, int cx, int cz) {
            long key = RootWalk.siteKey(seed ^ 0xabbc174L, cx, cz);
            int x = cx * 16 + 3 + (int) ((key >>> 8 & 65535) * 10 >> 16);
            int z = cz * 16 + 3 + (int) ((key >>> 24 & 65535) * 10 >> 16);
            return (key & 255) < 80 + 42 * west(x) ? new Scene(x, z, key) : null;
        }

        boolean spaced(long seed, ChunkPos chunk) {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                var other = candidate(seed, chunk.x + dx, chunk.z + dz);
                if (other == null || other.key > key) continue;
                int gapX = x - other.x, gapZ = z - other.z;
                if (gapX * gapX + gapZ * gapZ < 20 * 20) return false;
            }
            return true;
        }

        private Kind kind(WorldGenLevel world, BlockPos center) {
            if ((key >>> 40 & 7) == 0) return RELICS[Math.floorMod(key >>> 44, RELICS.length)];
            int choice = (int) (key >>> 48) & 3;
            if (choice == 0) return Kind.WINDFALL;
            if (choice == 1) return Kind.HUMMOCK;
            var biome = world.getBiome(center);
            if (biome.is(Pyrion.id("banyan_grove"))) return choice == 2 ? Kind.STUMP : Kind.PALMS;
            if (biome.is(Pyrion.id("firefly_wood"))) return choice == 2 ? Kind.SPLINTER : Kind.CAPS;
            if (biome.is(Pyrion.id("plum_glade"))) return choice == 2 ? Kind.STUMP : Kind.FLOWERS;
            if (biome.is(Pyrion.id("fig_bank")) || biome.is(Pyrion.id("flooded_valley"))) {
                // The bank biome also reaches high up the cliffs. Keep reeds in the floodplain.
                return choice == 3 && center.getY() <= world.getSeaLevel() + 2 ? Kind.REED_BANK : Kind.PALMS;
            }
            return choice == 2 ? Kind.STUMP : Kind.CAPS;
        }

        void place(WorldGenLevel world, SurfaceForage forage) {
            var cursor = new BlockPos.MutableBlockPos();
            if (!forage.allowed(cursor.set(x, 76, z))) return;
            int base = ground(world, cursor, x, z);
            if (base == 0 || !open(world.getBlockState(cursor.set(x, base, z)))) return;
            Kind kind = kind(world, cursor);
            boolean rotate = (key >>> 43 & 1) != 0;
            if (kind == Kind.WINDOW || kind == Kind.RIB) {
                // A clipped support would leave the lintel floating. Check the whole
                // span before committing any part of these two taller silhouettes.
                int reach = kind == Kind.WINDOW ? 2 : 3;
                for (int u = -reach; u <= reach; u++) {
                    int px = rotate ? x : x + u, pz = rotate ? z + u : z;
                    if (!forage.allowed(cursor.set(px, base, pz))) return;
                    int y = ground(world, cursor, px, pz);
                    if (Math.abs(y - base) > 2 || RainUnderstory.resinAccess(world, cursor.set(px, y, pz))) return;
                    for (int h = y; h <= base + 5; h++) {
                        if (!open(world.getBlockState(cursor.set(px, h, pz)))) return;
                    }
                }
            }
            scene(world, new BlockPos(x, base, z), kind, rotate, forage);
        }
    }

    private static boolean open(BlockState state) {
        return state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.MOSS_CARPET);
    }

    private static void scene(WorldGenLevel world, BlockPos center, Kind kind, boolean rotate, SurfaceForage forage) {
        var cursor = new BlockPos.MutableBlockPos();
        int base = center.getY();
        var wood = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState();
        if (kind == Kind.WINDFALL) wood = wood.setValue(RotatedPillarBlock.AXIS, rotate ? Direction.Axis.Z : Direction.Axis.X);
        var stone = Pyrion.CREEKSTONE.get().defaultBlockState();
        var slate = Pyrion.DUSK_SLATE.get().defaultBlockState();
        var light = Pyrion.GLOW_AMBER.get().defaultBlockState();
        var moss = Blocks.MOSS_BLOCK.defaultBlockState();
        var broken = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        var upstream = rotate ? Direction.EAST : Direction.SOUTH;
        if (RootWalk.siteKey(world.getSeed(), center.getX(), center.getZ()) < 0) upstream = upstream.getOpposite();
        for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) {
            int x = center.getX() + (rotate ? v : u), z = center.getZ() + (rotate ? u : v);
            if (!forage.allowed(cursor.set(x, base, z))) continue;
            int y = ground(world, cursor, x, z);
            if (Math.abs(y - base) > 2 || RainUnderstory.resinAccess(world, cursor.set(x, y, z))) continue;
            int a = Math.abs(u), b = Math.abs(v);
            double wear = ForestFloor.noise(world.getSeed() ^ 0x39L, x, z, 2.4);
            double r = u * u + v * v + wear * 3;
            int ridge = (int)Math.round(u * .38 + .6 * wear);
            long key = RootWalk.siteKey(world.getSeed(), x, z);
            for (int h = 0; h <= 7; h++) {
                var at = cursor.set(x, y + h, z);
                if (!open(world.getBlockState(at))) break;
                int t = y + h - base;
                BlockState state = null;
                switch (kind) {
                    case WINDFALL -> {
                        if (v == ridge || v == 0 && a <= 2) {
                            if (h == 0) state = wood;
                            if (h == 1 && wear > .15) state = Blocks.MOSS_CARPET.defaultBlockState();
                        }
                        if (b == 1 && u == -3 && h <= 1) state = wood;
                    }
                    case WINDOW -> {
                        if (v == 0 && a <= 2 && (a == 2 && t < 4 || t == 3 && u <= 1))
                            state = t < 2 && wear > -.1 ? broken : stone;
                        if (v == 0 && t == 4 && u <= 1 && u >= -2 && wear > -.28) state = moss;
                        if (h == 0 && b == 1 && a >= 2 && wear > .1) state = (key & 1) == 0 ? broken : moss;
                    }
                    case REED_BANK -> {
                        if (h == 0 && v == ridge && a < 3) state = wear > .36 ? moss : stone;
                        else if (h == 0 && Math.abs(v - ridge) <= 2 && r < 12 && (key & 3) != 0) {
                            state = (key & 12) == 0 ? ForestFlora.POND_STAR.block.get().defaultBlockState()
                                    : Pyrion.BENT_REED.get().defaultBlockState().setValue(BentReed.FACE, upstream);
                        }
                    }
                    case HUMMOCK -> {
                        double slope = .64 * u * u + (v - .32 * u) * (v - .32 * u) + wear * 2;
                        if (slope < 5.2 && h == 0) state = slope < 1.4 || wear < -.32 ? stone : moss;
                        if (slope < 1.4 && h == 1) state = moss;
                    }
                    case BELLS -> {
                        if ((u == -2 && v == -1 || u == 0 && v == 1 || u == 1 && v == -2) && h <= 3 + u)
                            state = h == 3 + u ? Pyrion.CHIME_STONE.get().defaultBlockState() : slate;
                    }
                    case STUMP -> {
                        if (r >= 2 && r <= 5.5 && !(v > 0 && u == 0) && h <= 1 + wear) state = wood;
                        if (u == 0 && v == 0 && h == 0) state = moss;
                    }
                    case CAPS -> {
                        if (r >= 5 && r <= 12 && h == 0 && (key & 7) == 0) state = ForestFlora.HONEY_CAP.block.get().defaultBlockState();
                    }
                    case RIB -> {
                        if (b == 0 && (t == 4 - a * a / 4 || a == 3 && t <= 3)) state = wood;
                        if (b == 0 && a <= 2 && t == 5 - a * a / 4) state = moss;
                    }
                    case PALMS -> {
                        if (r < 8 && (key & 3) == 0 && h == 0) state = ForestFlora.WOVEN_PALM.block.get().defaultBlockState();
                    }
                    case FINS -> {
                        if ((v == ridge || v == 0 && a <= 1) && a < 3 && h <= 3 - a) state = h == 3 - a ? stone : slate;
                        if (u == 0 && v == 1 && h == 0) state = Pyrion.CHIME_STONE.get().defaultBlockState();
                    }
                    case STEPS -> {
                        if (r <= 7 && (key & 3) != 0 && h <= 1 - v / 2)
                            state = h == 1 - v / 2 && (key & 1) == 0 ? moss : Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
                        else if (h == 0 && r > 7 && r < 13 && wear > .18) state = (key & 3) == 0 ? broken : moss;
                    }
                    case SPLINTER -> {
                        if (v == ridge && a < 3 && h <= 2 + wear) state = h == 1 && u == 0 ? light : wood;
                    }
                    case FLOWERS -> {
                        if (r <= 8 && h == 0 && (key & 7) == 0) state = ForestFlora.CREAM_STAR.block.get().defaultBlockState();
                    }
                }
                if (state == null) {
                    if (kind == Kind.WINDOW || kind == Kind.RIB) continue;
                    break;
                }
                if (!state.canSurvive(world, at) || !world.setBlock(at, state, Block.UPDATE_CLIENTS)) break;
                if ((kind == Kind.WINDFALL || kind == Kind.STUMP) && h <= 1 && state == wood) forage.windfall(at);
            }
        }
    }
}

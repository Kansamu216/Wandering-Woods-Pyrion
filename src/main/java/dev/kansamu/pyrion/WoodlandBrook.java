package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;

/** A spring north of the old fig walk. Distance along the brook increases westward. */
final class WoodlandBrook {
    private static final int HEAD = -264, LENGTH = 48, MID = 212;
    private static final int BLEND = 8;

    private WoodlandBrook() {}

    static boolean place(WorldGenLevel level, ChunkPos chunk) {
        if (chunk.x < -20 || chunk.x > -17 || chunk.z < 12 || chunk.z > 13
                || level.getLevel().dimension() != GroveTravel.WOODS
                || !(level instanceof WorldGenRegion region) || !chunk.equals(region.getCenter())
                || region.getChunk(chunk.x, chunk.z).getPersistedStatus() == ChunkStatus.FULL) return false;
        var seams = new ArrayList<Seam>(4);
        for (var side : Direction.Plane.HORIZONTAL) {
            var seam = Seam.read(region, chunk, side);
            if (seam != null) seams.add(seam);
        }
        boolean placed = false;
        var beds = new LinkedHashMap<BlockPos, Integer>();
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            int t = HEAD - x;
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                double edge = edge(t, z);
                boolean ordinary = Math.abs(z - MID) <= 8 && edge <= 5.5;
                if (!ordinary && (seams.isEmpty() || edge >= 14)) continue;
                int y = surface(t);
                var pos = new BlockPos(x, y, z);
                if (!level.ensureCanWrite(pos) || !free(level, pos)) continue;
                long key = RootWalk.siteKey(level.getSeed() ^ 0x6b21L, x, z);
                int ground = ground(level, x, z);
                if (ground == 60) continue;
                int rim = surface(t - 8);
                int target = 0;
                int planned = ordinary ? (int) Math.round(Mth.lerp(WoodlandAtlas.fade(edge, 2.25, 6), rim, ground)) : ground;
                for (var seam : seams) {
                    target = Math.max(target, seam.height(x, z, ground, planned));
                }
                if (target != 0) {
                    placed |= gradeShoulder(level, pos.atY(target), ground);
                    continue;
                }
                if (!ordinary) continue;
                int shoulder = edge <= 3.25 ? seamHeight(level, pos.atY(rim)) : 0;
                if (shoulder != 0) {
                    // End the channel on our side. The last dry row still seals the full spill height.
                    int height = Mth.clamp(shoulder, ground - 3, ground + 3);
                    placed |= grade(level, pos.atY(height), ground, height, Blocks.GRASS_BLOCK);
                } else if (wet(t, z) && surrounded(level, pos)) {
                    int depth = edge < -1.12 && t >= 0 && t % 16 >= 12 ? 2 : 1;
                    if (grade(level, pos.below(depth), ground, rim, lining(key))) beds.put(pos, depth);
                } else {
                    placed |= bank(level, pos, t, edge, ground, key);
                }
            }
        }
        // All banks are now in place. A rejected column may have left an open side.
        var blocked = new HashSet<BlockPos>();
        for (var entry : beds.entrySet()) {
            var pos = entry.getKey();
            int t = HEAD - pos.getX();
            int depth = entry.getValue();
            if (!contained(level, pos, depth, surface(t - 8), beds)) {
                blocked.add(pos);
                for (int y = pos.getY() - depth + 1; y <= surface(t - 8); y++)
                    put(level, pos.atY(y), Pyrion.CREEKSTONE.get());
            }
        }
        beds.keySet().removeAll(blocked);
        beds.forEach((pos, depth) -> channel(level, pos, HEAD - pos.getX(), depth, beds));
        return placed || !beds.isEmpty() || !blocked.isEmpty();
    }

    private static boolean free(WorldGenLevel level, BlockPos pos) {
        int x = pos.getX(), z = pos.getZ();
        return RegionMap.at(x, z) == RegionMap.Region.VEYRA && !FigSite.protectedColumn(level, x, z)
                && !WoodlandClearance.structure(level, pos) && !HighwoodPlan.onRoad(x, z, 10)
                && !ForestSanctuary.near(x, z, 4);
    }

    private static boolean surrounded(WorldGenLevel level, BlockPos pos) {
        for (var side : Direction.Plane.HORIZONTAL) {
            if (!free(level, pos.relative(side))) return false;
        }
        return true;
    }

    // Reserve a low shelf before the forest decorates the bank. Outside the bend, retain the original hillside.
    static double relief(int x, int z, double natural) {
        if (x < HEAD - LENGTH - 17 || x > HEAD + 17 || Math.abs(z - MID) > 19) return natural;
        int t = HEAD - x;
        double shore = edge(t, z);
        double shelf = surface(t - 4) + 1.5 + .65 * WoodlandAtlas.fade(shore, 2, 6);
        return Mth.lerp(WoodlandAtlas.fade(shore, 3, 14), shelf, natural);
    }

    static boolean corridor(int x, int z) {
        return x >= HEAD - LENGTH - 7 && x <= HEAD + 7 && Math.abs(z - MID) <= 8 && edge(HEAD - x, z) <= 3.25;
    }

    private static int surface(int t) {
        return 84 - (t >= 11 ? 1 : 0) - (t >= 27 ? 1 : 0) - (t >= 43 ? 1 : 0);
    }

    private static double axis(int t) {
        return MID + 1.72 * Math.sin(t * .31) + .62 * Math.sin(t * .66 - .8);
    }

    private static double edge(int t, int z) {
        int along = Mth.clamp(t, 0, LENGTH);
        double width = 1.72 + .42 * Math.cos(.45 * along) + .32 * Math.sin(.73 * along);
        // A plunge pool below each lip and a wider, rounded terminal pool.
        width += .8 * Math.max(0, 1 - Math.abs(along % 16 - 14) / 3.0);
        return Math.hypot(t - along, z - axis(along)) - width;
    }

    private static boolean wet(int t, int z) {
        return Math.abs(z - MID) <= 3 && edge(t, z) <= 0;
    }

    // Ignore crowns and understory when blending the outer bank into the original slope.
    private static int ground(WorldGenLevel level, int x, int z) {
        int top = Math.min(136, level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z));
        var p = new BlockPos.MutableBlockPos();
        for (int y = top; y > 60; y--) {
            var state = level.getBlockState(p.set(x, y, z));
            if (state.is(BlockTags.DIRT) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                    || state.is(Blocks.GRAVEL) || state.is(Pyrion.CREEKSTONE.get())) return y;
        }
        return 60;
    }

    // Sample a completed neighbour once, before any cuts. Never request FULL from a decoration
    // region: it exposes only the dependency already in its cache. A normal new shelf is unfinished
    // or has a lined crossing. In either case keep the original new-to-new generation path.
    record Seam(Direction side, int boundary, int[] columns) {
        static Seam read(WorldGenRegion region, ChunkPos chunk, Direction side) {
            int cx = chunk.x + side.getStepX(), cz = chunk.z + side.getStepZ();
            var neighbour = region.getChunk(cx, cz, ChunkStatus.SURFACE, false);
            if (neighbour == null || neighbour.getPersistedStatus() != ChunkStatus.FULL) return null;
            boolean alongX = side.getAxis() == Direction.Axis.X;
            int x = side == Direction.WEST ? chunk.getMinBlockX() - 1 : chunk.getMaxBlockX() + 1;
            int z = side == Direction.NORTH ? chunk.getMinBlockZ() - 1 : chunk.getMaxBlockZ() + 1;
            if (alongX && finishedCrossing(region, new BlockPos(x, surface(HEAD - x), MID + 1))) return null;
            int[] columns = new int[16];
            var p = new BlockPos.MutableBlockPos();
            for (int i = 0; i < 16; i++) {
                int px = alongX ? x : chunk.getBlockX(i);
                int pz = alongX ? chunk.getBlockZ(i) : z;
                for (int y = 136; y > 60; y--) {
                    var state = neighbour.getBlockState(p.set(px, y, pz));
                    if (!state.getFluidState().isEmpty() || state.hasBlockEntity()) break;
                    if (state.is(BlockTags.DIRT) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                            || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY)) {
                        columns[i] = y;
                        break;
                    }
                }
            }
            return new Seam(side, alongX ? x : z, columns);
        }

        // The height adapter blends out at edge 14, well past the planted bank. Descend from
        // the measured old surface one block per column until we meet the new slope or channel.
        int height(int x, int z, int ground, int planned) {
            boolean alongX = side.getAxis() == Direction.Axis.X;
            int distance = alongX ? (boundary - x) * side.getStepX() : (boundary - z) * side.getStepZ();
            int old = columns[(alongX ? z : x) & 15];
            if (distance < 1 || distance > BLEND || old == 0) return 0;
            if (old - distance > planned) return Math.min(old - distance, ground + BLEND);
            if (old + distance < planned) return Math.max(old + distance, ground - 3);
            return 0;
        }
    }

    private static Block lining(long key) {
        return (key & 7) < 3 ? Blocks.GRAVEL : (key & 7) == 3 ? Blocks.CLAY : Pyrion.CREEKSTONE.get();
    }

    // Read just the facing column. A fresh neighbour already has the shelf at the surface stage.
    // The channel crosses only X boundaries. A Z seam can touch the dry fringe at 207/208.
    // Zero leaves the normal channel plan intact. All nonzero heights are dry shoulders.
    static int seamHeight(WorldGenLevel level, BlockPos rim) {
        int local = rim.getX() & 15;
        int inset = Math.min(local, 15 - local);
        if (inset < 3) {
            var across = rim.relative(local < 8 ? Direction.WEST : Direction.EAST, inset + 1);
            if (!level.getFluidState(across).isEmpty()) return 0;
            if (highBank(level, across)) return rim.getY() + 3 - inset;
            if (inset < 2 && level.isEmptyBlock(across) && level.isEmptyBlock(across.below())
                    && level.isEmptyBlock(across.below(2))) return rim.getY() - 1 + inset;
        }
        if (rim.getZ() == 207 || rim.getZ() == 208) {
            var across = rim.getZ() == 207 ? rim.south() : rim.north();
            if (highBank(level, across)) return rim.getY() + 2;
        }
        return 0;
    }

    private static boolean highBank(WorldGenLevel level, BlockPos across) {
        for (int h = 4; h >= 0; h--) {
            var state = level.getBlockState(across.above(h));
            if (!state.is(BlockTags.DIRT) && !state.is(BlockTags.BASE_STONE_OVERWORLD)) return false;
        }
        return true;
    }

    // A single source over gravel can be a pond in an older chunk. Match the full shallow
    // cross-section and its seeded liner, without asking for a neighbour's decoration status.
    static boolean finishedCrossing(WorldGenLevel level, BlockPos pos) {
        int x = pos.getX(), t = HEAD - x;
        if (pos.getY() != surface(t) || !wet(t, pos.getZ())) return false;
        for (int z = MID - 3; z <= MID + 3; z++) {
            if (!wet(t, z)) continue;
            var p = new BlockPos(x, pos.getY(), z);
            var state = level.getBlockState(p);
            long key = RootWalk.siteKey(level.getSeed() ^ 0x6b21L, x, z);
            if (!state.is(Blocks.WATER) || !state.getFluidState().isSource()
                    || !level.getBlockState(p.below()).is(lining(key))
                    || !solid(level, p.below(2))) return false;
            if (!wet(t, z - 1) && !solid(level, p.north())) return false;
            if (!wet(t, z + 1) && !solid(level, p.south())) return false;
        }
        return true;
    }

    private static boolean solid(WorldGenLevel level, BlockPos p) {
        var state = level.getBlockState(p);
        return !state.hasBlockEntity() && state.getFluidState().isEmpty() && !state.is(BlockTags.LEAVES)
                && !(state.getBlock() instanceof LiquidBlockContainer) && state.isCollisionShapeFullBlock(level, p);
    }

    static boolean contained(WorldGenLevel level, BlockPos pos, int depth, int rim, Map<BlockPos, Integer> beds) {
        for (var side : Direction.Plane.HORIZONTAL) {
            var next = pos.relative(side);
            int along = HEAD - next.getX();
            if (beds.containsKey(next.atY(surface(along)))) continue;
            for (int y = pos.getY() - depth + 1; y <= rim; y++) {
                var p = next.atY(y);
                if (solid(level, p)) continue;
                if ((p.getX() >> 4) == (pos.getX() >> 4) || !finishedCrossing(level, p)) return false;
            }
        }
        return true;
    }

    private static void channel(WorldGenLevel level, BlockPos pos, int t, int depth, Map<BlockPos, Integer> beds) {
        boolean drop = surface(t) < surface(t - 1) && beds.containsKey(pos.east().above());
        for (int i = 0; i < depth; i++) put(level, pos.below(i), Blocks.WATER);
        if (drop) {
            var lip = pos.above();
            level.setBlock(lip, Fluids.FLOWING_WATER.getFlowing(7, false).createLegacyBlock(), Block.UPDATE_CLIENTS);
            level.scheduleTick(lip, Fluids.WATER, 5);
        }
    }

    private static boolean bank(WorldGenLevel level, BlockPos pos, int t, double edge, int ground, long key) {
        // A spill can travel seven blocks over the next pool. Keep its entire rim at lip height.
        int rim = surface(t - 8);
        double blend = WoodlandAtlas.fade(edge, 2.25, 6);
        boolean rock = edge < 1.4 && (key & 7) < 4;
        int rise = (rock && (key & 8) == 0 || edge > 1.25) ? 1 : 0;
        if (t <= -1 && edge < 1.8) rise += 1;
        int y = (int) Math.round(Mth.lerp(blend, rim + rise, ground));
        if (edge > 3 && y == ground) return false;
        Block top = rock ? ((key & 16) == 0 ? Pyrion.CREEKSTONE.get() : Blocks.MOSSY_COBBLESTONE)
                : (key & 24) == 0 ? Blocks.ROOTED_DIRT : edge < 2 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK;
        var bank = pos.atY(y);
        if (!grade(level, bank, ground, y, top)) return false;
        if (rock || (key >> 5 & 7) >= 5 || !level.ensureCanWrite(bank.above()) || !level.isEmptyBlock(bank.above())) return true;
        Block plant = switch ((int) (key >> 9 & 7)) {
            case 0, 1 -> WorkshopTrees.FAN_FERN.get();
            case 2, 3, 4 -> Blocks.FERN;
            case 5 -> ForestFlora.POND_STAR.block.get();
            default -> Blocks.SHORT_GRASS;
        };
        if (plant.defaultBlockState().canSurvive(level, bank.above())) put(level, bank.above(), plant);
        return true;
    }

    static boolean grade(WorldGenLevel level, BlockPos floor, int ground, int rim, Block top) {
        return grade(level, floor, ground, rim, top, false);
    }

    static boolean gradeShoulder(WorldGenLevel level, BlockPos floor, int ground) {
        return grade(level, floor, ground, floor.getY(), Blocks.GRASS_BLOCK, true);
    }

    private static boolean grade(WorldGenLevel level, BlockPos floor, int ground, int rim, Block top, boolean shoulder) {
        int y = floor.getY();
        if (y - ground > (shoulder ? BLEND : 3) || ground - y > 7) return false;
        // A naturally solid subsoil is already a seal. Leave buried ore intact.
        int base = Math.min(ground, y - 3);
        while (base < y) {
            var p = floor.atY(base);
            var existing = level.getBlockState(p);
            if (existing.hasBlockEntity() || !existing.getFluidState().isEmpty()
                    || !(existing.is(BlockTags.BASE_STONE_OVERWORLD) || existing.is(BlockTags.DIRT)
                    || existing.is(net.neoforged.neoforge.common.Tags.Blocks.ORES))) break;
            base++;
        }
        // Do not start a freestanding plug in a cave or build up from a hanging soil cap.
        if (!solid(level, floor.atY(base - 1))
                || y > ground && !solid(level, floor.atY(ground - 1))) return false;
        int clear = Math.max(ground + 1, rim);
        // Inspect the entire cut, including the root on the original soil, before changing any support.
        for (int h = base; h <= clear; h++) {
            var p = floor.atY(h);
            var state = level.getBlockState(p);
            if (!level.ensureCanWrite(p) || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                    || state.is(net.neoforged.neoforge.common.Tags.Blocks.ORES)
                    || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) return false;
            if (!(state.isAir() || state.is(BlockTags.DIRT) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                    || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Pyrion.CREEKSTONE.get())
                    || state.is(Blocks.MOSS_CARPET) || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN)
                    || state.getBlock() instanceof FanFern)) return false;
        }
        for (int h = base; h < y; h++) {
            put(level, floor.atY(h), shoulder || h == y - 1 ? Blocks.DIRT : Pyrion.CREEKSTONE.get());
        }
        put(level, floor, top);
        for (int h = y + 1; h <= clear; h++) {
            var p = floor.atY(h);
            if (!level.isEmptyBlock(p)) put(level, p, Blocks.AIR);
        }
        return true;
    }

    private static void put(WorldGenLevel level, BlockPos pos, Block block) {
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}

package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import dev.kansamu.pyrion.RootPitLayout.Material;
import static dev.kansamu.pyrion.RootPitLayout.Material.*;

/** Local v points downhill. Each invocation handles only the current chunk. */
final class HollowHillPiece extends StructurePiece {
    private final BlockPos center;
    private final Direction downhill;
    private final boolean wet;
    private final long seed;

    HollowHillPiece(BlockPos center, Direction downhill, boolean wet, long seed) {
        super(RootPit.HILL_PIECE.get(), 0, new BoundingBox(center.getX() - 15 + Math.min(0, downhill.getStepX() * 7), center.getY() - 12,
                center.getZ() - 15 + Math.min(0, downhill.getStepZ() * 7), center.getX() + 15 + Math.max(0, downhill.getStepX() * 7), center.getY() + 20, center.getZ() + 15 + Math.max(0, downhill.getStepZ() * 7)));
        this.center = center;
        this.downhill = downhill;
        this.wet = wet;
        this.seed = seed;
    }

    HollowHillPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(RootPit.HILL_PIECE.get(), tag);
        center = BlockPos.of(tag.getLong("Center"));
        downhill = Direction.from2DDataValue(tag.getInt("Mouth"));
        wet = tag.getBoolean("Wet");
        seed = tag.getLong("Seed");
    }

    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("Center", center.asLong());
        tag.putInt("Mouth", downhill.get2DDataValue());
        tag.putBoolean("Wet", wet);
        tag.putLong("Seed", seed);
    }

    BlockPos site(int u, int h, int v) {
        return center.relative(downhill, v).relative(downhill.getClockWise(), u).above(h);
    }

    static int pathHeight(int v) {
        return Math.clamp(Math.floorDiv(v - 11, 2), -4, 0);
    }

    @Override public void postProcess(WorldGenLevel level, StructureManager manager, ChunkGenerator generator,
            RandomSource random, BoundingBox chunkBox, ChunkPos chunk, BlockPos origin) {
        var spur = !wet && chunkBox.isInside(center) ? dryBranch(level, chunkBox) : java.util.List.<BlockPos>of();
        double phase = (seed & 255) * .02454;
        for (int v = -11; v <= 14; v++) {
            for (int u = -11; u <= 11; u++) {
                var base = site(u, 0, v);
                if (!chunkBox.isInside(base) || !level.ensureCanWrite(base)) continue;
                int surface = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, base.getX(), base.getZ()) - base.getY() - 1;
                int roll = Math.floorMod(RootWalk.siteKey(seed, u, v), 100);
                column(level, base, u, v, surface, phase, roll);
            }
        }
        for (var step : spur) {
            if (!step.equals(spur.getLast()) || !level.getBlockState(step.below()).isSolid()) put(level, step, -1, DUSK_SLATE);
            for (int h = 0; h < 3; h++) put(level, step, h, AIR);
        }
    }

    // Survey untouched terrain before carving. Leave the shelf and the last natural landing intact.
    private java.util.List<BlockPos> dryBranch(WorldGenLevel level, BoundingBox clip) {
        for (int side : new int[]{1, -1}) {
            for (int u : new int[]{7, 8}) {
                for (int end = 4; end >= 0; end--) {
                    for (int depth = 6; depth <= 10; depth++) {
                        var landing = site(u, -depth, end * side);
                        if (!clip.isInside(landing) || !level.getBlockState(landing.below()).isSolid()
                                || !level.isEmptyBlock(landing) || !level.isEmptyBlock(landing.above())
                                || !level.isEmptyBlock(landing.above(2)) || level.canSeeSky(landing)) continue;
                        int length = u - 1 + 4 - end;
                        if (depth - 3 > length) continue;
                        var route = new java.util.ArrayList<BlockPos>();
                        for (int i = 1; i <= length; i++) {
                            int height = -4 - (depth - 4) * i / length;
                            var step = site(Math.min(1 + i, u), height, side * (4 - Math.max(0, i + 1 - u)));
                            if (!dryStep(level, clip, step, i == length)) break;
                            route.add(step);
                            if (i == length) return route;
                        }
                    }
                }
            }
        }
        return java.util.List.of();
    }

    private boolean dryStep(WorldGenLevel level, BoundingBox clip, BlockPos step, boolean landing) {
        for (int h = -1; h <= 3; h++) {
            var p = step.above(h);
            if (!clip.isInside(p) || !level.ensureCanWrite(p)) return false;
            var state = level.getBlockState(p);
            if (!state.getFluidState().isEmpty() || state.hasBlockEntity()) return false;
            if (h == 3 && state.getBlock() instanceof net.minecraft.world.level.block.FallingBlock) return false;
            if (h < 3 && !landing && !state.isAir() && !state.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                    && !state.is(net.minecraft.tags.BlockTags.DIRT) && !state.is(net.minecraft.world.level.block.Blocks.GRAVEL)) return false;
            if (h < 0 || h == 3) continue;
            for (var side : Direction.Plane.HORIZONTAL) {
                var next = p.relative(side);
                if (!clip.isInside(next)) {
                    // At the edge only an already open, untouched landing is permissible.
                    if (!landing && !level.isEmptyBlock(p)) return false;
                } else if (!level.getFluidState(next).isEmpty()) return false;
            }
        }
        return true;
    }

    boolean hasStash() {
        return !wet && Math.floorMod(seed >>> 11, 4) == 0;
    }

    private void column(WorldGenLevel level, BlockPos base, int u, int v, int surface, double phase, int roll) {
        double fold = Math.sin(.57 * u + .22 * v + phase) + .65 * Math.cos(.78 * v - .24 * u);
        double radius = Math.hypot(u + .8 * Math.sin(v * .45 + phase), v * (wet ? .98 : .88)) + .65 * fold;
        double rib = Math.abs(u - 1.45 * Math.sin(v * .42 + phase));
        boolean passage = v >= 3 && (rib < 2.6 || Math.abs(u) <= 1);
        boolean lane = v >= -4 && Math.abs(u) <= 1;
        boolean vein = !wet && u >= 4 && u <= 6 && Math.abs(v) <= 2;
        boolean core = vein && Math.abs(v) <= 1;
        int feet = pathHeight(v);
        int top = Math.min(18, surface);
        if (radius > 8.3 && !passage && !core) {
            if (top < -2 || top > 16 || surface != top) return;
            boolean root = Math.abs(rib - 3.4) < .85 && v >= 5 && v <= 12;
            boolean spur = Math.abs(radius - 9.2) < .85 && fold > .48;
            if (root || spur) {
                Material exposed = wet || root ? (downhill.getAxis() == Direction.Axis.Z ? ROOT_Z : ROOT_X) : CALCITE;
                put(level, base, top, exposed);
                if (roll < 64) put(level, base, top + 1, wet ? CARPET : DUSK_SLATE);
            }
            return;
        }
        int floor = lane || passage ? feet - 1 : -5 + (int)Math.round(.52 * fold + Math.max(0, radius - 5) * .65);
        double pool = Math.hypot((u - 4) * 1.15, v + .7) + .3 * fold;
        boolean pond = wet && pool < 2.65 && u >= 2 && v < 3;
        boolean bank = wet && pool < 4.4 && !lane && !passage;
        if (bank || core) floor = -5;
        int ceiling = 5 - (int)Math.round(radius * radius * .115 + .75 * fold);
        if (core) ceiling = Math.max(ceiling, floor + 5);
        if (passage) ceiling = Math.max(ceiling, feet + (rib < 1.6 ? 4 : 3));
        if (lane) ceiling = Math.max(ceiling, feet + 3);
        if (ceiling <= floor + 1 && !pond || surface < floor - 3) return;
        boolean daylight = v >= 9 && passage;
        if (daylight) ceiling = Math.max(ceiling, top + 1);
        Material stone = wet ? CREEKSTONE : DUSK_SLATE;
        Material bed = wet && !pond && (bank || fold > -.4) ? MOSS : stone;
        put(level, base, floor - 2, stone);
        put(level, base, floor - 1, pond && pool < 1.35 ? WATER : stone);
        put(level, base, floor, pond ? WATER : bed);
        for (int h = floor + 1; h < ceiling; h++) put(level, base, h, AIR);
        if (!daylight) {
            int crown = (int)Math.round(1.3 + .8 * fold + Math.max(0, 2.5 - radius * .39));
            int cap = Math.min(18, Math.max(ceiling + Math.max(1, crown), top));
            for (int h = ceiling; h <= cap; h++) {
                if (h > ceiling && h < surface && !level.getBlockState(base.above(h)).isAir()) continue;
                put(level, base, h, h == cap ? (roll < 15 ? ROOTED : MOSS) : h == ceiling ? stone : ROOTED);
            }
            if (ceiling - floor > 5 && !lane && !passage) {
                if (pond && u == 4 && v == -1) {
                    put(level, base, ceiling, ROOT_Y);
                    put(level, base, ceiling - 1, ROOT_LAMP);
                } else if (bank && fold > .25 && roll < 30) {
                    put(level, base, ceiling, ROOT_Y);
                    put(level, base, ceiling - 1, BLOOM);
                } else if (!wet && u >= 2 && Math.abs(v + 2) <= 1 && roll < 32) {
                    put(level, base, ceiling, CALCITE);
                    put(level, base, ceiling - 1, HANGING_RING_BLOOM);
                }
            }
        }
        if (lane || passage || pond || ceiling - floor < 3) return;
        if (u == -2 && v == -2 && hasStash()) {
            var stash = base.above(floor + 1);
            if (level.isEmptyBlock(stash) && level.isEmptyBlock(stash.above())) {
                level.setBlock(stash, RainCache.state(downhill.getCounterClockWise(), 1, false), 2);
                return;
            }
        }
        double root = Math.hypot(u + 3.7 + .4 * fold, v - .7);
        if (root < (wet ? 1.7 : 1.1)) {
            for (int h = floor + 1; h <= ceiling; h++) put(level, base, h, ROOT_Y);
        } else if (root < 3.5 && ceiling - floor > 4) {
            int length = 1 + (int)((3.5 - root) * 1.2);
            for (int j = 0; j < length; j++) put(level, base, ceiling - j, ROOT_Y);
            if (wet && fold > 0 && roll < 27) put(level, base, ceiling - length, BLOOM);
            if (root < 2.5) put(level, base, floor + 1, downhill.getAxis() == Direction.Axis.Z ? ROOT_X : ROOT_Z);
        } else if (bank && (u == 2 && v == 2 || pool < 3.7 && v > 0 && roll < 45)) {
            put(level, base, floor + 1, ROOT_BLOOM);
        } else if (wet && bed == MOSS && roll < (bank ? 58 : 24)) {
            put(level, base, floor + 1, fold > .45 ? FROND : CARPET);
        } else if (vein) {
            int height = Math.min(ceiling - floor - 1, u - 3 + (v == 0 || v == 1 ? 1 : 0));
            int bend = (seed & 4) == 0 ? -1 : 1;
            for (int h = 1; h <= height; h++) {
                Material ore = h == height ? CHIME_STONE : DUSK_SLATE;
                if (h == 1 && u == 4 && (v == 0 || v == 1)) ore = RING_ORE;
                if (h == 1 && u == 5 && (v == 0 || v == bend)) ore = RING_ORE;
                if (u == 6 && v == bend && h <= 2 && (seed & 8) != 0) ore = RING_ORE;
                if (u == 6 && v == 0 && h == 1) ore = RICH_ORE;
                put(level, base, floor + h, ore);
            }
            if (u == 4 && v == 0) put(level, base, floor + height + 1, RING_BLOOM);
        }
    }

    private static void put(WorldGenLevel level, BlockPos base, int h, Material material) {
        level.setBlock(base.above(h), RootPitPiece.state(material), 2);
    }
}

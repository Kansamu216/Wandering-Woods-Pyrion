package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Keep at most one host of each kind from the existing ground and windfall passes.
 * Attachments come last so they never affect the outline of a tree or a fallen trunk. */
final class SurfaceForage {
    private final WorldGenLevel world;
    private final ChunkPos chunk;
    private BlockPos fig;
    private BlockPos windfall;
    private long figRank = Long.MAX_VALUE;
    private long woodRank = Long.MAX_VALUE;

    SurfaceForage(WorldGenLevel world, ChunkPos chunk) {
        this.world = world;
        this.chunk = chunk;
    }

    void fig(BlockPos foot) {
        if (!world.getBiome(foot).is(Pyrion.id("banyan_grove"))) return;
        long rank = RootWalk.siteKey(world.getSeed() ^ 0x915cL, foot.getX(), foot.getZ());
        if (rank < figRank && allowed(foot)) {
            figRank = rank;
            fig = foot.above();
        }
    }

    void windfall(BlockPos log) {
        long rank = RootWalk.siteKey(world.getSeed() ^ Mth.getSeed(log), log.getX(), log.getZ());
        if (rank < woodRank && allowed(log)) {
            woodRank = rank;
            windfall = log.immutable();
        }
    }

    void place() {
        if (fig != null) dress(fig, figRank, true);
        if (windfall != null) dress(windfall, woodRank, false);
        shore();
    }

    // Windfalls and their companions must respect the same landmark and chunk boundaries.
    boolean allowed(BlockPos pos) {
        int x = pos.getX(), z = pos.getZ();
        if ((x >> 4) != chunk.x || (z >> 4) != chunk.z || !world.ensureCanWrite(pos)) return false;
        if (WoodlandClearance.reserved(world, pos) || FigSite.protectedColumn(world, x, z)
                || Underwood.pit(x, z) || Underwood.rockFace(x, z)) return false;
        if (Math.abs(x - Underwood.TREE_X) <= 12 && Math.abs(z - Underwood.TREE_Z) <= 12
                || Math.abs(x - Underwood.SINK_X) <= 14 && Math.abs(z - Underwood.SINK_Z) <= 14
                || Math.abs(x - GroveArch.X) < 9 && Math.abs(z - GroveArch.Z) < 5) return false;
        // Keep clear of the root bridge, crown, cove, stone window and creek crossings.
        if (Math.abs(x + 296) <= 31 && Math.abs(z - 160) <= 13 || Math.hypot(x + 264, z + 72) <= 30
                || Math.hypot((x - 248) * .82, z - 408) <= 30 || Math.hypot(x - 264, z - 104) <= 12) return false;
        if (z < HighwoodPlan.INLET_Z || Math.abs(x - WoodlandAtlas.inletX(z)) > 48) return true;
        int reach = Math.floorDiv(z + 20, 96);
        return Math.abs(z - CreekTree.crossingZ(world.getSeed(), reach)) > 20;
    }

    private void dress(BlockPos log, long key, boolean living) {
        var face = Direction.from2DDataValue((int) key & 3);
        for (int turn = 0; turn < 4; turn++, face = face.getClockWise()) {
            var at = log.relative(face);
            var front = at.relative(face);
            if (!allowed(at) || !allowed(front) || !world.isEmptyBlock(at) || !world.isEmptyBlock(front)) continue;
            if (living) {
                if (!footing(at.below()) || !footing(front.below())) continue;
                SapKnot.attach(world, at, face);
                if (!world.getBlockState(at).is(Pyrion.SAP_KNOT.get())) continue;
                var back = face.getOpposite();
                var shell = log.relative(back);
                if ((key & 4) == 0 && allowed(shell) && world.isEmptyBlock(shell)) {
                    var state = Pyrion.CICADA_SHELL.get().defaultBlockState().setValue(FigCicada.FACE, back);
                    if (state.canSurvive(world, shell)) world.setBlock(shell, state, Block.UPDATE_CLIENTS);
                }
            } else {
                ApricotBracket.attach(world, log, face);
                if (!world.getBlockState(at).is(Pyrion.APRICOT_BRACKET.get())) continue;
            }
            var side = (key & 8) == 0 ? face.getClockWise() : face.getCounterClockWise();
            var flora = living ? ForestFlora.FIG_ORCHID : ForestFlora.HONEY_CAP;
            companion(at.relative(side), flora);
            companion(front.relative((key & 16) == 0 ? side : side.getOpposite()), flora);
            return;
        }
    }

    private boolean footing(BlockPos pos) {
        return lowCover(pos) && Block.canSupportCenter(world, pos.below(), Direction.UP);
    }

    private boolean lowCover(BlockPos pos) {
        var state = world.getBlockState(pos);
        return state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.MOSS_CARPET);
    }

    private void companion(BlockPos column, ForestFlora flora) {
        if (!allowed(column)) return;
        var plant = flora.block.get().defaultBlockState();
        for (int dy = 1; dy >= -2; dy--) {
            var at = column.above(dy);
            if (!lowCover(at) || !plant.canSurvive(world, at)) continue;
            if (!TrailGrade.soil(world, at.below()) && !world.getBlockState(at.below()).is(Blocks.MOSS_BLOCK)) continue;
            world.setBlock(at, plant, Block.UPDATE_CLIENTS);
            return;
        }
    }

    private void shore() {
        if (chunk.getMaxBlockZ() < HighwoodPlan.INLET_Z
                || Math.abs(chunk.getMiddleBlockX() - HighwoodPlan.CREEK_X) > 80) return;
        int start = (int) RootWalk.siteKey(world.getSeed() ^ 0x3ab2L, chunk.x, chunk.z);
        for (int row = 0; row < 16; row++) {
            int z = chunk.getBlockZ((start + 7 * row) & 15);
            if (z < HighwoodPlan.INLET_Z) continue;
            double channel = WoodlandAtlas.inletX(z);
            int lo = Math.max(chunk.getMinBlockX(), Mth.ceil(channel - 15));
            int hi = Math.min(chunk.getMaxBlockX(), Mth.floor(channel + 15));
            for (int x = lo; x <= hi; x++) {
                if (Math.abs(x - channel) < 3) continue;
                long key = RootWalk.siteKey(world.getSeed() ^ 0xf134L, x, z);
                if ((key & 3) != 0 || ForestFloor.drift(world.getSeed(), x, z) < -.15) continue;
                var fruit = new BlockPos(x, world.getSeaLevel(), z);
                if (!ShoreFruit.openWater(world.getBlockState(fruit.below())) || !allowed(fruit)) continue;
                var old = world.getBlockState(fruit);
                if (!old.isAir() && !old.is(Blocks.LILY_PAD)) continue;
                var inland = x < channel ? Direction.WEST : Direction.EAST;
                var bank = fruit.relative(inland);
                var reed = Pyrion.BENT_REED.get().defaultBlockState().setValue(BentReed.FACE, inland.getOpposite());
                var grass = reedSite(bank, reed);
                if (grass == null) continue;
                var drift = Pyrion.STRANDED_FRUIT.get().defaultBlockState();
                if (!drift.canSurvive(world, fruit) || !world.setBlock(fruit, drift, Block.UPDATE_CLIENTS)) continue;
                world.setBlock(grass, reed, Block.UPDATE_CLIENTS);
                var other = reedSite((key & 4) == 0 ? bank.north() : bank.south(), reed);
                if (other != null) world.setBlock(other, reed, Block.UPDATE_CLIENTS);
                return;
            }
        }
    }

    private BlockPos reedSite(BlockPos bank, BlockState reed) {
        if (!allowed(bank)) return null;
        for (int rise = 0; rise <= 2; rise++) {
            var at = bank.above(rise);
            if (lowCover(at) && reed.canSurvive(world, at)) return at;
        }
        return null;
    }
}

package dev.kansamu.pyrion;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

/** Outer shelf fan beds. The tallest fronds curl over a swim-through on the lee side. */
final class LossaFanGarden {
    private final BlockPos bed;
    private final Direction wing;
    private final Map<BlockPos, BlockState> parts = new LinkedHashMap<>();

    private LossaFanGarden(BlockPos bed, Direction wing) {
        this.bed = bed;
        this.wing = wing;
    }

    static void decorate(WorldGenLevel world, ChunkPos chunk) {
        if (!(world instanceof WorldGenRegion region) || !region.getCenter().equals(chunk)
                || world.getLevel().dimension() != GroveTravel.WOODS
                || region.getChunk(chunk.x, chunk.z).getPersistedStatus() == ChunkStatus.FULL) return;
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        if (LossaShelf.weight(x, z, RegionMap.shore(x, z)) < .98
                || Math.abs(x - Horizons.trenchX(z)) < 94) return;
        long seed = world.getSeed();
        double bank = ForestFloor.noise(seed ^ 0xd711bL, x, z, 45);
        long site = RootWalk.siteKey(seed ^ 0x724eaL, chunk.x, chunk.z);
        BlockPos foot = null;
        if (bank > .06 && (site & 3) != 0) {
            for (int i = 0; i < 12; i++) {
                long roll = RootWalk.siteKey(site, i, 1);
                int px = chunk.getBlockX(6 + (int) (roll & 3));
                int pz = chunk.getBlockZ(6 + (int) (roll >>> 2 & 3));
                var base = floor(world, px, pz);
                if (base.getY() < 9 || base.getY() > LossaForest.CANOPY_TOP - 9) continue;
                var across = Direction.from2DDataValue((int) (roll >>> 4 & 3));
                if (build(world, base, across, roll)) {
                    foot = base;
                    break;
                }
            }
        }
        // Low satellite colonies follow the same current across seams, with bare sand between them.
        for (int px = chunk.getMinBlockX(); px <= chunk.getMaxBlockX(); px++) {
            for (int pz = chunk.getMinBlockZ(); pz <= chunk.getMaxBlockZ(); pz++) {
                if (foot != null && Math.abs(foot.getX() - px) <= 5 && Math.abs(foot.getZ() - pz) <= 5) continue;
                if (LossaShelf.veilPatch(seed, px, pz)) {
                    var bed = floor(world, px, pz);
                    if (bed.getY() >= 41 && bed.getY() <= 58 && LossaShelf.plantVeil(world, bed)) continue;
                }
                if (bank < -.25) continue;
                long roll = RootWalk.siteKey(seed ^ 0xa113eL, px, pz);
                if ((roll & 7) >= 3) continue;
                double flow = ForestFloor.noise(seed ^ 0xd711bL, px, pz, 45);
                double tuft = ForestFloor.noise(seed ^ 0x233aL, px, pz, 5.5);
                if (flow < -.08 || tuft + .58 * flow < .46) continue;
                var base = floor(world, px, pz);
                if (base.getY() < 9 || base.getY() > LossaForest.CANOPY_TOP - 2 || !ground(world, base)) continue;
                var p = base.above();
                if (!world.ensureCanWrite(p) || !Tidewillow.water(world.getBlockState(p))
                        || !Tidewillow.water(world.getBlockState(p.above()))) continue;
                boolean cool = base.getY() < 34;
                Block accent = cool ? Blocks.BUBBLE_CORAL_FAN : Blocks.HORN_CORAL_FAN;
                if (tuft > .55) accent = cool ? Blocks.TUBE_CORAL : Blocks.FIRE_CORAL;
                var state = (roll >>> 5 & 15) == 0 ? Blocks.SEA_PICKLE.defaultBlockState() : accent.defaultBlockState();
                if (state.canSurvive(world, p)) world.setBlock(p, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    private static BlockPos floor(WorldGenLevel world, int x, int z) {
        return new BlockPos(x, world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1, z);
    }

    private static boolean ground(WorldGenLevel world, BlockPos pos) {
        var state = world.getBlockState(pos);
        return (state.is(Pyrion.SHELL_LIMESTONE.get()) || state.is(Pyrion.SHELLSTONE.get())
                || state.is(Blocks.SAND) || state.is(Pyrion.TIDE_STONE.get()))
                && world.getBlockState(pos.below()).isCollisionShapeFullBlock(world, pos.below());
    }

    private BlockPos at(int u, int h, int v) {
        return bed.relative(wing, u).relative(wing.getClockWise(), v).above(h);
    }

    // Follow the bottom down to the fan lip. Skip occupied steps instead of lifting or clearing them.
    private void trail(WorldGenLevel world, ChunkPos chunk, long roll) {
        int bend = (int) (roll >>> 11 & 1);
        for (int v = 3; v <= 6; v++) {
            int u = v == 3 ? -1 : v == 4 ? -1 - bend : v == 5 ? -bend : 1;
            var point = at(u, 0, v);
            if (!chunk.equals(new ChunkPos(point))) continue;
            var base = floor(world, point.getX(), point.getZ());
            if (Math.abs(base.getY() - bed.getY()) > 2 || !ground(world, base)) continue;
            var p = base.above();
            if (!world.ensureCanWrite(p) || !Tidewillow.water(world.getBlockState(p))
                    || !Tidewillow.water(world.getBlockState(p.above()))) continue;
            Block accent = v == 4 ? Blocks.SEA_PICKLE : v == 6 ? Blocks.TUBE_CORAL_FAN : HorizonMaterials.TIDE_VEIL.get();
            world.setBlock(p, accent.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void add(int u, int h, int v, Block block) {
        parts.put(at(u, h, v), block.defaultBlockState());
    }

    private void shape(long roll) {
        Block shell = Pyrion.SHELL_LIMESTONE.get();
        boolean cool = bed.getY() < 34;
        Block vein = cool ? Blocks.TUBE_CORAL_BLOCK : Blocks.FIRE_CORAL_BLOCK;
        Block lobe = cool ? Blocks.BUBBLE_CORAL_BLOCK : Blocks.BRAIN_CORAL_BLOCK;
        Block fringe = cool ? Blocks.BUBBLE_CORAL_FAN : Blocks.HORN_CORAL_FAN;
        Block veil = HorizonMaterials.TIDE_VEIL.get();
        // A pale buttress, a dim lip and a brighter harvest hidden behind the spine.
        for (int h = 1; h <= 5; h++) add(0, h, 0, h <= 3 ? shell : vein);
        add(-1, 2, 0, shell);
        add(0, 2, 1, shell);
        add(0, 3, 1, Blocks.SEA_PICKLE);
        add(0, 2, -1, shell);
        add(0, 3, -1, Blocks.HORN_CORAL_BLOCK);
        parts.put(at(0, 4, -1), Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 4));

        // Split into two unequal cups. Turn the far ribs out of plane and leave windows between tips.
        add(-1, 3, 0, vein);
        add(-2, 3, 0, vein);
        add(-2, 4, 0, lobe);
        add(-2, 5, 0, lobe);
        add(-2, 6, 0, veil);
        add(-3, 4, 0, vein);
        add(-3, 4, 1, vein);
        add(-3, 5, 1, lobe);
        add(-4, 5, 1, lobe);
        int left = 6 + (int) (roll >>> 6 & 1);
        for (int h = 6; h < left; h++) add(-4, h, 1, lobe);
        add(-4, left, 1, fringe);
        add(0, 6, 0, vein);
        add(0, 6, -1, lobe);
        add(-1, 6, -1, lobe);
        add(-1, 7, -1, vein);
        add(-1, 8, -1, veil);
        if ((roll & 512) != 0) {
            add(-1, 7, -2, lobe);
            add(-2, 7, -2, lobe);
            add(-2, 8, -2, fringe);
        }
        add(1, 5, 0, vein);
        add(1, 5, -1, vein);
        add(2, 5, -1, lobe);
        add(2, 5, 0, vein);
        add(2, 5, 1, lobe);
        add(2, 6, 1, veil);
        add(2, 6, -1, vein);
        add(2, 7, -1, lobe);
        add(2, 8, -1, fringe);
        add(3, 6, -1, vein);
        add(3, 6, 0, vein);
        add(4, 6, 0, lobe);
        if ((roll & 1024) != 0) {
            add(3, 5, 1, vein);
            add(3, 4, 1, lobe);
            add(3, 4, 2, lobe);
            add(3, 5, 2, fringe);
        }
        int turn = (roll & 128) == 0 ? 1 : -1;
        add(4, 6, turn, vein);
        add(4, 7, turn, lobe);
        if ((roll & 256) != 0) {
            add(5, 7, turn, lobe);
            add(5, 8, turn, fringe);
        }
        add(4, 8, turn, lobe);
        add(4, 9, turn, fringe);
    }

    // Grow a complete short fork or leave the parent bare. Each step touches its predecessor.
    private void curl(WorldGenLevel world, ChunkPos chunk, BlockPos start, Block stem, Block tip,
                      Direction... steps) {
        var chain = new BlockPos[steps.length];
        var p = start;
        for (int i = 0; i < steps.length; i++) {
            p = p.relative(steps[i]);
            if (!free(world, chunk, p)) return;
            chain[i] = p;
        }
        var crown = p.above();
        if (!free(world, chunk, crown) || !Tidewillow.water(world.getBlockState(crown.above()))) return;
        for (var piece : chain) parts.put(piece, stem.defaultBlockState());
        parts.put(crown, tip.defaultBlockState());
    }

    private boolean free(WorldGenLevel world, ChunkPos chunk, BlockPos p) {
        return chunk.equals(new ChunkPos(p)) && !parts.containsKey(p) && world.ensureCanWrite(p)
                && Tidewillow.water(world.getBlockState(p));
    }

    private void forks(WorldGenLevel world, ChunkPos chunk, long roll) {
        var front = wing.getClockWise();
        var back = front.getOpposite();
        var left = wing.getOpposite();
        boolean cool = bed.getY() < 34;
        Block lobe = cool ? Blocks.BUBBLE_CORAL_BLOCK : Blocks.BRAIN_CORAL_BLOCK;
        Block rib = cool ? Blocks.TUBE_CORAL_BLOCK : Blocks.FIRE_CORAL_BLOCK;
        Block bud = cool ? Blocks.TUBE_CORAL : Blocks.FIRE_CORAL;
        Block veil = HorizonMaterials.TIDE_VEIL.get();
        // Keep daylight between the ribs. Only the rear fork needs a tall solid spine.
        curl(world, chunk, at(-1, 2, 0), lobe, veil, front, left);
        curl(world, chunk, at(2, 7, -1), rib, bud, back, (roll & 4096) != 0 ? left : wing, Direction.UP);
        var crest = at(0, 7, 0);
        if (free(world, chunk, crest) && Tidewillow.water(world.getBlockState(crest.above()))) {
            parts.put(crest, veil.defaultBlockState());
        }
        if ((roll & 256) == 0) {
            curl(world, chunk, at(4, 6, 0), lobe, veil, wing);
        }
        // A single pair nestles against one shoulder, below the skyline and clear of the swim lane.
        var glow = (roll & 64) == 0 ? at(-3, 6, 1) : at(2, 6, 0);
        if (free(world, chunk, glow) && Tidewillow.water(world.getBlockState(glow.above()))) {
            parts.put(glow, Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 2));
        }
    }

    private void lace(WorldGenLevel world, ChunkPos chunk, BlockPos parent, Direction face, Block fan) {
        if (!parts.containsKey(parent)) return;
        var p = parent.relative(face);
        if (!free(world, chunk, p)) return;
        var state = fan.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, face);
        if (state.canSurvive(world, p)) world.setBlock(p, state, Block.UPDATE_CLIENTS);
    }

    private void fringe(WorldGenLevel world, ChunkPos chunk, long roll) {
        var front = wing.getClockWise();
        var left = wing.getOpposite();
        boolean cool = bed.getY() < 34;
        Block inner = cool ? Blocks.TUBE_CORAL_WALL_FAN : Blocks.BRAIN_CORAL_WALL_FAN;
        Block rim = cool ? Blocks.BUBBLE_CORAL_WALL_FAN : Blocks.HORN_CORAL_WALL_FAN;
        Block accent = cool ? Blocks.BRAIN_CORAL_WALL_FAN : Blocks.FIRE_CORAL_WALL_FAN;
        // Wrap short overlapping fans around the elbows.
        lace(world, chunk, at(-2, 2, 1), front, rim);
        lace(world, chunk, at(-1, 3, 0), front, inner);
        lace(world, chunk, at(-2, 4, 0), front, rim);
        lace(world, chunk, at(-3, 4, 1), front, inner);
        lace(world, chunk, at(-3, 5, 1), front, accent);
        lace(world, chunk, at(-4, 5, 1), front, rim);
        lace(world, chunk, at(-4, 5, 1), left, inner);
        lace(world, chunk, at(-4, 6, 1), left, rim);
        lace(world, chunk, at(-1, 6, -1), front, accent);
        lace(world, chunk, at(-1, 7, -1), left, rim);
        lace(world, chunk, at(-1, 7, -1), front, inner);
        lace(world, chunk, at(0, 6, 0), front, rim);
        lace(world, chunk, at(0, 6, 0), wing, inner);
        lace(world, chunk, at(0, 4, 0), front, inner);
        lace(world, chunk, at(2, 5, 1), front, inner);
        lace(world, chunk, at(2, 7, -1), front, rim);
        lace(world, chunk, at(2, 7, -1), wing, accent);
        lace(world, chunk, at(3, 6, 0), front, rim);
        lace(world, chunk, at(5, 6, 0), front, accent);
        int turn = (roll & 128) == 0 ? 1 : -1;
        lace(world, chunk, at(4, 8, turn), wing, inner);
        lace(world, chunk, at(4, 8, turn), front, rim);
        lace(world, chunk, at(4, 7, turn), wing, accent);
        lace(world, chunk, at(4, 7, turn), front, rim);
    }

    static boolean build(WorldGenLevel world, BlockPos bed, Direction wing, long roll) {
        return new LossaFanGarden(bed, wing).grow(world, new ChunkPos(bed), roll);
    }

    private boolean grow(WorldGenLevel world, ChunkPos chunk, long roll) {
        if (!ground(world, bed)) return false;
        // Two wide, two high from the open water to the back of the arch.
        for (int v = -2; v <= 4; v++) {
            for (int u = 1; u <= 2; u++) {
                for (int h = 3; h <= 4; h++) {
                    var p = at(u, h, v);
                    if (!chunk.equals(new ChunkPos(p)) || !Tidewillow.water(world.getBlockState(p))) return false;
                }
            }
        }
        shape(roll);
        for (var p : parts.keySet()) {
            if (!chunk.equals(new ChunkPos(p)) || !world.ensureCanWrite(p)
                    || !Tidewillow.water(world.getBlockState(p))) return false;
            if (!parts.containsKey(p.above()) && !Tidewillow.water(world.getBlockState(p.above()))) return false;
        }
        forks(world, chunk, roll);
        for (var part : parts.entrySet()) world.setBlock(part.getKey(), part.getValue(), Block.UPDATE_CLIENTS);
        fringe(world, chunk, roll);
        trail(world, chunk, roll);
        return true;
    }
}

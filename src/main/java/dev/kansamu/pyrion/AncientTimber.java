package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Old growth exposed by erosion. Each limb starts on a rock face, in ice, or on existing wood. */
final class AncientTimber {
    private final WorldGenLevel world;
    private final ChunkPos chunk;
    private final Block wood;
    private final Predicate<BlockState> medium;
    private final List<BlockPos> limbs = new ArrayList<>();

    private AncientTimber(WorldGenLevel world, ChunkPos chunk, Block wood, Predicate<BlockState> medium) {
        this.world = world;
        this.chunk = chunk;
        this.wood = wood;
        this.medium = medium;
    }

    private boolean owns(BlockPos p) {
        return (p.getX() >> 4) == chunk.x && (p.getZ() >> 4) == chunk.z;
    }

    /** Stop at the first obstruction. Subsequent forks always use the actual end of the run. */
    private BlockPos extend(BlockPos from, Direction direction, int length) {
        var timber = wood.defaultBlockState().setValue(RotatedPillarBlock.AXIS, direction.getAxis());
        for (int i = 0; i < length; i++) {
            var next = from.relative(direction);
            if (!owns(next)) break;
            var current = world.getBlockState(next);
            if (!current.is(wood)) {
                if (!medium.test(current) || !world.setBlock(next, timber, Block.UPDATE_CLIENTS)) break;
                limbs.add(next);
            }
            from = next;
        }
        return from;
    }

    private BlockPos slope(BlockPos start, Direction along, Direction tilt, int reach) {
        var p = start;
        for (int i = 0; i < reach; i++) {
            p = extend(p, along, 1);
            if ((i & 1) == 1) p = extend(p, tilt, 1);
        }
        return p;
    }

    static void skyRoots(WorldGenLevel world, ChunkPos chunk, RandomSource random, boolean landmark) {
        int x = landmark ? chunk.getMiddleBlockX() : chunk.getBlockX(4 + random.nextInt(5));
        int z = landmark ? chunk.getMiddleBlockZ() : chunk.getBlockZ(5 + random.nextInt(6));
        int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        var sod = new BlockPos(x, y, z);
        if (!world.getBlockState(sod).is(Pyrion.GOLDEN_SOD.get())) return;

        // Read down through the actual rock. A column merged into a ridge or pierced by a fall is unsuitable.
        var ceiling = sod.below(3);
        while (ceiling.getY() > y - 65) {
            var rock = world.getBlockState(ceiling);
            if (!rock.is(Pyrion.WIND_TUFF.get()) && !rock.is(Blocks.TUFF)) return;
            if (world.isEmptyBlock(ceiling.below())) break;
            ceiling = ceiling.below();
        }
        int drop = 11 + random.nextInt(7);
        for (int depth = 1; depth <= drop + 4; depth++) {
            if (!world.isEmptyBlock(ceiling.below(depth))) return;
        }
        var root = new AncientTimber(world, chunk, HorizonMaterials.SKY_ROOT.get(), BlockState::isAir);
        var side = random.nextBoolean() ? Direction.NORTH : Direction.SOUTH;
        var stem = root.extend(ceiling, Direction.DOWN, 1);
        if (stem.equals(ceiling)) return;
        for (int step = 1; step < drop; step++) {
            if (step == drop / 3 || step == drop - 3) stem = root.extend(stem, Direction.EAST, 1);
            if (step < drop / 2) root.extend(stem, Direction.WEST, 1);
            if (step < drop / 3) root.extend(stem, side, 1);
            if (step == drop / 3 || step == drop * 2 / 3) {
                var fork = root.slope(stem, side, Direction.DOWN, 2 + random.nextInt(3));
                fork = root.extend(fork, Direction.DOWN, 2 + random.nextInt(4));
                fork = root.extend(fork, Direction.EAST, 1 + random.nextInt(2));
                root.spray(fork, random);
                side = side.getOpposite();
            }
            stem = root.extend(stem, Direction.DOWN, 1);
        }
        root.spray(root.extend(stem, Direction.EAST, 1 + random.nextInt(2)), random);
    }

    private void spray(BlockPos tip, RandomSource random) {
        // Short cloudcrown shoots support regrowing driftfruit, stretched east by the prevailing wind.
        var shoot = tip.east();
        if (owns(shoot) && world.isEmptyBlock(shoot)) {
            var twig = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            if (world.setBlock(shoot, twig, Block.UPDATE_CLIENTS)) tip = shoot;
        }
        var leaf = WorkshopTrees.CLOUDCROWN.leaves.get().defaultBlockState();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (side == Direction.WEST) continue;
            var p = tip.relative(side);
            int length = side == Direction.EAST ? Math.min(3, chunk.getMaxBlockX() - tip.getX()) : 1 + random.nextInt(2);
            for (int distance = 1; distance <= length; distance++) {
                if (!owns(p) || !world.isEmptyBlock(p)) break;
                if (!world.setBlock(p, leaf.setValue(LeavesBlock.DISTANCE, distance), Block.UPDATE_CLIENTS)) break;
                if (distance == length && (side == Direction.EAST || random.nextInt(4) == 0)) {
                    HorizonGroves.hangFruit(world, p.below(), random);
                }
                p = p.east();
            }
        }
    }

    private static boolean ice(BlockState state) {
        return state.is(Pyrion.BANDED_ICE.get()) || state.is(Blocks.BLUE_ICE);
    }

    static void frozen(WorldGenLevel world, ChunkPos chunk, RandomSource random) {
        int x = chunk.getBlockX(6 + random.nextInt(4)), z = chunk.getBlockZ(6 + random.nextInt(4));
        int surface = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        var anchor = new BlockPos(x, surface - 2, z);
        if (!ice(world.getBlockState(anchor)) || !ice(world.getBlockState(anchor.above()))) return;
        var trunk = new AncientTimber(world, chunk, HorizonMaterials.FROZEN_WOOD.get(),
                state -> state.isAir() || ice(state));
        var along = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        var side = along.getClockWise();
        var center = trunk.extend(anchor, Direction.UP, 1);
        if (center.equals(anchor)) return;

        // The upstream fork disappears a second layer down. The torn root plate breaks the surface.
        var fork = trunk.extend(center, along, 2 + random.nextInt(2));
        var buried = trunk.extend(fork, Direction.DOWN, 1);
        trunk.extend(buried, along, 2 + random.nextInt(2));
        var rib = trunk.extend(fork, side, 2 + random.nextInt(3));
        trunk.extend(rib, along, 1 + random.nextInt(2));
        var knot = trunk.extend(center, along.getOpposite(), 2 + random.nextInt(3));
        var crown = trunk.extend(knot, Direction.UP, 2);
        var prong = trunk.slope(crown, side.getOpposite(), Direction.UP, 2 + random.nextInt(2));
        trunk.extend(prong, Direction.UP, 1 + random.nextInt(2));
        trunk.extend(trunk.extend(knot, side, 2), Direction.UP, 2 + random.nextInt(2));
        trunk.clearIce(surface);
    }

    private void clearIce(int surface) {
        // Reveal the submerged fork through a narrow window of translucent ice.
        for (var limb : limbs) {
            var p = limb.above();
            if (p.getY() > surface && world.isEmptyBlock(p)) {
                world.setBlock(p, Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            while (p.getY() <= surface && ice(world.getBlockState(p))) {
                world.setBlock(p, Blocks.ICE.defaultBlockState(), Block.UPDATE_CLIENTS);
                p = p.above();
            }
        }
    }

    static void reef(WorldGenLevel world, ChunkPos chunk, RandomSource random) {
        int x = chunk.getBlockX(6 + random.nextInt(4)), z = chunk.getBlockZ(6 + random.nextInt(4));
        int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        if (y < -50 || y > 29 || LossaForest.reserved(x, z)
                || Math.hypot(x - Lossa.X, z - Lossa.Z - 54) < 24) return;
        var floor = new BlockPos(x, y, z);
        var bed = world.getBlockState(floor);
        if (!bed.is(Pyrion.SHELLSTONE.get()) && !bed.is(Pyrion.TIDE_STONE.get())
                && !bed.is(Blocks.SAND) && !bed.is(Blocks.GRAVEL)) return;
        var cover = world.getBlockState(floor.above());
        if (cover.is(Blocks.SEAGRASS) || cover.is(Blocks.BRAIN_CORAL_FAN) || cover.is(Blocks.FIRE_CORAL)
                || cover.is(Blocks.HORN_CORAL_FAN) || cover.is(Blocks.BUBBLE_CORAL_FAN)
                || cover.is(Blocks.TUBE_CORAL) || cover.is(Blocks.SEA_PICKLE) || cover.is(HorizonMaterials.SUN_SPONGE.get())) {
            world.setBlock(floor.above(), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var tree = new AncientTimber(world, chunk, HorizonMaterials.REEF_WOOD.get(), state -> state.is(Blocks.WATER));
        var along = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        var side = along.getClockWise();
        var stem = tree.extend(floor, Direction.UP, 3);
        if (stem.equals(floor)) return;
        // A low arch leaves a swim-through under the long, current-bent bough.
        var arch = tree.slope(stem, along.getOpposite(), Direction.UP, 3 + random.nextInt(3));
        tree.extend(arch, Direction.DOWN, 8);
        tree.extend(tree.extend(stem.below(), side, 2), Direction.DOWN, 6);
        var knee = tree.extend(stem, along, 1 + random.nextInt(2));
        var high = tree.slope(knee, Direction.UP, side, 3 + random.nextInt(4));
        var low = tree.extend(knee, side.getOpposite(), 2 + random.nextInt(3));
        low = tree.extend(low, Direction.UP, 2 + random.nextInt(3));
        var fan = tree.slope(high, along, Direction.UP, 2 + random.nextInt(3));
        var spur = tree.extend(high, side, 1 + random.nextInt(3));
        spur = tree.extend(spur, Direction.UP, 1 + random.nextInt(2));
        tree.coral(arch, random);
        tree.coral(low, random);
        tree.coral(fan, random);
        tree.coral(spur, random);
        for (var limb : tree.limbs) {
            var p = limb.above();
            if (random.nextInt(5) != 0 || !world.getBlockState(p).is(Blocks.WATER)) continue;
            Block epiphyte = random.nextBoolean() ? Blocks.SEA_PICKLE : Blocks.TUBE_CORAL_FAN;
            world.setBlock(p, epiphyte.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void coral(BlockPos tip, RandomSource random) {
        var p = tip.above();
        if (!world.getBlockState(p).is(Blocks.WATER)) return;
        boolean red = random.nextBoolean();
        var colony = red ? Blocks.FIRE_CORAL_BLOCK : Blocks.BRAIN_CORAL_BLOCK;
        var fan = red ? Blocks.FIRE_CORAL_FAN : Blocks.BRAIN_CORAL_FAN;
        world.setBlock(p, colony.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (world.getBlockState(p.above()).is(Blocks.WATER)) {
            world.setBlock(p.above(), fan.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }
}

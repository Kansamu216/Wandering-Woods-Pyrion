package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** All slices replay the same skeleton. Only geometry inside the active chunk is rasterized. */
final class CreekTreePiece extends StructurePiece {
    private final BlockPos trunk;
    private final BlockPos toe;
    private final long seed;

    CreekTreePiece(BlockPos trunk, BlockPos toe, long seed) {
        super(WoodlandStructures.CREEK_PIECE.get(), 0, new BoundingBox(
                Math.min(trunk.getX() - 19, toe.getX() - 7), trunk.getY() - 10, trunk.getZ() - 19,
                Math.max(trunk.getX() + 19, toe.getX() + 7), trunk.getY() + 72, trunk.getZ() + 19));
        this.trunk = trunk;
        this.toe = toe;
        this.seed = seed;
    }

    CreekTreePiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(WoodlandStructures.CREEK_PIECE.get(), tag);
        trunk = BlockPos.of(tag.getLong("Trunk"));
        toe = BlockPos.of(tag.getLong("Toe"));
        seed = tag.getLong("Shape");
    }

    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("Trunk", trunk.asLong());
        tag.putLong("Toe", toe.asLong());
        tag.putLong("Shape", seed);
    }

    @Override public void postProcess(WorldGenLevel level, StructureManager manager, ChunkGenerator generator,
            RandomSource random, BoundingBox box, ChunkPos chunk, BlockPos origin) {
        new Slice(level, box, trunk, toe, seed).grow();
    }

    private static final class Slice {
        private final WorldGenLevel world;
        private final BoundingBox clip;
        private final BlockPos base;
        private final BlockPos foot;
        private final long seed;
        private final BlockState bark = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState();
        private final BlockState leaves = WorkshopTrees.CLOUDCROWN.leaves.get().defaultBlockState();
        private final BlockPos.MutableBlockPos branchTip = new BlockPos.MutableBlockPos();
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        private final int[] fruitSupports;

        Slice(WorldGenLevel world, BoundingBox clip, BlockPos base, BlockPos foot, long seed) {
            this.world = world;
            this.clip = clip;
            this.base = base;
            this.foot = foot;
            this.seed = seed;
            fruitSupports = Math.floorDiv(base.getZ(), 96) == 5 ? new int[clip.getXSpan() * clip.getZSpan()] : null;
        }

        void grow() {
            var random = RandomSource.create(seed);
            int height = 51 + random.nextInt(12);
            int span = foot.getX() - base.getX();
            int side = Integer.signum(span);
            double twist = random.nextDouble() * Math.PI * 2;
            for (int y = -5; y <= height; y++) {
                double t = (double) y / height;
                int lean = (int) Math.round(-side * t * 2);
                double radius = 4.15 - 2.6 * t + Math.max(0, 5 - y) * .17;
                for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
                    double angle = Math.atan2(z, x - lean);
                    double fold = .52 * Math.sin(angle * 8 + twist + t) + .28 * Math.sin(angle * 13 + t);
                    if (Math.hypot(x - lean, z) < radius + fold) place(x, y, z, bark);
                }
            }
            for (int i = 0; i < 8; i++) {
                double a = twist + i * Math.PI / 4;
                double dx = Math.cos(a), dz = Math.sin(a);
                if (dx * side > .55) continue;
                double reach = 8 + random.nextInt(6);
                int start = 9 + random.nextInt(6);
                double stream = WoodlandAtlas.inletX(base.getZ() + (int) Math.round(reach * dz));
                if ((stream - base.getX() - reach * dx) * side < 5) continue;
                limb(0, start, 0, 5 * dx, 3, 5 * dz, 2.35, 1.7);
                limb(5 * dx, 3, 5 * dz, reach * dx, -3, reach * dz, 1.7, .92);
            }
            // Broad haunch, thinning span, and a fork that grips the far bank.
            double arch = 10 + random.nextInt(3);
            int bend = random.nextBoolean() ? 1 : -1;
            int rise = foot.getY() - base.getY();
            int reach = Math.floorDiv(base.getZ(), 96);
            if (reach == 1) arch += 3;
            if (reach == 2) arch -= 2;
            int sweep = bend * (reach == 2 ? 4 : 2);
            limb(0, arch + 2, 0, span * .42, arch, sweep, 3.65, 2.35);
            limb(span * .42, arch, sweep, span * .83, rise + 6, 0, 2.35, 2.03);
            limb(span * .83, rise + 6, 0, span, rise - 3, -1, 2.16, 2.45);
            limb(span * .77, rise + 6.3, 0, span + side * 3, rise - 2, 5, 1.7, 1.3);
            limb(span * .79, rise + 6, 0, span - side, rise - 2, -5, 1.45, .94);
            limb(side * 2, arch, -1, span * .54, arch - 2.5, bend - 1, 1.65, 1.1);
            limb(span * .54, arch - 2.5, bend - 1, span * .85, rise + 4.8, -1, 1.15, .9);
            if (reach == 1 || reach == 4) {
                // A second strand twists over the crown of the arch and buries its far end.
                limb(0, arch + 6, -4, span * .32, arch + 3, -2, 2.2, 1.5);
                limb(span * .32, arch + 3, -2, span * .65, arch - 1, sweep, 1.5, 1.25);
                limb(span * .65, arch - 1, sweep, span - side, rise - 2, 5, 1.25, 1.85);
            }
            if (reach == 2) {
                limb(0, 18, 0, span * .46, 14, -6, 2.55, 1.7);
                limb(span * .46, 14, -6, span * .85, 8, -9, 1.7, 1.25);
                limb(span * .85, 8, -9, span + side * 2, rise - 4, -11, 1.25, 2.1);
            }
            for (int i = 0; i < 16; i++) {
                double a = twist + 2.4 * i;
                double distance = 8 + random.nextInt(6);
                int y = height - 6 - i * 2;
                double x = Math.cos(a) * distance - side;
                double z = Math.sin(a) * distance;
                int lift = 4 + random.nextInt(4);
                limb(-side, y, 0, x * .64, y + 2, z * .64, 1.66, 1.1);
                limb(x * .64, y + 2, z * .64, x, y + lift, z, 1.16, .87);
                crown(x, y + lift, z);
            }
            crown(-2 * side, height, 0);
            // The upstream crossing is a single, reproducible field site.
            if (fruitSupports != null) fruitingBank();
            dress();
            if (fruitSupports != null) {
                driftLine();
                shelterCrab(side);
            }
        }

        private void crown(double x, double y, double z) {
            branchTip.set((int) Math.round(x), (int) y, (int) Math.round(z));
            double width = 4.3 + .65 * Math.sin(x * .6 + z);
            ball(x, y + 1, z, width, 2.64, leaves);
            ball(x + 2, y, z - 1, 2.8, 1.9, leaves);
            ball(x - 2, y - 1, z + 1, 2.4, 1.6, leaves);
        }

        private void limb(double x, double y, double z, double endX, double endY, double endZ, double r0, double r1) {
            double dx = Math.abs(endX - x), dy = Math.abs(endY - y), dz = Math.abs(endZ - z);
            var axis = dy > Math.max(dx, dz) ? Direction.Axis.Y : dx > dz ? Direction.Axis.X : Direction.Axis.Z;
            var state = bark.setValue(RotatedPillarBlock.AXIS, axis);
            int count = (int) Math.ceil(Math.max(dx, Math.max(dy, dz)) * 1.5);
            for (int i = 0; i <= count; i++) {
                double t = (double) i / count;
                double r = Mth.lerp(t, r0, r1);
                ball(Mth.lerp(t, x, endX), Mth.lerp(t, y, endY), Mth.lerp(t, z, endZ), r, r, state);
            }
        }

        private void ball(double x, double y, double z, double radius, double height, BlockState state) {
            int lowX = Math.max(clip.minX() - base.getX(), Mth.ceil(x - radius));
            int highX = Math.min(clip.maxX() - base.getX(), Mth.floor(x + radius));
            int lowZ = Math.max(clip.minZ() - base.getZ(), Mth.ceil(z - radius));
            int highZ = Math.min(clip.maxZ() - base.getZ(), Mth.floor(z + radius));
            for (int u = lowX; u <= highX; u++) for (int v = lowZ; v <= highZ; v++) {
                double distance = ((u - x) * (u - x) + (v - z) * (v - z)) / (radius * radius);
                if (distance > 1) continue;
                double half = height * Math.sqrt(1 - distance);
                for (int h = Mth.ceil(y - half); h <= y + half; h++) place(u, h, v, state);
            }
        }

        private void place(int x, int y, int z, BlockState state) {
            cursor.setWithOffset(base, x, y, z);
            if (!clip.isInside(cursor)) return;
            var old = world.getBlockState(cursor);
            if (state == leaves) {
                int distance = Math.abs(x - branchTip.getX()) + Math.abs(y - branchTip.getY()) + Math.abs(z - branchTip.getZ());
                if (distance == 0 || distance > 6 || !clearForPlant(old) && !old.is(state.getBlock())) return;
                if (old.is(state.getBlock())) distance = Math.min(distance, old.getValue(LeavesBlock.DISTANCE));
                state = leaves.setValue(LeavesBlock.DISTANCE, distance);
            }
            // Swamp seagrass can arrive from a neighbouring chunk before its bank roots.
            // Treat the occupied water column exactly like bare water, including the open channel.
            boolean water = old.is(Blocks.WATER) || old.is(Blocks.SEAGRASS) || old.is(Blocks.TALL_SEAGRASS);
            if (water && Math.abs(cursor.getX() - WoodlandAtlas.inletX(cursor.getZ())) < 2.5) return;
            if (clearForPlant(old)
                    || old.is(leaves.getBlock()) || old.is(bark.getBlock()) || old.is(Blocks.GRASS_BLOCK)
                    || old.is(Blocks.DIRT) || water || old.is(Blocks.GRAVEL) || old.is(Blocks.SAND)) {
                if (old != state && !world.setBlock(cursor, state, 2)) return;
                if (old.is(Blocks.TALL_SEAGRASS)) {
                    var half = old.getValue(net.minecraft.world.level.block.DoublePlantBlock.HALF);
                    var other = half == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER
                            ? cursor.below() : cursor.above();
                    if (world.getBlockState(other).is(Blocks.TALL_SEAGRASS)) {
                        world.setBlock(other, Blocks.WATER.defaultBlockState(), 2);
                    }
                }
                // A neighbouring tree may already overhang the slice. Only this tree bears fruit.
                if (fruitSupports != null && y >= 3) {
                    int index = column(cursor.getX(), cursor.getZ());
                    if (fruitSupports[index] == 0 || y < fruitSupports[index]) fruitSupports[index] = y;
                }
            }
        }

        private int column(int x, int z) {
            return (z - clip.minZ()) * clip.getXSpan() + x - clip.minX();
        }

        // Grass patches from adjacent chunks may have already decorated this slice.
        private static boolean clearForPlant(BlockState state) {
            return state.isAir() || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN);
        }

        private void fruitingBank() {
            int side = Integer.signum(foot.getX() - base.getX());
            // An accessible spur on the downstream face, in addition to the crowns overhead.
            limb(side * 2, 6, 1, side * 5, 4, 5, 1.35, .88);
            limb(side * 5, 4, 5, side * 8, 4, 6, .92, .8);
            crown(side * 7, 5, 6);
            for (int x = clip.minX(); x <= clip.maxX(); x++) {
                for (int z = clip.minZ(); z <= clip.maxZ(); z++) {
                    int dx = x - base.getX(), dz = z - base.getZ();
                    if (Math.abs(dx) > 18 || Math.abs(dz) > 18) continue;
                    long key = RootWalk.siteKey(seed, x, z);
                    int height = fruitSupports[column(x, z)];
                    if (height != 0) {
                        int air = PyrionConcentration.sample(world.getSeed(), GroveTravel.WOODS.location().toString(), x >> 4, z >> 4);
                        boolean spur = height < 8 && dz >= 4 && dz <= 8 && dx * side >= 4;
                        var fruit = new BlockPos(x, base.getY() + height - 1, z);
                        if (Math.floorMod(key, 1000) < (spur ? 260 : air) && clearForPlant(world.getBlockState(fruit))
                                && clearForPlant(world.getBlockState(fruit.below()))) {
                            if (world.setBlock(fruit, Pyrion.DRIFTFRUIT.get().defaultBlockState(), 2)) {
                                world.scheduleTick(fruit, Pyrion.DRIFTFRUIT.get(), 20 + Math.floorMod(key, 40));
                            }
                        }
                    }
                    if (dx * dx + dz * dz > 196 || Math.floorMod(key >> 9, 100) > 37) continue;
                    for (int h = 4; h >= -3; h--) {
                        cursor.set(x, base.getY() + h, z);
                        if (!world.getBlockState(cursor).is(net.minecraft.tags.BlockTags.DIRT)) continue;
                        if (clearForPlant(world.getBlockState(cursor.above()))) world.setBlock(cursor.above(),
                                Pyrion.CUPLEAF.get().defaultBlockState(), 2);
                        break;
                    }
                }
            }
        }

        private void driftLine() {
            int water = world.getSeaLevel() - 1;
            for (int z = Math.max(clip.minZ(), base.getZ() - 16); z <= Math.min(clip.maxZ(), base.getZ() + 10); z++) {
                double channel = WoodlandAtlas.inletX(z);
                int bend = (int) Math.round(channel - WoodlandAtlas.inletX(z - 1));
                Direction flow = bend > 0 ? Direction.WEST : bend < 0 ? Direction.EAST : Direction.NORTH;
                for (int x = clip.minX(); x <= clip.maxX(); x++) {
                    double offset = x - channel;
                    if (Math.abs(offset) < 2.5 || Math.abs(offset) > 11) continue;
                    // Two eddies, on opposite banks. Keep the middle free for boats.
                    int dz = z - base.getZ() + (offset > 0 ? 9 : -4);
                    if (Math.abs(dz) > 5) continue;
                    var pos = new BlockPos(x, water, z);
                    if (!ShoreFruit.openWater(world.getBlockState(pos))) continue;
                    // A lily patch may spread here before or after the crossing. Reeds share
                    // the bank with it and a drifting husk takes priority on the water.
                    var surface = world.getBlockState(pos.above());
                    if (!surface.isAir() && !surface.is(Blocks.LILY_PAD)) continue;
                    var outward = offset > 0 ? Direction.EAST : Direction.WEST;
                    var rim = pos.relative(outward);
                    if (!clip.isInside(rim) || !world.getBlockState(rim).isFaceSturdy(world, rim, Direction.UP)) continue;
                    long pattern = RootWalk.siteKey(seed, x, z);
                    var reed = Pyrion.BENT_REED.get().defaultBlockState().setValue(BentReed.FACE, flow);
                    if (Math.floorMod(pattern >>> 7, 10) < 6) {
                        for (int rise = 1; rise <= 3; rise++) {
                            var grass = rim.above(rise);
                            if (!clearForPlant(world.getBlockState(grass))) continue;
                            if (reed.canSurvive(world, grass)) world.setBlock(grass, reed, 2);
                            break;
                        }
                    }
                    if (Math.floorMod(pattern, 10) >= 7 - Math.abs(dz)) continue;
                    var drift = (pattern & 4) == 0 ? Pyrion.FRUIT_HUSK.get() : Pyrion.STRANDED_FRUIT.get();
                    world.setBlock(pos.above(), drift.defaultBlockState(), 2);
                }
            }
        }

        private void shelterCrab(int side) {
            // Only the slice containing the low branch may populate this bank.
            var spur = base.offset(side * 7, 0, 6);
            if (!clip.isInside(spur)) return;
            for (var plant : BlockPos.withinManhattan(spur, 5, 5, 5)) {
                if (!clip.isInside(plant) || !world.getBlockState(plant).is(Pyrion.CUPLEAF.get())) continue;
                for (var direction : Direction.Plane.HORIZONTAL) {
                    var spot = plant.relative(direction);
                    if (!clip.isInside(spot) || !world.isEmptyBlock(spot) || !world.isEmptyBlock(spot.above())
                            || !world.getBlockState(spot.below()).is(net.minecraft.tags.BlockTags.DIRT)) continue;
                    var crab = WoodlandFauna.CRAB.get().create(world.getLevel());
                    if (crab == null) return;
                    crab.moveTo(spot.getX() + .5, spot.getY(), spot.getZ() + .5, direction.toYRot(), 0);
                    world.addFreshEntity(crab);
                    return;
                }
            }
        }

        private void dress() {
            int minX = Math.max(clip.minX(), Math.min(base.getX() - 18, foot.getX() - 6));
            int maxX = Math.min(clip.maxX(), Math.max(base.getX() + 18, foot.getX() + 6));
            for (int x = minX; x <= maxX; x++) {
                for (int z = Math.max(clip.minZ(), base.getZ() - 18); z <= Math.min(clip.maxZ(), base.getZ() + 18); z++) {
                    for (int h = 0; h < 69; h++) {
                        cursor.set(x, base.getY() + h, z);
                        var state = world.getBlockState(cursor);
                        boolean wood = state.is(bark.getBlock());
                        if (!wood && !state.is(leaves.getBlock())) continue;
                        long hash = Mth.getSeed(cursor) ^ seed;
                        boolean arch = wood && h >= 6 && h < 17 && Math.abs(z - base.getZ()) <= 5;
                        if (h > 4 && world.isEmptyBlock(cursor.below()) && Math.floorMod(hash, arch ? 4 : 28) == 0) {
                            int length = Math.min(h - 3, 2 + Math.floorMod(hash >> 9, h < 17 ? 6 : 14));
                            boolean bloom = ((hash >> 17) & 3) == 0;
                            if (arch) {
                                // Let the long tassels collect along the two shoulders. Keep the centre open.
                                double bank = WoodlandAtlas.fade(Math.abs(x - WoodlandAtlas.inletX(z)), 2, 8);
                                int reach = 2 + (int)Math.round((h - 5) * (.4 + .6 * bank));
                                length = Math.min(reach, 2 + Math.floorMod(hash >> 10, h - 3));
                                // Lower the lit tips towards the two banks so the water catches
                                // the reflection, leaving the open centre of the arch in silhouette.
                                bloom = Math.floorMod(hash >> 20, bank > .4 ? 2 : 8) == 0;
                                if (bloom && bank > .4) length = Math.max(length, h - 4 - (int)(hash >> 27 & 1));
                            }
                            LeafdropVine.hang(world, cursor, length, bloom);
                        }
                        if (!wood || h > 17) continue;
                        if (world.isEmptyBlock(cursor.above()) && (hash & 3) != 0) {
                            double wet = ForestFloor.noise(seed, x, z, 3.6);
                            var moss = wet > .08 ? Blocks.MOSS_BLOCK : Blocks.MOSS_CARPET;
                            world.setBlock(cursor.above(), moss.defaultBlockState(), 2);
                            if (wet > .08) {
                                var plant = h <= 5 ? ForestFlora.HONEY_CAP.block.get() : ForestFlora.FIG_ORCHID.block.get();
                                ForestFloor.cover(world, cursor.above(2), plant, 2.2);
                            }
                        }
                        if (h < 2 || Math.floorMod(hash >> 4, 5) != 0) continue;
                        for (var face : Direction.Plane.HORIZONTAL) {
                            var front = cursor.relative(face);
                            if (!clip.isInside(front) || !world.isEmptyBlock(front)) continue;
                            if ((hash & 3) == 0) ApricotBracket.attach(world, cursor, face);
                            else {
                                var vine = Blocks.VINE.defaultBlockState()
                                        .setValue(VineBlock.getPropertyForFace(face.getOpposite()), true);
                                int span = 1 + Math.floorMod(hash >> 8, 4);
                                for (int i = 0; i < span && i < h; i++) {
                                    var at = front.below(i);
                                    if (!world.isEmptyBlock(at) || !world.getBlockState(cursor.below(i)).is(bark.getBlock())) break;
                                    world.setBlock(at, vine, 2);
                                }
                            }
                            break;
                        }
                    }
                }
            }
        }
    }
}

package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Rooted stands on the continental shelves, coral tables in the gaps, and kelp on the sand. */
final class LossaForest {
    // SEA is the first air cell. Leave a continuous swimming layer above natural crowns.
    static final int CANOPY_TOP = Lossa.SEA - 1 - 6;

    private LossaForest() {}

    static void decorate(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos cursor) {
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        if (RegionMap.shore(x, z) < 10 || RegionMap.outer(x, z) < 10) return;
        var random = RandomSource.create(RootWalk.siteKey(world.getSeed() ^ 0x9160bL, chunk.x, chunk.z));
        double stand = ForestFloor.noise(world.getSeed() ^ 0x912dL, x, z, 32);
        boolean garden = Math.hypot(x - Lossa.X + 48, z - Lossa.Z + 36) < 27;
        boolean city = Math.hypot(x - Lossa.X, z - Lossa.Z) < 78;
        BlockPos root = null;
        if (garden || stand > -.24 || city && random.nextBoolean()) {
            root = grove(world, chunk, random, garden);
        }
        int tables = garden ? 4 : stand < -.12 ? 3 : 1;
        for (int i = 0; i < tables; i++) {
            int px = chunk.getBlockX(3 + random.nextInt(10)), pz = chunk.getBlockZ(3 + random.nextInt(10));
            int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR, px, pz);
            if (y > 58 || reserved(px, pz) || !Tidewillow.bed(world.getBlockState(cursor.set(px, y - 1, pz)))) continue;
            table(world, cursor.immutable().above(), random);
        }
        for (int px = chunk.getMinBlockX(); px <= chunk.getMaxBlockX(); px++) {
            for (int pz = chunk.getMinBlockZ(); pz <= chunk.getMaxBlockZ(); pz++) {
                if (reserved(px, pz)) continue;
                int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR, px, pz) - 1;
                Lossa.meadow(world, cursor, px, pz, y);
            }
        }
        LossaFanGarden.decorate(world, chunk);
        LossaFauna.populate(world, chunk, root, garden);
    }

    static boolean reserved(int x, int z) {
        if (LossaTrials.reserved(x, z)) return true;
        int u = x - Lossa.X, v = z - Lossa.Z;
        if (Math.abs(u) > 57 || Math.abs(v) > 100) return false;
        // Open sightline in front of the statue, mouth of the street, ray's turning circle, and ascent vents.
        return u >= -12 && u <= 6 && v >= -15 && v <= 12
                || u >= 4 && u <= 33 && v >= -27 && v <= -13
                || u >= -23 && u <= 15 && v >= 20 && v <= 40
                || u >= -33 && u <= -13 && Math.abs(v + 21) <= 5
                || u >= -15 && u <= 5 && v >= 10 && v <= 25
                || Math.hypot(u, v - 54) < 16 || Math.hypot(u - 5, v - 19) < 4
                || Math.hypot(u + 6, v - 37) < 4 || Math.hypot(u - 10, v + 91) < 6
                || Math.hypot(u - 32, v - 20) < 7 || Math.abs(v + 44) < 4 && u > -26 && u < 8;
    }

    private static BlockPos grove(WorldGenLevel world, ChunkPos chunk, RandomSource random, boolean garden) {
        // Maximum horizontal reach is five, including root knees and trailing leaves.
        for (int i = 0; i < 16; i++) {
            boolean sapling = i >= 9;
            int margin = sapling ? 4 : 5;
            int x = chunk.getBlockX(margin + random.nextInt(16 - margin * 2));
            int z = chunk.getBlockZ(margin + random.nextInt(16 - margin * 2));
            int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
            int room = CANOPY_TOP - y - Tidewillow.CROWN_RISE;
            if (room < Tidewillow.MIN_HEIGHT || y < -39 || reserved(x, z)) continue;
            var root = new BlockPos(x, y, z);
            if (!Tidewillow.water(world.getBlockState(root))) continue;
            // Roll inside the available space so neighbouring crowns do not all flatten at the limit.
            int tallest = Math.min(room, sapling ? 9 : garden ? 21 : 18);
            int shortest = Math.max(Tidewillow.MIN_HEIGHT, tallest - (sapling ? 3 : 10));
            int height = random.nextIntBetweenInclusive(shortest, tallest);
            if (!Tidewillow.grow(world, root, height, random)) continue;
            // A few resident schools at the arch. Outside it, the biome supplies transient fish.
            if (garden && Math.abs(chunk.getMiddleBlockX() - Lossa.X + 48) <= 8) {
                int waterSide = x < Lossa.X - 48 ? 3 : -3;
                LossaRuins.shoal(world, x + waterSide, y + 2, z);
            }
            return root;
        }
        return null;
    }

    private static void table(WorldGenLevel world, BlockPos foot, RandomSource random) {
        int size = 1 + random.nextInt(3);
        int height = Math.min(60 - foot.getY(), 1 + random.nextInt(5));
        boolean deep = foot.getY() < 8;
        Block colony = deep ? Blocks.BUBBLE_CORAL_BLOCK : Blocks.BRAIN_CORAL_BLOCK;
        if (random.nextBoolean()) colony = deep ? Blocks.TUBE_CORAL_BLOCK : Blocks.FIRE_CORAL_BLOCK;
        for (int i = 0; i <= height; i++) {
            if (!Tidewillow.water(world.getBlockState(foot.above(i)))) return;
        }
        for (int i = 0; i < height; i++) {
            var p = foot.above(i);
            world.setBlock(p, Pyrion.TIDE_STONE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            if (i == 0 || random.nextInt(3) == 0) continue;
            var side = p.relative(Direction.Plane.HORIZONTAL.getRandomDirection(random));
            if (Tidewillow.water(world.getBlockState(side))) {
                world.setBlock(side, colony.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        var top = foot.above(height);
        var cursor = top.mutable();
        // Grow the fan in rings from its stalk. Each tile needs a live connection towards the centre.
        for (int ring = 0; ring <= size + 1; ring++) {
            for (int dx = -size; dx <= size; dx++) {
                for (int dz = -size; dz <= size; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) != ring || dx * dx + dz * dz > size * size + 1) continue;
                    if (ring > size && random.nextBoolean()) continue;
                    var p = top.offset(dx, 0, dz);
                    if (!Tidewillow.water(world.getBlockState(p))) continue;
                    if (ring > 0 && !world.getBlockState(p.offset(-Integer.signum(dx), 0, 0)).is(colony)
                            && !world.getBlockState(p.offset(0, 0, -Integer.signum(dz))).is(colony)) continue;
                    world.setBlock(p, colony.defaultBlockState(), Block.UPDATE_CLIENTS);
                    if (ring == 0 && deep && Tidewillow.water(world.getBlockState(p.above()))) {
                        world.setBlock(p.above(), HorizonMaterials.SUN_SPONGE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else if (random.nextInt(3) != 0) {
                        Lossa.coral(world, cursor, p.getX(), p.getY() + 1, p.getZ(), deep, random.nextLong());
                    }
                }
            }
        }
    }
}

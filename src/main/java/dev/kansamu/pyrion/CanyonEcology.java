package dev.kansamu.pyrion;

import dev.kansamu.pyrion.CanyonValleys.Heat;
import dev.kansamu.pyrion.CanyonValleys.Section;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import static dev.kansamu.pyrion.Horizons.put;
import static dev.kansamu.pyrion.WoodlandAtlas.fade;

final class CanyonEcology {
    private CanyonEcology() {}

    static boolean surface(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int h,
                           Section cut, double noise, long hash) {
        if (cut == null || cut.edge() > 8 + 4 * noise) {
            return upland(world, pos, x, z, h, noise, hash);
        }
        boolean hot = cut.heat() == Heat.FURNACE;
        boolean cool = cut.heat() == Heat.SHADE;
        if (h < 63) {
            put(world, pos, x, h - 1, z, Pyrion.CREEKSTONE.get());
            Block bed = cool ? Blocks.CLAY : HorizonMaterials.SINTER.get();
            put(world, pos, x, h, z, cut.radius() > 3 && noise > .22 ? Pyrion.CREEKSTONE.get() : bed);
            return true;
        }
        if (cool && stump(world, pos, x, z, h, cut, noise)) return true;
        if (!cool && chimney(world, pos, x, z, h, cut, noise)) return true;

        double fleck = ForestFloor.noise(world.getSeed() ^ 0x9ca35L, x, z, 3.8);
        double wash = Math.abs(cut.across() + 2.6 * noise) + 1.3 * fleck;
        if (hot) {
            // Rust halos and slender dark fingers lead uphill towards the split chimney.
            double vein = Math.abs(wash - 5.5) + .16 * cut.edge() + 1.5 * noise;
            if (vein > 2.1) return false;
            put(world, pos, x, h - 1, z, Blocks.BASALT);
            Block crust = vein < .25 ? Blocks.BASALT : Blocks.ORANGE_TERRACOTTA;
            if (vein < -.65 && fleck > .18) crust = Blocks.YELLOW_TERRACOTTA;
            put(world, pos, x, h, z, crust);
            return true;
        }

        double wet = 1 - fade(h, 63, 70) + .43 * noise + .22 * fleck;
        wet -= .52 * fade(cut.radius(), 20, 60) + .28 * fade(wash, 4, 9);
        if (wet < .22) return false;
        Block soil;
        if (!cool && wet > .68) {
            soil = wet > 1.04 ? HorizonMaterials.SINTER.get() : Blocks.LIGHT_GRAY_TERRACOTTA;
            put(world, pos, x, h - 1, z, Pyrion.CREEKSTONE.get());
        } else if (wet > .52 && !cut.lane()) {
            soil = wet > .87 ? Blocks.MOSS_BLOCK : Blocks.ROOTED_DIRT;
            put(world, pos, x, h - 1, z, Blocks.COARSE_DIRT);
        } else {
            soil = wash < 2.6 ? Pyrion.CREEKSTONE.get() : Blocks.COARSE_DIRT;
        }
        put(world, pos, x, h, z, soil);
        if (cut.lane() || (hash & 255) >= 75 * wet) return true;
        Block plant = Blocks.SHORT_GRASS;
        if (!cool) plant = HorizonMaterials.SUN_SPIKE.get();
        else if (wet > .85) plant = (hash >>> 8 & 15) == 0 ? Pyrion.CUPLEAF.get() : Blocks.FERN;
        pos.set(x, h + 1, z);
        if (world.isEmptyBlock(pos) && plant.defaultBlockState().canSurvive(world, pos)) {
            put(world, pos, x, h + 1, z, plant);
        }
        return true;
    }

    // The high cap weathers to pale stone. Its lower, sheltered talus carries dry brush.
    private static boolean upland(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int h,
                                  double noise, long hash) {
        if (h < 90) return false;
        double exposure = ForestFloor.noise(world.getSeed() ^ 0x754aL, x, z, 49) + .46 * noise;
        double bleaching = exposure + (h - 122) * .017;
        if (bleaching > .58) {
            put(world, pos, x, h - 1, z, Blocks.YELLOW_TERRACOTTA);
            put(world, pos, x, h, z, bleaching > .95 ? Blocks.WHITE_TERRACOTTA : Blocks.TERRACOTTA);
            return true;
        }
        if (exposure > -.42 || h > 126) return false;
        Block soil = noise < -.27 ? Blocks.BASALT : Blocks.BROWN_TERRACOTTA;
        put(world, pos, x, h, z, soil);
        if ((hash & 255) < 42 * (-exposure - .38)) {
            Block plant = soil == Blocks.BASALT ? HorizonMaterials.SUN_SPIKE.get() : Blocks.DEAD_BUSH;
            pos.set(x, h + 1, z);
            if (world.isEmptyBlock(pos) && plant.defaultBlockState().canSurvive(world, pos)) {
                put(world, pos, x, h + 1, z, plant);
            }
        }
        return true;
    }

    // A shattered trunk on the far bank. Buried horizontal roots continue under the moss.
    private static boolean stump(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int h,
                                 Section cut, double noise) {
        int u = cut.along(), v = cut.side() - cut.landmark();
        if (Math.abs(u) > 9 || Math.abs(v) > 5) return false;
        double radius = Math.hypot(u + .4 * v, v * 1.24);
        if (radius < 2.8 + .6 * noise) {
            int rise = 2 + (int) Math.max(0, 4 - radius + u + 1.8 * noise);
            for (int dy = -2; dy <= rise; dy++) {
                Block wood = radius > 1.9 && dy < rise ? HorizonMaterials.RED_SHALE.get()
                        : HorizonMaterials.STONEWOOD.get();
                put(world, pos, x, h + dy, z, wood);
            }
            return true;
        }
        if (Math.abs(v - .42 * u - noise) > 1 || Math.abs(u) > 7 + 2 * noise) return false;
        var root = HorizonMaterials.STONEWOOD.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int dy = -1; dy <= (radius < 5 ? 1 : 0); dy++) {
            world.setBlock(pos.set(x, h + dy, z), root, Block.UPDATE_CLIENTS);
        }
        return true;
    }

    // Two eroded stacks flank an open steam slot. Only the throat bears harvestable sulfur.
    private static boolean chimney(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int h,
                                   Section cut, double noise) {
        boolean hot = cut.heat() == Heat.FURNACE;
        int u = cut.along(), v = cut.side() - cut.landmark();
        if (Math.abs(u) > 9 || Math.abs(v) > 7) return false;
        if (u < 0 && v == 0) return false;
        if (u == 0 && Math.abs(v) <= 1) {
            put(world, pos, x, h - 1, z, HorizonMaterials.SINTER.get());
            put(world, pos, x, h, z, v == 0 ? HorizonMaterials.STEAM_VENT.get() : HorizonMaterials.SULFUR_CRUST.get());
            return true;
        }
        double spine = Math.hypot((u - 4) * .81, v - .32 * u);
        double spur = Math.hypot((u + 3) * 1.15, v + 2);
        double mass = Math.max(1 - spine / 4.6, .63 - spur / 4.2) + .17 * noise;
        if (mass < 0 && (u != 1 || v != 0)) return false;
        int height = (int) (mass * (hot ? 12 : 4));
        if (u == 1 && v == 0) height = 2;
        for (int dy = -2; dy <= height; dy++) {
            Block rock = hot ? Blocks.BASALT : HorizonMaterials.SINTER.get();
            if (dy == 0 || dy == 4) rock = hot ? Blocks.ORANGE_TERRACOTTA : Blocks.LIGHT_GRAY_TERRACOTTA;
            if (u == 1 && v == 0 && dy == 2) rock = Pyrion.GLOW_AMBER.get();
            if (hot && u == 1 && v == 0 && dy == 1) rock = HorizonMaterials.SULFUR_CRUST.get();
            put(world, pos, x, h + dy, z, rock);
        }
        return true;
    }

    static void grove(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        int cx = chunk.getMiddleBlockX(), cz = chunk.getMiddleBlockZ();
        double river = ThermalCanyon.creek(cz);
        Section center = CanyonValleys.section(cx, cz, river);
        if (center == null || center.heat() == Heat.FURNACE || center.edge() > 12) return;
        int attempts = center.heat() == Heat.SHADE ? 7 : 3;
        for (int i = 0; i < attempts; i++) {
            long key = RootWalk.siteKey(world.getSeed() ^ (0x5472aL + i), cx, cz);
            // Emberthorn limbs and leaves extend at most three blocks from this point.
            int x = chunk.getBlockX(3 + Math.floorMod(key >>> 12, 10));
            int z = chunk.getBlockZ(3 + Math.floorMod(key >>> 32, 10));
            double creek = ThermalCanyon.creek(z);
            if (Math.abs(x - creek) < 47 || CanyonValleys.interior(x, z, Math.abs(x - creek)) < 1) continue;
            Section cut = CanyonValleys.section(x, z, creek);
            if (cut == null || cut.edge() > 6 || Math.abs(cut.across()) < 8) continue;
            if (Math.abs(cut.along()) <= 4 && Math.abs(cut.side() - cut.landmark()) <= 5) continue;
            int y = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
            if (y < 64 || y > 74) continue;
            var soil = world.getBlockState(pos.set(x, y - 1, z));
            if (!soil.is(Blocks.MOSS_BLOCK) && !soil.is(Blocks.ROOTED_DIRT) && !soil.is(Blocks.COARSE_DIRT)) continue;
            HorizonTrees.grow(world, pos.set(x, y, z), HorizonTrees.Species.EMBERTHORN, key);
        }
    }
}

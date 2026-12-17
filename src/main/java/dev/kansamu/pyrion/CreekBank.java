package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Exposed ground below the canopy, from the mineral slopes to the wet banks. */
final class CreekBank extends Feature<NoneFeatureConfiguration> {
    CreekBank() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var world = context.level();
        var chunk = new ChunkPos(context.origin());
        var cursor = new BlockPos.MutableBlockPos();
        int sea = world.getSeaLevel();
        boolean changed = false;
        for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
            for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
                double weight = WoodlandAtlas.forestWeight(x, z);
                if (weight == 0) continue;
                long key = RootWalk.siteKey(world.getSeed(), x, z);
                if ((key & 255) >= 236 * weight) continue;
                cursor.set(x, sea, z);
                boolean upland = z < HighwoodPlan.INLET_Z;
                if (upland ? protectedSite(world, cursor) : WoodlandClearance.reserved(world, cursor)) continue;
                int top = Math.min(sea + 48, world.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z));
                for (int y = top - 1; y >= sea - 7; y--) {
                    var bed = world.getBlockState(cursor.set(x, y, z));
                    if (!bed.is(Blocks.GRASS_BLOCK) && !bed.is(Blocks.DIRT) && !bed.is(Blocks.GRAVEL)
                            && !bed.is(Blocks.SAND)) continue;
                    changed |= upland ? hillslope(world, cursor, key) : decorate(world, cursor, key, sea);
                    break;
                }
            }
        }
        return changed;
    }

    private static boolean protectedSite(WorldGenLevel world, BlockPos column) {
        int x = column.getX(), z = column.getZ();
        return HighwoodPlan.onRoad(x, z, 3) || QuarryTrail.near(x, z, 3) || ResinBend.near(x, z, 7)
                || Math.abs(z - GroveArch.Z) < 5 && Math.abs(x - GroveArch.X) < 9
                || Math.hypot(x, z) < 6 || FigSite.protectedColumn(world, x, z)
                || WoodlandClearance.structure(world, column);
    }

    private static boolean hillslope(WorldGenLevel world, BlockPos floor, long key) {
        var pos = floor.above();
        var old = world.getBlockState(pos);
        if (!old.isAir() && !old.is(Blocks.SHORT_GRASS) && !old.is(Blocks.FERN)) return false;
        if (RainUnderstory.resinAccess(world, pos)) return false;
        int x = pos.getX(), z = pos.getZ();
        int roll = Math.floorMod(key >>> 10, 100);
        double phase = (world.getSeed() & 255) * .11;
        double cover = Math.sin(x * .33 + z * .17 + phase) + Math.cos(z * .42 - x * .16)
                + .5 * Math.sin(x * .74 - z * .5);
        double rim = Math.hypot(x - QuarryTrail.X, z - QuarryTrail.Z);
        if (rim < 40 + 6 * Math.cos(x * .22 + z * .16) && TrailGrade.soil(world, floor)) {
            var soil = cover > -.25 ? Blocks.MOSS_BLOCK : roll < 65 ? Blocks.PODZOL : Blocks.ROOTED_DIRT;
            world.setBlock(floor, soil.defaultBlockState(), 2);
            Block plant = cover > .5 && roll < 32 ? WorkshopTrees.FAN_FERN.get()
                    : cover > .8 && roll < 49 ? WorkshopTrees.CLOUDCROWN.leaves.get()
                    : roll < 19 ? Blocks.AZALEA : roll < 44 ? Blocks.FERN : roll < 75 ? Blocks.MOSS_CARPET : null;
            if (plant != null) {
                var state = plant.defaultBlockState();
                if (plant instanceof net.minecraft.world.level.block.LeavesBlock)
                    state = state.setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
                if (state.canSurvive(world, pos)) world.setBlock(pos, state, 2);
            }
            return true;
        }
        // Narrow pale seams run across the contours, converging on the quarry lip.
        if (rim < 72 && pos.getY() >= QuarryTrail.HEIGHT) {
            double seam = Math.sin(x * .23 + z * .13 + phase + .55 * cover) + .33 * Math.cos(z * .21);
            if (seam > .73 && cover > -.6) {
                Block rock = seam > 1.05 ? Blocks.CALCITE : roll < 65 ? Pyrion.DUSK_SLATE.get() : Blocks.MOSSY_COBBLESTONE;
                world.setBlock(floor, rock.defaultBlockState(), 2);
                Block cap = roll < 13 ? Blocks.TUFF_SLAB : Blocks.MOSS_CARPET;
                if (roll < 57) world.setBlock(pos, cap.defaultBlockState(), 2);
                else if (!old.isAir()) world.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                return true;
            }
        }
        if (cover < -.8 || !TrailGrade.soil(world, floor)) return false;
        if (cover > .55) {
            var ground = roll < 73 ? Blocks.MOSS_BLOCK : Blocks.PODZOL;
            world.setBlock(floor, ground.defaultBlockState(), 2);
        }
        Block plant;
        if (cover > 1 && roll < 30) plant = WorkshopTrees.FAN_FERN.get();
        else if (cover > .35 && roll < 45) plant = Blocks.FERN;
        else if (roll < 55) plant = Blocks.MOSS_CARPET;
        else if (cover > 1.35 && roll < 68) plant = Blocks.AZALEA;
        else return cover > .55;
        return world.setBlock(pos, plant.defaultBlockState(), 2);
    }

    private static boolean decorate(WorldGenLevel world, BlockPos floor, long key, int sea) {
        var pos = floor.above();
        var old = world.getBlockState(pos);
        int x = floor.getX(), z = floor.getZ();
        int roll = Math.floorMod(key >>> 9, 100);
        double patch = Math.sin(x * .46 + z * .21 + (world.getSeed() & 255))
                + Math.cos(z * .67 - x * .14) + .6 * Math.sin(z * .15 - x * .25);
        if (old.is(Blocks.WATER)) {
            if (patch < -.6 || floor.getY() < sea - 5) return false;
            Block bed = patch > .65 ? Pyrion.CREEKSTONE.get() : roll < 37 ? Blocks.GRAVEL : Blocks.TUFF;
            return world.setBlock(floor, bed.defaultBlockState(), 2);
        }
        if (!old.isAir() && !old.is(Blocks.FERN) && !old.is(Blocks.SHORT_GRASS)) return false;
        if (floor.getY() < sea - 1 || RainUnderstory.resinAccess(world, pos)) return false;
        boolean shore = floor.getY() <= sea + 1;
        boolean rock = patch > (shore ? .95 : 1.45);
        boolean changed = false;
        if (rock || patch > -.45 || roll < 20) {
            Block ground = !rock ? Blocks.MOSS_BLOCK : shore ? Pyrion.CREEKSTONE.get()
                    : roll < 72 ? Blocks.MOSSY_COBBLESTONE : Blocks.TUFF;
            changed = world.setBlock(floor, ground.defaultBlockState(), 2);
        }
        Block plant;
        if (rock) {
            if (roll < 17) plant = Blocks.MOSSY_COBBLESTONE_SLAB;
            else if (roll < 30) plant = shore ? Pyrion.CREEKSTONE.get() : Blocks.MOSSY_COBBLESTONE;
            else plant = Blocks.MOSS_CARPET;
        } else if (roll < 9 && patch < .15) plant = Blocks.AZALEA;
        else if (roll < (shore ? 16 : 22) && patch < .9) plant = WorkshopTrees.FAN_FERN.get();
        else if (roll < 37) plant = Blocks.FERN;
        else if (roll < 57) plant = Blocks.SHORT_GRASS;
        else if (roll < 78) plant = Blocks.MOSS_CARPET;
        else return changed;
        var state = plant.defaultBlockState();
        if (!state.canSurvive(world, pos)) return changed;
        return world.setBlock(pos, state, 2) || changed;
    }
}

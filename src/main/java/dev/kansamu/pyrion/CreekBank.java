package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.VineBlock;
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
                if (RegionMap.interior(x, z) < 0) continue;
                double lake = VeyraRelief.lakeEdge(x, z, 0);
                double fringe = 1 - WoodlandAtlas.fade(Math.abs(lake), 11, 32);
                // The western lake drains across the bend, far from the main river centreline.
                double river = z < 305 ? 0 : 1 - WoodlandAtlas.fade(WoodlandAtlas.sample(x, z, 0).toWater(), 37, 74);
                double weight = Math.max(river, Math.max(fringe, WoodlandAtlas.forestWeight(x, z)));
                if (weight == 0) continue;
                long key = RootWalk.siteKey(world.getSeed(), x, z);
                boolean scatter = (key & 255) < 236 * weight;
                boolean bluff = Math.max(river, fringe) > .15 || WoodlandAtlas.gorgeWeight(x, z) > .35;
                if (!scatter && !bluff) continue;
                cursor.set(x, sea, z);
                boolean upland = z < HighwoodPlan.INLET_Z && fringe == 0 && river == 0 && WoodlandAtlas.headwater(x,z,16,31) < .25;
                if (upland) {
                    if (protectedSite(world, cursor)) continue;
                } else if (WoodlandClearance.reserved(world, cursor) || FigSite.protectedColumn(world, x, z)) continue;
                int top = Math.min(sea + 78, world.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z));
                int canopy = 0;
                boolean curtains = (key >>> 20 & 7) == 0 && ForestFloor.bed(world.getSeed(), x, z) > .22;
                for (int y = top - 1; y >= sea - 7; y--) {
                    var bed = world.getBlockState(cursor.set(x, y, z));
                    if (bed.isAir()) continue;
                    if (CanopyGlider.branch(bed)) {
                        canopy = y;
                        continue;
                    }
                    if (!bed.is(Blocks.GRASS_BLOCK) && !bed.is(Blocks.DIRT) && !bed.is(Blocks.GRAVEL)
                            && !bed.is(Blocks.SAND)) continue;
                    if (bluff && y >= sea + 3) changed |= weatherFace(world, chunk, cursor, key);
                    if (!scatter) break;
                    changed |= upland ? hillslope(world, cursor, key) : decorate(world, cursor, key, sea, canopy > y);
                    if (curtains && y > sea + 1 && canopy > y + 8 && world.isEmptyBlock(cursor.atY(canopy - 1))
                            && !RainUnderstory.resinAccess(world, cursor.above())) {
                        // Keep four blocks of clearance under the lowest branch of a curtain.
                        int length = Math.min(canopy - y - 4, 3 + (int)(key >>> 29 & 7));
                        LeafdropVine.hang(world, cursor.atY(canopy), length, (key >>> 39 & 3) == 0);
                        changed = true;
                    }
                    break;
                }
            }
        }
        return changed;
    }

    private static boolean protectedSite(WorldGenLevel world, BlockPos column) {
        int x = column.getX(), z = column.getZ();
        return HighwoodPlan.onRoad(x, z, 3) || QuarryTrail.near(x, z, 3) || ResinBend.near(x, z, 7)
                || ForestSanctuary.near(x, z, 0) || CrownStone.within(x, z, 26)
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
        double cover = 1.6 * ForestFloor.drift(world.getSeed(), x, z) + .7 * ForestFloor.bed(world.getSeed(), x, z);
        double rim = Math.hypot(x - QuarryTrail.X, z - QuarryTrail.Z);
        if (rim < 40 + 6 * Math.cos(x * .22 + z * .16) && TrailGrade.soil(world, floor)) {
            var soil = cover > -.25 ? Blocks.MOSS_BLOCK : roll < 65 ? Blocks.PODZOL : Blocks.ROOTED_DIRT;
            world.setBlock(floor, soil.defaultBlockState(), 2);
            Block plant = cover > .5 && roll < 32 ? WorkshopTrees.FAN_FERN.get()
                    : cover > .8 && roll < 49 ? WorkshopTrees.CLOUDCROWN.leaves.get()
                    : roll < 19 ? Blocks.AZALEA : roll < 44 ? Blocks.FERN : roll < 75 ? Blocks.MOSS_CARPET : null;
            if (plant != null) {
                var state = plant.defaultBlockState();
                if (plant instanceof LeavesBlock) state = state.setValue(LeavesBlock.PERSISTENT, true);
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

    // Only rock showing through the side of the slope is weathered. The turf still supports trees.
    private static boolean weatherFace(WorldGenLevel world, ChunkPos chunk, BlockPos floor, long key) {
        int x = floor.getX(), z = floor.getZ();
        var wall = new BlockPos.MutableBlockPos();
        var face = new BlockPos.MutableBlockPos();
        boolean changed = false;
        double wet = ForestFloor.noise(world.getSeed() ^ 0x572dL, x, z, 8);
        for (int depth = 0; depth <= 7; depth++) {
            wall.set(x, floor.getY() - depth, z);
            var old = world.getBlockState(wall);
            if (depth > 0 && !old.is(Blocks.DIRT) && !old.is(Blocks.STONE)) break;
            Direction outward = null;
            for (var side : Direction.Plane.HORIZONTAL) {
                face.setWithOffset(wall, side);
                var adjacent = world.getBlockState(face);
                if (adjacent.isAir() || adjacent.canBeReplaced() && adjacent.getFluidState().isEmpty()) {
                    outward = side;
                    break;
                }
            }
            if (depth == 0) {
                if (outward != null && wet > .03 && old.is(Blocks.GRASS_BLOCK)) {
                    changed = world.setBlock(wall, Blocks.MOSS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                continue;
            }
            if (outward == null) break;
            double fault = .18 * x + .11 * z + wet * 3;
            double band = Math.sin(wall.getY() * .72 + fault + 1.4 * Math.sin(.24 * fault));
            Block rock = depth <= 2 && wet > -.15 ? Blocks.MOSS_BLOCK
                    : band < -.63 ? Pyrion.DUSK_SLATE.get() : band < -.15 ? Blocks.TUFF : Pyrion.CREEKSTONE.get();
            changed |= world.setBlock(wall, rock.defaultBlockState(), Block.UPDATE_CLIENTS);
            if ((face.getX() >> 4) != chunk.x || (face.getZ() >> 4) != chunk.z
                    || !world.isEmptyBlock(face) || wet < .04) continue;
            if (depth == 1 && (key & 7) < 3 && world.isEmptyBlock(face.below()) && world.isEmptyBlock(face.below(2))) {
                // A lip anchored to the wall, with a short curtain over the recess below it.
                world.setBlock(face, Blocks.MOSS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                ForestFloor.cover(world, face.above(), WorkshopTrees.FAN_FERN.get(), 2.4);
                LeafdropVine.hang(world, face, 2 + Math.floorMod(key >> 15, 6), wet > .58 && (key & 24) == 0);
            } else if (depth > 1 && wet + .22 * band > .32) {
                Block coating = wet > .57 && band < .18 ? Blocks.GLOW_LICHEN : Blocks.VINE;
                var patch = coating.defaultBlockState().setValue(VineBlock.getPropertyForFace(outward.getOpposite()), true);
                world.setBlock(face, patch, Block.UPDATE_CLIENTS);
            }
        }
        return changed;
    }

    private static boolean decorate(WorldGenLevel world, BlockPos floor, long key, int sea, boolean shaded) {
        var pos = floor.above();
        var old = world.getBlockState(pos);
        int x = floor.getX(), z = floor.getZ();
        int roll = Math.floorMod(key >>> 9, 100);
        // Coarse rock runs through the waterline. Fine sediment settles between outcrops.
        double bed = ForestFloor.bed(world.getSeed(), x, z);
        double stone = ForestFloor.noise(world.getSeed() ^ 0xe7b2L, x + 2 * bed, z, 3.4) + .42 * bed;
        if (old.is(Blocks.WATER)) {
            if (stone < -.57 || floor.getY() < sea - 6) return false;
            Block bottom = stone > .5 ? Pyrion.CREEKSTONE.get() : stone > .05 ? Blocks.TUFF : Blocks.GRAVEL;
            return world.setBlock(floor, bottom.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        if (!old.isAir() && !old.is(Blocks.FERN) && !old.is(Blocks.SHORT_GRASS)) return false;
        if (floor.getY() < sea || RainUnderstory.resinAccess(world, pos)) return false;
        boolean shore = floor.getY() <= sea + 1;
        // A few luminous beds among the low bank plants, with dark gaps on the dry ridges.
        // Use actual block light here: shader packs may replace the dimension light map.
        if (floor.getY() <= sea + 6 && (key >>> 32 & 255) < (shaded ? 24 : 8)
                && ForestFloor.noise(world.getSeed() ^ 0x42ea1L, x, z, 6.5) + .45 * bed > -.08
                && world.isEmptyBlock(pos.above())) {
            var growth = (key >>> 43 & 3) == 0 ? ForestFlora.MOTH_LILY.block.get().defaultBlockState()
                    : GroveCutting.ripe(Pyrion.LANTERN_BED.get());
            world.setBlock(floor, Blocks.MOSS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            return world.setBlock(pos, growth, Block.UPDATE_CLIENTS);
        }
        if (stone > (shore ? .42 : .65)) {
            Block rock = bed < .1 ? Pyrion.CREEKSTONE.get() : Blocks.MOSSY_COBBLESTONE;
            world.setBlock(floor, rock.defaultBlockState(), Block.UPDATE_CLIENTS);
            Block cap = Blocks.MOSS_CARPET;
            if (stone > .88 && roll < 66 && world.isEmptyBlock(pos.above())) {
                world.setBlock(pos, rock.defaultBlockState(), Block.UPDATE_CLIENTS);
                pos = pos.above();
            } else if (stone > .64 && roll < 56) {
                cap = Blocks.MOSSY_COBBLESTONE_SLAB;
            }
            world.setBlock(pos, cap.defaultBlockState(), Block.UPDATE_CLIENTS);
            return true;
        }
        double patch = ForestFloor.drift(world.getSeed(), x, z);
        if (!shore && patch + .45 * bed > .47 && world.isEmptyBlock(pos.above())) {
            var shrub = WorkshopTrees.CLOUDCROWN.leaves.get().defaultBlockState()
                    .setValue(LeavesBlock.PERSISTENT, true);
            world.setBlock(floor, Blocks.MOSS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            world.setBlock(pos, shrub, Block.UPDATE_CLIENTS);
            if (patch > .67 && roll < 58) world.setBlock(pos.above(), shrub, Block.UPDATE_CLIENTS);
            return true;
        }
        boolean changed = (bed > -.14 || patch > .46)
                && world.setBlock(floor, Blocks.MOSS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        if (roll > 45 + 40 * WoodlandAtlas.fade(patch, -.52, .58)) return changed;
        Block plant;
        if (floor.getY() <= sea + 3 && roll < 14 && bed + patch > .14
                && ForestFloor.noise(world.getSeed() ^ 0x21abL, x, z, 5.2) > .28) {
            plant = shore ? ForestFlora.MOTH_LILY.block.get() : ForestFlora.HONEY_CAP.block.get();
        } else if (shore && patch > .36 && roll < 22) {
            plant = bed < .05 ? ForestFlora.RIVER_RUSH.block.get() : ForestFlora.POND_STAR.block.get();
        } else if (patch > .42 && roll < 31) {
            plant = shore ? WorkshopTrees.FAN_FERN.get() : ForestFlora.WOVEN_PALM.block.get();
        } else if (patch > .24 && roll < 45) {
            plant = Blocks.AZALEA;
        } else if (bed > .3 && roll >= 24) {
            plant = Blocks.MOSS_CARPET;
        } else {
            plant = ForestFloor.groundCover(bed, key, false);
        }
        var state = plant.defaultBlockState();
        if (!state.canSurvive(world, pos)) return changed;
        return world.setBlock(pos, state, Block.UPDATE_CLIENTS) || changed;
    }
}

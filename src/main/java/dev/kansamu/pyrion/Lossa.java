package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.SeaPickleBlock;

import static dev.kansamu.pyrion.Horizons.put;
import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** Heights in world blocks. The breach, the old street and the theatre share a fault. */
final class Lossa {
    static final int X = -32, Z = 898;
    static final int SEA = 63;

    private Lossa() {}

    static double relief(int x, int z, double shore, double rain, double detail) {
        double offshore = fade(shore, 18, 168);
        double side = x - Horizons.trenchX(z);
        double width = Math.abs(side + 10 * rain + 4 * detail);
        double shelf = 12 * Math.sin(x * .023 + z * .009 + rain) + 9 * detail + 6 * rain;
        double coast = 57 + detail * 3;
        double floor = Mth.lerp(offshore, coast, 30 + shelf);
        // Offshore buttresses and two shelves divided by a narrow band of steep rock.
        double gorge = 1 - fade(width, 14, 47) * .7 - fade(width, 49, 81) * .3;
        floor = Mth.lerp(offshore * gorge, floor, -43 + 7 * rain + 3 * detail);
        double u = x - X, v = z - Z;
        double radius = Math.hypot(u, v * .86);
        if (radius > 100 && width > 50) {
            // Broken volcanic banks rise into narrow islands. The fault remains a continuous deep channel.
            double banks = ForestFloor.noise(0x6ea53L, x + 17 * rain, z + 12 * detail, 71);
            double ribs = ForestFloor.noise(0x51d8L, x, z, 22);
            double bank = fade(banks + .36 * ribs + .12 * detail, .11, .76);
            double ridge = 61 + 18 * ribs + 8 * banks + 5 * detail;
            floor = Mth.lerp(bank * fade(width, 50, 91) * fade(shore, 5, 54), floor, Math.max(floor, ridge));
        }
        if (radius >= 158) return Math.max(-50, floor);

        // Uplift on the rim is discontinuous. The estuary and the south breach stay open.
        double rim = radius + 8 * Math.sin(u / 18 + v / 30) + 6 * detail;
        double crest = 1 - fade(Math.abs(rim - 85), 3, 22);
        double outcrop = 9 + 7 * Math.cos(v / 13 - u / 21) + 6 * rain;
        double lagoon = 57.7 + 2 * detail + 1.3 * rain + crest * outcrop * fade(Math.abs(side), 14, 48);
        double wall = Math.abs(side + detail * 2 + 2.4 * Math.sin(.26 * v + rain));
        double inland = 1 - fade(v, -98, -51);
        double deep = fade(v, -74, 40);
        double bottom = 34 - 72 * deep + 2 * detail;
        double cut = wall - 11 * fade(v, -36, 44) + 9 * (1 - fade(v, -49, -15)) * fade(wall, 1, 12);
        double steps = .38 * fade(cut, 5, 16) + .37 * fade(cut, 19, 33) + .25 * fade(cut, 37, 56);
        double bay = Mth.lerp(inland, Mth.lerp(steps, bottom, lagoon), lagoon);

        // Two tongues of pale sand curl from the stream mouth towards the broken span.
        double beach = Math.hypot((u - 10) * .72, v + 91);
        double shoal = Math.hypot(u + 3 + .47 * (v + 74) + 1.8 * detail, .53 * (v + 74));
        bay = Mth.lerp(fade(shoal, 5, 12), 57.3 + 1.1 * detail - .09 * (v + 74), bay);
        bay = Mth.lerp(fade(beach, 9, 23), 58 + .9 * detail + .55 * Math.sin(.42 * u + .27 * v), bay);
        double islet = Math.min(Math.hypot(u - 28, (v + 52) * .66),
                Math.min(Math.hypot((u + 33) * .64, v + 78), Math.hypot((u - 56) * .84, v + 15)));
        if (islet < 25) {
            double edge = islet + 1.9 * Math.sin(.39 * u + .14 * v) + detail;
            double sand = 64.4 + 4 * (1 - fade(edge, 0, 10)) + 1.6 * detail;
            bay = Mth.lerp(fade(edge, 7, 22), sand, bay);
        }
        // Uneven spires on the east shore and a sunken terrace beside the western sea arch.
        double stacks = Math.min(Math.hypot(u - 32, (v + 49) * .82), Math.hypot((u - 54) * 1.5, v + 22) + 1);
        if (stacks < 14) bay = Math.max(bay, 82 - 31 * fade(stacks + detail, 2, 13) + 4 * rain);
        // The nursery drops away under the arch, then climbs back to the pearl flats.
        double garden = Math.hypot((u + 48) * .65, v + 34);
        if (garden < 29) {
            double bed = 34 + 4 * rain + 2 * detail;
            bay = Mth.lerp(fade(garden + 1.5 * detail, 13, 27), bed, bay);
        }
        double cape = Math.min(Math.hypot(u - 47, .72 * (v - 55)),
                Math.hypot(.67 * (u + 51), v - 38) - 1.5);
        if (cape < 21) {
            double ledge = cape + detail * 2 + 1.8 * Math.sin(.38 * u - .26 * v);
            double summit = 69 + 6 * rain + 4 * detail + 10 * (1 - fade(ledge, 1, 8));
            bay = Math.max(bay, Mth.lerp(fade(ledge, 6, 18), summit, bay));
        }
        // A weathered spit carrying the remaining span of the bridge.
        double spur = Math.hypot((u + 26) * .68, v + 44);
        if (spur < 20) bay = Mth.lerp(fade(spur, 5, 20), 65 + 1.4 * detail, bay);
        double pier = Math.hypot((u - 5) * 1.13, v + 44);
        if (pier < 14) bay = Mth.lerp(fade(pier, 3, 14), 58 + 2 * detail, bay);
        // The east footing has slipped down a scalloped chute to the mouth of the reef cave.
        if (v > -47 && v < -26 && u > 0 && u < 23) {
            double chute = Math.abs(u - 10 - .32 * (v + 37) + 1.4 * detail);
            double lip = fade(v, -47, -41) * (1 - fade(v, -31, -26));
            double slope = 54 - 24 * fade(v, -43, -29) + 1.4 * detail;
            bay = Mth.lerp(lip * (1 - fade(chute, 2, 9)), bay, Math.min(bay, slope));
        }
        // The two sides of the street have slipped to different depths.
        double street = Math.hypot((u - 24) * .66, v + 4);
        bay = Mth.lerp(fade(street, 7, 15), 35 + detail, bay);
        double head = Math.hypot((u + 19) * 1.3, v);
        bay = Mth.lerp(fade(head, 10, 19), 19 + 1.6 * detail, bay);
        double reef = Math.hypot((u + 28) * .9, v - 3) + 1.6 * detail;
        if (reef < 20) bay = Math.max(bay, 43 - 25 * fade(reef, 5, 20));
        double wreck = Math.hypot(u - 40, v - 22);
        bay = Mth.lerp(fade(wreck, 6, 16), 24 + 2 * detail, bay);
        double hold = Math.hypot(u - 31, v - 17);
        bay = Mth.lerp(fade(hold, 7, 12), 22 + detail, bay);
        double theatre = Math.hypot(u, v - 54);
        bay = Mth.lerp(fade(theatre, 20, 33), -33 + 1.2 * detail, bay);
        double sea = Mth.lerp(fade(radius, 100, 158), bay, Math.max(-50, floor));
        double spit = Math.hypot((u + 8) * .68, v + 122);
        double coastBed = Mth.lerp(fade(spit, 7, 17), 66 + detail, sea);
        return LossaArena.relief(x, z, coastBed, detail);
    }

    static void reef(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int h,
                     double noise, long hash) {
        double shore = RegionMap.shore(x, z);
        if (shore < 2) return;
        int u = x - X, v = z - Z;
        if (h >= SEA - 1) {
            if (h <= SEA + 1) {
                put(world, pos, x, h, z, noise > -.26 ? Pyrion.SHELLSTONE.get() : Blocks.SAND);
                if (noise > .08 && (hash & 7) < 2) put(world, pos, x, h + 1, z, HorizonMaterials.DUNE_REED.get());
            } else if (h > 68) {
                for (int i = 1; i <= 5; i++) put(world, pos, x, h - i, z, i < 4 ? Pyrion.SHELLSTONE.get() : Pyrion.TIDE_STONE.get());
                put(world, pos, x, h, z, noise < -.35 ? Pyrion.SHELLSTONE.get() : Blocks.GRASS_BLOCK);
            }
            if (h >= SEA + 2 && world.getBlockState(pos.set(x, h, z)).is(Blocks.GRASS_BLOCK)) {
                if (v < -80 && (hash & 7) == 0) put(world, pos, x, h + 1, z, ForestFlora.RAIN_CUP.block.get());
                else if ((hash & 7) < 3) put(world, pos, x, h + 1, z, noise < -.12 ? Blocks.FERN : Blocks.SHORT_GRASS);
            }
            return;
        }
        boolean deep = h < 7;
        double shelf = LossaShelf.weight(x, z, shore);
        if (shelf > 0 && !LossaShelf.natural(world, pos, x, h, z)) return;
        Block rock = Pyrion.TIDE_STONE.get();
        Block pale = Pyrion.SHELLSTONE.get();
        // Mask dirt seams where the shelf breaks. A thin sand skin needs a solid bed.
        for (int i = 1; i <= 4; i++) put(world, pos, x, h - i, z, i == 1 && !deep ? pale : rock);
        Block bed = deep ? rock : noise < -.12 ? Blocks.SAND : pale;
        if (deep && noise < -.31) bed = Blocks.GRAVEL;
        put(world, pos, x, h, z, bed);
        if (h >= 54 && h <= 59 && v >= -103 && v <= -55 && u >= -25 && u <= 22) {
            pearlShoal(world, pos, x, z, h, noise, hash);
            return;
        }
        if (h >= 56 && h <= 59 && noise > .37 && (hash & 7) == 0) {
            put(world, pos, x, h, z, Pyrion.PEARL_REEF.get());
            return;
        }
        if (deep && noise > .32 && (hash & 15) == 0) {
            put(world, pos, x, h, z, Pyrion.PEARL_REEF.get());
            return;
        }
        // Preserve the original pearl rolls and their collection height before shaping the outer shelf.
        if (shelf > 0 && LossaShelf.place(world, pos, x, h, z, noise, hash, shelf)) return;
        if (h > 60 || Math.hypot(u, v - 54) < 13) return;
        if (noise > .22) {
            int height = Math.min(60 - h, (int)((noise - .22) * (deep ? 8 : 6)));
            for (int i = 1; i <= height; i++) put(world, pos, x, h + i, z, rock);
            h += height;
            if (height > 0 && noise > .54 && (hash & 7) != 0) {
                Block colony = deep ? Blocks.BUBBLE_CORAL_BLOCK : Blocks.BRAIN_CORAL_BLOCK;
                if (ForestFloor.noise(world.getSeed() ^ 0x7541L, x, z, 11) > .08) {
                    colony = deep ? Blocks.TUBE_CORAL_BLOCK : Blocks.FIRE_CORAL_BLOCK;
                }
                put(world, pos, x, h, z, colony);
            }
            if ((hash & 3) != 0) coral(world, pos, x, h + 1, z, deep, hash);
        } else if (noise < -.12 && (hash & 7) < 4 && !deep) {
            put(world, pos, x, h + 1, z, Blocks.SEAGRASS);
        } else if (deep && noise < -.38 && (hash & 7) <= 1) {
            put(world, pos, x, h + 1, z, HorizonMaterials.SUN_SPONGE.get());
        }
    }

    private static void pearlShoal(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z,
                                   int h, double noise, long hash) {
        int u = x - X, v = z - Z;
        double edge = Math.min(Math.hypot(.68 * (u - 10) + .4 * (v + 91), v + 91),
                Math.hypot(u - 5, .76 * (v + 86)) + .55);
        edge = Math.min(edge, Math.hypot(.8 * (u + 17), v + 76) + .45);
        edge = Math.min(edge, Math.hypot(u + 2 + .42 * (v + 76), .68 * (v + 76)) + .3);
        edge = Math.min(edge, Math.hypot(.76 * (u + 8), v + 65) + .7);
        double wear = ForestFloor.noise(world.getSeed() ^ 0x45eaL, x, z, 3.7);
        edge += 1.1 * wear * fade(edge, 1, 3);
        if (edge > 5.6) {
            if (noise < -.12 && (hash & 7) < 3) put(world, pos, x, h + 1, z, Blocks.SEAGRASS);
            return;
        }

        // Small raised lips with bare, harvestable tops. Fans grow on the darker seaward margin.
        Block shell = Pyrion.SHELLSTONE.get();
        int top = Math.min(59, h + (edge < 1.3 ? 2 : edge < 3.2 ? 1 : 0));
        for (int y = h; y < top; y++) put(world, pos, x, y, z, shell);
        if (top >= 56 && (edge < 1.6 || edge < 2.6 && (hash & 3) == 0)) {
            put(world, pos, x, top, z, Pyrion.PEARL_REEF.get());
        } else if (edge < 3.5) {
            put(world, pos, x, top, z, wear < -.18 ? Blocks.CALCITE : shell);
        } else if (wear < -.12 || noise > .3) {
            put(world, pos, x, h, z, Pyrion.TIDE_STONE.get());
            if ((hash & 3) != 0) {
                put(world, pos, x, h + 1, z, wear < -.58 ? Blocks.FIRE_CORAL : Blocks.TUBE_CORAL_FAN);
            }
        }
    }

    // Kelp is last so a stem can stop below a branch or the underside of a ruin.
    static void meadow(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int h) {
        if (h > 58 || h < -14 || !Tidewillow.bed(world.getBlockState(pos.set(x, h, z)))) return;
        double patch = ForestFloor.noise(world.getSeed() ^ 0xe3acL, x, z, 12);
        long hash = RootWalk.siteKey(world.getSeed() ^ 0x21a5L, x, z);
        if (patch < .05 || (hash & 31) > 3 + patch * 9) return;
        int limit = Math.min(61, h + 3 + (int)(11 * patch) + (int)(hash >>> 6 & 3));
        int y = h;
        while (y < limit) {
            var state = world.getBlockState(pos.set(x, y + 1, z));
            if (!state.is(Blocks.WATER) && !state.is(Blocks.SEAGRASS)) break;
            y++;
        }
        if (y - h < 2) return;
        for (int i = h + 1; i < y; i++) put(world, pos, x, i, z, Blocks.KELP_PLANT);
        world.setBlock(pos.set(x, y, z), Blocks.KELP.defaultBlockState().setValue(KelpBlock.AGE, 25), Block.UPDATE_CLIENTS);
    }

    static void coral(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int y, int z,
                      boolean deep, long hash) {
        if (!world.getBlockState(pos.set(x, y, z)).is(Blocks.WATER)) return;
        if ((hash & 12) == 0) {
            if (deep) put(world, pos, x, y, z, HorizonMaterials.SUN_SPONGE.get());
            else world.setBlock(pos, Blocks.SEA_PICKLE.defaultBlockState()
                    .setValue(SeaPickleBlock.PICKLES, 2 + Math.floorMod(hash >> 7, 3)), Block.UPDATE_CLIENTS);
            return;
        }
        double patch = ForestFloor.noise(world.getSeed() ^ 0x1531L, x, z, 13);
        Block fan = deep ? Blocks.BUBBLE_CORAL_FAN : Blocks.BRAIN_CORAL_FAN;
        if (deep && patch < -.13) fan = Blocks.TUBE_CORAL;
        if (deep && y < 7 && patch > .21) fan = HorizonMaterials.MOON_FAN.get();
        if (!deep && patch < -.2) fan = Blocks.FIRE_CORAL;
        if (!deep && patch > .32) fan = Blocks.HORN_CORAL_FAN;
        put(world, pos, x, y, z, fan);
    }
}

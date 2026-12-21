package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.entity.PotDecorations;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;

/** Local coordinates run east (u) and south (v) from the split street. Each chunk owns its columns. */
final class LossaRuins {
    private final WorldGenLevel world;
    private final BlockPos.MutableBlockPos cursor;
    private final Block shell = Pyrion.SHELLSTONE.get();
    private final Block stone = Pyrion.TIDE_STONE.get();
    private final Block brick = HorizonMaterials.SHELL_BRICKS.get();
    private final Block blue = HorizonMaterials.LOSSA_TILE.get();
    private final Block lamp = HorizonMaterials.SUN_SPONGE.get();
    private final Block pearl = HorizonMaterials.PEARL_LAMP.get();
    private final Block fan = HorizonMaterials.MOON_FAN.get();
    private int x, z, floor;
    private long key;

    private LossaRuins(WorldGenLevel world, BlockPos.MutableBlockPos cursor) {
        this.world = world;
        this.cursor = cursor;
    }

    static void place(WorldGenLevel world, ChunkPos chunk, BlockPos.MutableBlockPos cursor) {
        if (Math.abs(chunk.getMiddleBlockX() - Lossa.X) > 72
                || Math.abs(chunk.getMiddleBlockZ() - Lossa.Z) > 85) return;
        var ruins = new LossaRuins(world, cursor);
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                ruins.column(x, z);
            }
        }
    }

    private void column(int x, int z) {
        this.x = x;
        this.z = z;
        floor = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        key = RootWalk.siteKey(world.getSeed() ^ 0x9092bL, x, z);
        int u = x - Lossa.X, v = z - Lossa.Z;
        if (v >= -77 && v <= -49 && Math.abs(u + 5) <= 28) tideDial(u + 5, v + 62);
        if (u < -26 && v < -17 && v > -53) seaArch(u + 48, v + 36);
        if (Math.abs(v + 44) <= 2) bridge(u, v + 44);
        if (u >= -36 && u <= -13 && v >= -29 && v <= -14) arcade(u + 25, v + 21);
        if (v >= -16 && v <= 19 && u >= -31 && u <= -7) statueReef(u, v);
        if (u >= 9 && u <= 48 && v > -43 && v < -25) reefPassage(u, v);
        if (u >= -18 && u <= 8 && v >= -37 && v <= -25) aqueduct(u + 4, v + 31);
        if (v >= -10 && v <= 10) head(u, v);
        if (Math.abs(v + 4) <= 4) street(u, v + 4);
        if (v >= 11 && v <= 41 && Math.abs(u) <= 29) dropoff(u, v);
        if (v >= 12 && v <= 23) hand(u, v - 12);
        if (v >= -27 && v <= -13) bath(u, v + 20);
        if (v >= 15 && v <= 29) grotto(u, v - 22);
        if (v >= 10 && v <= 24 && u >= 26 && u <= 36) hold(u - 31, v - 17);
        if (v >= 34) theatre(u, v - 54);
        if (v >= 59 && v <= 76 && Math.abs(u) <= 17) conch(u, v - 54);
        if (u == 5 && v == 19 || u == -6 && v == 37) updraft();
        if (u == 9 && v == 54) {
            var ray = WoodlandFauna.RAY.get().create(world.getLevel());
            if (ray != null) {
                ray.moveTo(x + .5, -19, z + .5, 0, 0);
                ray.setPersistenceRequired();
                world.addFreshEntity(ray);
            }
        }
        if (u == -21 && v == -21) goldsails(35);
        if (u == -5 && v == 18) goldsails(23);
        if (u == 9 && v == -16) shoal(world, x, 39, z);
    }

    private void goldsails(int y) {
        BlockPos reef = new BlockPos(x, y, z);
        for (int i = 0; i < Goldsail.SCHOOL_SIZE; i++) {
            var fish = WoodlandFauna.GOLDSAIL.get().create(world.getLevel());
            if (fish == null) return;
            // Start in one column. The neighbouring chunks may not be decorated yet.
            fish.moveTo(x + .31 + (i % 2) * .38, y - 1.3 + i * .53, z + .5, 90, 0);
            if (!Tidewillow.water(world.getBlockState(fish.blockPosition()))) continue;
            fish.settle(reef, i);
            world.addFreshEntity(fish);
        }
    }

    static void shoal(WorldGenLevel world, int x, int y, int z) {
        SpawnGroupData group = null;
        for (int i = 0; i < 5; i++) {
            var fish = EntityType.TROPICAL_FISH.create(world.getLevel());
            if (fish == null) return;
            fish.moveTo(x + .15 + (i % 2) * .65, y + i * .47, z + .2 + (i % 3) * .3, 0, 0);
            if (!world.getBlockState(fish.blockPosition()).is(Blocks.WATER)) continue;
            group = fish.finalizeSpawn(world, world.getCurrentDifficultyAt(fish.blockPosition()),
                    MobSpawnType.CHUNK_GENERATION, group);
            fish.setPersistenceRequired();
            world.addFreshEntity(fish);
        }
    }

    private void set(int y, Block block) {
        Horizons.put(world, cursor, x, y, z, block);
    }

    private void set(int y, BlockState state) {
        world.setBlock(cursor.set(x, y, z), state, Block.UPDATE_CLIENTS);
    }

    private static BlockState wet(Block block) {
        return block.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true);
    }

    private static BlockState steps(Block block, Direction rise) {
        return wet(block).setValue(BlockStateProperties.HORIZONTAL_FACING, rise);
    }

    // The front motif faces back along the approach, just as it would after player placement.
    private void jar(int y, Direction approach, Item motif) {
        var pos = new BlockPos(x, y, z);
        var state = wet(Blocks.DECORATED_POT).setValue(BlockStateProperties.HORIZONTAL_FACING, approach);
        if (world.setBlock(pos, state, Block.UPDATE_CLIENTS)
                && world.getBlockEntity(pos) instanceof DecoratedPotBlockEntity pot) {
            var pattern = new PotDecorations(Items.BRICK, Items.BRICK, Items.BRICK, motif);
            pot.setFromItem(DecoratedPotBlockEntity.createDecoratedPotItem(pattern));
        }
    }

    // A broken fin of limestone. Boat passage above, a sheltered nursery below.
    private void seaArch(int along, int cross) {
        if (Math.abs(along) > 21) return;
        double wear = ForestFloor.noise(world.getSeed() ^ 0x7513L, x, z, 4);
        double offset = Math.abs(cross - .23 * along - 1.2 * Math.sin(.35 * along));
        double edge = Math.hypot(Math.max(0, Math.abs(along) - 10), offset) + 1.25 * wear;
        if (edge > 10.5) return;
        double span = Math.abs(along + .34 * cross);
        double peak = Math.max(0, 8 - Math.hypot(along + 9, offset) * 1.6);
        int top = (int)(76 + peak + 2 * wear - Math.max(0, edge - 1.8) * 2.65);
        int low = span < 6.5 ? (int)(71 - .155 * span * span - edge * .3 + wear) : floor;
        if (edge > 4 && span >= 6.5) {
            // Slumped tiers sit outside the narrow waist at the waterline.
            double toe = edge + 1.1 * Math.sin(.53 * along) + .7 * Math.cos(.6 * cross);
            if (toe > 9.8) return;
            top = Math.min(top, (int)(67 - 3.1 * (toe - 4) + wear));
        }
        if (low > top || top < 63 && span < 6.5) return;
        for (int y = low; y < top; y++) {
            double seam = y + .22 * along + wear;
            boolean band = seam < 53 || seam > 58 && seam < 60 || seam > 67 && seam < 68;
            if (top >= 68 && y >= 62 && y <= 65 && edge > 3.6 + .65 * Math.cos(.78 * along)) continue;
            set(y, band ? stone : seam > 59 && seam < 62 ? Blocks.CALCITE : shell);
        }
        if (top < 62) {
            set(top, wear < -.25 ? Blocks.TUBE_CORAL_BLOCK : wear < .15 ? shell : Blocks.FIRE_CORAL_BLOCK);
            encrust(top + 1);
        } else if (top < 67 || edge > 4.5 || wear < -.52) {
            set(top, shell);
            if ((key & 3) < 2) set(top + 1, HorizonMaterials.DUNE_REED.get());
        } else {
            set(top, wear < -.15 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
            if (wear > .24 && edge > 2.4) {
                var leaf = HorizonTrees.Species.BRINEWOOD.leaves.get().defaultBlockState()
                        .setValue(LeavesBlock.PERSISTENT, true);
                world.setBlock(cursor.set(x, top + 1, z), leaf, Block.UPDATE_CLIENTS);
                if (wear > .46) world.setBlock(cursor.set(x, top + 2, z), leaf, Block.UPDATE_CLIENTS);
            } else if ((key & 3) <= 1) set(top + 1, wear > .2 ? Blocks.FERN : Blocks.SHORT_GRASS);
        }
    }

    // A tilted tide dial. Its gap faces the open water and the bridge is visible through the hub.
    // Work in the plane of the dial so both faces and every radial rib meet across chunk seams.
    private void tideDial(int dx, int dz) {
        double along = dz - .16 * dx;
        if (Math.abs(along) > 10) return;
        double wear = ForestFloor.noise(world.getSeed() ^ 0x42e4L, x, z, 3.6);
        double foot = Math.hypot((Math.abs(dx) - 16) * .83, along + 1.3) + 1.45 * wear;
        int ground = floor;
        if (foot < 8 && !world.getBlockState(cursor.set(x, floor, z)).is(Pyrion.PEARL_REEF.get())) {
            int crest = (int)(68 + 3 * wear - Math.max(0, foot - 2.8) * 2.6);
            if (crest > floor) {
                fill(floor, crest - 3, stone);
                fill(Math.max(floor, crest - 2), crest, shell);
                ground = crest;
            }
        }
        int top = ground;
        for (int y = Math.max(60, ground); y <= 100; y++) {
            int dy = y - 73;
            if (dy < 0 && Math.abs(dx) < 11) continue;
            double depth = Math.abs(along - .17 * dy);
            if (depth > 3.8) continue;
            double radius = Math.hypot(dx, dy);
            if (radius < 11 || radius > 27) continue;
            // A shear across the west quadrant exposes the two courses at different heights.
            if (dx < 0 && dy > 6 + wear * 2 + depth && dx < -6 - .6 * (radius - 17) + wear * 2) continue;
            double spoke = Math.abs(Math.sin(6 * Math.atan2(dy, dx))) * radius / 6;
            boolean rib = spoke < 1.5;
            double inner = rib ? 12 + 1.6 * spoke : 14.8;
            double outer = 20.2 + .6 * wear + (rib ? (dy > 12 ? 6 : 4) * (1 - spoke / 1.6) : 0);
            if (radius < inner || radius > outer) continue;
            double rim = Math.abs(radius - 17.5);
            double width = rib ? 3.6 - .45 * spoke : rim > 1.55 ? 2.8 : 2.15;
            if (depth > width) continue;
            Block material = rim > 1.65 ? shell : brick;
            if (depth > width - 1.04) {
                if (rib && spoke < .58 && rim < .65) material = pearl;
                else if (rim < .8 || rib && spoke < .62 && radius > 16) material = blue;
                else if (rim > 2.1 && !rib) material = stone;
                else if (wear < -.28) material = Blocks.MOSSY_STONE_BRICKS;
            }
            set(y, material);
            top = y;
        }
        if (top == floor) return;
        if (top < 62) {
            encrust(top + 1);
        } else if (top == ground && top >= 64 && wear > -.26) {
            set(top, Blocks.GRASS_BLOCK);
            if ((key & 3) != 0) set(top + 1, Blocks.FERN);
        } else if (top > 69 && wear > .12 && Math.abs(dx) > 3) {
            set(top, Blocks.MOSS_BLOCK);
            if ((key & 3) != 0) set(top + 1, Blocks.SHORT_GRASS);
            if (wear > .38) {
                var leaves = HorizonTrees.Species.BRINEWOOD.leaves.get().defaultBlockState()
                        .setValue(LeavesBlock.PERSISTENT, true);
                for (int i = 1; i <= 1 + (int)(wear * 3); i++) set(top + i, leaves);
            }
        }
    }

    // The broken upper street descends from the bridge to the baths. Its vault admits
    // swimmers on the way down, and the sheared rim admits daylight from above.
    private void aqueduct(int dx, int dz) {
        int cross = dz - (int)Math.round(.25 * dx);
        int side = Math.abs(cross);
        if (side > 2) return;
        int span = Math.abs(dx);
        int deck = 48 - Math.floorDiv(dx + 2, 4);
        int soffit = 45 - (dx * dx + 3) / 9 - Math.floorDiv(dx + 2, 4);
        if (span >= 8) soffit = floor;
        if (side == 2 && (span < 7 || span > 10)) return;
        if (side == 2) deck -= cross < 0 ? 4 : 7;
        if (span > 10) deck -= (span - 10) * 2;
        if (cross > 0 && dx >= 2 && dx <= 5) deck -= dx == 3 ? 4 : 2;
        if (floor >= deck || soffit > deck) return;
        int low = Math.max(floor, soffit);
        boolean breakRoof = span == 3 || span == 9 || cross == 0 && (key & 7) == 0;
        if (side == 0) {
            // The middle remains a source-water lane with three blocks of headroom.
            int waterTop = Math.max(low + 2, deck - (breakRoof ? 1 : 3));
            fill(low, waterTop, Blocks.WATER);
            if (!breakRoof) {
                set(deck - 2, blue);
                set(deck - 1, brick);
                set(deck, shell);
            }
            if ((key & 3) == 0 && !breakRoof) set(deck + 1, pearl);
        } else if (side == 1) {
            // Broken ribs touch the roof only every few columns. The gaps keep the lane legible.
            if (Math.floorMod(dx + 14, 5) == 0) {
                fill(low, deck - 3, stone);
                set(deck - 2, blue);
                set(deck - 1, brick);
                set(deck, shell);
            } else {
                set(deck - 1, brick);
                set(deck, shell);
            }
            if (cross < 0 && (span == 6 || dx == 0)) set(deck - 1, pearl);
        } else {
            // The outer feet sit on the collapsed banks and carry the visible rim.
            fill(low, deck - 3, stone);
            set(deck - 2, shell);
            set(deck - 1, brick);
            set(deck, shell);
            if ((key & 1) == 0) set(deck + 1, Blocks.FIRE_CORAL_BLOCK);
        }
        if (side != 0 || !breakRoof && dx > 2) encrust(deck + 1);
    }

    // Only the shell's fluted ribs survive over the rear seats. They spread from a
    // buried hinge, bow back over the stage and leave windows between their tips.
    private void conch(int u, int v) {
        int side = Math.abs(u);
        int back = 17 - (int)Math.round(.031 * u * u);
        if (Math.abs(v - back) > 8) return;
        double wear = ForestFloor.noise(world.getSeed() ^ 0xac54L, x, z, 3);
        int top = floor;
        for (int y = Math.max(-32, floor); y <= -5; y++) {
            int rise = y + 32;
            double angle = Math.atan2(u, rise + 2);
            double radius = Math.hypot(u, rise + 2);
            double rib = Math.abs(Math.sin(angle * 12)) * radius / 12;
            double edge = 25.5 - .024 * side * side - 2.4 * rib + wear;
            if (u > 4) edge -= 2 + .4 * (u - 4);
            if (radius > edge || Math.abs(angle) > 1.01) continue;
            double depth = v - back + .025 * (rise - 8) * (rise - 8);
            if (Math.abs(depth) > 1.8 || rib > 1.05 && rise > 6) continue;
            Block course = depth > .65 ? stone : rib < .52 ? shell : brick;
            if (depth < -.6 && rib < .52 && rise > 2) {
                course = (rise == 5 || rise == 12 || radius > edge - 1.7) ? pearl : blue;
            }
            set(y, course);
            top = y;
        }
        if (top <= floor) return;
        if (top > -25 && (key & 3) == 0) set(top + 1, fan);
        else if ((key & 3) == 1) encrust(top + 1);
    }

    private void reefPassage(int u, int v) {
        if (v >= -26) return;
        double wear = ForestFloor.noise(world.getSeed() ^ 0x5332L, x, z, 5);
        double slip = Math.abs(u - 10 - .36 * (v + 38));
        if (u <= 13 && v <= -32 && slip < 2.1) {
            slippedFooting(u, v, slip, wear);
            return;
        }
        double bend = ForestFloor.noise(world.getSeed() ^ 0x1550aL, x, z, 18);
        double radius = Math.abs(v + 34 - 3 * Math.sin(u * .2) + 2 * bend);
        // A short side passage turns south to meet the collapsed north wall of the baths.
        double turn = Math.hypot(u - 18 - .7 * (v + 32), Math.max(0, -33 - v));
        boolean south = turn < 3.2 && v >= -35;
        if (south) radius = Math.min(radius, turn + .6);
        if (radius > 3.8 + .8 * wear) return;
        int base = 29 + (u - 9) / 2 + (int)Math.floor(radius * .55 + wear);
        if (south) base = Math.min(base, 31 + (int)(turn * .6));
        if (floor < base) return;
        int roof = base + 7 - (int)(radius + 1.6 * wear) + 2 * Math.max(0, u - 40);
        int ceiling = Math.min(61, roof);
        fill(base, ceiling, Blocks.WATER);
        if (ceiling < floor) set(ceiling + 1, wear > .38 ? shell : stone);
        boolean shard = south && v == -29 && u >= 19 && u <= 21;
        set(base - 1, shard ? (u == 20 ? blue : brick) : wear < -.22 ? shell : stone);
        if (shard && u == 19 || radius > 2.2 && (key & 15) == 1) set(base, lamp);
        else if (radius > 2.6 && (key & 3) == 0) encrust(base);
    }

    // Glazed fragments of the east pier sink with the sloping ledge. Keep the sky open here.
    private void slippedFooting(int u, int v, double slip, double wear) {
        int bed = Math.min(floor, 30 + (-32 - v) * 3 + (int)slip);
        if (bed < floor) fill(bed + 1, floor + 1, Blocks.WATER);
        boolean fragment = v == -40 || v == -39 && u == 10 || v == -35 && u >= 11;
        if (fragment) {
            set(bed, u == 10 || u == 12 ? blue : brick);
            if (u == 10 && v == -39 || u == 13 && v == -35) set(bed + 1, lamp);
            else encrust(bed + 1);
        } else if (bed < floor || slip > 1.1) {
            set(bed, wear > .16 ? shell : stone);
        }
    }

    // Heeled over to port. Silt has come in through the torn side and buried the keel aft.
    private void hold(int cross, int along) {
        int width = 4 - Math.max(0, Math.abs(along) - 4);
        int edge = Math.abs(cross);
        boolean breach = cross < 0 && along >= -1 && along <= 2;
        if (edge > width) {
            if (breach) fill(24, 27, Blocks.WATER);
            return;
        }
        var plank = HorizonTrees.Species.BRINEWOOD.planks.get();
        var rib = HorizonTrees.Species.BRINEWOOD.log.get();
        var keel = rib.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        int deck = 23 + Math.max(0, cross) / 2;
        boolean stash = cross == 1 && along == 2;
        boolean silt = cross + along > 6 || cross <= -2 && along >= cross + 3;
        fill(floor, deck - 1, stone);
        if (silt) set(deck, (key & 3) == 0 ? Blocks.GRAVEL : Blocks.SAND);
        else if (cross == -1 || edge == width) set(deck, keel);
        else set(deck, plank);
        fill(stash ? 25 : deck + 1, 29, Blocks.WATER);

        // The torn window has only its sill and the remains of a hinged shutter.
        if (edge == width && !breach) {
            int top = deck + 1 + (int)(key & 1);
            if (width == 4 && cross > 0) top = 28;
            if (along == -3 || along == 3 && cross > 0) top = 29;
            if (along >= 5 && cross < 0) top = deck;
            if (along <= -6) top = 27 - edge;
            boolean frame = Math.abs(along) == 3 || along == 0 || along == -7;
            fill(deck + 1, top, frame ? rib : plank);
            if (cross == 4 && !frame && Math.abs(along) <= 2) {
                set(27, Blocks.WATER);
                if (along == -1) set(27, wet(Blocks.DARK_OAK_TRAPDOOR)
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST)
                        .setValue(BlockStateProperties.OPEN, true));
            }
            if (cross == 4 && along == 1 || cross == -3 && along == 5) {
                top++;
                set(top, Blocks.FIRE_CORAL_BLOCK);
                set(top + 1, Blocks.FIRE_CORAL);
            } else if (along == -7 && cross == 1) set(top + 1, lamp);
            else encrust(top + 1);
            return;
        }

        // One yard survives on the broken mast. The shorter aft beam still carries the ship's light.
        var spar = rib.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
        if (along == -4 && cross >= -2) {
            if (cross == 1) fill(deck + 1, 33, rib);
            else set(31, spar);
            if (cross == -2) {
                set(30, wet(Blocks.CHAIN));
                set(29, wet(Blocks.CHAIN));
            }
            if (cross == 2) set(32, Blocks.HORN_CORAL_FAN);
        }
        if (along == -3 || along == 3 && cross >= 0) {
            set(28, spar);
            if (cross == 1 && along == 3) {
                set(27, wet(Blocks.CHAIN));
                set(26, wet(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
            }
            if ((key & 4) == 0) encrust(29);
        } else if (Math.abs(along) < 3 && cross >= (along < 0 ? 1 : 3)) {
            if (cross == 1) set(28, wet(Blocks.DARK_OAK_SLAB));
            else set(28, plank);
            if (along == -2 && cross == 2) set(29, fan);
        }

        if (cross >= 0 && cross <= 1 && along >= -2 && along <= 0) {
            set(24, HorizonMaterials.REEF_WOOD.get().defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
            if (cross == 1 && along == -2) set(25, Blocks.HORN_CORAL_FAN);
        } else if (stash) {
            LossaSalvage.HOLD.place(world);
        } else if (cross == 2 && along == -1) jar(25, Direction.EAST, Items.ANGLER_POTTERY_SHERD);
        else if (cross == 2 && along == 1 || cross == -3 && along == -1) set(deck + 1, lamp);
        else if (cross == 3 && along == 0) set(deck + 1, fan);
        else if (cross == -2 && along >= -3 && along <= -1) {
            set(deck + 1, steps(Blocks.DARK_OAK_STAIRS, Direction.WEST));
        } else if (silt && (key & 3) != 0) set(deck + 1, Blocks.SEAGRASS);
    }

    private void fill(int low, int high, Block block) {
        for (int y = low; y <= high; y++) set(y, block);
    }

    private void encrust(int y) {
        if ((key & 3) != 0) Lossa.coral(world, cursor, x, y, z, y < 8, key);
    }

    private void bridge(int u, int offset) {
        if (u < -26 || u > 8) return;
        int edge = Math.abs(offset);
        if (u >= 3) {
            // A broken course has rolled over onto the shoal, dipping towards the south.
            int run = u - 5;
            if (Math.abs(run) + Math.abs(offset - 1) > 3 || floor > 60) return;
            int cap = Math.min(61, floor + (run <= 0 ? 3 : 1) - Math.max(0, offset));
            if (cap < floor) return;
            fill(floor, cap - 1, shell);
            set(cap, offset == 1 && run <= 1 ? blue : (key & 3) == 0 ? Blocks.TUBE_CORAL_BLOCK : brick);
            if (run == 0 && offset == 2) set(cap + 1, lamp);
            else encrust(cap + 1);
            return;
        }

        int side = Math.abs(u + 6);
        if (edge == 2) {
            if (side < 6 || side > 9) return;
            int toe = 63 - Math.abs(side - 7) * 2 + (offset > 0 ? -2 : 0) + (int)(key & 1);
            if (floor > toe) return;
            fill(floor, toe - 3, stone);
            fill(Math.max(floor, toe - 2), toe - 1, shell);
            set(toe, toe < 61 && (key & 2) != 0 ? Blocks.BRAIN_CORAL_BLOCK : brick);
            if (toe < 62) encrust(toe + 1);
            return;
        }

        // The sailing channel has three blocks of headroom across its middle nine columns.
        int cap = 69 - Math.max(0, -15 - u) / 3 - Math.max(0, u) * 2;
        if (u >= -4 && offset < 0 || u < -19 && offset > 0) cap--;
        if (side <= 5) {
            int arch = 67 - (side * side + 1) / 10;
            set(arch, shell);
            fill(arch + 1, cap, brick);
            if (edge == 1 && side <= 4 && cap > arch + 1) set(arch + 1, blue);
            if (side <= 1 && offset > 0) set(cap + 1, Blocks.STONE_BRICK_SLAB);
            return;
        }
        if (floor > cap) return;
        int foot = Math.min(cap, 62 + Math.max(0, side - 8) / 2 + (int)(key & 1));
        fill(floor, foot - 4, stone);
        fill(Math.max(floor, foot - 3), foot - 1, shell);
        fill(Math.max(floor, foot), cap, brick);
        if (side == 6 && floor < 62) set(61, blue);
        if (side == 7 && floor <= 65) set(65, shell);
        if (edge == 1 && side == 7) set(cap + 1, Blocks.STONE_BRICK_SLAB);
        if (u < -13 && (key & 3) != 0) {
            set(cap, Blocks.MOSS_BLOCK);
            if ((key & 8) != 0) set(cap + 1, Blocks.SHORT_GRASS);
        } else if (edge == 1 && (key & 1) == 0) {
            set(cap, Blocks.MOSSY_STONE_BRICKS);
        }
    }

    // The last standing span faces the sea forest. Beyond it, the pavement slides off the shelf.
    private void arcade(int run, int cross) {
        int side = Math.abs(cross);
        int depth = Math.abs(run);
        int deck = 30 - Math.floorDiv(run + 1, 3);
        if (side <= 3 && run + side < 10 && (floor <= deck + 2 || side <= 2)) {
            fill(floor, deck - 2, stone);
            set(deck - 1, brick);
            boolean glazed = side == 2 && (key & 3) != 0;
            set(deck, glazed ? blue : (key & 7) < 2 ? shell : brick);
            if (floor >= deck) fill(deck + 1, floor + 1, Blocks.WATER);
            if (side == 3 && (key & 3) == 1) encrust(deck + 1);
        }
        // The second span has fallen, leaving two unequal feet and a few buried drums.
        if (run >= 7 && run <= 10 && side >= 4 && side <= 6) {
            int top = cross < 0 ? 34 - (run - 7) : 29 + (int)(key & 1);
            if (floor > top) return;
            fill(floor, 25, stone);
            fill(26, top, side == 5 && run <= 9 ? Blocks.QUARTZ_PILLAR : brick);
            if (top >= 31) set(30, blue);
            encrust(top + 1);
            return;
        }
        if (depth > 2 || side > 7) return;
        if (side >= 5) {
            if (depth == 2 && side == 7) return;
            int top = 41 - (side - 5) - depth;
            if (side == 7 || depth == 2) top = 31 + (int)(key & 1);
            if (floor > top) return;
            fill(floor, 27, stone);
            fill(Math.max(floor, 28), top, brick);
            if (top > 34 && floor <= 35) {
                fill(Math.max(31, floor), 35, side == 5 ? Blocks.QUARTZ_PILLAR : shell);
                set(36, blue);
            }
            if (run == -2 && side == 5 || run == 1 && cross == 7) set(top + 1, lamp);
            else encrust(top + 1);
            return;
        }
        if (depth > 1) return;
        int underside = 40 - (side * side + 2) / 5;
        int cap = 42 - side / 2;
        if (run == 1 && cross >= 2 || run == -1 && cross <= -2) cap -= 2;
        if (side == 4 && floor >= underside) fill(underside - 2, floor + 1, Blocks.WATER);
        fill(underside, cap, brick);
        set(underside, shell);
        if (cross == 0 || cross == 3 && run < 0) set(underside + 1, blue);
        if (cross < -1 && (key & 1) == 0) {
            cap++;
            set(cap, Blocks.BRAIN_CORAL_BLOCK);
        }
        encrust(cap + 1);
    }

    private void statueReef(int u, int v) {
        double shelf = Math.min(Math.hypot(u + 18, (v + 10) * 1.25),
                Math.hypot((u + 14) * .94, v - 9));
        double noise = ForestFloor.noise(world.getSeed(), x, z, 4);
        double lip = Math.max(0, u + 12) + Math.max(0, v - 10) * .7;
        int ledge = (int)(36 - 1.82 * shelf + 3 * noise + (v > 0 ? 4 : 0) - .73 * lip * lip);
        if (ledge < floor || ledge < 10) return;
        fill(floor, ledge - 1, stone);
        double reef = ForestFloor.noise(world.getSeed() ^ 0x67adL, x, z, 6);
        set(ledge, reef > .23 ? Blocks.BRAIN_CORAL_BLOCK : noise < -.24 ? stone : shell);
        if (reef < -.28 && (key & 7) < 3) set(ledge + 1, lamp);
        else if (reef > .04) encrust(ledge + 1);
        else if (reef > -.21 && (key & 15) < 2) set(ledge + 1, Blocks.SEAGRASS);
    }

    // The statue faces east. Carve the brow, eyelids and mouth into the same mass as the cliff.
    private void head(int u, int v) {
        if (u < -26 || u > -7) return;
        int side = Math.abs(v);
        int crown = 41 - Math.max(0, side - 4) - Math.max(0, -21 - u) - Math.max(0, u + 16);
        int top = 0;
        for (int y = 16; y <= crown; y++) {
            int height = y - 19;
            int width = 9 - Math.max(0, 4 - height) / 2 - Math.max(0, height - 16) / 2;
            if (side > width) continue;
            int front = -13 - Math.max(0, side - 5) / 2 - Math.max(0, 21 - y) / 2;
            boolean band = y == 36 || y == 37 && side <= 1 || y == 35 && side == 0;
            int lid = side == 2 || side >= 6 ? 30 : 29;
            boolean eye = side >= 2 && side <= 6;
            if (band || y == 32 && side <= 4 || y == 31 && side >= 5 && side <= 7) front++;
            if (eye && y == lid) front -= 2;
            if (eye && y > lid && y <= 30) front--;
            if (side >= 3 && side <= 5 && y == 27) front++;
            if (y >= 25 && y <= 32 && side <= (y == 25 ? 2 : 1)) front += 1 + (32 - y) / 3;
            if (y == 22 && side <= 3 || y == 23 && side == 0) front++;
            if (y == 21 && side <= 3) front--;
            if (v > 3 && y > 31 && y + v >= 43) front -= 2 + (v - 3) / 2;
            if (u > front || y < floor && u <= -20) continue;
            Block face = band ? blue : shell;
            if (u < front - 2 && !band) face = stone;
            if (eye && y == lid || y == 21 && side <= 3) face = stone;
            if (band && u == front && (side == 3 || v == 0 && y == 37)) face = pearl;
            if (y >= 23 && y <= 28 && v == 5 + (28 - y) / 2 && u == front) face = stone;
            if (band && v > 3 && u >= front - 1) face = brick;
            if (v < -5 && y >= 19 && y <= 34 && (key & 7) < 3) face = Blocks.MOSSY_COBBLESTONE;
            set(y, face);
            top = y;
        }
        if (top > 0 && floor < 16 && side <= 6) fill(floor, 15, stone);
        if (top >= 37 && (v > 1 || u < -16 || v < -3) && (key & 3) != 0) {
            set(top + 1, Blocks.BRAIN_CORAL_BLOCK);
            encrust(top + 2);
        } else if (top > 0 && (v > 6 || u < -17 || top < 24)) encrust(top + 1);
    }

    private void street(int u, int cross) {
        if (u < 1 || u > 36) return;
        boolean fallen = u <= 9;
        int edge = Math.abs(cross);
        if (fallen && u <= edge || !fallen && u < 12 + edge) return;
        double wear = ForestFloor.noise(world.getSeed() ^ 0x51d0aL, x, z, 4);
        if (edge == 4 && wear < .18 || cross > 1 && u + cross > 37) return;
        int y = fallen ? 10 + u / 3 : 37;
        if (floor > y + 2 && (u != 20 || cross != 0)) return;

        // Broken edges project over the fault. The central spine still rests on the shelf.
        int footing = floor;
        if (fallen && edge >= 2 || !fallen && u < 17) {
            int thickness = fallen ? 7 - edge : 3 + (u - 12) * 2 - edge;
            footing = Math.max(floor, y - thickness + (int)(wear * 2));
        }
        fill(footing, y - 2, stone);
        set(y - 1, brick);
        if (floor > y) fill(y + 1, floor, Blocks.WATER);
        boolean marker = cross == 0 && (u == 8 || u == 13 || u == 28);
        boolean slip = u > 28 && cross >= 1 && u - cross > 27;
        boolean drift = edge >= 2 && (wear < -.24 || slip);
        int diamond = Math.abs(u - 20) + edge;
        boolean glaze = cross == 0 && (u == 20 || diamond > 2 && (key & 7) != 0)
                || diamond == 2 && cross != 2;
        if (marker) set(y, pearl);
        else if (drift) set(y, (key & 3) == 0 ? Blocks.GRAVEL : Blocks.SAND);
        else if (glaze) set(y, blue);
        else set(y, wear > .27 || diamond < 2 ? shell : brick);

        if (cross == -3 && u >= 18 && u <= 26) {
            colonnade(u - 22);
        } else if (cross == 3 && u >= 18 && u <= 23) {
            // The opposite row has fallen with its capital facing the drop.
            if (u == 18) set(38, Blocks.CHISELED_QUARTZ_BLOCK);
            else if (u == 23) set(38, blue);
            else set(38, Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
            if (u == 21) set(39, fan);
            else if (u > 21) encrust(39);
        } else if (!fallen && edge == 3 && (u == 16 || u == 32)) {
            int high = u == 16 && cross > 0 ? 43 : 39 + (int)(key & 1);
            set(38, shell);
            fill(39, high, Blocks.QUARTZ_PILLAR);
            if (high == 43) {
                set(42, blue);
                set(43, Blocks.BRAIN_CORAL_BLOCK);
                set(44, Blocks.BRAIN_CORAL);
            } else encrust(high + 1);
        } else if (edge >= 2 && drift && (key & 3) != 0) {
            set(y + 1, Blocks.SEAGRASS);
        } else if (edge >= 2 && (key & 4) == 0) encrust(y + 1);
    }

    // A single stall survives under a sagging arch. Its stone counter has become a nursery.
    private void colonnade(int run) {
        int side = Math.abs(run);
        if (side == 4) {
            set(38, brick);
            fill(39, 42, Blocks.QUARTZ_PILLAR);
            set(43, blue);
            set(44, Blocks.CHISELED_QUARTZ_BLOCK);
            if (run > 0) set(45, lamp);
            else encrust(45);
            return;
        }
        int spring = 45 - (side * side + 1) / 4;
        fill(spring, 45, brick);
        if (side == 3) {
            Direction rise = run < 0 ? Direction.WEST : Direction.EAST;
            set(spring, steps(Blocks.SMOOTH_QUARTZ_STAIRS, rise).setValue(BlockStateProperties.HALF, Half.TOP));
        } else if (run == 0) {
            set(45, blue);
            set(44, wet(Blocks.CHAIN));
            set(43, wet(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
        }
        if (run < -1) set(46, Blocks.TUBE_CORAL_BLOCK);
        if (run == -2) set(47, fan);
        if (run == 3) {
            set(38, Blocks.BRAIN_CORAL_BLOCK);
            set(39, Blocks.BRAIN_CORAL);
        } else if (run == -3) {
            set(38, wet(Blocks.PRISMARINE_BRICK_SLAB));
        } else if (run <= 1) {
            set(38, run == 0 ? blue : brick);
            if (run == -2) set(39, fan);
            else set(39, wet(Blocks.SMOOTH_QUARTZ_SLAB));
        }
    }

    // Palm up over the fault. The fingers curl at different distances from the wrist.
    private void hand(int u, int cross) {
        if (u < -20 || u > 2) return;
        if (u < -12 && (cross < 2 || cross > 9)) return;
        if (cross == 0 && u < -8 || cross >= 10 && u < -10) return;
        int top = 19;
        int thickness = 4;
        if (u < -12) {
            top += (-u - 12) / 3;
            thickness = 5;
        } else if (cross < 2) {
            if (u > -4 || u < -10) return;
            top += u >= -6 ? 3 : 1;
            thickness = 3;
        } else if (u > -6) {
            int tip = switch (cross) {
                case 2, 3 -> 0;
                case 5, 6 -> 2;
                case 8, 9 -> 1;
                case 11 -> -2;
                default -> -6;
            };
            if (u > tip) return;
            top += u >= tip - 1 ? 2 : 1;
            thickness = 2;
        }
        if (cross == 2 || cross >= 10) thickness--;
        if (u >= -10 && u <= -6 && cross >= 5 && cross <= 7) thickness++;
        boolean cuff = u == -13 || u == -12;
        if (cuff) top++;
        fill(top - thickness, top, cuff && u == -12 ? blue : shell);
        if (u == -12 && cross == 8) set(top - thickness, pearl);
        if (u == -12 && cross == 5) set(top, pearl);
        if (floor >= top) return;
        if (u == -10 && cross == 4 || u == -8 && cross == 9) set(top + 1, lamp);
        else if (u <= -7 && (key & 3) != 0) encrust(top + 1);
        else if (u == -5 && cross == 11 || u == -2 && cross == 3) set(top + 1, Blocks.HORN_CORAL);
        else if (u == -4 && cross == 8) set(top + 1, Blocks.SEA_PICKLE);
    }

    // Opposing ledges overlap in plan but leave open water down the middle of the fault.
    private void dropoff(int u, int v) {
        if (u < -6) {
            ledge(u + 17, v - 19, 10, 5, 8);
            ledge(u + 18, v - 26, 10, 5, -9);
            ledge(u + 17, v - 34, 8, 6, -20);
        } else if (u > 6) {
            ledge(u - 18, v - 23, 10, 6, 7);
            ledge(u - 16, v - 31, 9, 6, -10);
        }
    }

    private void ledge(int dx, int dz, int width, int depth, int height) {
        if (Math.abs(dx) > width + 1 || Math.abs(dz) > depth + 2 || floor > height + 1) return;
        double wear = ForestFloor.noise(world.getSeed() ^ 0x74e92L, x, z, 4);
        double r = Math.hypot((double)dx / width, (dz + .18 * dx) / depth) + .14 * wear;
        if (r > 1) return;
        int top = height + (int)Math.floor(1.5 * wear - 3 * r * r);
        if (top < floor || !world.getBlockState(cursor.set(x, top + 1, z)).is(Blocks.WATER)) return;
        // Exposed lips overhang the trench. Only the broad core joins the rock below.
        int base = r < .68 ? floor : Math.max(floor, top - 2 - (int)(19 * (1 - r)));
        fill(base, top - 2, stone);
        if (base < top) set(top - 1, r > .74 ? shell : stone);
        set(top, wear < -.2 ? Blocks.BUBBLE_CORAL_BLOCK : wear > .25 ? stone : shell);
        if (r > .47 && (key & 3) == 0) set(top + 1, fan);
        else if ((key & 7) == 1) encrust(top + 1);
    }

    // The vaulted changing room still traps air. Steps lead down to a pool fed from the south wall.
    private void bath(int u, int along) {
        if (u < 5 || u > 32) return;
        int side = Math.abs(along);
        int dx = u - 23;
        double radius = Math.hypot(dx * .82, along);
        if (radius > 6.2) {
            if (side <= 2) {
                int top = u >= 31 ? Math.clamp(floor + 1, 35, Lossa.SEA - 1) : 35;
                fill(31, top, Blocks.WATER);
            }
            return;
        }

        // Sand fans out from the collapsed north aisle, burying one end of a fluted column.
        boolean breach = along < -4 && dx <= 0;
        boolean drift = along < -1 && Math.abs(dx + 2) + along <= -2 + (key & 1);
        int seat = radius < 2.6 ? 29 : radius < 3.6 || side <= 1 ? 30 : 31;
        if (drift && along <= -3) seat = 31;
        fill(floor, seat - 2, stone);
        set(seat - 1, brick);
        boolean rim = radius >= 3.6 && radius < 4.3 && (key & 3) != 0;
        if (drift) set(seat, Blocks.SAND);
        else if (radius == 0) set(seat, wet(Blocks.OXIDIZED_COPPER_GRATE));
        else if (seat == 29 && Math.abs(dx) + side == 2) set(seat, dx == 0 ? blue : Blocks.PRISMARINE_BRICKS);
        else if (side <= 1 && Math.abs(dx) == 4) {
            set(seat, steps(Blocks.SMOOTH_QUARTZ_STAIRS, dx < 0 ? Direction.WEST : Direction.EAST));
        } else set(seat, rim ? blue : radius < 3.6 ? shell : brick);

        boolean wall = radius > 5.1;
        boolean stash = dx == 3 && along == 3;
        if (wall && side > 2 && !breach) {
            fill(32, 35, side == 3 ? Blocks.QUARTZ_PILLAR : brick);
            if (along > 3) set(32, (key & 3) == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.PRISMARINE_BRICKS);
        } else {
            fill(stash ? 33 : seat + 1, 35, Blocks.WATER);
            if (stash) LossaSalvage.BATH.place(world);
            else if (drift && dx <= -1 && dx >= -3 && along == -4) {
                set(32, Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
                if (dx == -2) set(33, fan);
            } else if (drift && (key & 3) == 1) set(seat + 1, Blocks.SEAGRASS);
            else if (dx == -6 && side == 2 || dx == 2 && along == 4) set(seat + 1, lamp);
            else if (dx == -2 && along == 4) jar(32, Direction.SOUTH, Items.BREWER_POTTERY_SHERD);
            else if (dx == -3 && along == 3) set(32, Blocks.BRAIN_CORAL);
            else if (dx == 5 && along == -2) set(seat + 1, fan);
        }

        // Solid springing above every opening. The ribs converge on a single pearl in the dry dome.
        int vault = radius < 2.5 ? 41 : radius < 4.5 ? 40 : 39;
        fill(36, vault - 1, wall ? brick : Blocks.CAVE_AIR);
        if (wall && side <= 2) set(36, blue);
        boolean rib = dx == 0 || side == 0;
        set(vault, radius == 0 ? pearl : rib && (key & 3) != 0 ? blue : shell);
        int cap = vault;
        if (!breach && (!wall || (key & 3) != 0)) {
            cap++;
            set(cap, (key & 7) == 0 ? Blocks.MOSSY_STONE_BRICKS : brick);
        }
        if (floor <= cap) encrust(cap + 1);
        if (side == 3 && Math.abs(dx) == 4) {
            int top = along < 0 && dx < 0 ? 33 : vault - 1;
            fill(32, top, Blocks.QUARTZ_PILLAR);
            if (top >= 36) {
                set(36, blue);
                set(top, Blocks.CHISELED_QUARTZ_BLOCK);
            } else encrust(top + 1);
        }
        if (along >= 4 && Math.abs(dx) <= 3) bathSpout(dx, along);
    }

    // A copper spout above a low scalloped basin, with only the east lamp still in place.
    private void bathSpout(int dx, int along) {
        int side = Math.abs(dx);
        if (along == 6) {
            set(33, side == 0 ? blue : Blocks.CHISELED_QUARTZ_BLOCK);
            set(34, side == 0 ? Blocks.OXIDIZED_CUT_COPPER : blue);
            set(35, side == 0 ? blue : shell);
            if (side == 0) set(36, pearl);
        } else if (along == 5 && side <= 1) {
            set(32, Blocks.PRISMARINE_BRICKS);
            if (side == 0) {
                set(34, wet(Blocks.LIGHTNING_ROD).setValue(BlockStateProperties.FACING, Direction.NORTH));
            } else {
                set(33, steps(Blocks.OXIDIZED_CUT_COPPER_STAIRS, Direction.SOUTH));
                set(35, steps(Blocks.SMOOTH_QUARTZ_STAIRS, Direction.SOUTH).setValue(BlockStateProperties.HALF, Half.TOP));
            }
        } else if (along == 4 && side <= 1) {
            if (side == 0) set(32, wet(Blocks.DARK_PRISMARINE_SLAB));
            else set(32, steps(Blocks.PRISMARINE_BRICK_STAIRS, dx < 0 ? Direction.WEST : Direction.EAST));
        } else if (along == 4 && dx == 3) {
            set(35, Blocks.CHISELED_QUARTZ_BLOCK);
            set(34, wet(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
        }
    }

    // A second refuge is a natural cavity approached under an overhanging lip.
    private void grotto(int u, int along) {
        if (u < -39 || u > -8) return;
        double bend = .8 * Math.sin((u + 29) * .43);
        double radius = Math.hypot((u + 29) * .74, along + bend);
        if (radius > 6.3) {
            double width = Math.abs(along + bend);
            if (u > -29 && width <= 2.8) {
                int roof = -3;
                if (width < 1.7 && u < -14 && u > -20) roof++;
                fill(-6, roof, Blocks.WATER);
                if (u <= -11) {
                    int sill = -7 - Math.max(0, u + 13) + (width > 1.8 ? 1 : 0);
                    fill(floor, sill - 1, stone);
                    set(sill, width < 1.3 ? shell : stone);
                    if (along == -1 && (u == -13 || u == -18)) set(sill + 1, lamp);
                    else if (width > 1.8 && (key & 3) == 0) set(sill + 1, fan);
                }
            }
            return;
        }
        double wear = ForestFloor.noise(world.getSeed() ^ 0x7c114L, x, z, 4);
        int bed = -8 + (int)(radius * .3 + wear);
        fill(Math.min(floor, bed), bed, stone);
        boolean buttress = radius > 5.1 && (u < -29 || Math.abs(along + bend) > 3.5);
        fill(bed + 1, -2, buttress ? stone : Blocks.WATER);
        if (along == -2 && u == -22 || along == -3 && u == -31) set(bed + 1, lamp);
        else if (!buttress && Math.abs(along) >= 3 && (key & 4) == 0) encrust(bed + 1);

        // A continuous rock collar surrounds the air. Vary the inside and outside of the lip independently.
        int ceiling = 2 + (int)Math.max(0, 2.5 - .45 * radius + wear);
        fill(-1, ceiling - 1, radius <= 4.5 + .5 * wear ? Blocks.CAVE_AIR : stone);
        fill(ceiling, 5, stone);
        if (wear > .27) set(ceiling, Blocks.CALCITE);
        // A lamp lodged at the waterline can be seen both on approach and when surfacing.
        if (u == -33 && along >= -1 && along <= 1) {
            fill(bed, -3, stone);
            set(-2, along == 0 ? blue : shell);
            if (along == 0) set(-1, pearl);
            else set(-1, Blocks.CALCITE);
        }
        if (u == -25 && along == 2) {
            fill(bed, -3, shell);
            set(-2, fan);
        }
        if (radius > 2 && radius < 4 && wear < -.17) {
            set(ceiling - 1, Blocks.CALCITE);
            if (wear < -.42) set(ceiling - 2, shell);
        }
        if (floor <= 5) {
            int crest = 5 + (int)Math.max(0, 2 - radius * .35 + wear);
            fill(6, crest, stone);
            if (wear < -.15) set(crest, Blocks.BUBBLE_CORAL_BLOCK);
            encrust(crest + 1);
        }
    }

    private void theatre(int u, int v) {
        double radius = Math.hypot(u, v);
        if (radius < 12) {
            pavement(u, v);
            return;
        }
        if (radius < 13 || radius > 23 || u > 3 + v * .28) return;
        double erosion = ForestFloor.noise(world.getSeed() + 314, x, z, 5);
        if (v < -9 && erosion < -.12 || u < -14 && Math.abs(v - 5) < 3
                || v < 0 && Math.abs(u - v) <= 1) return;
        int course = (int)((radius - 13) / 2);
        int y = -32 + course + (int)(erosion * 2);
        if (floor > y) return;
        fill(floor, y - 1, stone);
        boolean trim = course == 2 && erosion > -.15;
        set(y, trim ? blue : erosion < -.37 ? shell : brick);
        if (course == 3 && u < -7 && Math.floorMod(v, 8) == 0 && radius < 20) {
            int cap = y + 2 + Math.floorMod(key, 6);
            fill(y + 1, cap, Blocks.QUARTZ_PILLAR);
            set(y + 1, blue);
            if (cap >= y + 4) set(cap - 1, pearl);
            set(cap, shell);
            encrust(cap + 1);
        } else if (course == 0 && Math.floorMod(v, 6) == 0 && radius < 14 && u < -2) {
            set(y, pearl);
        } else if (course >= 3 && (key & 7) < 2) {
            set(y + 1, fan);
        } else if ((key & 7) == 0) encrust(y + 1);
    }

    // The broken inlay echoes the animal circling above it. Leave the east wing under silt.
    private void pavement(int u, int v) {
        int side = Math.abs(u);
        int leading = -5 + (side * 2 + 1) / 3;
        int trailing = 3 - (side + 1) / 6;
        boolean wing = side <= 10 && v >= leading && v <= trailing;
        boolean tail = v > 3 && v <= 9 && u == (v - 3) / 3;
        if (!wing && !tail || floor > -31) return;
        if (u > 3 && u < 9 && v > 0 && (key & 3) != 0 || u < -3 && v == -1) return;
        boolean highlight = side == 2 && v == -3 || side == 8 && v == 0 || side == 0 && v == 2;
        boolean rim = v == leading || v == trailing || side == 0;
        fill(floor, -32, stone);
        set(-31, highlight ? pearl : rim && wing ? brick : blue);
        if (!highlight && (key & 15) == 0) set(-30, fan);
    }

    private void updraft() {
        set(floor, Blocks.SOUL_SAND);
        var bubbles = Blocks.BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, false);
        for (int y = floor + 1; y < Lossa.SEA; y++) {
            world.setBlock(cursor.set(x, y, z), bubbles, Block.UPDATE_CLIENTS);
        }
    }
}

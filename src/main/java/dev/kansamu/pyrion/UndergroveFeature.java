package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** A single chunk-owned pass after the pit and ores. The noise router fills negative density below
 * sea level with water, so excavate dry air and the sealed local river together here. */
final class UndergroveFeature extends Feature<NoneFeatureConfiguration> {
    UndergroveFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var chunk = new ChunkPos(context.origin());
        int x = chunk.getMinBlockX(), z = chunk.getMinBlockZ();
        // The northern crown straddles the edge of the cave sampler.
        if (!Underwood.contains(x + 15, z + 15) && !Underwood.contains(x, z)
                && !VeyraLandmarks.nearCrown(chunk)) return false;
        new Slice(context.level(), chunk).build();
        return true;
    }

    static final class Slice {
        final WorldGenLevel world;
        final ChunkPos chunk;
        private final Climate.Sampler sampler;
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        private final Underwood.Column[] columns = new Underwood.Column[256];
        private final double[] rainByQuart = new double[16];
        final CavernRelief relief;
        private final BlockState stone = Pyrion.CREEKSTONE.get().defaultBlockState();
        private final BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();
        private final BlockState air = Blocks.CAVE_AIR.defaultBlockState();
        private final BlockState water = Blocks.WATER.defaultBlockState();
        private final BlockState wood = WorkshopTrees.CLOUDCROWN_WOOD.get().defaultBlockState();

        Slice(WorldGenLevel world, ChunkPos chunk) {
            this.world = world;
            this.chunk = chunk;
            relief = new CavernRelief(this);
            sampler = world.getLevel().getChunkSource().randomState().sampler();
            for (int i = 0; i < rainByQuart.length; i++) {
                rainByQuart[i] = sampleRain(chunk.getBlockX((i & 3) * 4), chunk.getBlockZ((i >> 2) * 4));
            }
        }

        double humidity(int x, int z) {
            if (owns(x, z)) return rainByQuart[((x & 15) >> 2) + (z & 12)];
            return sampleRain(x, z);
        }

        private double sampleRain(int x, int z) {
            return Climate.unquantizeCoord(sampler.sample(QuartPos.fromBlock(x), 0, QuartPos.fromBlock(z)).humidity());
        }

        boolean owns(int x, int z) { return (x >> 4) == chunk.x && (z >> 4) == chunk.z; }

        Underwood.Column column(int x, int z) {
            if (owns(x, z)) return columns[(x & 15) + (z & 15) * 16];
            return Underwood.column(x, z, humidity(x, z));
        }

        void set(int x, int y, int z, BlockState state) {
            world.setBlock(cursor.set(x, y, z), state, Block.UPDATE_CLIENTS);
        }

        boolean empty(int x, int y, int z) { return world.isEmptyBlock(cursor.set(x, y, z)); }

        boolean leavesAt(int x, int y, int z, BlockState leaves) {
            return world.getBlockState(cursor.set(x, y, z)).is(leaves.getBlock());
        }

        int shelfHeight(int x, int z) {
            double slope = 4 * Math.sin((z - 310) / 11.0) + 1.8 * relief.patch(x, z);
            return -16 + (int) Math.round(slope) - Math.max(0, Math.abs(z - 310) - 22);
        }

        void build() {
            // Relief may query its neighbours before any blocks have been written.
            for (int i = 0; i < columns.length; i++) {
                int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
                columns[i] = Underwood.column(x, z, humidity(x, z));
            }
            for (int i = 0; i < columns.length; i++) {
                int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
                double rain = humidity(x, z);
                var cave = columns[i];
                var random = RandomSource.create(RootWalk.siteKey(world.getSeed(), x, z));
                if (cave.open()) {
                    boolean wet = Underwood.wetWall(x, z, rain);
                    double patch = relief.patch(x, z);
                    excavate(x, z, cave, wet, patch);
                    relief.shape(x, z, cave, wet, random);
                    DeepWonders.place(this, x, z, cave, patch);
                    plants(x, z, cave, wet, patch, random);
                }
                if (Underwood.pit(x, z) || x >= 70 && x <= 80 && Math.abs(z - 205) <= 4) {
                    eastExit(x, z);
                }
                if (Math.abs(x - Underwood.TREE_X) <= 12 && Math.abs(z - Underwood.TREE_Z) <= 12) {
                    entrance(x, z, true);
                }
                if (Math.abs(x - Underwood.SINK_X) <= 14 && Math.abs(z - Underwood.SINK_Z) <= 14) {
                    entrance(x, z, false);
                }
                if (WoodlandAtlas.fireflies(x, z, rain) && random.nextInt(15) == 0
                        && !FigSite.protectedColumn(world,x,z) && !WoodlandClearance.reserved(world,cursor.set(x,76,z))) {
                    int y = world.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                    if (y >= 64 && empty(x, y, z) && world.getBlockState(cursor.set(x, y - 1, z)).is(net.minecraft.tags.BlockTags.DIRT)) {
                        set(x, y - 1, z, moss);
                        set(x, y, z, GroveCutting.ripe(Pyrion.LANTERN_BED.get()));
                    }
                }
            }
            HangingCrown.grow(this);
            CaveThickets.grow(this);
            VeyraLandmarks.place(this);
            LuminousFungi.grow(this);
            ForestPockets.underground(this);
            ForgeCourt.place(this);
            seedFauna();
        }

        // Vanilla chunk spawning samples the surface heightmap. Seed a few sheltered perches
        // during generation, then leave replenishment to the biome's ordinary spawn table.
        private void seedFauna() {
            long key = RootWalk.siteKey(world.getSeed(), chunk.x, chunk.z);
            boolean den = chunk.x == (-205 >> 4) && chunk.z == (310 >> 4);
            boolean bank = chunk.x == (30 >> 4) && chunk.z == (360 >> 4);
            boolean crown = chunk.x == (-40 >> 4) && chunk.z == (136 >> 4);
            if ((!den && !bank && !crown && Math.floorMod(key, 8) != 0) || !world.getLevel().getGameRules()
                    .getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)) return;
            for (int i = 0; i < 144; i++) {
                int x = chunk.getBlockX(2 + Math.floorMod((int) key + i * 5, 12));
                int z = chunk.getBlockZ(2 + Math.floorMod((int) (key >> 18) + i * 7 + i / 12, 12));
                if (CrownStone.within(x,z,20)) continue;
                var cave = column(x, z);
                if (!cave.open()) continue;
                int y = cave.floor() + 1;
                EntityType<? extends Mob> type;
                if (Underwood.wetWall(x, z, humidity(x, z))) {
                    if (den) {
                        y = shelfHeight(x, z) + 1;
                        var perch = world.getBlockState(cursor.set(x, y - 1, z));
                        if (perch.isAir() || perch.is(Pyrion.GLOW_AMBER.get()) || !empty(x, y, z)) continue;
                        set(x, y - 1, z, moss);
                    }
                    if (!world.getBlockState(cursor.set(x, y - 1, z)).is(Blocks.MOSS_BLOCK)) continue;
                    type = WoodlandFauna.BADGER.get();
                } else if (cave.shore() && y < -44) {
                    if (y <= Underwood.WATER) continue;
                    type = WoodlandFauna.CRAB.get();
                } else {
                    while (y < cave.roof() - 4 && (!CanopyGlider.branch(world.getBlockState(cursor.set(x, y - 1, z)))
                            || !empty(x, y, z) || !empty(x, y + 1, z))) y++;
                    if (y >= cave.roof() - 4) continue;
                    type = WoodlandFauna.GLIDER.get();
                }
                if (!empty(x, y, z) || !empty(x, y + 1, z)) continue;
                Mob animal = type.create(world.getLevel());
                if (animal == null) return;
                animal.moveTo(x + .5, y, z + .5, Math.floorMod(key, 360), 0);
                animal.finalizeSpawn(world, world.getCurrentDifficultyAt(animal.blockPosition()), MobSpawnType.CHUNK_GENERATION, null);
                world.addFreshEntity(animal);
                return;
            }
        }

        private void excavate(int x, int z, Underwood.Column cave, boolean wet, double patch) {
            int floor = cave.floor(), roof = cave.roof();
            boolean stream = floor <= Underwood.WATER + 2;
            boolean fault = Underwood.rockFace(x, z);
            double tilt = relief.tilt(x, z);
            BlockState top = moss;
            if (stream) top = patch > 0 ? Blocks.CLAY.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
            else if (fault || patch < (wet ? -.46 : -.12)) top = relief.stratum(floor, tilt);
            else if (wet && patch < -.22) top = Blocks.ROOTED_DIRT.defaultBlockState();
            // A continuous stone lining also seals the river where a vanilla carver ran below it.
            int base = floor <= Underwood.WATER + 6 ? Math.min(floor - 3, Underwood.WATER - 9) : floor - 3;
            for (int y = base; y <= roof + 2; y++) {
                BlockState state;
                if (y < floor) state = relief.stratum(y, tilt);
                else if (y == floor) state = top;
                else if (y >= roof) state = wet && y == roof && patch > .34 ? wood : relief.stratum(y, tilt);
                else state = y <= Underwood.WATER ? water : air;
                set(x, y, z, state);
            }
            if (!fault) return;
            int distance = Underwood.faultDistanceSq(x, z);
            if (distance <= 1) {
                set(x, floor - 1, z, Pyrion.RING_ORE.get().defaultBlockState());
                set(x, floor, z, Pyrion.CHIME_STONE.get().defaultBlockState());
                if (distance == 0 && floor >= Underwood.WATER) {
                    set(x, floor + 1, z, Pyrion.RING_BLOOM.get().defaultBlockState()
                            .setValue(AmethystClusterBlock.FACING, Direction.UP));
                }
            } else if (distance < 17 + 5 * patch) {
                set(x, floor, z, Blocks.CALCITE.defaultBlockState());
            }
        }

        private void plants(int x, int z, Underwood.Column cave, boolean wet, double patch, RandomSource random) {
            int floor = cave.floor(), roof = cave.roof();
            if (Underwood.rockFace(x, z)) return;
            if (floor < Underwood.WATER) {
                if (patch > .48 && random.nextInt(24) == 0 && roof > Underwood.WATER + 2 && empty(x, Underwood.WATER + 1, z)
                        && world.getBlockState(cursor.set(x, Underwood.WATER, z)).is(Blocks.WATER)
                        && floor >= Underwood.WATER - 4) {
                    var fruit = random.nextBoolean() ? Pyrion.STRANDED_FRUIT : Pyrion.FRUIT_HUSK;
                    set(x, Underwood.WATER + 1, z, fruit.get().defaultBlockState());
                }
            } else if (empty(x, floor + 1, z)) {
                if (floor <= Underwood.WATER + 2 && patch > .08 && random.nextFloat() < .22 + .54 * patch) {
                    var reed = Pyrion.BENT_REED.get().defaultBlockState()
                            .setValue(ClippablePlant.FACE, Direction.from2DDataValue(random.nextInt(4)));
                    set(x, floor + 1, z, reed);
                } else if (patch > 0 && random.nextFloat() < .12 + .62 * patch) {
                    set(x, floor, z, moss);
                    set(x, floor + 1, z, relief.understory(x, floor, z, wet, cave.shore(), patch, random));
                }
            }
            double curtain = relief.patch(z + 41, -x + 73);
            if (curtain > (wet ? .28 : .45) && random.nextFloat() < .42 * curtain) {
                int length = Math.min(roof - Math.max(floor, Underwood.WATER) - 3, (int)(14 * curtain) + random.nextInt(5));
                drape(x, roof, z, length, curtain > .65 && random.nextInt(4) == 0);
            }
        }

        void drape(int x, int y, int z, int length, boolean bloom) {
            int n = 0;
            while (n < length && empty(x, y - n - 1, z)) n++;
            for (int i = 1; i <= n; i++) {
                var vine = WorkshopTrees.LEAFDROP.get().defaultBlockState().setValue(LeafdropVine.TIP, i == n)
                        .setValue(LeafdropVine.BLOOM, i == n && bloom);
                set(x, y - i, z, vine);
            }
        }

        // Meet the existing hollow on its western side, clear of both path and ladder.
        private void eastExit(int x, int z) {
            if (x < 70 || x > 99 || Math.abs(z - 205) > 2) return;
            // The last switchback still descends at Z 203–204, two blocks above the exit.
            if (x >= 91 && z < 205) return;
            int y = 14 - Math.max(0, 80 - x) / 2;
            set(x, y - 1, z, stone);
            set(x, y, z, moss);
            for (int h = 1; h <= 5 - Math.abs(z - 205); h++) set(x, y + h, z, air);
        }

        // Remnants of the eroded shaft support the path where it opens into the main hall.
        private void springRibs(int x, int z, double radius, double angle) {
            var cave = column(x, z);
            if (!cave.open() || radius > 14) return;
            double tilt = relief.tilt(x, z);
            double flare = Math.sin(3 * angle + .7) + .67 * Math.cos(5 * angle - .4);
            double patch = relief.patch(x, z);
            boolean supported = true;
            for (int y = cave.floor() + 1; y <= cave.roof(); y++) {
                double rise = (double)(y - cave.floor()) / (cave.roof() - cave.floor());
                double mouth = Math.abs(2 * rise - 1);
                double width = 5.7 + 2.5 * flare + 4.6 * mouth * mouth + 1.6 * patch
                        + 1.1 * Math.sin(.39 * y + 2 * angle);
                if (radius < width) {
                    if (!supported && patch > .35) drape(x, y, z, 5, patch > .63);
                    set(x, y, z, relief.stratum(y, tilt));
                    supported = true;
                } else {
                    if (supported && patch > -.35) {
                        set(x, y - 1, z, moss);
                        if (patch > .32) set(x, y, z, GroveCutting.ripe(Pyrion.LANTERN_BED.get()));
                    }
                    supported = false;
                }
            }
        }

        // A root winds inside the mother tree. The sink has a stone shelf around a free waterfall.
        private void entrance(int x, int z, boolean tree) {
            int dx = x - (tree ? Underwood.TREE_X : Underwood.SINK_X);
            int dz = z - (tree ? Underwood.TREE_Z : Underwood.SINK_Z);
            double radius = Math.hypot(dx, dz);
            double angle = Math.atan2(dz, dx);
            int rim = tree ? 82 : 66;
            int foot = tree ? 28 : -21;
            var support = tree ? WorkshopTrees.BANNERFIG.log.get().defaultBlockState() : stone;
            if (radius >= 6) {
                if (tree && radius < 8.2 + .75 * Math.sin(5 * angle)) {
                    for (int y = foot + 6; y <= 113; y++) {
                        boolean door = dz > 0 && Math.abs(dx) <= 2 && y > rim && y <= rim + 6;
                        set(x, y, z, door ? air : support);
                    }
                } else if (tree && radius < 12 && Math.cos(7 * angle) > .45 && Math.abs(dx) > 2) {
                    for (int y = rim - 3; y < rim + 2 * (12 - radius); y++) set(x, y, z, support);
                }
                if (!tree) springRibs(x, z, radius, angle);
                if (!tree && radius < 7.5 && dz >= 0 && Math.abs(dx) <= 2) {
                    set(x, rim, z, stone);
                    for (int h = 1; h <= 4; h++) set(x, rim + h, z, air);
                }
                return;
            }
            int bottom = Math.min(foot, column(x, z).floor());
            for (int y = bottom + 1; y <= rim + 4; y++) set(x, y, z, air);
            if (!tree && radius < 2.3) {
                set(x, foot - 5, z, stone);
                for (int y = foot - 4; y <= foot; y++) set(x, y, z, water);
                if (dx == 0 && dz == 0) {
                    for (int y = foot + 1; y <= rim - 1; y++) {
                        set(x, y, z, water.setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 8));
                    }
                    set(x, rim, z, water.setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 5));
                }
            } else {
                for (int y = bottom; y <= foot; y++) set(x, y, z, moss);
            }
            if (!tree && dz < 0 && Math.abs(dx) <= 1) {
                set(x, rim - 1, z, stone);
                set(x, rim, z, dx == 0 ? water.setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 5 + dz) : stone);
            }
            if (radius < 3.35) return;
            double turns = (angle - Math.PI / 2 + Math.PI * 2) % (Math.PI * 2);
            int rise = Mth.floor(turns * 8 / Math.PI);
            for (int y = rim - rise; y > foot; y -= 16) {
                set(x, y - 1, z, support);
                set(x, y, z, radius >= 5.5 && y % 5 == 0 ? moss : support);
                if (radius >= 5 && dz == 0) set(x, y + 1, z, GroveCutting.ripe(Pyrion.LANTERN_BED.get()));
            }
        }
    }
}

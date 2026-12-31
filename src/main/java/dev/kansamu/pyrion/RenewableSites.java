package dev.kansamu.pyrion;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Read-only landmark checks, including harvested sites in worlds without a harvest history. */
final class RenewableSites {
    private RenewableSites() {}

    record Site(BlockPos pos, BlockState original) {}

    private static final List<ChunkPos> PASSAGES = List.of(
            new ChunkPos(-37, 1), new ChunkPos(-75, 111), new ChunkPos(1, 54),
            new ChunkPos(-35, 152), new ChunkPos(-34, 153));
    private static final List<ChunkPos> CHUNKS = java.util.stream.Stream.concat(PASSAGES.stream(), List.of(
            new ChunkPos(-4, 2), new ChunkPos(9, 17), new ChunkPos(10, 18), new ChunkPos(10, 20),
            new ChunkPos(-2, 50), new ChunkPos(-37, 2),
            new ChunkPos(-75, 89), new ChunkPos(-74, 89),
            new ChunkPos(-44, 148), new ChunkPos(-43, 148)).stream()).toList();

    static boolean passage(BlockPos pos) {
        return PASSAGES.contains(new ChunkPos(pos));
    }

    static List<ChunkPos> chunks() {
        return CHUNKS;
    }

    static List<BlockPos> candidates(ServerLevel level, ChunkPos chunk) {
        var sites = find(level, chunk);
        return sites.isEmpty() ? List.of() : sites.stream().map(Site::pos).toList();
    }

    static BlockState original(ServerLevel level, BlockPos pos) {
        for (var site : find(level, new ChunkPos(pos))) {
            if (site.pos.equals(pos)) return site.original;
        }
        return null;
    }

    static List<Site> find(ServerLevel level, ChunkPos pos) {
        var chunk = loaded(level, pos);
        if (chunk == null) return List.of();
        var sites = landmarks(level, chunk);
        sites.removeIf(site -> {
            var state = chunk.getBlockState(site.pos);
            return state != site.original && !ResourceRenewal.vacant(site.original, state);
        });
        return sites;
    }

    // The player's block is already gone. In particular a mined reef can still be
    // air until water flows back. Check the harvested state against the landmark.
    static boolean harvested(ServerLevel level, BlockPos pos, BlockState broken) {
        var chunk = loaded(level, new ChunkPos(pos));
        if (chunk == null || chunk.getBlockState(pos) == broken) return false;
        for (var site : landmarks(level, chunk)) {
            if (site.pos.equals(pos) && site.original == broken) return true;
        }
        return false;
    }

    private static LevelChunk loaded(ServerLevel level, ChunkPos pos) {
        if (level.dimension() != GroveTravel.WOODS || !CHUNKS.contains(pos)) return null;
        return level.getChunkSource().getChunkNow(pos.x, pos.z);
    }

    private static List<Site> landmarks(ServerLevel level, LevelChunk chunk) {
        var pos = chunk.getPos();
        int x = pos.x, z = pos.z;
        var sites = new ArrayList<Site>(6);
        if (PASSAGES.contains(pos)) {
            passageSites(chunk, sites, level.getSeed());
            return sites;
        }
        switch (x) {
            case -37 -> flax(chunk, sites);
            case -75, -74 -> ice(chunk, sites, x == -75 ? -5 : 5);
            case -44, -43 -> seam(chunk, sites, level.getSeed());
            case -2 -> shoal(chunk, sites);
            case -4 -> pool(chunk, sites, level.getSeed());
            case 9 -> fault(level, chunk, sites, 147, 272);
            case 10 -> fault(level, chunk, sites, z == 18 ? 160 : 173, z == 18 ? 300 : 328);
        }
        return sites;
    }

    // Restrict regrowth to the recessed faces, away from walking lanes and the air pocket.
    private static void passageSites(LevelChunk chunk, List<Site> sites, long seed) {
        switch (chunk.getPos().x) {
            case -37 -> {
                for (int x = -582; x <= -580; x++) {
                    var pos = new BlockPos(x, 142, x == -580 ? 22 : 21);
                    if (chunk.getBlockState(pos.below()).is(Pyrion.GOLDEN_SOD.get()))
                        sites.add(new Site(pos, Pyrion.WIND_FLAX.get().defaultBlockState()));
                }
            }
            case -75 -> {
                for (int z : new int[]{1784, 1786}) {
                    var pos = new BlockPos(-1186, 56, z);
                    var cap = chunk.getBlockState(pos.above());
                    // SovaBlueRift.wall can raise the gneiss layer to BED + 3 over either resin pocket.
                    if (chunk.getBlockState(pos.below()).is(HorizonMaterials.FROZEN_WOOD.get())
                            && (cap.is(Blocks.BLUE_ICE) || cap.is(Pyrion.BANDED_ICE.get())
                            || cap.is(Pyrion.FROST_GNEISS.get())))
                        sites.add(new Site(pos, Pyrion.RESIN_ICE.get().defaultBlockState()));
                }
            }
            case 1 -> {
                for (int x : new int[]{20, 24}) {
                    int z = x == 20 ? 879 : 874;
                    double grain = ForestFloor.noise(seed ^ 0x5f3a7L, x, z, 3);
                    double basin = LossaPearlCove.basin(x, z, grain);
                    if (basin >= 4.9) continue;
                    var pos = new BlockPos(x, LossaPearlCove.shelf(x, basin), z);
                    if (chunk.getBlockState(pos.above()).is(Blocks.WATER))
                        sites.add(new Site(pos, Pyrion.PEARL_REEF.get().defaultBlockState()));
                }
            }
            case -35, -34 -> {
                var pos = chunk.getPos().x == -35 ? new BlockPos(-549, 90, 2441) : new BlockPos(-531, 85, 2450);
                // Amber on the lip is loot too. Keep the seam if it has a rock face behind it.
                if (chunk.getBlockState(pos.above()).is(Pyrion.GLOW_AMBER.get())
                        || Direction.Plane.HORIZONTAL.stream().anyMatch(d ->
                                chunk.getBlockState(pos.relative(d)).isSolidRender(chunk, pos.relative(d))))
                    sites.add(new Site(pos, HorizonMaterials.SULFUR_CRUST.get().defaultBlockState()));
            }
        }
    }

    // UndergroveFeature.Slice.excavate reserves the three fault centres before growing spires.
    private static void fault(ServerLevel level, LevelChunk chunk, List<Site> sites, int x, int z) {
        var sampler = level.getChunkSource().randomState().sampler();
        double rain = Climate.unquantizeCoord(sampler.sample(QuartPos.fromBlock(x), 0, QuartPos.fromBlock(z)).humidity());
        var cave = Underwood.column(x, z, rain);
        if (!cave.open() || cave.floor() < Underwood.WATER || !Underwood.rockFace(x, z)
                || Underwood.faultDistanceSq(x, z) != 0) return;
        var base = new BlockPos(x, cave.floor(), z);
        // The ore below the chime stone is independently harvestable.
        if (chunk.getBlockState(base).is(Pyrion.CHIME_STONE.get())) {
            sites.add(new Site(base.above(), bloom(Direction.UP)));
        }
    }

    // ForestDetours.backwater always reserves the hanging bloom at local (0, -7).
    private static void pool(LevelChunk chunk, List<Site> sites, long seed) {
        var foot = ForestDetours.BACKWATER.center.offset(0, 0, -7);
        double noise = ForestFloor.noise(seed ^ 0x6d75L, 0, -7, 3.1);
        double hollow = 1.23 + noise;
        int lip = Math.max(2, 4 + (int) Math.round(noise - .23 * hollow));
        var roof = foot.above(lip);
        Block stone = lip + noise < 3 ? Pyrion.DUSK_SLATE.get() : Pyrion.CREEKSTONE.get();
        var cap = chunk.getBlockState(roof.above());
        if (chunk.getBlockState(roof).is(stone) && (cap.is(Blocks.MOSS_BLOCK)
                || cap.is(Pyrion.CREEKSTONE.get()) || cap.is(Pyrion.DUSK_SLATE.get()))) {
            sites.add(new Site(roof.below(), bloom(Direction.DOWN)));
        }
    }

    private static BlockState bloom(Direction facing) {
        return Pyrion.RING_BLOOM.get().defaultBlockState().setValue(AmethystClusterBlock.FACING, facing);
    }

    // The two innermost lips in Lossa.pearlShoal have edge < 1.3 even after wear.
    private static void shoal(LevelChunk chunk, List<Site> sites) {
        int x = Lossa.X + 10, z = Lossa.Z - 91;
        reef(chunk, sites, x, z);
        for (var side : Direction.Plane.HORIZONTAL) {
            reef(chunk, sites, x + side.getStepX(), z + side.getStepZ());
        }
        reef(chunk, sites, Lossa.X + 5, Lossa.Z - 86);
    }

    // Recover the old ocean floor from the shell/tide stone boundary, independent of mining.
    private static void reef(LevelChunk chunk, List<Site> sites, int x, int z) {
        for (int h = 54; h <= 59; h++) {
            var base = new BlockPos(x, h, z);
            if (!chunk.getBlockState(base.below()).is(Pyrion.SHELLSTONE.get())
                    || !chunk.getBlockState(base.below(2)).is(Pyrion.TIDE_STONE.get())
                    || !chunk.getBlockState(base.below(3)).is(Pyrion.TIDE_STONE.get())) continue;
            var top = new BlockPos(x, Math.min(59, h + 2), z);
            for (int y = h; y < top.getY(); y++) {
                if (!chunk.getBlockState(new BlockPos(x, y, z)).is(Pyrion.SHELLSTONE.get())) return;
            }
            if (chunk.getBlockState(top.above()).is(Blocks.WATER)) {
                sites.add(new Site(top, Pyrion.PEARL_REEF.get().defaultBlockState()));
            }
            return;
        }
    }

    // SkyIslands.LOW has a level shoulder at the final rung. ElanRootway.flaxBeds levels all six.
    private static void flax(LevelChunk chunk, List<Site> sites) {
        int x = ElanRootway.X;
        if (!chunk.getBlockState(new BlockPos(x, 151, 34)).is(Pyrion.WIND_TUFF.get())
                || !chunk.getBlockState(new BlockPos(x, 151, 35)).is(HorizonMaterials.SKY_ROOT.get())) return;
        for (int dx = -2; dx <= 2; dx++) {
            for (int z = 33; z <= 36; z++) {
                if (!(dx == -2 && z <= 35 || dx == -1 && z == 33 || dx == 2 && z >= 35)) continue;
                var base = new BlockPos(x + dx, 151, z);
                if (chunk.getBlockState(base).is(Pyrion.GOLDEN_SOD.get())) {
                    sites.add(new Site(base.above(), Pyrion.WIND_FLAX.get().defaultBlockState()));
                }
            }
        }
    }

    // Each buttress of SovaIceway.arch is independent, including when the other chunk is absent.
    private static void ice(LevelChunk chunk, List<Site> sites, int u) {
        for (int v = -1; v <= 1; v++) {
            var wood = new BlockPos(SovaIceway.X + u, SovaIceway.ICE + 1, SovaIceway.Z + v);
            var pos = wood.above(v == 0 ? 2 : 1);
            var cap = chunk.getBlockState(pos.above());
            if (chunk.getBlockState(wood).is(HorizonMaterials.FROZEN_WOOD.get())
                    && (cap.is(Blocks.BLUE_ICE) || cap.is(Pyrion.BANDED_ICE.get()))) {
                sites.add(new Site(pos, Pyrion.RESIN_ICE.get().defaultBlockState()));
            }
        }
    }

    // Mirror CanyonSeam.place, excluding the passage plug at dx=7 on both seeds.
    private static void seam(LevelChunk chunk, List<Site> sites, long seed) {
        int sign = (RootWalk.siteKey(seed, -692, 2373) & 1) == 0 ? 1 : -1;
        var mouth = new BlockPos(-692, 66, 2373);
        var sulfur = HorizonMaterials.SULFUR_CRUST.get().defaultBlockState();
        if (chunk.getPos().x == -44) {
            var vent = mouth.offset(-2, 0, -sign);
            if (!chunk.getBlockState(vent).is(HorizonMaterials.STEAM_VENT.get())) return;
            for (var pos : List.of(vent.west(), vent.east())) {
                if (chunk.getBlockState(pos.below()).is(HorizonMaterials.SINTER.get())) sites.add(new Site(pos, sulfur));
            }
            return;
        }
        var fossil = mouth.east(4);
        if (chunk.getBlockState(fossil).is(HorizonMaterials.SINTER.get())
                && chunk.getBlockState(fossil.above()).is(HorizonMaterials.STONEWOOD.get())) {
            sites.add(new Site(fossil.above(2), sulfur));
        }
        var vent = mouth.offset(5, 0, -2 * sign);
        if (!chunk.getBlockState(vent).is(HorizonMaterials.STEAM_VENT.get())) return;
        var step = vent.offset(0, 0, sign);
        if (chunk.getBlockState(step).is(HorizonMaterials.SINTER.get())) sites.add(new Site(step.above(), sulfur));
    }
}

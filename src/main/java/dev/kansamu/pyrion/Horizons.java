package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import static dev.kansamu.pyrion.WoodlandAtlas.fade;

/** Shared relief for the outer regions. Decoration only writes into the active chunk. */
final class Horizons extends Feature<NoneFeatureConfiguration> {
    Horizons() { super(NoneFeatureConfiguration.CODEC); }

    static double iceDistance(double x, double z) {
        // The glacier bends towards the coast, where it meets a narrower tributary.
        double river = x + 690 + .46 * (z - 440) + 93 * Math.sin(z / 166) + 31 * Math.sin(z / 61);
        double arm = z - 1360 + .49 * (x + 1050) + 73 * Math.sin(x / 108);
        return Math.min(Math.abs(river), Math.abs(arm) + Math.max(0, x + 1030));
    }

    static double trenchX(double z) {
        double offshore = -115 + .20 * (z - 860) + 98 * Math.sin(z / 194) + 32 * Math.cos(z / 73);
        return Mth.lerp(fade(z, 986, 1290), Lossa.X + 4 * Math.sin((z - Lossa.Z) / 23), offshore);
    }

    static boolean deepChannel(int x, int z) {
        return Math.abs(x - trenchX(z)) < Mth.lerp(fade(z, 965, 1170), 34, 75)
                && RegionMap.shore(x,z) > 80;
    }

    static double relief(int x, int z, double natural, double rain, double detail) {
        double inland = Math.max(RegionMap.forestWest(z) - x, z - RegionMap.forestSouth(x));
        double shore = RegionMap.shore(x, z);
        double land = natural;
        if (inland > -36 && shore < 42) {
            // Keep the major ridgelines recognisable, but let the seed move the smaller saddles.
            double fold = ForestFloor.noise(0x1154L, x, z, 169);
            double spur = ForestFloor.noise(0x6c38L, x+39*fold, z-18*rain, 83);
            double spine = ForestFloor.noise(0x93aL, x+21*spur, z+28*fold, 124);
            double ridge = Math.max(0, 1 - Math.abs(1.38*spine + .51*rain + .48*spur + .17*detail));
            double rock = 68 + 15 * rain + 22 * ridge * ridge + 8 * detail + 14 * fold;
            double river = iceDistance(x,z);
            double crest = 33 + 64 * ridge * ridge + 33 * fold + 13 * spur + 25 * rain + 14 * detail;
            double ice = 59 + 2 * detail + fade(river, 14 + 6 * rain, 105) * Math.max(18, crest);
            ice = SovaDragon.ridge(x,z,ice,river,rain,detail);
            double mountain = Mth.lerp(fade(z - RegionMap.snowline(x), -64, 64), rock, ice);
            land = Mth.lerp(fade(inland, -36, 60), natural, mountain);
            double thermal = RegionMap.thermal(x,z);
            if (thermal > -50) {
                land = Mth.lerp(fade(thermal, -50, 70), land, ThermalCanyon.relief(x,z,land,rain,detail));
            }
        }
        if (shore > -36) {
            double sea = Lossa.relief(x, z, shore, rain, detail);
            land = Mth.lerp(fade(shore, -36, 42), land, sea);
        }
        return Mth.lerp(fade(RegionMap.outer(x,z), -40, 38), 28, land);
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var world = context.level();
        if (!(world.getLevel().getChunkSource().getGenerator().getBiomeSource() instanceof WoodlandBiomes)) return false;
        var chunk = new ChunkPos(context.origin());
        int cx = chunk.getMiddleBlockX(), cz = chunk.getMiddleBlockZ();
        if (RegionMap.outer(cx,cz) < -12) return false;
        var pos = new BlockPos.MutableBlockPos();
        if (RegionMap.at(cx,cz) == RegionMap.Region.VEYRA) {
            VeyraDrifts.decorate(world,chunk,pos);
            if (RegionMap.interior(cx,cz) > 24) {
                HorizonFringe.decorate(world, chunk, pos);
                return true;
            }
        }
        var islands = SkyIslands.near(chunk.x, chunk.z);
        for (int i = 0; i < 256; i++) {
            int x = chunk.getBlockX(i & 15), z = chunk.getBlockZ(i >> 4);
            var region = RegionMap.at(x,z);
            if (region == RegionMap.Region.VEYRA || region == RegionMap.Region.OUTER) continue;
            int h = world.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
            long hash = RootWalk.siteKey(world.getSeed(), x, z);
            double noise = ForestFloor.noise(world.getSeed() ^ 0x7f4eL, x, z, 8);
            switch (region) {
                case ELAN -> {
                    if (h >= 64 && noise > .06) put(world,pos,x,h,z,Pyrion.WIND_TUFF.get());
                    ElanEcology.ground(world,pos,x,z,h,noise,hash);
                    for (var island : islands) island.place(world,pos,x,z,h,noise,hash);
                }
                case SOVA -> glacier(world,pos,x,z,h,noise,hash);
                case LOSSA -> Lossa.reef(world,pos,x,z,h,noise,hash);
                case CANYON -> ThermalCanyon.column(world,pos,x,z,h,noise,hash);
            }
        }
        RegionTransition.decorate(world, chunk, pos);
        var center = RegionMap.at(cx,cz);
        if (HorizonOutposts.place(world, chunk, center)) return true;
        if (center == RegionMap.Region.SOVA) {
            boolean decorated = SovaIceway.place(world, chunk, pos);
            SovaRemains.place(world, chunk, pos);
            if (decorated) return true;
        }
        if (center == RegionMap.Region.LOSSA) LossaRuins.place(world, chunk, pos);
        switch (center) {
            case CANYON -> ThermalCanyon.decorate(world,chunk,pos);
            case SOVA, ELAN, LOSSA -> HorizonGroves.decorate(world,chunk,pos,center);
        }
        if (center == RegionMap.Region.LOSSA) {
            LossaForest.decorate(world, chunk, pos);
            LossaArena.decorate(world, chunk, pos);
        }
        HorizonFringe.decorate(world, chunk, pos);
        switch (center) {
            case LOSSA -> LossaPearlCove.place(world, chunk, pos);
            case ELAN -> ElanWindpass.place(world, chunk, pos);
            case SOVA -> SovaBlueRift.place(world, chunk, pos);
            case CANYON -> CanyonKilns.place(world, chunk, pos);
        }
        return true;
    }

    private static void glacier(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int z, int h, double noise, long hash) {
        double river = iceDistance(x,z);
        if (h < 63 && (RegionMap.outer(x,z) < 28 || RegionMap.shore(x,z) > -21)) return;
        if (h < 63 || river < 33 + 7 * noise) {
            int surface = Math.max(h,62);
            for (int y = Math.max(h - 2, surface - 7); y <= surface; y++) {
                Block layer = (y + (int)(noise * 6)) % 5 == 0 ? Blocks.BLUE_ICE : Pyrion.BANDED_ICE.get();
                put(world,pos,x,y,z,layer);
            }
            double weight = river < 40 ? SovaGlacier.interior(x, z) : 0;
            if (weight > 0) {
                SovaGlacier.margin(world, pos, x, z, surface, river, noise, hash, weight);
            } else if (river > 13 && noise > .18 && (hash & 7) == 0) {
                put(world,pos,x,surface,z,Pyrion.RESIN_ICE.get());
            }
            return;
        }
        h = SovaDragon.rock(world,pos,x,z,h,river);
        boolean crag = h >= 77 && SovaGlacier.exposed(world, x, z, h, noise);
        put(world,pos,x,h-1,z,Pyrion.FROST_GNEISS.get());
        put(world,pos,x,h,z,crag ? Pyrion.FROST_GNEISS.get() : Blocks.SNOW_BLOCK);
        if (!crag && noise > .05) put(world,pos,x,h+1,z,Blocks.SNOW);
    }

    static void put(WorldGenLevel world, BlockPos.MutableBlockPos pos, int x, int y, int z, Block block) {
        world.setBlock(pos.set(x,y,z),block.defaultBlockState(),Block.UPDATE_CLIENTS);
    }
}

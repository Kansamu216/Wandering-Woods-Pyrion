package dev.kansamu.pyrion;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** A single exposed column per sample. At borders the source material follows the terrain. */
final class HorizonAmbience {
    private HorizonAmbience() {}

    static void sample(ClientLevel level, BlockPos eye, RandomSource random) {
        int dx = random.nextIntBetweenInclusive(-10, 10);
        int dz = random.nextIntBetweenInclusive(-10, 10);
        if (dx * dx + dz * dz < 25) return;
        int x = eye.getX() + dx;
        int z = eye.getZ() + dz;
        var region = RegionMap.at(x, z);
        float daylight = .5f + .5f * Mth.cos(level.getSunAngle(1));
        float chance = switch (region) {
            case ELAN -> .08f + .21f * daylight;
            case SOVA -> .40f - .24f * daylight;
            case CANYON -> .75f - .30f * daylight;
            default -> 0;
        };
        if (random.nextFloat() >= chance || !level.hasChunkAt(eye.offset(dx, 0, dz))) return;
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        if (Math.abs(y - eye.getY()) > 6) return;
        var air = new BlockPos(x, y, z);
        if (!level.isEmptyBlock(air)) return;
        float rain = level.getRainLevel(1);
        if (rain > 0 && level.getBiome(air).value().hasPrecipitation() && random.nextFloat() < rain) return;

        var surface = air.below();
        var state = level.getBlockState(surface);
        boolean source = switch (region) {
            case ELAN -> state.is(Pyrion.WIND_FLAX.get()) || state.is(Pyrion.GOLDEN_SOD.get())
                    || state.is(HorizonMaterials.CLOUD_BLOOM.get());
            case SOVA -> state.is(Pyrion.BANDED_ICE.get()) || state.is(Blocks.BLUE_ICE)
                    || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.SNOW);
            case CANYON -> state.is(Blocks.WATER) && state.getFluidState().isSource() && sinterBed(level, surface);
            default -> false;
        };
        if (!source || !level.getEntitiesOfClass(Monster.class, new AABB(eye).inflate(48),
                mob -> mob instanceof CrownStag || mob instanceof ForgeGolem || mob instanceof LossaGuardian).isEmpty()) return;

        double px = x + random.nextDouble();
        double pz = z + random.nextDouble();
        switch (region) {
            case ELAN -> level.addParticle(Pyrion.DRIFT_SEED.get(), px, y + .35, pz, 0, 0, 0);
            case SOVA -> level.addParticle(ParticleTypes.SNOWFLAKE, px, y + .55, pz, .045, .01, -.014);
            case CANYON -> level.addParticle(ParticleTypes.CLOUD, px, y + .06, pz, .009, .016, 0);
        }
    }

    // Spring pools are one or two blocks deep. Leave the vent's own plume to animateTick.
    private static boolean sinterBed(ClientLevel level, BlockPos surface) {
        var bed = level.getBlockState(surface.below());
        if (bed.is(Blocks.WATER)) bed = level.getBlockState(surface.below(2));
        return bed.is(HorizonMaterials.SINTER.get());
    }
}

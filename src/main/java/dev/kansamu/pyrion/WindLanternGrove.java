package dev.kansamu.pyrion;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** A clearing of mixed workshop trees, placed only after both species have room. */
final class WindLanternGrove extends Feature<NoneFeatureConfiguration> {
    WindLanternGrove() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var world = context.level();
        var chunk = new ChunkPos(context.origin());
        var centre = chunk.getMiddleBlockPosition(0);
        return plant(world, centre, context.random());
    }

    static boolean plant(WorldGenLevel world, BlockPos centre, RandomSource random) {
        var structures = world.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var plans = new ArrayList<GroveFeature.Plan>();
        var bases = new ArrayList<BlockPos>();
        int wind = 2 + random.nextInt(3);
        int lamp = 2 + random.nextInt(3);
        int windCount = 0, lampCount = 0;
        // In a closed forest, use the extra attempts only to find the missing partner.
        for (int attempt = 0; attempt < 80 && (windCount < wind || lampCount < lamp); attempt++) {
            if (attempt >= 48 && windCount > 0 && lampCount > 0) break;
            boolean arch = windCount < wind && (lampCount >= lamp || windCount <= lampCount);
            int radius = arch ? 10 : 15;
            int dx = random.nextInt(2 * radius + 1) - radius;
            int dz = random.nextInt(2 * radius + 1) - radius;
            int distance = dx * dx + dz * dz;
            if (distance > radius * radius || !arch && distance < 49) continue;
            var base = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centre.offset(dx, 0, dz));
            if (!world.getBlockState(base.below()).is(Blocks.GRASS_BLOCK) || !world.getFluidState(base).isEmpty()) continue;
            var biome = world.getBiome(base);
            if (!biome.is(Biomes.PLAINS) && !biome.is(Biomes.FOREST)) continue;
            if (bases.stream().anyMatch(p -> p.distSqr(base) < 49 || Math.abs(p.getY() - base.getY()) > 5)) continue;
            if (world.getChunk(base).getAllReferences().keySet().stream()
                    .anyMatch(s -> structures.wrapAsHolder(s).is(StructureTags.VILLAGE))) continue;
            var tree = arch ? WorkshopTrees.REDHEART : WorkshopTrees.JADEVEIN;
            var plan = new GroveFeature.Plan(tree, base, Direction.Plane.HORIZONTAL.getRandomDirection(random));
            if (arch) plan.arch(random);
            else plan.lanterns(4 + random.nextInt(2));
            if (plans.stream().anyMatch(plan::intersects) || !plan.fits(world, false)) continue;
            plans.add(plan);
            bases.add(base);
            if (arch) windCount++;
            else lampCount++;
        }
        if (windCount == 0 || lampCount == 0) return false;
        plans.forEach(plan -> plan.apply(world));
        return true;
    }
}

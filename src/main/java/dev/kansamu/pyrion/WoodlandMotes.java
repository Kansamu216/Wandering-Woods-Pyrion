package dev.kansamu.pyrion;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Sample small patches of damp ground and shaded branches in the loaded forest. */
@EventBusSubscriber(modid = Pyrion.ID, value = Dist.CLIENT)
public final class WoodlandMotes {
    private static final RandomSource RANDOM = RandomSource.create();

    private WoodlandMotes() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        var level = client.level;
        if (level == null || level.dimension() != GroveTravel.WOODS || client.isPaused()) return;
        var quality = client.options.particles().get();
        int interval = quality == ParticleStatus.ALL ? 3 : 6;
        if (quality == ParticleStatus.MINIMAL || level.getGameTime() % interval != 0) return;
        var camera = client.gameRenderer.getMainCamera();
        if (!camera.isInitialized() || camera.getFluidInCamera() != FogType.NONE) return;
        var eye = camera.getBlockPosition();
        if (eye.getY() < 44 ? LuminousFungi.inGrotto(eye.getX(), eye.getZ())
                : LuminousFungi.nearSurface(eye.getX(), eye.getZ())) {
            shedSpores(level, eye);
        }
        if (eye.getY() < 56 || eye.getY() > 148 || RegionMap.at(eye.getX(), eye.getZ()) != RegionMap.Region.VEYRA
                || CrownStone.within(eye.getX(), eye.getZ(), 31)) return;

        // One successful patch per interval, with independent flashes around the same perch.
        for (int i = 0; i < 3; i++) {
            int dx = RANDOM.nextIntBetweenInclusive(-14, 14);
            int dz = RANDOM.nextIntBetweenInclusive(-14, 14);
            if (dx * dx + dz * dz < 25) continue;
            BlockPos point = eye.offset(dx, RANDOM.nextIntBetweenInclusive(-1, 5), dz);
            if (RegionMap.interior(point.getX(), point.getZ()) <= 2 || !level.hasChunkAt(point)
                    || CrownStone.within(point.getX(), point.getZ(), 29)) continue;
            if (cluster(level, point)) return;
        }
    }

    // Sample only the underside of a nearby cap. No ticking block entities or server packets.
    private static void shedSpores(ClientLevel level, BlockPos eye) {
        var cursor = new BlockPos.MutableBlockPos();
        for (int attempt = 0; attempt < 3; attempt++) {
            int x = eye.getX() + RANDOM.nextIntBetweenInclusive(-10, 10);
            int z = eye.getZ() + RANDOM.nextIntBetweenInclusive(-10, 10);
            int y = eye.getY() + RANDOM.nextIntBetweenInclusive(-2, 4);
            if (!level.hasChunkAt(cursor.set(x, y, z))) continue;
            for (int rise = 0; rise < 14; rise++) {
                var cap = level.getBlockState(cursor.set(x, y + rise, z));
                if (cap.isAir()) continue;
                if (rise >= 2 && (cap.is(Blocks.SHROOMLIGHT) || cap.is(Blocks.WARPED_WART_BLOCK)
                        || cap.is(Blocks.BROWN_MUSHROOM_BLOCK) || cap.is(Blocks.MUSHROOM_STEM))) {
                    level.addParticle(Pyrion.CAP_SPORE.get(), x + RANDOM.nextDouble(), y + rise - .18,
                            z + RANDOM.nextDouble(), 0, 0, 0);
                    return;
                }
                break;
            }
        }
    }

    private static boolean nearPerch(ClientLevel level, BlockPos point) {
        for (int gap = 1; gap <= 4; gap++) {
            var below = level.getBlockState(point.below(gap));
            if (below.isAir()) continue;
            if (below.is(Blocks.WATER) || below.is(Blocks.MOSS_BLOCK) || below.is(Blocks.MOSS_CARPET)
                    || below.is(Pyrion.LANTERN_BED.get())
                    || below.is(BlockTags.LEAVES) || below.getBlock() instanceof FanFern) return true;
            break;
        }
        for (int gap = 1; gap <= 5; gap++) {
            var above = level.getBlockState(point.above(gap));
            if (above.isAir()) continue;
            return CanopyGlider.branch(above) || above.is(WorkshopTrees.LEAFDROP.get())
                    || above.is(WorkshopTrees.CLOUDCROWN_WOOD.get());
        }
        return false;
    }

    private static boolean cluster(ClientLevel level, BlockPos point) {
        if (!level.isEmptyBlock(point)) return false;
        int sky = level.getBrightness(LightLayer.SKY, point);
        if (sky == 0 && level.getBrightness(LightLayer.BLOCK, point) < 5) return false;
        if (!nearPerch(level, point)) return false;

        // Open water stays quiet in the sun. In the shade the first lights appear earlier.
        float evening = level.getSkyDarken() / 11f;
        float shade = 1 - sky / 15f;
        boolean grove = level.getBiome(point).is(Pyrion.id("firefly_wood"));
        float chance = .08f + .34f * shade + .66f * evening + (grove ? .2f : 0);
        if (RANDOM.nextFloat() > chance) return false;
        int count = 1 + RANDOM.nextInt(grove || evening > .55f ? 3 : 2);
        for (int i = 0; i < count; i++) {
            double x = point.getX() + .5 + RANDOM.triangle(0, 1.55);
            double y = point.getY() + .5 + RANDOM.triangle(0, .85);
            double z = point.getZ() + .5 + RANDOM.triangle(0, 1.55);
            var spawn = BlockPos.containing(x, y, z);
            if (level.hasChunkAt(spawn) && level.isEmptyBlock(spawn)) {
                level.addParticle(Pyrion.GROVE_FIREFLY.get(), x, y, z, 0, 0, 0);
            }
        }
        return true;
    }
}

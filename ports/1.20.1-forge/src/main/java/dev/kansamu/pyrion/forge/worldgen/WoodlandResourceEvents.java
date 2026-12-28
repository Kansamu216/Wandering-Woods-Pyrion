package dev.kansamu.pyrion.forge.worldgen;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeRegistries.*;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/** Only biome decoration invokes these features. Never run a retroactive chunk-load pass. */
@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WoodlandResourceEvents {
    private WoodlandResourceEvents() {}

    static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, name);
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.FEATURE, helper -> {
            helper.register(id("wild_bannerfig"), new Resources(true));
            helper.register(id("regional_timber"), new Resources(false));
            helper.register(id("wild_ring_bloom"), new WildRingBloom());
        });
    }

    private static boolean freshColumn(WorldGenRegion world, BlockPos p) {
        if (!world.getLevel().dimension().location().equals(id("wandering_woods"))) return false;
        var center = world.getCenter();
        if ((p.getX() >> 4) != center.x || (p.getZ() >> 4) != center.z || !world.ensureCanWrite(p)) return false;
        var chunk = world.getChunk(center.x, center.z);
        return chunk instanceof ProtoChunk && !(chunk instanceof ImposterProtoChunk)
                && !chunk.getStatus().isOrAfter(ChunkStatus.FEATURES);
    }

    // CavernRelief decorates mineral floors and ceilings. Use existing dry caves in the Forge terrain.
    private static final class WildRingBloom extends Feature<NoneFeatureConfiguration> {
        WildRingBloom() {
            super(NoneFeatureConfiguration.CODEC);
        }

        @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
            var origin = context.origin();
            if (!(context.level() instanceof WorldGenRegion world) || !freshColumn(world, origin)) return false;
            var placed = world.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).get(id("wild_ring_bloom"));
            if (placed == null) return false;
            var cursor = origin.mutable();
            int air = 0;
            boolean stoneRoof = false;
            for (int y = origin.getY(); y >= world.getMinBuildHeight(); y--) {
                cursor.setY(y);
                var state = world.getBlockState(cursor);
                if (state.isAir()) {
                    air++;
                    continue;
                }
                boolean stone = state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(CHIME_STONE.get())
                        || state.is(RING_IRON_ORE.get());
                if (stone && stoneRoof && air >= 4) {
                    Direction facing = context.random().nextBoolean() ? Direction.UP : Direction.DOWN;
                    var pos = cursor.above(facing == Direction.UP ? 1 : air);
                    var bloom = RING_BLOOM.get().defaultBlockState().setValue(BlockStateProperties.FACING, facing);
                    if (world.ensureCanWrite(pos) && world.isEmptyBlock(pos) && bloom.canSurvive(world, pos)
                            && world.getBiome(pos).value().getGenerationSettings().hasFeature(placed)) {
                        return world.setBlock(pos, bloom, Block.UPDATE_CLIENTS);
                    }
                }
                air = 0;
                stoneRoof = stone;
            }
            return false;
        }
    }

    private static final class Resources extends Feature<NoneFeatureConfiguration> {
        private final boolean fig;

        Resources(boolean fig) {
            super(NoneFeatureConfiguration.CODEC);
            this.fig = fig;
        }

        @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
            var p = context.origin();
            if (!(context.level() instanceof WorldGenRegion world) || !interior(p) || !freshColumn(world, p)) return false;
            var random = context.random();
            if (fig) {
                if (!grow(context, "bannerfig_tree")) return false;
                decorateFig(world, p, random);
                return true;
            }
            var biome = world.getBiome(p).unwrapKey().orElseThrow().location();
            if (!biome.getNamespace().equals(PyrionIds.MOD_ID)) return false;
            var ground = p.below();
            if (!substrate(world.getBlockState(ground)) || !world.ensureCanWrite(ground)) return false;
            boolean wet = world.getBlockState(p).is(Blocks.WATER);
            if (!wet && !world.isEmptyBlock(p)) return false;
            return switch (biome.getPath()) {
                case "geothermal_canyon" -> !wet && canyon(context, ground);
                case "sova", "sova_glacier" -> !wet && glacier(context, ground, biome.getPath().equals("sova_glacier"));
                case "elan", "elan_heights" -> !wet && upland(context, ground);
                case "lossa", "lossa_rift" -> coast(context, ground, wet);
                default -> false;
            };
        }
    }

    // The widest regional canopy and its prop roots fit within three blocks.
    private static boolean interior(BlockPos p) {
        int x = p.getX() & 15, z = p.getZ() & 15;
        return x >= 3 && x <= 12 && z >= 3 && z <= 12;
    }

    private static boolean grow(FeaturePlaceContext<?> c, String tree) {
        var feature = c.level().registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(id(tree));
        return feature != null && feature.place(c.level(), c.chunkGenerator(), c.random(), c.origin());
    }

    private static void decorateFig(WorldGenLevel world, BlockPos foot, RandomSource random) {
        var side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        if (random.nextInt(3) == 0 && world.isEmptyBlock(foot.above().relative(side, 2))
                && attach(world, foot.above(), side, SAP_KNOT.get())) {
            attach(world, foot.above(2), side.getOpposite(), APRICOT_BRACKET.get());
        }
        long pattern = Mth.getSeed(foot) ^ world.getSeed() ^ 0x51A48C13L;
        if (Math.floorMod(pattern, 5) != 0) return;
        var trunk = foot.above(2 + (int) ((pattern >>> 4) & 1));
        var face = Direction.from2DDataValue((int) (pattern >>> 7) & 3);
        for (int i = 0; i < 4; i++, face = face.getClockWise()) {
            if (!attach(world, trunk, face, FIG_CICADA.get())) continue;
            if ((pattern & 2L) == 0 && !attach(world, foot.above(), face.getOpposite(), CICADA_SHELL.get())) {
                attach(world, foot.above(2), face.getOpposite(), CICADA_SHELL.get());
            }
            break;
        }
    }

    static boolean attach(WorldGenLevel world, BlockPos trunk, Direction face, Block block) {
        var p = trunk.relative(face);
        var state = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, face);
        return world.getBlockState(trunk).is(BANNERFIG_LOG.get()) && world.ensureCanWrite(p)
                && world.isEmptyBlock(p) && state.canSurvive(world, p)
                && world.setBlock(p, state, Block.UPDATE_CLIENTS);
    }

    private static boolean substrate(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE);
    }

    private static boolean put(WorldGenLevel world, BlockPos p, Block block) {
        return world.ensureCanWrite(p) && world.setBlock(p, block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static BlockState grain(Block block, Direction.Axis axis) {
        // Stonewood's natural default keeps placed=false only when written to a protochunk.
        return block.defaultBlockState().setValue(BlockStateProperties.AXIS, axis);
    }

    private static boolean canyon(FeaturePlaceContext<?> c, BlockPos ground) {
        var world = c.level();
        var random = c.random();
        var along = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        int roll = random.nextInt(4);
        if (roll == 0) {
            // ThermalCanyon exposes the longitudinal grain through a broken shale shell.
            var fossil = grain(STONEWOOD.get(), along.getAxis());
            for (int i = -2; i <= 2; i++) {
                var p = ground.relative(along, i);
                if (!substrate(world.getBlockState(p)) || !world.ensureCanWrite(p)) continue;
                world.setBlock(p, fossil, Block.UPDATE_CLIENTS);
                if (world.ensureCanWrite(p.above()) && world.isEmptyBlock(p.above())) {
                    world.setBlock(p.above(), Math.abs(i) == 2 ? RED_SHALE.get().defaultBlockState() : fossil,
                            Block.UPDATE_CLIENTS);
                }
            }
            return true;
        }
        if (roll == 1) {
            var side = ground.relative(along);
            if (substrate(world.getBlockState(side))) put(world, side, SULFUR_CRUST.get());
            var seam = ground.relative(along.getOpposite());
            if (substrate(world.getBlockState(seam)) && substrate(world.getBlockState(seam.below()))) {
                put(world, seam, SINTER.get());
                put(world, seam.below(), GLOW_AMBER.get());
            }
            return put(world, ground, random.nextBoolean() ? SINTER.get() : STEAM_VENT.get());
        }
        if (!put(world, ground, RED_SHALE.get())) return false;
        if (roll == 2) grow(c, "sapling/emberthorn");
        return true;
    }

    private static boolean glacier(FeaturePlaceContext<?> c, BlockPos ground, boolean ice) {
        var world = c.level();
        var random = c.random();
        if (!ice) {
            if (!put(world, ground, FROST_GNEISS.get())) return false;
            grow(c, "sapling/snowcedar");
            return true;
        }
        if (!put(world, ground, random.nextInt(8) == 0 ? RESIN_ICE.get() : BANDED_ICE.get())) return false;
        if (random.nextInt(13) == 0) {
            var dir = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            limb(world, ground.above(), dir, FROZEN_WOOD.get(), Blocks.AIR, 4);
        }
        return true;
    }

    private static boolean upland(FeaturePlaceContext<?> c, BlockPos ground) {
        var world = c.level();
        if (!put(world, ground, GOLDEN_SOD.get())) return false;
        if (substrate(world.getBlockState(ground.below()))) put(world, ground.below(), WIND_TUFF.get());
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var lip = ground.below().relative(side);
            if (world.isEmptyBlock(lip) && world.getBlockState(ground.below()).is(WIND_TUFF.get())) {
                limb(world, lip, Direction.DOWN, SKY_ROOT.get(), Blocks.AIR, 11 + c.random().nextInt(7));
                break;
            }
        }
        // Keep the windplum half of the roll and use a quarter of the sod for SkyIslands flax.
        int cover = c.random().nextInt(4);
        if (cover >= 2) grow(c, "sapling/windplum");
        else if (cover == 0 && world.isEmptyBlock(c.origin()) && world.getBlockState(ground).is(GOLDEN_SOD.get())) {
            put(world, c.origin(), WIND_FLAX.get());
        }
        return true;
    }

    private static boolean coast(FeaturePlaceContext<?> c, BlockPos ground, boolean wet) {
        var world = c.level();
        var random = c.random();
        if (!wet) {
            if (!put(world, ground, SHELLSTONE.get())) return false;
            grow(c, "sapling/brinewood");
            return true;
        }
        if (!put(world, ground, random.nextInt(5) == 0 ? PEARL_REEF.get() : TIDE_STONE.get())) return false;
        if (random.nextInt(5) == 0 && world.getBlockState(ground.above(4)).is(Blocks.WATER)) {
            limb(world, ground.above(), Direction.UP, REEF_WOOD.get(), Blocks.WATER, 3);
            var dir = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            limb(world, ground.above(3).relative(dir), dir, REEF_WOOD.get(), Blocks.WATER, 3);
        }
        return true;
    }

    private static void limb(WorldGenLevel world, BlockPos p, Direction dir, Block wood, Block medium, int length) {
        var state = grain(wood, dir.getAxis());
        for (int i = 0; i < length; i++, p = p.relative(dir)) {
            if (!world.ensureCanWrite(p) || !world.getBlockState(p).is(medium)
                    || !world.setBlock(p, state, Block.UPDATE_CLIENTS)) break;
        }
    }
}

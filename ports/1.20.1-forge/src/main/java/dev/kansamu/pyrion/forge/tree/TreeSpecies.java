package dev.kansamu.pyrion.forge.tree;

import static dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries.*;

import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.AbstractTreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.RegistryObject;

enum TreeSpecies {
    BANNERFIG(BANNERFIG_LOG, BANNERFIG_LEAVES, BANNERFIG_SAPLING),
    BRINEWOOD(BRINEWOOD_LOG, BRINEWOOD_LEAVES, BRINEWOOD_SAPLING,
            MapColor.TERRACOTTA_CYAN, MapColor.COLOR_GREEN, 2.3F),
    CLOUDCROWN(CLOUDCROWN_LOG, CLOUDCROWN_LEAVES, CLOUDCROWN_SAPLING),
    COPPERPINE(COPPERPINE_LOG, COPPERPINE_LEAVES, COPPERPINE_SAPLING),
    EMBERTHORN(EMBERTHORN_LOG, EMBERTHORN_LEAVES, EMBERTHORN_SAPLING,
            MapColor.TERRACOTTA_ORANGE, MapColor.TERRACOTTA_RED, 2.7F),
    HONEYPLUM(HONEYPLUM_LOG, HONEYPLUM_LEAVES, HONEYPLUM_SAPLING),
    INKPLUME(INKPLUME_LOG, INKPLUME_LEAVES, INKPLUME_SAPLING),
    JADEVEIN(JADEVEIN_LOG, JADEVEIN_LEAVES, JADEVEIN_SAPLING),
    REDHEART(REDHEART_LOG, REDHEART_LEAVES, REDHEART_SAPLING),
    SILVERWILLOW(SILVERWILLOW_LOG, SILVERWILLOW_LEAVES, SILVERWILLOW_SAPLING),
    SNOWCEDAR(SNOWCEDAR_LOG, SNOWCEDAR_LEAVES, SNOWCEDAR_SAPLING,
            MapColor.TERRACOTTA_WHITE, MapColor.TERRACOTTA_CYAN, 1.9F),
    TIDEWILLOW(TIDEWILLOW_LOG, TIDEWILLOW_LEAVES, TIDEWILLOW_SAPLING,
            MapColor.COLOR_BLUE, MapColor.COLOR_CYAN, 2.0F),
    WINDPLUM(WINDPLUM_LOG, WINDPLUM_LEAVES, WINDPLUM_SAPLING,
            MapColor.TERRACOTTA_PINK, MapColor.TERRACOTTA_PURPLE, 1.6F);

    final RegistryObject<Block> log;
    final RegistryObject<Block> leaves;
    final RegistryObject<Block> sapling;
    private final MapColor timber;
    private final MapColor foliage;
    private final float hardness;

    TreeSpecies(RegistryObject<Block> log, RegistryObject<Block> leaves, RegistryObject<Block> sapling) {
        this(log, leaves, sapling, null, null, 2.0F);
    }

    TreeSpecies(RegistryObject<Block> log, RegistryObject<Block> leaves, RegistryObject<Block> sapling,
                MapColor timber, MapColor foliage, float hardness) {
        this.log = log;
        this.leaves = leaves;
        this.sapling = sapling;
        this.timber = timber;
        this.foliage = foliage;
        this.hardness = hardness;
    }

    ResourceLocation growthId() {
        return ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "sapling/" + name().toLowerCase(java.util.Locale.ROOT));
    }

    Feature<?> feature() {
        return switch (this) {
            case REDHEART, JADEVEIN -> new GroveFeature(this == REDHEART);
            case BRINEWOOD, EMBERTHORN, SNOWCEDAR, WINDPLUM -> new HorizonTrees(this);
            case TIDEWILLOW -> throw new IllegalStateException("Tidewillow grows directly underwater");
            default -> new HighwoodFeature(this);
        };
    }

    Block block(String part) {
        return switch (part) {
            case "log" -> new RotatedPillarBlock(timber == null ? Properties.copy(Blocks.OAK_LOG)
                    : Properties.copy(Blocks.OAK_LOG).mapColor(timber).strength(hardness));
            case "planks" -> new Block(timber == null ? Properties.copy(Blocks.OAK_PLANKS)
                    : Properties.copy(Blocks.OAK_PLANKS).mapColor(this == TIDEWILLOW ? MapColor.TERRACOTTA_CYAN : timber)
                            .strength(hardness, 3.0F));
            case "leaves" -> this == HONEYPLUM || this == SILVERWILLOW ? new CrownLeaves()
                    : new LeavesBlock(foliage == null ? Properties.copy(Blocks.OAK_LEAVES)
                            : Properties.copy(Blocks.OAK_LEAVES).mapColor(foliage));
            case "sapling" -> this == TIDEWILLOW
                    ? new TideTassel(Properties.copy(Blocks.OAK_SAPLING)
                            .lightLevel(state -> state.getValue(TideTassel.HANGING) ? 12 : 5))
                    : landSapling();
            default -> throw new IllegalArgumentException(part);
        };
    }

    private SaplingBlock landSapling() {
        var grower = new AbstractTreeGrower() {
            @Override protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean flowers) {
                return ResourceKey.create(Registries.CONFIGURED_FEATURE, growthId());
            }
        };
        return new SaplingBlock(grower, Properties.copy(Blocks.OAK_SAPLING)) {
            @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
                return super.canSurvive(state, level, pos) || nativeSoil(level.getBlockState(pos.below()));
            }
        };
    }

    boolean nativeSoil(BlockState soil) {
        return switch (this) {
            case WINDPLUM -> soil.is(PyrionForgeRegistries.GOLDEN_SOD.get());
            case SNOWCEDAR -> soil.is(Blocks.SNOW_BLOCK) || soil.is(PyrionForgeRegistries.FROST_GNEISS.get());
            case BRINEWOOD -> soil.is(BlockTags.SAND) || soil.is(Blocks.MUD) || soil.is(PyrionForgeRegistries.SHELLSTONE.get());
            case EMBERTHORN -> soil.is(BlockTags.SAND) || soil.is(Blocks.GRAVEL) || soil.is(Blocks.BASALT)
                    || soil.is(BlockTags.TERRACOTTA) || soil.is(PyrionForgeRegistries.RED_SHALE.get());
            default -> false;
        };
    }
}

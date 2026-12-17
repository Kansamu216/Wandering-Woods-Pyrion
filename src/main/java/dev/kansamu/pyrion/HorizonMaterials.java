package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

final class HorizonMaterials {
    private HorizonMaterials() {}

    static final DeferredBlock<Block> RED_SHALE = Pyrion.BLOCKS.registerSimpleBlock("red_shale",
            Properties.ofFullCopy(Blocks.TUFF).mapColor(MapColor.TERRACOTTA_RED));
    static final DeferredBlock<Block> SINTER = Pyrion.BLOCKS.registerSimpleBlock("sinter",
            Properties.ofFullCopy(Blocks.CALCITE));
    static final DeferredBlock<Block> SULFUR_CRUST = Pyrion.BLOCKS.registerSimpleBlock("sulfur_crust",
            Properties.ofFullCopy(Blocks.CALCITE).mapColor(MapColor.COLOR_YELLOW));
    static final DeferredItem<Item> SULFUR = Pyrion.ITEMS.registerSimpleItem("sulfur_crystal");
    static final DeferredBlock<Block> STEAM_VENT = Pyrion.BLOCKS.register("steam_vent",
            () -> new Block(Properties.ofFullCopy(Blocks.TUFF)) {
                @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
                    // Each vent releases a short plume on its own cycle, only while the mouth is open.
                    long pulse = Math.floorMod(level.getGameTime() + pos.asLong(), 98);
                    if (pulse > 27 || !level.isEmptyBlock(pos.above())) return;
                    for (int i = 0; i < 3; i++) {
                        double x = pos.getX() + .35 + .3 * random.nextDouble();
                        double z = pos.getZ() + .35 + .3 * random.nextDouble();
                        level.addParticle(ParticleTypes.CLOUD, x, pos.getY() + 1.04, z, 0, .11 + i * .06, 0);
                    }
                }
            });

    static final DeferredBlock<RotatedPillarBlock> STONEWOOD = timber("stonewood", Blocks.RED_SANDSTONE);
    static final DeferredBlock<RotatedPillarBlock> SKY_ROOT = timber("sky_root", Blocks.OAK_LOG);
    static final DeferredBlock<RotatedPillarBlock> FROZEN_WOOD = timber("frozen_wood", Blocks.PACKED_ICE);
    static final DeferredBlock<RotatedPillarBlock> REEF_WOOD = timber("reef_wood", Blocks.PRISMARINE);
    static final DeferredBlock<BushBlock> SUN_SPIKE = herb("sun_spike");
    static final DeferredBlock<BushBlock> RIME_BELL = herb("rime_bell");
    static final DeferredBlock<BushBlock> DUNE_REED = herb("dune_reed");
    static final DeferredBlock<BushBlock> CLOUD_BLOOM = herb("cloud_bloom");
    private static final List<DeferredBlock<? extends Block>> BLOCKS = List.of(
            SKY_ROOT, CLOUD_BLOOM, FROZEN_WOOD, RIME_BELL, REEF_WOOD, DUNE_REED,
            RED_SHALE, SINTER, STONEWOOD, SUN_SPIKE, STEAM_VENT, SULFUR_CRUST);
    private static final List<DeferredBlock<Block>> INLAYS = List.of(
            inlay("windplum"), inlay("snowcedar"), inlay("brinewood"), inlay("emberthorn"));

    private static DeferredBlock<RotatedPillarBlock> timber(String name, Block material) {
        return Pyrion.BLOCKS.register(name, () -> new RotatedPillarBlock(Properties.ofFullCopy(material)));
    }

    private static DeferredBlock<Block> inlay(String timber) {
        return Pyrion.BLOCKS.registerSimpleBlock(timber + "_inlay",
                Properties.ofFullCopy(Blocks.OAK_PLANKS).lightLevel(state -> 10));
    }

    private static DeferredBlock<BushBlock> herb(String name) {
        return Pyrion.BLOCKS.register(name, () -> new Herb(Properties.ofFullCopy(Blocks.FERN)));
    }

    private static final class Herb extends BushBlock {
        private static final MapCodec<Herb> CODEC = simpleCodec(Herb::new);

        Herb(Properties properties) { super(properties); }

        @Override public MapCodec<Herb> codec() { return CODEC; }

        @Override protected boolean mayPlaceOn(BlockState floor, BlockGetter world, BlockPos pos) {
            if (super.mayPlaceOn(floor, world, pos)) return true;
            if (this == RIME_BELL.get()) {
                return floor.is(Blocks.SNOW_BLOCK) || floor.is(Pyrion.FROST_GNEISS.get()) || floor.is(Pyrion.BANDED_ICE.get());
            }
            if (this == DUNE_REED.get()) {
                return floor.is(BlockTags.SAND) || floor.is(Blocks.MUD) || floor.is(Pyrion.SHELLSTONE.get()) || floor.is(Pyrion.TIDE_STONE.get());
            }
            if (this == CLOUD_BLOOM.get()) return floor.is(Pyrion.GOLDEN_SOD.get()) || floor.is(Pyrion.WIND_TUFF.get());
            return floor.is(RED_SHALE.get()) || floor.is(SINTER.get()) || floor.is(BlockTags.SAND)
                    || floor.is(BlockTags.TERRACOTTA) || floor.is(Blocks.BASALT) || floor.is(Blocks.GRAVEL);
        }
    }

    static void register() {
        BLOCKS.forEach(Pyrion.ITEMS::registerSimpleBlockItem);
        INLAYS.forEach(Pyrion.ITEMS::registerSimpleBlockItem);
    }

    static void display(CreativeModeTab.Output output) {
        BLOCKS.forEach(block -> output.accept(block.get()));
        output.accept(SULFUR.get());
        INLAYS.forEach(block -> output.accept(block.get()));
    }
}

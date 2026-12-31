package dev.kansamu.pyrion;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseCoralPlantBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

final class HorizonMaterials {
    private HorizonMaterials() {}

    static final DeferredBlock<Block> RED_SHALE = Pyrion.BLOCKS.registerSimpleBlock("red_shale",
            Properties.ofFullCopy(Blocks.TUFF).mapColor(MapColor.TERRACOTTA_RED));
    static final DeferredBlock<Block> SINTER = Pyrion.BLOCKS.registerSimpleBlock("sinter",
            Properties.ofFullCopy(Blocks.CALCITE));
    static final DeferredBlock<Block> SULFUR_CRUST = Pyrion.BLOCKS.register("sulfur_crust",
            () -> new Block(Properties.ofFullCopy(Blocks.CALCITE).mapColor(MapColor.COLOR_YELLOW)) {
                @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                                              boolean willHarvest, FluidState fluid) {
                    boolean removed = super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
                    // A wrong tool removes the crust without a drops event. Passage sites need proof of removal.
                    if (removed && !willHarvest && level instanceof ServerLevel server && player instanceof ServerPlayer
                            && !player.isCreative() && !player.isSpectator() && RenewableSites.passage(pos)) {
                        ResourceRenewal.recordHarvest(server, pos, state);
                    }
                    return removed;
                }
            });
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

    static final DeferredBlock<RotatedPillarBlock> STONEWOOD = Pyrion.BLOCKS.register("stonewood",
            () -> new Stonewood(Properties.ofFullCopy(Blocks.RED_SANDSTONE)));
    static final DeferredBlock<RotatedPillarBlock> SKY_ROOT = timber("sky_root", Blocks.OAK_LOG);
    static final DeferredBlock<RotatedPillarBlock> FROZEN_WOOD = timber("frozen_wood", Blocks.PACKED_ICE);
    static final DeferredBlock<RotatedPillarBlock> REEF_WOOD = timber("reef_wood", Blocks.PRISMARINE);
    static final DeferredBlock<Block> SHELL_BRICKS = Pyrion.BLOCKS.registerSimpleBlock("shell_bricks",
            Properties.ofFullCopy(Blocks.CALCITE).strength(1.6f, 5));
    static final DeferredBlock<Block> LOSSA_TILE = Pyrion.BLOCKS.registerSimpleBlock("lossa_tile",
            Properties.ofFullCopy(Blocks.PRISMARINE).mapColor(MapColor.COLOR_BLUE));
    static final DeferredBlock<Block> PEARL_LAMP = Pyrion.BLOCKS.registerSimpleBlock("pearl_lamp",
            Properties.ofFullCopy(Blocks.PRISMARINE).mapColor(MapColor.SAND).lightLevel(state -> 15));
    static final DeferredBlock<BaseCoralPlantBlock> MOON_FAN = Pyrion.BLOCKS.register("moon_fan",
            () -> new BaseCoralPlantBlock(Properties.ofFullCopy(Blocks.BUBBLE_CORAL)
                    .lightLevel(state -> state.getValue(BaseCoralPlantBlock.WATERLOGGED) ? 10 : 0)));
    static final DeferredBlock<SunSponge> SUN_SPONGE = Pyrion.BLOCKS.register("sun_sponge",
            () -> new SunSponge(Properties.ofFullCopy(Blocks.SPONGE).noOcclusion().lightLevel(state -> 12)));
    static final DeferredBlock<BushBlock> SUN_SPIKE = herb("sun_spike");
    static final DeferredBlock<BushBlock> RIME_BELL = herb("rime_bell");
    static final DeferredBlock<BushBlock> DUNE_REED = herb("dune_reed");
    static final DeferredBlock<BushBlock> CLOUD_BLOOM = herb("cloud_bloom");
    static final DeferredBlock<BushBlock> DEW_FERN = Pyrion.BLOCKS.register("dew_fern",
            () -> new Herb(Properties.ofFullCopy(Blocks.FERN).lightLevel(s -> 5)));
    static final DeferredBlock<BushBlock> WIND_TASSEL = herb("wind_tassel");
    static final DeferredBlock<BushBlock> FROSTBERRY = herb("frostberry");
    static final DeferredBlock<BushBlock> ASH_ROSETTE = herb("ash_rosette");
    static final DeferredBlock<BaseCoralPlantBlock> TIDE_VEIL = Pyrion.BLOCKS.register("tide_veil",
            () -> new TideVeil(Properties.ofFullCopy(Blocks.BUBBLE_CORAL)
                    .lightLevel(s -> s.getValue(BaseCoralPlantBlock.WATERLOGGED) ? 6 : 0)));
    private static final List<DeferredBlock<? extends Block>> BLOCKS = List.of(
            DEW_FERN, WIND_TASSEL, FROSTBERRY, ASH_ROSETTE, TIDE_VEIL,
            SKY_ROOT, CLOUD_BLOOM, FROZEN_WOOD, RIME_BELL, REEF_WOOD, DUNE_REED, SHELL_BRICKS, LOSSA_TILE, SUN_SPONGE,
            MOON_FAN, PEARL_LAMP, RED_SHALE, SINTER, STONEWOOD, SUN_SPIKE, STEAM_VENT, SULFUR_CRUST);
    private static final List<DeferredBlock<Block>> INLAYS = List.of(
            inlay("windplum"), inlay("snowcedar"), inlay("brinewood"), inlay("emberthorn"));

    private static DeferredBlock<RotatedPillarBlock> timber(String name, Block material) {
        return Pyrion.BLOCKS.register(name, () -> new RotatedPillarBlock(Properties.ofFullCopy(material)));
    }

    private static final class Stonewood extends RotatedPillarBlock {
        private static final MapCodec<Stonewood> CODEC = simpleCodec(Stonewood::new);
        private static final BooleanProperty PLACED = BooleanProperty.create("placed");

        Stonewood(Properties properties) {
            super(properties);
            // Canyon generation and older chunk palettes use the default. Every item placement spends the roll.
            registerDefaultState(defaultBlockState().setValue(PLACED, false));
        }

        @Override public MapCodec<Stonewood> codec() { return CODEC; }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(PLACED);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return super.getStateForPlacement(context).setValue(PLACED, true);
        }

        @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
            // Some placers write the default state directly. Canyon generation writes protochunks, which skip onPlace.
            if (!moving && !previous.is(this) && !state.getValue(PLACED)) {
                level.setBlockAndUpdate(pos, state.setValue(PLACED, true));
            }
        }
    }

    private static DeferredBlock<Block> inlay(String timber) {
        return Pyrion.BLOCKS.registerSimpleBlock(timber + "_inlay",
                Properties.ofFullCopy(Blocks.OAK_PLANKS).lightLevel(state -> 10));
    }

    private static DeferredBlock<BushBlock> herb(String name) {
        return Pyrion.BLOCKS.register(name, () -> new Herb(Properties.ofFullCopy(Blocks.FERN)));
    }

    private static final class TideVeil extends BaseCoralPlantBlock implements KitchenGarden {
        TideVeil(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(CULTIVATED, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(CULTIVATED);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return KitchenGarden.transplant(context, super.getStateForPlacement(context));
        }

        @Override protected boolean isRandomlyTicking(BlockState state) {
            return state.getValue(CULTIVATED) && state.getValue(WATERLOGGED);
        }

        @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            KitchenGarden.grow(state, level, pos, random);
        }
    }

    private static final class Herb extends KitchenGarden.Bush {
        private static final MapCodec<Herb> CODEC = simpleCodec(Herb::new);

        Herb(Properties properties) { super(properties); }

        @Override public MapCodec<Herb> codec() { return CODEC; }

        @Override protected boolean mayPlaceOn(BlockState floor, BlockGetter world, BlockPos pos) {
            if (super.mayPlaceOn(floor, world, pos)) return true;
            if (this == DEW_FERN.get()) return floor.is(Pyrion.LEAF_MOULD.get());
            if (this == WIND_TASSEL.get()) return floor.is(Pyrion.WIND_TUFF.get())
                    || floor.is(Pyrion.LICHEN_TUFF.get()) || floor.is(Pyrion.GOLDEN_SOD.get());
            if (this == FROSTBERRY.get()) return floor.is(Blocks.SNOW_BLOCK)
                    || floor.is(Pyrion.FROST_SCREE.get()) || floor.is(Pyrion.FROST_GNEISS.get());
            if (this == ASH_ROSETTE.get()) return floor.is(RED_SHALE.get()) || floor.is(SINTER.get())
                    || floor.is(Pyrion.CINDER_BRECCIA.get()) || floor.is(BlockTags.TERRACOTTA);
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

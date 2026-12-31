package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseCoralPlantBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.common.extensions.IBlockExtension;

/** Only transplants on native beds tick. Worldgen and daughter plants use the default state. */
interface KitchenGarden extends BonemealableBlock, IBlockExtension {
    BooleanProperty CULTIVATED = BooleanProperty.create("cultivated");

    // A replacement (even another wild plant of the same species) cannot inherit a harvest.
    @Override default void onBlockStateChange(LevelReader level, BlockPos pos, BlockState oldState, BlockState newState) {
        if (level instanceof ServerLevel server) KitchenHarvest.forget(server, pos);
    }

    abstract class Bush extends BushBlock implements KitchenGarden {
        Bush(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(CULTIVATED, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(CULTIVATED);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return transplant(context, super.getStateForPlacement(context));
        }

        @Override protected boolean isRandomlyTicking(BlockState state) {
            return state.getValue(CULTIVATED);
        }

        @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            grow(state, level, pos, random);
        }
    }

    static BlockState transplant(BlockPlaceContext context, BlockState state) {
        if (state == null || context.getPlayer() == null) return state;
        var floor = context.getLevel().getBlockState(context.getClickedPos().below());
        return nativeBed(state, floor) ? state.setValue(CULTIVATED, true) : state;
    }

    private static boolean nativeBed(BlockState plant, BlockState floor) {
        if (plant.is(ForestFlora.HONEY_CAP.block.get())) return floor.is(Pyrion.LEAF_MOULD.get());
        if (plant.is(HorizonMaterials.TIDE_VEIL.get())) return floor.is(Pyrion.SHELL_LIMESTONE.get())
                || floor.is(Pyrion.SHELLSTONE.get()) || floor.is(Pyrion.TIDE_STONE.get()) || floor.is(Blocks.SAND);
        if (plant.is(HorizonMaterials.CLOUD_BLOOM.get())) return floor.is(Pyrion.GOLDEN_SOD.get())
                || floor.is(Pyrion.WIND_TUFF.get());
        if (plant.is(HorizonMaterials.FROSTBERRY.get())) return floor.is(Blocks.SNOW_BLOCK)
                || floor.is(Pyrion.FROST_SCREE.get()) || floor.is(Pyrion.FROST_GNEISS.get());
        return plant.is(HorizonMaterials.ASH_ROSETTE.get()) && (floor.is(HorizonMaterials.RED_SHALE.get())
                || floor.is(HorizonMaterials.SINTER.get()) || floor.is(Pyrion.CINDER_BRECCIA.get())
                || floor.is(BlockTags.TERRACOTTA));
    }

    static void grow(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(CULTIVATED) || random.nextInt(8) != 0 || !level.isAreaLoaded(pos, 2)
                || !level.getWorldBorder().isWithinBounds(pos) || level.getBlockState(pos) != state) return;
        var floor = level.getBlockState(pos.below());
        if (!nativeBed(state, floor) || !state.canSurvive(level, pos)) return;
        boolean aquatic = state.is(HorizonMaterials.TIDE_VEIL.get());
        if (aquatic && !state.getValue(BaseCoralPlantBlock.WATERLOGGED)) return;

        // The composter over a waterlogged slab fixes the harvest lane on the opposite side.
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var bin = pos.relative(side);
            if (!level.getWorldBorder().isWithinBounds(bin) || !KitchenHarvest.ready(level, pos, bin)
                    || !level.getBlockState(bin).is(Blocks.COMPOSTER)) continue;
            var slab = level.getBlockState(bin.below());
            if (!(slab.getBlock() instanceof SlabBlock) || !slab.getValue(SlabBlock.WATERLOGGED)) continue;
            var target = pos.relative(side.getOpposite());
            if (!level.getWorldBorder().isWithinBounds(target) || !KitchenHarvest.ready(level, pos, target)
                    || !level.getBlockState(target.below()).is(floor.getBlock())) continue;
            var space = level.getBlockState(target);
            boolean empty = aquatic ? space == Blocks.WATER.defaultBlockState()
                    : space.is(Blocks.AIR) || space.is(Blocks.CAVE_AIR);
            var child = state.getBlock().defaultBlockState();
            if (!empty) {
                if (space == child && KitchenHarvest.collect(level, pos, target, child)) return;
                continue;
            }
            if (!child.canSurvive(level, target)) continue;
            if (level.setBlockAndUpdate(target, child) && level.getBlockState(target) == child) {
                KitchenHarvest.remember(level, pos, target);
            }
            return;
        }
    }

    @Override default boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        if (state.getBlock() != this) return false;
        boolean edible = state.is(ForestFlora.HONEY_CAP.block.get())
                || state.is(HorizonMaterials.CLOUD_BLOOM.get())
                || state.is(HorizonMaterials.FROSTBERRY.get())
                || state.is(HorizonMaterials.ASH_ROSETTE.get())
                || (state.is(HorizonMaterials.TIDE_VEIL.get()) && state.getValue(BaseCoralPlantBlock.WATERLOGGED));
        return edible && level.hasChunkAt(pos) && state.canSurvive(level, pos);
    }

    @Override default boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override default void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (isValidBonemealTarget(level, pos, state) && level.getBlockState(pos) == state) {
            Block.popResource(level, pos, new ItemStack(state.getBlock()));
        }
    }
}

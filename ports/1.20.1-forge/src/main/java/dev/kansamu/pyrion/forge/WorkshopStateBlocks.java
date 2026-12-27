package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.KilnBlockEntity;
import dev.kansamu.pyrion.forge.machine.SteelFurnaceBlockEntity;
import dev.kansamu.pyrion.forge.machine.WorkshopFrame;
import dev.kansamu.pyrion.forge.machine.WorkshopMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

final class WorkshopStateBlocks {
    private WorkshopStateBlocks() {}

    static RegistryObject<Block> register(DeferredRegister<Block> blocks, DeferredRegister<Item> items,
                                          String id, Supplier<Block> factory) {
        RegistryObject<Block> block = blocks.register(id, factory);
        items.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    static final class Seal extends Block {
        static final BooleanProperty LIT = BlockStateProperties.LIT;

        Seal() {
            super(Properties.of().strength(-1, 3600000).noLootTable()
                    .lightLevel(state -> state.getValue(LIT) ? 15 : 8));
            registerDefaultState(defaultBlockState().setValue(LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(LIT);
        }
    }

    static final class LossaCache extends Block {
        static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);
        static final BooleanProperty RICH = BooleanProperty.create("rich");
        static final BooleanProperty ACTIVE = BlockStateProperties.LIT;
        static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

        LossaCache() {
            super(Properties.of().strength(-1, 3600000).noOcclusion().sound(SoundType.WOOD)
                    .pushReaction(PushReaction.BLOCK)
                    .lightLevel(s -> s.getValue(ACTIVE) || s.getValue(STAGE) == 1 ? 15 :
                            s.getValue(STAGE) == 2 ? (s.getValue(RICH) ? 12 : 2) : 10));
            registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)
                    .setValue(STAGE, 0).setValue(RICH, true).setValue(ACTIVE, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, STAGE, RICH, ACTIVE);
        }
    }

    // Keep the existing Forge machine inventory and ticker on the controller.
    static final class Furnace extends WorkshopFrame {
        static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 17);
        private final boolean kiln;

        Furnace(Properties properties, boolean kiln) {
            super(properties.lightLevel(s -> s.getValue(LIT) ? (kiln ? 12 : 11) : 0));
            this.kiln = kiln;
            registerDefaultState(defaultBlockState().setValue(CELL, 1));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(CELL);
        }

        @Override
        protected BlockEntityType<? extends WorkshopMachine> machineType() {
            return kiln ? PyrionForgeMachineRegistries.KILN_CORE_BLOCK_ENTITY
                    : PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE_BLOCK_ENTITY;
        }

        @Override
        protected WorkshopMachine createMachine(BlockPos pos, BlockState state) {
            if (state.getValue(CELL) != 1) return null;
            return kiln ? new KilnBlockEntity(pos, state) : new SteelFurnaceBlockEntity(pos, state);
        }

        @Override
        public BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        }

        @Override
        public BlockState mirror(BlockState state, Mirror mirror) {
            return state.rotate(mirror.getRotation(state.getValue(FACING)));
        }
    }

    static final class MechanicalBrewPot extends Block {
        static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 11);
        static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
        static final BooleanProperty LIT = BlockStateProperties.LIT;

        MechanicalBrewPot() {
            super(Properties.of().strength(3).sound(SoundType.METAL).noOcclusion()
                    .pushReaction(PushReaction.BLOCK).lightLevel(state -> state.getValue(LIT) ? 9 : 0));
            registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)
                    .setValue(CELL, 1).setValue(LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, CELL, LIT);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }

        @Override
        public BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        }

        @Override
        public BlockState mirror(BlockState state, Mirror mirror) {
            return state.rotate(mirror.getRotation(state.getValue(FACING)));
        }
    }
}

package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

final class FungalBlocks {
    static final DeferredBlock<Block> HONEY_CAP = tissue("honey_cap_block", MapColor.TERRACOTTA_ORANGE, 2);
    static final DeferredBlock<Block> VEIL_CAP = tissue("veil_cap_block", MapColor.COLOR_CYAN, 5);
    static final DeferredBlock<Block> STEM = tissue("giant_stipe", MapColor.SAND, 0);
    static final DeferredBlock<Block> GILLS = tissue("lantern_gills", MapColor.GOLD, 15);
    static final List<DeferredBlock<Block>> ALL = List.of(HONEY_CAP, VEIL_CAP, STEM, GILLS);

    private FungalBlocks() {}

    private static DeferredBlock<Block> tissue(String id, MapColor color, int light) {
        return Pyrion.BLOCKS.registerSimpleBlock(id, BlockBehaviour.Properties.ofFullCopy(Blocks.SHROOMLIGHT)
                .mapColor(color).strength(.4f).lightLevel(state -> light));
    }

    static boolean isFungus(BlockState state) {
        return state.is(HONEY_CAP.get()) || state.is(VEIL_CAP.get()) || state.is(STEM.get()) || state.is(GILLS.get());
    }
}

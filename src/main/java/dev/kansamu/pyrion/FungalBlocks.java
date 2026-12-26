/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.world.level.block.Block
 *  net.minecraft.world.level.block.Blocks
 *  net.minecraft.world.level.block.state.BlockBehaviour
 *  net.minecraft.world.level.block.state.BlockBehaviour$Properties
 *  net.minecraft.world.level.block.state.BlockState
 *  net.minecraft.world.level.material.MapColor
 *  net.neoforged.neoforge.registries.DeferredBlock
 */
package dev.kansamu.pyrion;

import dev.kansamu.pyrion.Pyrion;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;

final class FungalBlocks {
    static final DeferredBlock<Block> HONEY_CAP = FungalBlocks.tissue("honey_cap_block", MapColor.TERRACOTTA_ORANGE, 2);
    static final DeferredBlock<Block> VEIL_CAP = FungalBlocks.tissue("veil_cap_block", MapColor.COLOR_CYAN, 5);
    static final DeferredBlock<Block> STEM = FungalBlocks.tissue("giant_stipe", MapColor.SAND, 0);
    static final DeferredBlock<Block> GILLS = FungalBlocks.tissue("lantern_gills", MapColor.GOLD, 15);
    static final List<DeferredBlock<Block>> ALL = List.of(HONEY_CAP, VEIL_CAP, STEM, GILLS);

    private FungalBlocks() {
    }

    private static DeferredBlock<Block> tissue(String id, MapColor color, int light) {
        return Pyrion.BLOCKS.registerSimpleBlock(id, BlockBehaviour.Properties.ofFullCopy((BlockBehaviour)Blocks.SHROOMLIGHT).mapColor(color).strength(0.4f).lightLevel(state -> light));
    }

    static boolean isFungus(BlockState state) {
        return state.is((Block)HONEY_CAP.get()) || state.is((Block)VEIL_CAP.get()) || state.is((Block)STEM.get()) || state.is((Block)GILLS.get());
    }
}


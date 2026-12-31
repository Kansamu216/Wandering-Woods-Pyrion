package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class GroundMaterialsGameTest {
    @GameTest(template = "tree_test")
    public static void wildPlantsCanBeCollectedAndReplanted(GameTestHelper test) {
        var pos = test.absolutePos(new BlockPos(4, 3, 4));
        var level = test.getLevel();
        var grounds = List.of(Pyrion.LEAF_MOULD.get(), Pyrion.SHELL_LIMESTONE.get(),
                Pyrion.LICHEN_TUFF.get(), Pyrion.FROST_SCREE.get(), Pyrion.CINDER_BRECCIA.get());
        int i = 0;
        for (Block block : List.of(HorizonMaterials.DEW_FERN.get(), HorizonMaterials.TIDE_VEIL.get(),
                HorizonMaterials.WIND_TASSEL.get(), HorizonMaterials.FROSTBERRY.get(), HorizonMaterials.ASH_ROSETTE.get())) {
            level.setBlock(pos.below(), grounds.get(i++).defaultBlockState(), Block.UPDATE_CLIENTS);
            var state = block.defaultBlockState();
            test.assertTrue(state.canSurvive(level, pos), "Unsupported " + block);
            test.assertTrue(state.getFluidState().isEmpty() == (block != HorizonMaterials.TIDE_VEIL.get()), "Water " + block);
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            var drops = Block.getDrops(state, level, pos, null, null, ItemStack.EMPTY);
            test.assertTrue(drops.size() == 1 && drops.getFirst().getCount() == 1
                    && drops.getFirst().getItem() instanceof BlockItem item && item.getBlock() == block, "Drop " + block);
        }
        test.succeed();
    }

    @GameTest(template = "tree_test")
    public static void regionalSurfacesReturnTheirPlaceableItem(GameTestHelper test) {
        var pos = test.absolutePos(new BlockPos(4, 3, 4));
        var level = test.getLevel();
        for (Block block : List.of(Pyrion.LEAF_MOULD.get(), Pyrion.SHELL_LIMESTONE.get(),
                Pyrion.LICHEN_TUFF.get(), Pyrion.FROST_SCREE.get(), Pyrion.CINDER_BRECCIA.get())) {
            var state = block.defaultBlockState();
            boolean soil = block == Pyrion.LEAF_MOULD.get();
            test.assertTrue(state.is(soil ? BlockTags.MINEABLE_WITH_SHOVEL : BlockTags.MINEABLE_WITH_PICKAXE)
                    && soil == state.is(BlockTags.DIRT), "Wrong substrate/tool tags for " + block);
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            var tool = new ItemStack(soil ? Items.IRON_SHOVEL : Items.IRON_PICKAXE);
            var drops = Block.getDrops(state, level, pos, null, null, tool);
            test.assertTrue(drops.size() == 1 && drops.getFirst().getCount() == 1
                    && drops.getFirst().getItem() instanceof BlockItem item && item.getBlock() == block,
                    "Expected one placeable drop for " + block);
        }
        test.succeed();
    }
}

package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeHorizonMaterialsGameTests {
    private static final List<RegistryObject<Item>> SIMPLE_ITEMS = List.of(
            PyrionForgeRegistries.SULFUR_CRYSTAL);
    private static final List<RegistryObject<Block>> SIMPLE_BLOCKS = List.of(
            PyrionForgeRegistries.RED_SHALE,
            PyrionForgeRegistries.SINTER,
            PyrionForgeRegistries.SULFUR_CRUST);

    private PyrionForgeHorizonMaterialsGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_horizon_materials")
    public static void horizonMaterialsRegisterWithBlockItems(GameTestHelper test) {
        for (RegistryObject<Item> item : SIMPLE_ITEMS) {
            ResourceLocation id = item.getId();
            test.assertTrue(item.isPresent(), id + " was not registered as an item");
            test.assertTrue(
                    BuiltInRegistries.ITEM.get(id) == item.get(),
                    id + " is missing from the runtime item registry");
        }
        for (RegistryObject<Block> block : SIMPLE_BLOCKS) {
            ResourceLocation id = block.getId();
            test.assertTrue(block.isPresent(), id + " was not registered as a block");
            test.assertTrue(
                    BuiltInRegistries.BLOCK.get(id) == block.get(),
                    id + " is missing from the runtime block registry");
            test.assertTrue(
                    BuiltInRegistries.ITEM.get(id) == block.get().asItem(),
                    id + " is missing its BlockItem");
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_horizon_materials")
    public static void horizonMaterialsDropExpectedItems(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        assertDropsSelf(test, level, PyrionForgeRegistries.RED_SHALE.get());
        assertDropsSelf(test, level, PyrionForgeRegistries.SINTER.get());

        List<ItemStack> sulfurDrops = Block.getDrops(
                PyrionForgeRegistries.SULFUR_CRUST.get().defaultBlockState(),
                level,
                BlockPos.ZERO,
                null,
                null,
                ItemStack.EMPTY);
        test.assertTrue(
                sulfurDrops.stream().anyMatch(stack -> stack.is(PyrionForgeRegistries.SULFUR_CRYSTAL.get())),
                "sulfur_crust must drop sulfur_crystal without Silk Touch");
        test.succeed();
    }

    private static void assertDropsSelf(GameTestHelper test, ServerLevel level, Block block) {
        List<ItemStack> drops = Block.getDrops(
                block.defaultBlockState(), level, BlockPos.ZERO, null, null, ItemStack.EMPTY);
        test.assertTrue(
                drops.stream().anyMatch(stack -> stack.is(block.asItem())),
                block.getDescriptionId() + " must drop itself");
    }
}

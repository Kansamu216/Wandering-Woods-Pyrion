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
public final class PyrionForgeSimpleContentGameTests {
    private static final ResourceLocation RING_BLOOM_ID =
            new ResourceLocation(PyrionIds.MOD_ID, PyrionIds.RING_BLOOM);
    private static final List<RegistryObject<Item>> SIMPLE_ITEMS = List.of(
            PyrionForgeRegistries.CRUCIBLE,
            PyrionForgeRegistries.SEALED_VIAL);

    private PyrionForgeSimpleContentGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_simple_content")
    public static void simpleItemsAndRingBloomAreRegistered(GameTestHelper test) {
        for (RegistryObject<Item> item : SIMPLE_ITEMS) {
            test.assertTrue(item.isPresent(), item.getId() + " was not registered");
            test.assertTrue(
                    BuiltInRegistries.ITEM.get(item.getId()) == item.get(),
                    item.getId() + " is missing from the runtime item registry");
        }

        test.assertTrue(
                PyrionForgeRegistries.RING_BLOOM.isPresent(),
                "ring_bloom was not registered as a block");
        test.assertTrue(
                BuiltInRegistries.BLOCK.get(RING_BLOOM_ID) == PyrionForgeRegistries.RING_BLOOM.get(),
                "ring_bloom is missing from the runtime block registry");
        test.assertTrue(
                BuiltInRegistries.ITEM.get(RING_BLOOM_ID) == PyrionForgeRegistries.RING_BLOOM.get().asItem(),
                "ring_bloom is missing its BlockItem");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_simple_content")
    public static void ringBloomDropsItself(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        Block block = PyrionForgeRegistries.RING_BLOOM.get();
        List<ItemStack> drops = Block.getDrops(
                block.defaultBlockState(), level, BlockPos.ZERO, null, null, ItemStack.EMPTY);

        test.assertTrue(
                drops.stream().anyMatch(stack -> stack.is(block.asItem())),
                "ring_bloom must drop itself");
        test.succeed();
    }
}

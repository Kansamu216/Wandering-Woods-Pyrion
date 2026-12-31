package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class KitchenLineGameTest {
    private static final String COOKERY = "kaleidoscope_cookery";

    private static BlockState block(String mod, String path) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(mod, path))
                .orElseThrow().defaultBlockState();
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 1200)
    public static void mixerResumesTwoBatches(GameTestHelper test) {
        checkLine(test, Direction.SOUTH);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 1200)
    public static void northboundKitchen(GameTestHelper test) {
        checkLine(test, Direction.EAST);
    }

    @GameTest(template = "root_walk_test", timeoutTicks = 1200)
    public static void southboundKitchen(GameTestHelper test) {
        checkLine(test, Direction.WEST);
    }

    private static void checkLine(GameTestHelper test, Direction front) {
        if (!Pyrion.withCreate() || !ModList.get().isLoaded(COOKERY)) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(6, 3, 6));
        level.setBlockAndUpdate(pos.below(), HorizonMaterials.STEAM_VENT.get().defaultBlockState());
        level.setBlockAndUpdate(pos, block(COOKERY, "pot").setValue(BlockStateProperties.HORIZONTAL_FACING, front));
        var pot = level.getBlockEntity(pos);
        var supply = pos.relative(front.getClockWise());
        var serving = pos.relative(front.getCounterClockWise());
        level.setBlockAndUpdate(supply, Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(serving, Blocks.BARREL.defaultBlockState());
        level.setBlockAndUpdate(supply.above(), Blocks.HOPPER.defaultBlockState()
                .setValue(BlockStateProperties.FACING_HOPPER, Direction.DOWN));
        var input = (Container) level.getBlockEntity(supply);
        var output = (Container) level.getBlockEntity(serving);
        var hopper = (Container) level.getBlockEntity(supply.above());

        // The mixer meshes sideways with a vertical cog. It has no shaft socket.
        var cog = pos.above(2).relative(front.getOpposite());
        var motor = block("create", "creative_motor").setValue(BlockStateProperties.FACING, Direction.DOWN);
        level.setBlockAndUpdate(pos.above(2), block("create", "mechanical_mixer"));
        level.setBlockAndUpdate(cog, block("create", "cogwheel").setValue(BlockStateProperties.AXIS, Direction.Axis.Y));

        var oil = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(COOKERY, "oil")).orElseThrow();
        var cap = BuiltInRegistries.ITEM.getOptional(Pyrion.id("honey_cap")).orElseThrow();
        var supplies = new ItemStack[] {new ItemStack(oil, 2), new ItemStack(cap, 2),
                new ItemStack(Items.BEEF, 2), new ItemStack(Items.CARROT, 2), new ItemStack(Items.BOWL, 2)};
        for (int i = 0; i < supplies.length; i++) hopper.setItem(i, supplies[i].copy());
        var dish = level.getRecipeManager().byKey(Pyrion.id(COOKERY + "/regional_grove")).orElseThrow()
                .value().getResultItem(level.registryAccess()).copy();
        test.assertTrue(dish.getCount() == 1 && "grove".equals(dish.getOrDefault(DataComponents.CUSTOM_DATA,
                CustomData.EMPTY).copyTag().getString("pyrion_region")), "Missing grove recipe marker");

        test.startSequence()
                .thenWaitUntil(() -> test.assertTrue(hopper.isEmpty(), "Hopper did not feed the supply barrel"))
                .thenExecuteAfter(30, () -> {
                    for (var stack : supplies) test.assertTrue(input.countItem(stack.getItem()) == 2,
                            "Unpowered kitchen consumed " + stack);
                    fill(output);
                    level.setBlockAndUpdate(cog.above(), motor);
                    Drive.speed(level.getBlockEntity(cog.above()));
                })
                .thenExecuteAfter(40, () -> {
                    for (var stack : supplies) test.assertTrue(input.countItem(stack.getItem()) == 2,
                            "Kitchen started without output space for " + stack);
                    output.clearContent();
                })
                .thenWaitUntil(() -> cooking(test, pot))
                .thenExecute(() -> {
                    for (var stack : supplies) test.assertTrue(input.countItem(stack.getItem()) ==
                            (stack.is(Items.BOWL) ? 2 : 1), "Wrong first batch cost for " + stack);
                    fill(output);
                })
                .thenExecuteAfter(240, () -> {
                    cooking(test, pot);
                    test.assertTrue(output.countItem(Items.STONE) == 64 * output.getContainerSize()
                            && input.countItem(Items.BOWL) == 2, "Blocked serving lost a bowl or overwrote cargo");
                    output.clearContent();
                })
                .thenWaitUntil(() -> test.assertTrue(servings(test, output, dish) == 1, "First dish missing"))
                .thenWaitUntil(() -> cooking(test, pot))
                .thenExecuteAfter(45, () -> {
                    test.assertTrue(Drive.lowered(level.getBlockEntity(pos.above(2))), "Mixer head did not reach pot");
                    level.removeBlock(cog.above(), false);
                })
                .thenExecuteAfter(240, () -> {
                    cooking(test, pot);
                    test.assertFalse(Drive.lowered(level.getBlockEntity(pos.above(2))), "Mixer stayed down after outage");
                    test.assertTrue(servings(test, output, dish) == 1 && input.countItem(Items.BOWL) == 1,
                            "Second dish served without power");
                    level.setBlockAndUpdate(cog.above(), motor);
                    Drive.speed(level.getBlockEntity(cog.above()));
                })
                .thenWaitUntil(() -> test.assertTrue(servings(test, output, dish) == 2, "Second dish missing"))
                .thenExecuteAfter(40, () -> test.assertTrue(input.isEmpty() && hopper.isEmpty()
                        && servings(test, output, dish) == 2 && pot.saveWithoutMetadata(level.registryAccess())
                        .getInt("Status") == 0, "Kitchen failed to reset or duplicated a batch"))
                .thenSucceed();
    }

    private static final class Drive {
        static boolean lowered(BlockEntity block) {
            var mixer = (com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity) block;
            return mixer.running && mixer.runningTicks == 20;
        }

        static void speed(BlockEntity motor) {
            ((com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity) motor).generatedSpeed.setValue(64);
        }
    }

    private static void fill(Container output) {
        for (int i = 0; i < output.getContainerSize(); i++) output.setItem(i, new ItemStack(Items.STONE, 64));
    }

    // Observe Cookery's own state without advancing the pot or calling the driver.
    private static void cooking(GameTestHelper test, BlockEntity pot) {
        var tag = pot.saveWithoutMetadata(test.getLevel().registryAccess());
        test.assertTrue(tag.getInt("Status") == 1 && tag.getInt("CurrentTick") > 0,
                "Expected a cooking batch, got status " + tag.getInt("Status"));
    }

    private static int servings(GameTestHelper test, Container output, ItemStack dish) {
        int count = 0;
        for (int i = 0; i < output.getContainerSize(); i++) {
            var stack = output.getItem(i);
            if (stack.isEmpty()) continue;
            test.assertTrue(ItemStack.isSameItemSameComponents(stack, dish), "Unexpected kitchen output " + stack);
            count += stack.getCount();
        }
        return count;
    }
}

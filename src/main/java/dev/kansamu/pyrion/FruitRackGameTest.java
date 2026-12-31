package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class FruitRackGameTest {
    @GameTest(template = "root_walk_test")
    public static void rackRecipeAndRecovery(GameTestHelper test) {
        var world = test.getLevel();
        var pos = test.absolutePos(new BlockPos(4, 3, 4));
        var block = Pyrion.FRUIT_RACK.get();
        var plank = new ItemStack(WorkshopTrees.CLOUDCROWN.planks.get());
        var stick = new ItemStack(Items.STICK);
        var grid = CraftingInput.of(3, 3, java.util.List.of(plank, plank, plank, stick,
                new ItemStack(Pyrion.WIND_FLOSS.get()), stick, stick, ItemStack.EMPTY, stick));
        var recipe = world.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, world).orElseThrow();
        test.assertTrue(recipe.value().assemble(grid, world.registryAccess()).is(block.asItem()), "Cannot craft rack");
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        var hit = new BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false);
        world.setBlockAndUpdate(pos, block.defaultBlockState());
        var fresh = new ItemStack(Pyrion.DRIFTFRUIT.get(), 2);
        player.setItemInHand(hand, fresh);
        for (int i = 0; i < 2; i++) block.useItemOn(fresh, world.getBlockState(pos), world, pos, player, hand, hit);
        test.assertTrue(fresh.getCount() == 1 && world.getBlockState(pos).getValue(FruitRack.STAGE) == 1,
                "Repeated click consumed fruit");
        player.setItemInHand(hand, ItemStack.EMPTY);
        block.useWithoutItem(world.getBlockState(pos), world, pos, player, hit);
        test.assertTrue(player.getMainHandItem().is(Pyrion.DRIFTFRUIT.get().asItem())
                && world.getBlockState(pos).getValue(FruitRack.STAGE) == 0, "Could not take fruit early");
        test.succeed();
    }

    @GameTest(template = "root_walk_test")
    public static void rackProcessingAndPorts(GameTestHelper test) {
        var world = test.getLevel();
        var pos = test.absolutePos(new BlockPos(5, 2, 5));
        var block = Pyrion.FRUIT_RACK.get();
        world.setBlockAndUpdate(pos, block.defaultBlockState());
        var rack = (FruitRack.Batch)world.getBlockEntity(pos);
        var input = world.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.EAST);
        var output = world.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN);
        var fresh = new ItemStack(Pyrion.DRIFTFRUIT.get(), 2);
        test.assertTrue(input.insertItem(0, new ItemStack(Items.APPLE), false).getCount() == 1
                && input.insertItem(0, fresh, true).getCount() == 1 && input.getStackInSlot(0).isEmpty(),
                "Invalid or simulated insert");
        test.assertTrue(input.insertItem(0, fresh, false).getCount() == 1
                && output.extractItem(0, 1, false).isEmpty(), "Pulled fresh fruit");
        var registry = world.registryAccess();
        world.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
        block.tick(world.getBlockState(pos), world, pos, world.random);
        test.assertTrue(rack.saveWithoutMetadata(registry).getInt("Sun") == 0, "Dried under roof");
        world.removeBlock(pos.above(), false);
        for (int i = 0; i < FruitRack.SECONDS / 2; i++) rack.dry();
        var saved = rack.saveWithoutMetadata(registry);
        test.assertTrue(world.getBlockState(pos).getValue(FruitRack.STAGE) == 2
                && output.extractItem(0, 1, false).isEmpty(), "No half-dry stage");
        rack.loadWithComponents(saved, registry);
        for (int i = FruitRack.SECONDS / 2; i < FruitRack.SECONDS; i++) rack.dry();
        test.assertTrue(world.getBlockState(pos).getValue(FruitRack.STAGE) == 3
                && output.extractItem(0, 1, true).is(Pyrion.DRIED_DRIFTFRUIT.get())
                && output.extractItem(0, 1, false).is(Pyrion.DRIED_DRIFTFRUIT.get())
                && output.extractItem(0, 1, false).isEmpty()
                && world.getBlockState(pos).getValue(FruitRack.STAGE) == 0, "Incorrect harvest");
        test.succeed();
    }
}

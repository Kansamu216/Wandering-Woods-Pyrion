package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.KilnBlockEntity;
import dev.kansamu.pyrion.forge.machine.WorkshopMachine;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionKilnRecipeClosureGameTests {
    private PyrionKilnRecipeClosureGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_kiln_recipe_closure", timeoutTicks = 260)
    public static void kilnUsesRecipeManagerSmeltingRecipe(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.KILN);
        KilnBlockEntity kiln = (KilnBlockEntity) test.getBlockEntity(position);
        kiln.inventory().setStackInSlot(
                WorkshopMachine.INPUT,
                new ItemStack(PyrionForgeRegistries.UNFIRED_BRICK.get()));
        kiln.inventory().setStackInSlot(
                WorkshopMachine.AUXILIARY,
                new ItemStack(Items.COAL));

        test.assertTrue(kiln.duration() == 200,
                "Kiln did not use the RecipeManager cooking time for firebrick");
        for (int tick = 0; tick < kiln.duration(); tick++) {
            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), kiln);
        }

        test.assertTrue(kiln.getItem(WorkshopMachine.OUTPUT).is(PyrionForgeRegistries.FIREBRICK.get()),
                "Kiln did not use the RecipeManager firebrick result");
        test.assertTrue(kiln.getItem(WorkshopMachine.INPUT).isEmpty(),
                "Kiln did not consume the data-recipe input");
        test.assertTrue(kiln.getItem(WorkshopMachine.AUXILIARY).isEmpty(),
                "Kiln did not consume the data-recipe fuel");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_kiln_recipe_closure")
    public static void kilnRequiresLegacyFuelForDataRecipe(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.KILN);
        KilnBlockEntity kiln = (KilnBlockEntity) test.getBlockEntity(position);
        kiln.inventory().setStackInSlot(
                WorkshopMachine.INPUT,
                new ItemStack(PyrionForgeRegistries.UNFIRED_BRICK.get()));

        for (int tick = 0; tick < 20; tick++) {
            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), kiln);
        }

        test.assertTrue(kiln.getItem(WorkshopMachine.OUTPUT).isEmpty(),
                "Kiln processed a data recipe without its legacy fuel slot");
        test.assertTrue(kiln.progress() == 0,
                "Kiln accumulated progress without its legacy fuel slot");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_kiln_recipe_closure")
    public static void kilnKeepsHardcodedFallbackForLegacyRecipeShape(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.KILN);
        KilnBlockEntity kiln = (KilnBlockEntity) test.getBlockEntity(position);
        kiln.inventory().setStackInSlot(
                WorkshopMachine.INPUT,
                new ItemStack(PyrionForgeRegistries.UNFIRED_BRICK.get()));
        kiln.inventory().setStackInSlot(
                WorkshopMachine.AUXILIARY,
                new ItemStack(Items.COAL));
        test.assertTrue(kiln.getItem(WorkshopMachine.INPUT).getCount() == 1,
                "Kiln legacy fallback input was not accepted");
        test.assertTrue(kiln.getItem(WorkshopMachine.AUXILIARY).is(Items.COAL),
                "Kiln legacy fallback fuel was not accepted");
        test.succeed();
    }
}

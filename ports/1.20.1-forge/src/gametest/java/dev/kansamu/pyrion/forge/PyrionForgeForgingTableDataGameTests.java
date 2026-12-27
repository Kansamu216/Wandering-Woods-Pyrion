package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.ForgingTableBlockEntity;
import dev.kansamu.pyrion.forge.machine.WorkshopMachine;
import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeForgingTableDataGameTests {
    private PyrionForgeForgingTableDataGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_forging_table_data", timeoutTicks = 120)
    public static void forgingTableProcessesOneMaterialRecipeFromRecipeManager(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.FORGING_TABLE);
        ForgingTableBlockEntity table = (ForgingTableBlockEntity) test.getBlockEntity(position);
        table.inventory().setStackInSlot(
                WorkshopMachine.INPUT,
                new ItemStack(PyrionForgeEquipmentRegistries.PYRION_STEEL_INGOT, 2));

        test.assertTrue(table.duration() == 80, "Forging table did not read recipe ticks");
        test.assertTrue(
                ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "forging/plate")
                        .equals(table.activeRecipeId()),
                "Forging table did not resolve the data recipe id");
        test.assertTrue("rolling".equals(table.activeOperation()),
                "Forging table did not read the operation field");
        test.assertTrue(table.activePyrionCost() == 0,
                "Forging table did not read the Pyrion cost field");
        test.assertFalse(table.activeUpgrade(),
                "The plate recipe must not be marked as an upgrade");

        for (int tick = 0; tick < table.duration(); tick++) {
            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), table);
        }

        test.assertTrue(table.getItem(WorkshopMachine.OUTPUT)
                        .is(PyrionForgeRegistries.PYRION_STEEL_PLATE.get()),
                "Forging table did not use the RecipeManager output");
        test.assertTrue(table.getItem(WorkshopMachine.OUTPUT).getCount() == 2,
                "Forging table did not preserve the recipe output count");
        test.assertTrue(table.getItem(WorkshopMachine.INPUT).isEmpty(),
                "Forging table did not consume the recipe material count");
        test.assertTrue(table.completedBatches() == 1,
                "Forging table did not complete one data-driven batch");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_forging_table_data", timeoutTicks = 140)
    public static void forgingTableProcessesTwoMaterialRecipeAndPersistsMachineState(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.FORGING_TABLE);
        ForgingTableBlockEntity table = (ForgingTableBlockEntity) test.getBlockEntity(position);
        table.inventory().setStackInSlot(
                WorkshopMachine.INPUT,
                new ItemStack(PyrionForgeRegistries.PYRION_CRYSTAL.get()));
        table.inventory().setStackInSlot(
                WorkshopMachine.AUXILIARY,
                new ItemStack(PyrionForgeContentCoverageRegistries.CHIME_SAND.get()));

        test.assertTrue(table.duration() == 100,
                "Forging table did not use the two-material recipe ticks");
        test.assertTrue(table.activePyrionCost() == 250,
                "Forging table did not read the two-material Pyrion cost");
        test.assertTrue("inlay".equals(table.activeOperation()),
                "Forging table did not read the two-material operation");

        for (int tick = 0; tick < 13; tick++) {
            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), table);
        }
        CompoundTag saved = table.saveWithoutMetadata();
        ForgingTableBlockEntity loaded = new ForgingTableBlockEntity(
                position, PyrionForgeMachineRegistries.FORGING_TABLE.defaultBlockState());
        loaded.load(saved);
        test.assertTrue(loaded.progress() == 13,
                "Forging table save/load lost the in-progress tick count");
        test.assertTrue(table.activeRecipeId().equals(loaded.activeRecipeId()),
                "Forging table save/load lost the active recipe id");
        test.assertTrue(loaded.activePyrionCost() == 250,
                "Forging table save/load lost the recipe cost metadata");
        test.assertTrue("inlay".equals(loaded.activeOperation()),
                "Forging table save/load lost the operation metadata");

        for (int tick = 13; tick < 100; tick++) {
            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), table);
        }
        test.assertTrue(table.getItem(WorkshopMachine.OUTPUT)
                        .is(PyrionForgeRegistries.PYRION_FOCUS.get()),
                "Forging table did not complete the two-material recipe");
        test.assertTrue(table.getItem(WorkshopMachine.INPUT).isEmpty(),
                "Forging table did not consume the first material");
        test.assertTrue(table.getItem(WorkshopMachine.AUXILIARY).isEmpty(),
                "Forging table did not consume the second material");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_forging_table_data")
    public static void forgingTableKeepsLegacyFallbackWhenNoDataRecipeMatches(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.FORGING_TABLE);
        ForgingTableBlockEntity table = (ForgingTableBlockEntity) test.getBlockEntity(position);
        table.inventory().setStackInSlot(
                WorkshopMachine.INPUT,
                new ItemStack(PyrionForgeRegistries.IRON_PLATE.get()));
        table.inventory().setStackInSlot(
                WorkshopMachine.AUXILIARY,
                new ItemStack(PyrionForgeRegistries.PYRION_STEEL_PLATE.get()));

        test.assertTrue(table.duration() == 60,
                "Forging table did not retain the hardcoded fallback duration");
        test.assertTrue(table.activeRecipeId() == null,
                "Forging table exposed stale data recipe metadata for the fallback");
        for (int tick = 0; tick < table.duration(); tick++) {
            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), table);
        }
        test.assertTrue(table.getItem(WorkshopMachine.OUTPUT)
                        .is(PyrionForgeRegistries.PYRION_FOCUS.get()),
                "Forging table broke its legacy fallback output");
        test.succeed();
    }
}

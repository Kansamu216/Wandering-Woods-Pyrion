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
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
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

        var tank = table.fluidHandler();
        var pyrion = PyrionForgeFluidRegistries.PYRION.get();
        test.assertTrue(tank.fill(new FluidStack(pyrion, 300), FluidAction.EXECUTE) == 300,
                "Could not supply the inlay recipe");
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

        test.assertTrue(loaded.fluidAmount() == 300 && loaded.fluid().getFluid() == pyrion,
                "Inlay spent liquid before settlement or lost it on reload");
        table.load(saved);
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
        test.assertTrue(table.completedBatches() == 1 && table.fluidAmount() == 50
                && table.getItem(WorkshopMachine.OUTPUT).getCount() == 1, "Inlay must spend exactly 250 mB once");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_forging_table_data")
    public static void forgingInlayRejectsDryWrongShortAndBlockedBatches(GameTestHelper test) {
        test.setBlock(BlockPos.ZERO, PyrionForgeMachineRegistries.FORGING_TABLE);
        var table = (ForgingTableBlockEntity) test.getBlockEntity(BlockPos.ZERO);
        var crystal = new ItemStack(PyrionForgeRegistries.PYRION_CRYSTAL.get(), 2);
        var sand = new ItemStack(PyrionForgeContentCoverageRegistries.CHIME_SAND.get(), 2);
        test.assertTrue(table.inventory().insertItem(WorkshopMachine.AUXILIARY, sand.copy(), false).isEmpty()
                && table.inventory().insertItem(WorkshopMachine.INPUT, crystal.copy(), false).isEmpty(),
                "Could not feed inlay ingredients in reverse order");
        var tank = table.fluidHandler();
        var pyrion = PyrionForgeFluidRegistries.PYRION.get();
        for (var fluid : new FluidStack[] {FluidStack.EMPTY,
                new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 250), new FluidStack(pyrion, 249)}) {
            if (!fluid.isEmpty()) test.assertTrue(tank.fill(fluid, FluidAction.EXECUTE) == fluid.getAmount(),
                    "Failed to prepare inlay fluid");
            tick(table, 100);
            test.assertTrue(table.progress() == 0 && table.completedBatches() == 0
                    && table.getItem(WorkshopMachine.OUTPUT).isEmpty() && table.fluidAmount() == fluid.getAmount()
                    && ItemStack.matches(crystal, table.getItem(WorkshopMachine.INPUT))
                    && ItemStack.matches(sand, table.getItem(WorkshopMachine.AUXILIARY)),
                    "Invalid liquid advanced or settled inlay");
            if (!fluid.isEmpty() && fluid.getFluid() != pyrion) tank.drain(250, FluidAction.EXECUTE);
        }
        test.assertTrue(tank.fill(new FluidStack(pyrion, 1), FluidAction.EXECUTE) == 1, "Missing final mB");
        var blocked = new ItemStack(net.minecraft.world.item.Items.STONE);
        table.inventory().setStackInSlot(WorkshopMachine.OUTPUT, blocked.copy());
        tick(table, 100);
        test.assertTrue(table.progress() == 0 && table.fluidAmount() == 250
                && ItemStack.matches(blocked, table.getItem(WorkshopMachine.OUTPUT))
                && ItemStack.matches(crystal, table.getItem(WorkshopMachine.INPUT))
                && ItemStack.matches(sand, table.getItem(WorkshopMachine.AUXILIARY)), "Blocked inlay spent resources");
        table.inventory().extractItem(WorkshopMachine.OUTPUT, 1, false);
        tick(table, 99);
        test.assertTrue(table.progress() == 99 && table.fluidAmount() == 250
                && table.getItem(WorkshopMachine.OUTPUT).isEmpty(), "Inlay settled early");
        tick(table, 101);
        test.assertTrue(table.completedBatches() == 1 && table.fluidAmount() == 0 && table.progress() == 0
                && table.getItem(WorkshopMachine.INPUT).getCount() == 1
                && table.getItem(WorkshopMachine.AUXILIARY).getCount() == 1
                && table.getItem(WorkshopMachine.OUTPUT).is(PyrionForgeRegistries.PYRION_FOCUS.get())
                && table.getItem(WorkshopMachine.OUTPUT).getCount() == 1, "One dose must yield one focus");
        test.succeed();
    }

    private static void tick(ForgingTableBlockEntity table, int count) {
        for (int i = 0; i < count; i++) {
            WorkshopMachine.serverTick(table.getLevel(), table.getBlockPos(), table.getBlockState(), table);
        }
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

package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.AssemblyTableBlockEntity;
import dev.kansamu.pyrion.forge.machine.ForgingTableBlockEntity;
import dev.kansamu.pyrion.forge.machine.KilnBlockEntity;
import dev.kansamu.pyrion.forge.machine.SteelFurnaceBlockEntity;
import dev.kansamu.pyrion.forge.machine.WorkshopMachine;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;

import java.util.List;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionWorkshopMachineGameTests {
    private PyrionWorkshopMachineGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machines")
    public static void workshopMachinesRegisterWithItemsAndBlockEntities(GameTestHelper test) {
        List<MachineCase> machines = machines();
        for (MachineCase machine : machines) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, machine.id());
            test.assertTrue(
                    BuiltInRegistries.BLOCK.get(id) == machine.block(),
                    machine.id() + " block was not registered");
            test.assertTrue(
                    BuiltInRegistries.ITEM.get(id) == machine.block().asItem(),
                    machine.id() + " BlockItem was not registered");
            test.assertTrue(
                    BuiltInRegistries.BLOCK_ENTITY_TYPE.get(id) == machine.type(),
                    machine.id() + " BlockEntityType was not registered");
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machines")
    public static void workshopMachinePlacementAndNbtRoundTrip(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.KILN);

        BlockEntity blockEntity = test.getBlockEntity(position);
        test.assertTrue(blockEntity instanceof KilnBlockEntity,
                "placing a kiln did not create its BlockEntity");
        WorkshopMachine machine = (WorkshopMachine) blockEntity;
        machine.inventory().setStackInSlot(
                WorkshopMachine.INPUT,
                new ItemStack(PyrionForgeRegistries.UNFIRED_BRICK.get(), 2));
        machine.inventory().setStackInSlot(
                WorkshopMachine.AUXILIARY,
                new ItemStack(Items.COAL, 2));

        CompoundTag saved = machine.saveWithoutMetadata();
        test.assertTrue(saved.contains("Inventory"), "machine did not save its inventory");
        test.assertTrue(saved.getInt("Progress") == 0, "fresh machine has non-zero progress");

        KilnBlockEntity loaded = new KilnBlockEntity(
                position,
                PyrionForgeMachineRegistries.KILN.defaultBlockState());
        loaded.load(saved);
        test.assertTrue(
                loaded.getItem(WorkshopMachine.INPUT).is(PyrionForgeRegistries.UNFIRED_BRICK.get()),
                "machine NBT load lost its input");
        test.assertTrue(
                loaded.getItem(WorkshopMachine.AUXILIARY).is(Items.COAL),
                "machine NBT load lost its auxiliary material");
        test.assertTrue(
                loaded.getItem(WorkshopMachine.INPUT).getCount() == 2,
                "machine NBT load changed the input count");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machines")
    public static void workshopMachinesProcessTheirVerticalSliceRecipes(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos origin = BlockPos.ZERO;
        List<MachineCase> machines = machines();

        for (int index = 0; index < machines.size(); index++) {
            MachineCase machineCase = machines.get(index);
            BlockPos position = origin.offset(index * 2, 0, 0);
            test.setBlock(position, machineCase.block());
            WorkshopMachine machine = (WorkshopMachine) test.getBlockEntity(position);
            machine.inventory().setStackInSlot(WorkshopMachine.INPUT, new ItemStack(machineCase.input()));
            machine.inventory().setStackInSlot(WorkshopMachine.AUXILIARY, new ItemStack(machineCase.auxiliary()));

            for (int tick = 0; tick < machine.duration(); tick++) {
                WorkshopMachine.serverTick(level, position, level.getBlockState(position), machine);
            }

            test.assertTrue(
                    machine.getItem(WorkshopMachine.OUTPUT).is(machineCase.output()),
                    machineCase.id() + " did not produce its output");
            test.assertTrue(
                    machine.completedBatches() == 1,
                    machineCase.id() + " did not complete exactly one batch");
            test.assertTrue(
                    machine.getItem(WorkshopMachine.INPUT).isEmpty(),
                    machineCase.id() + " did not consume its input");
            test.assertTrue(
                    machine.getItem(WorkshopMachine.AUXILIARY).isEmpty(),
                    machineCase.id() + " did not consume its auxiliary material");
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machines")
    public static void workshopMachinesExposeForgeItemAutomation(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.ASSEMBLY_TABLE);
        WorkshopMachine machine = (WorkshopMachine) test.getBlockEntity(position);
        var optional = machine.getCapability(ForgeCapabilities.ITEM_HANDLER, null);
        test.assertTrue(optional.isPresent(), "assembly table did not expose ITEM_HANDLER");
        IItemHandler handler = optional.orElse(null);
        test.assertTrue(handler != null, "assembly table returned a null ITEM_HANDLER");
        test.assertTrue(handler.getSlots() == 3, "machine automation must expose three slots");
        test.assertTrue(
                handler.isItemValid(WorkshopMachine.INPUT, new ItemStack(PyrionForgeRegistries.PYRION_FOCUS.get())),
                "assembly input slot rejected the expected focus");
        test.assertFalse(
                handler.isItemValid(WorkshopMachine.OUTPUT, new ItemStack(Items.IRON_INGOT)),
                "machine output slot accepted an inserted item");
        test.succeed();
    }

    private static List<MachineCase> machines() {
        return List.of(
                new MachineCase(
                        "kiln",
                        PyrionForgeMachineRegistries.KILN,
                        PyrionForgeMachineRegistries.KILN_BLOCK_ENTITY,
                        PyrionForgeRegistries.UNFIRED_BRICK.get(),
                        Items.COAL,
                        PyrionForgeRegistries.FIREBRICK.get()),
                new MachineCase(
                        "steel_furnace",
                        PyrionForgeMachineRegistries.STEEL_FURNACE,
                        PyrionForgeMachineRegistries.STEEL_FURNACE_BLOCK_ENTITY,
                        PyrionForgeRegistries.RAW_RING_IRON.get(),
                        Items.COAL,
                        PyrionForgeRegistries.RING_IRON_INGOT.get()),
                new MachineCase(
                        "forging_table",
                        PyrionForgeMachineRegistries.FORGING_TABLE,
                        PyrionForgeMachineRegistries.FORGING_TABLE_BLOCK_ENTITY,
                        PyrionForgeRegistries.IRON_PLATE.get(),
                        PyrionForgeRegistries.PYRION_STEEL_PLATE.get(),
                        PyrionForgeRegistries.PYRION_FOCUS.get()),
                new MachineCase(
                        "assembly_table",
                        PyrionForgeMachineRegistries.ASSEMBLY_TABLE,
                        PyrionForgeMachineRegistries.ASSEMBLY_TABLE_BLOCK_ENTITY,
                        PyrionForgeRegistries.PYRION_FOCUS.get(),
                        PyrionForgeRegistries.WOODEN_FRAME.get(),
                        PyrionForgeRegistries.PYRION_DRIVE_CORE.get()));
    }

    private record MachineCase(
            String id,
            Block block,
            net.minecraft.world.level.block.entity.BlockEntityType<?> type,
            net.minecraft.world.item.Item input,
            net.minecraft.world.item.Item auxiliary,
            net.minecraft.world.item.Item output) {
    }
}

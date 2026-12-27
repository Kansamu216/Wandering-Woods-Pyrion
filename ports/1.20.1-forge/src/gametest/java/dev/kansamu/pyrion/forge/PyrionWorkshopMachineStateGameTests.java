package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.machine.WorkshopFrame;
import dev.kansamu.pyrion.forge.machine.WorkshopMachine;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionWorkshopMachineStateGameTests {
    private PyrionWorkshopMachineStateGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machines")
    public static void workshopMachinesToggleLitStateWithProcessing(GameTestHelper test) {
        List<MachineCase> machines = List.of(
                new MachineCase(
                        "kiln",
                        PyrionForgeMachineRegistries.KILN,
                        PyrionForgeRegistries.UNFIRED_BRICK.get(),
                        Items.COAL),
                new MachineCase(
                        "steel furnace",
                        PyrionForgeMachineRegistries.STEEL_FURNACE,
                        PyrionForgeRegistries.RAW_RING_IRON.get(),
                        Items.COAL),
                new MachineCase(
                        "forging table",
                        PyrionForgeMachineRegistries.FORGING_TABLE,
                        PyrionForgeRegistries.IRON_PLATE.get(),
                        PyrionForgeRegistries.PYRION_STEEL_PLATE.get()),
                new MachineCase(
                        "assembly table",
                        PyrionForgeMachineRegistries.ASSEMBLY_TABLE,
                        PyrionForgeRegistries.PYRION_FOCUS.get(),
                        PyrionForgeRegistries.WOODEN_FRAME.get()));

        for (int index = 0; index < machines.size(); index++) {
            MachineCase machineCase = machines.get(index);
            BlockPos position = BlockPos.ZERO.offset(index * 2, 0, 0);
            test.setBlock(position, machineCase.block());
            WorkshopMachine machine = (WorkshopMachine) test.getBlockEntity(position);

            test.assertFalse(
                    test.getBlockState(position).getValue(WorkshopFrame.LIT),
                    machineCase.name() + " started lit");
            machine.inventory().setStackInSlot(
                    WorkshopMachine.INPUT,
                    new ItemStack(machineCase.input()));
            machine.inventory().setStackInSlot(
                    WorkshopMachine.AUXILIARY,
                    new ItemStack(machineCase.auxiliary()));

            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), machine);
            test.assertTrue(
                    test.getBlockState(position).getValue(WorkshopFrame.LIT),
                    machineCase.name() + " did not turn lit while processing");
            test.assertTrue(machine.progress() == 1,
                    machineCase.name() + " did not advance after starting");

            for (int tick = 1; tick < machine.duration(); tick++) {
                WorkshopMachine.serverTick(
                        test.getLevel(), position, test.getLevel().getBlockState(position), machine);
            }

            test.assertFalse(
                    test.getBlockState(position).getValue(WorkshopFrame.LIT),
                    machineCase.name() + " remained lit after its last batch");
            test.assertTrue(machine.completedBatches() == 1,
                    machineCase.name() + " did not complete exactly one batch");
            test.assertTrue(!machine.getItem(WorkshopMachine.OUTPUT).isEmpty(),
                    machineCase.name() + " did not produce an output");
        }
        test.succeed();
    }

    private record MachineCase(String name, Block block, Item input, Item auxiliary) {
    }
}

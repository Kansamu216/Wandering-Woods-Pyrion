package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries;
import dev.kansamu.pyrion.forge.machine.AssemblyTableBlockEntity;
import dev.kansamu.pyrion.forge.machine.BrewPotBlockEntity;
import dev.kansamu.pyrion.forge.machine.ForgingTableBlockEntity;
import dev.kansamu.pyrion.forge.machine.KilnBlockEntity;
import dev.kansamu.pyrion.forge.machine.SteelFurnaceBlockEntity;
import dev.kansamu.pyrion.forge.machine.WorkshopMachine;
import dev.kansamu.pyrion.forge.machine.WorkshopMachineMenu;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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
        ResourceLocation brewPotId = ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "brew_pot");
        test.assertTrue(
                BuiltInRegistries.BLOCK.get(brewPotId) == PyrionForgeMachineRegistries.BREW_POT,
                "brew_pot block was not registered");
        test.assertTrue(
                BuiltInRegistries.ITEM.get(brewPotId) == PyrionForgeMachineRegistries.BREW_POT_ITEM,
                "brew_pot BlockItem was not registered");
        test.assertTrue(
                BuiltInRegistries.BLOCK_ENTITY_TYPE.get(brewPotId)
                        == PyrionForgeMachineRegistries.BREW_POT_BLOCK_ENTITY,
                "brew_pot BlockEntityType was not registered");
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
    public static void kilnProcessesItsValidRecipe(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.KILN);
        WorkshopMachine kiln = (WorkshopMachine) test.getBlockEntity(position);
        kiln.inventory().setStackInSlot(
                WorkshopMachine.INPUT,
                new ItemStack(PyrionForgeRegistries.UNFIRED_BRICK.get()));
        kiln.inventory().setStackInSlot(
                WorkshopMachine.AUXILIARY,
                new ItemStack(Items.COAL));

        for (int tick = 0; tick < kiln.duration(); tick++) {
            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), kiln);
        }

        test.assertTrue(
                kiln.getItem(WorkshopMachine.OUTPUT).is(PyrionForgeRegistries.FIREBRICK.get()),
                "Kiln did not produce firebrick from its valid recipe");
        test.assertTrue(
                kiln.getItem(WorkshopMachine.OUTPUT).getCount() == 1,
                "Kiln produced the wrong firebrick count");
        test.assertTrue(kiln.getItem(WorkshopMachine.INPUT).isEmpty(),
                "Kiln did not consume its unfired brick");
        test.assertTrue(kiln.getItem(WorkshopMachine.AUXILIARY).isEmpty(),
                "Kiln did not consume its coal");
        test.assertTrue(kiln.progress() == 0,
                "Kiln did not reset progress after completing a batch");
        test.assertTrue(kiln.completedBatches() == 1,
                "Kiln did not record the completed batch");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machines")
    public static void kilnRejectsAnInvalidInputRecipe(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.KILN);
        WorkshopMachine kiln = (WorkshopMachine) test.getBlockEntity(position);
        kiln.inventory().setStackInSlot(
                WorkshopMachine.INPUT,
                new ItemStack(Items.DIRT));
        kiln.inventory().setStackInSlot(
                WorkshopMachine.AUXILIARY,
                new ItemStack(Items.COAL));

        for (int tick = 0; tick < kiln.duration() + 5; tick++) {
            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), kiln);
        }

        test.assertTrue(kiln.getItem(WorkshopMachine.INPUT).is(Items.DIRT),
                "Kiln consumed an invalid input");
        test.assertTrue(kiln.getItem(WorkshopMachine.INPUT).getCount() == 1,
                "Kiln changed the invalid input count");
        test.assertTrue(kiln.getItem(WorkshopMachine.AUXILIARY).is(Items.COAL),
                "Kiln consumed auxiliary fuel for an invalid recipe");
        test.assertTrue(kiln.getItem(WorkshopMachine.OUTPUT).isEmpty(),
                "Kiln produced output for an invalid recipe");
        test.assertTrue(kiln.progress() == 0,
                "Kiln accumulated progress for an invalid recipe");
        test.assertTrue(kiln.completedBatches() == 0,
                "Kiln recorded an invalid recipe as completed");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machines")
    public static void kilnStopsWhenItsOutputSlotIsFull(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.KILN);
        WorkshopMachine kiln = (WorkshopMachine) test.getBlockEntity(position);
        kiln.inventory().setStackInSlot(
                WorkshopMachine.INPUT,
                new ItemStack(PyrionForgeRegistries.UNFIRED_BRICK.get()));
        kiln.inventory().setStackInSlot(
                WorkshopMachine.AUXILIARY,
                new ItemStack(Items.COAL));
        kiln.inventory().setStackInSlot(
                WorkshopMachine.OUTPUT,
                new ItemStack(PyrionForgeRegistries.FIREBRICK.get(), 64));

        for (int tick = 0; tick < kiln.duration() + 5; tick++) {
            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), kiln);
        }

        test.assertTrue(kiln.getItem(WorkshopMachine.OUTPUT).is(PyrionForgeRegistries.FIREBRICK.get()),
                "Kiln changed the full output stack item");
        test.assertTrue(kiln.getItem(WorkshopMachine.OUTPUT).getCount() == 64,
                "Kiln changed a full output stack");
        test.assertTrue(kiln.getItem(WorkshopMachine.INPUT).getCount() == 1,
                "Kiln consumed input while its output slot was full");
        test.assertTrue(kiln.getItem(WorkshopMachine.AUXILIARY).getCount() == 1,
                "Kiln consumed fuel while its output slot was full");
        test.assertTrue(kiln.progress() == 0,
                "Kiln accumulated progress while its output slot was full");
        test.assertTrue(kiln.completedBatches() == 0,
                "Kiln completed a batch while its output slot was full");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machines")
    public static void kilnPersistsProcessingStateAndInventoryThroughNbt(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.KILN);
        WorkshopMachine kiln = (WorkshopMachine) test.getBlockEntity(position);
        kiln.inventory().setStackInSlot(
                WorkshopMachine.INPUT,
                new ItemStack(PyrionForgeRegistries.UNFIRED_BRICK.get(), 2));
        kiln.inventory().setStackInSlot(
                WorkshopMachine.AUXILIARY,
                new ItemStack(Items.COAL, 2));

        for (int tick = 0; tick < kiln.duration(); tick++) {
            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), kiln);
        }
        for (int tick = 0; tick < 7; tick++) {
            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), kiln);
        }

        CompoundTag saved = kiln.saveWithoutMetadata();
        test.assertTrue(saved.contains("Inventory"),
                "Kiln NBT did not contain its inventory");
        test.assertTrue(saved.getInt("Progress") == 7,
                "Kiln NBT did not contain its in-progress tick count");
        test.assertTrue(saved.getInt("CompletedBatches") == 1,
                "Kiln NBT did not contain its completed batch count");

        KilnBlockEntity loaded = new KilnBlockEntity(
                position, PyrionForgeMachineRegistries.KILN.defaultBlockState());
        loaded.load(saved);
        test.assertTrue(loaded.progress() == 7,
                "Kiln NBT load lost its in-progress tick count");
        test.assertTrue(loaded.completedBatches() == 1,
                "Kiln NBT load lost its completed batch count");
        test.assertTrue(
                loaded.getItem(WorkshopMachine.INPUT).is(PyrionForgeRegistries.UNFIRED_BRICK.get()),
                "Kiln NBT load lost its remaining input");
        test.assertTrue(loaded.getItem(WorkshopMachine.INPUT).getCount() == 1,
                "Kiln NBT load changed its remaining input count");
        test.assertTrue(loaded.getItem(WorkshopMachine.AUXILIARY).is(Items.COAL),
                "Kiln NBT load lost its remaining fuel");
        test.assertTrue(loaded.getItem(WorkshopMachine.AUXILIARY).getCount() == 1,
                "Kiln NBT load changed its remaining fuel count");
        test.assertTrue(
                loaded.getItem(WorkshopMachine.OUTPUT).is(PyrionForgeRegistries.FIREBRICK.get()),
                "Kiln NBT load lost its output");
        test.assertTrue(loaded.getItem(WorkshopMachine.OUTPUT).getCount() == 1,
                "Kiln NBT load changed its output count");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machines")
    public static void brewPotProcessesAndPersistsItsState(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.BREW_POT);
        BlockEntity blockEntity = test.getBlockEntity(position);
        test.assertTrue(blockEntity instanceof BrewPotBlockEntity,
                "placing a brew pot did not create its BlockEntity");
        BrewPotBlockEntity pot = (BrewPotBlockEntity) blockEntity;
        pot.inventory().setStackInSlot(
                BrewPotBlockEntity.SOURCE,
                new ItemStack(PyrionForgeRegistries.PYRION_CRYSTAL.get()));
        pot.inventory().setStackInSlot(
                BrewPotBlockEntity.CATALYST,
                new ItemStack(Items.GLOWSTONE_DUST));
        pot.getCapability(ForgeCapabilities.FLUID_HANDLER, null).ifPresent(handler ->
                handler.fill(
                        new net.minecraftforge.fluids.FluidStack(
                                net.minecraft.world.level.material.Fluids.WATER,
                                BrewPotBlockEntity.WATER_PER_BATCH),
                        net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE));

        for (int tick = 0; tick < BrewPotBlockEntity.BREW_TIME; tick++) {
            BrewPotBlockEntity.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), pot);
        }
        test.assertTrue(
                pot.getItem(BrewPotBlockEntity.OUTPUT).is(PyrionForgeEquipmentRegistries.PYRION_INK),
                "brew pot did not produce Pyrion Ink");
        test.assertTrue(pot.waterAmount() == 0, "brew pot did not consume one water batch");
        test.assertTrue(pot.completedBatches() == 1, "brew pot did not record one completed batch");

        CompoundTag saved = pot.saveWithoutMetadata();
        BrewPotBlockEntity loaded = new BrewPotBlockEntity(
                position, PyrionForgeMachineRegistries.BREW_POT.defaultBlockState());
        loaded.load(saved);
        test.assertTrue(
                loaded.getItem(BrewPotBlockEntity.OUTPUT).is(PyrionForgeEquipmentRegistries.PYRION_INK),
                "brew pot NBT load lost its output");
        test.assertTrue(loaded.completedBatches() == 1,
                "brew pot NBT load lost completed batch count");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machines")
    public static void brewPotSupportsPlayerInteractionAndFluidAutomation(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.BREW_POT);
        BrewPotBlockEntity pot = (BrewPotBlockEntity) test.getBlockEntity(position);
        Player player = test.makeMockPlayer();
        BlockPos absolute = test.absolutePos(position);
        player.setPos(absolute.getX() + 0.5D, absolute.getY() + 0.5D, absolute.getZ() + 1.5D);
        BlockHitResult hit = new BlockHitResult(
                Vec3.atCenterOf(absolute), Direction.NORTH, absolute, false);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        PyrionForgeMachineRegistries.BREW_POT.use(
                test.getLevel().getBlockState(absolute),
                test.getLevel(), absolute, player, InteractionHand.MAIN_HAND, hit);
        test.assertTrue(pot.waterAmount() == 1000, "water bucket interaction did not fill the brew pot");
        test.assertTrue(player.getMainHandItem().is(Items.BUCKET),
                "water bucket interaction did not return an empty bucket");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        PyrionForgeMachineRegistries.BREW_POT.use(
                test.getLevel().getBlockState(absolute),
                test.getLevel(), absolute, player, InteractionHand.MAIN_HAND, hit);
        WorkshopMachineMenu menu = new WorkshopMachineMenu(0, player.getInventory(), pot);
        player.getInventory().setItem(9, new ItemStack(PyrionForgeRegistries.PYRION_CRYSTAL.get()));
        player.getInventory().setItem(10, new ItemStack(Items.GLOWSTONE_DUST));
        menu.quickMoveStack(player, 3);
        menu.quickMoveStack(player, 4);
        test.assertTrue(!pot.getItem(BrewPotBlockEntity.SOURCE).isEmpty(),
                "Brew Pot menu did not insert the source item");
        test.assertTrue(!pot.getItem(BrewPotBlockEntity.CATALYST).isEmpty(),
                "Brew Pot menu did not insert the catalyst");

        test.assertTrue(
                pot.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).isPresent(),
                "brew pot did not expose a fluid capability for automation");
        test.assertTrue(
                pot.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).isPresent(),
                "brew pot did not expose an item capability for automation");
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
    public static void workshopMachineAccumulatesExistingOutput(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.KILN);
        WorkshopMachine machine = (WorkshopMachine) test.getBlockEntity(position);
        machine.inventory().setStackInSlot(
                WorkshopMachine.INPUT,
                new ItemStack(PyrionForgeRegistries.UNFIRED_BRICK.get(), 2));
        machine.inventory().setStackInSlot(
                WorkshopMachine.AUXILIARY,
                new ItemStack(Items.COAL, 2));
        machine.inventory().setStackInSlot(
                WorkshopMachine.OUTPUT,
                new ItemStack(PyrionForgeRegistries.FIREBRICK.get(), 3));

        for (int tick = 0; tick < machine.duration() * 2; tick++) {
            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), machine);
        }

        test.assertTrue(
                machine.getItem(WorkshopMachine.OUTPUT).is(PyrionForgeRegistries.FIREBRICK.get()),
                "machine changed the existing output item during a second batch");
        test.assertTrue(
                machine.getItem(WorkshopMachine.OUTPUT).getCount() == 5,
                "machine did not accumulate two batches onto the existing output stack");
        test.assertTrue(
                machine.completedBatches() == 2,
                "machine did not record both batches when output was prefilled");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machines")
    public static void workshopMachineProducesAndAccumulatesFromEmptyOutput(GameTestHelper test) {
        BlockPos position = BlockPos.ZERO;
        test.setBlock(position, PyrionForgeMachineRegistries.KILN);
        WorkshopMachine machine = (WorkshopMachine) test.getBlockEntity(position);
        machine.inventory().setStackInSlot(
                WorkshopMachine.INPUT,
                new ItemStack(PyrionForgeRegistries.UNFIRED_BRICK.get(), 2));
        machine.inventory().setStackInSlot(
                WorkshopMachine.AUXILIARY,
                new ItemStack(Items.COAL, 2));

        for (int tick = 0; tick < machine.duration() * 2; tick++) {
            WorkshopMachine.serverTick(
                    test.getLevel(), position, test.getLevel().getBlockState(position), machine);
        }

        ItemStack output = machine.getItem(WorkshopMachine.OUTPUT);
        test.assertTrue(
                output.is(PyrionForgeRegistries.FIREBRICK.get()),
                "machine did not create output when the output slot was empty");
        test.assertTrue(
                output.getCount() == 2,
                "machine did not accumulate consecutive batches from an empty output slot");
        test.assertTrue(
                machine.completedBatches() == 2,
                "machine did not record both consecutive batches from an empty output slot");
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

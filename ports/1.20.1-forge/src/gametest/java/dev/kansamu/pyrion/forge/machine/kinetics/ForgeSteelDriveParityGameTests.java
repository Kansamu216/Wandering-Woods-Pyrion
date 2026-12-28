package dev.kansamu.pyrion.forge.machine.kinetics;

import dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries;
import dev.kansamu.pyrion.forge.machine.SteelFurnaceBlockEntity;
import dev.kansamu.pyrion.forge.machine.WorkshopFrame;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import static dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries.*;
import static dev.kansamu.pyrion.forge.machine.WorkshopMachine.INPUT;
import static dev.kansamu.pyrion.forge.machine.WorkshopMachine.AUXILIARY;
import static dev.kansamu.pyrion.forge.machine.WorkshopMachine.OUTPUT;
import static dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.PYRION_STEEL_INGOT;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ForgeSteelDriveParityGameTests {
    private static final String BATCH = "pyrion_forge_steel_drive_parity";

    @GameTest(template = "empty", batch = BATCH)
    public static void forgeSteelDriveSurvivalRecipes(GameTestHelper test) {
        var level = test.getLevel();
        for (String name : new String[]{"drive_shaft", "gearbox", "hand_crank", "wheel_hub",
                "copper_band", "water_wheel", "sail_hub", "pyrion_blast_furnace"}) {
            var id = ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, name);
            var recipe = level.getRecipeManager().byKey(id).orElseThrow(() -> new AssertionError("Missing " + id));
            var result = recipe.getResultItem(level.registryAccess());
            test.assertTrue(!recipe.isIncomplete() && id.equals(BuiltInRegistries.ITEM.getKey(result.getItem())),
                    "Unavailable ingredient or incorrect output for " + id);
        }
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void forgeSteelDriveVerticalLimit(GameTestHelper test) {
        var level = test.getLevel();
        var base = test.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(base.west(), HAND_CRANK.defaultBlockState());
        level.setBlockAndUpdate(base, GEARBOX.defaultBlockState());
        var crank = (KineticBlockEntity) level.getBlockEntity(base.west());
        crank.crank();
        level.setBlockAndUpdate(base.above(), DRIVE_SHAFT.defaultBlockState());
        test.assertTrue(!KineticNetwork.scan(level, base.above()).running(), "Horizontal shaft bridged floors");
        var vertical = DRIVE_SHAFT.defaultBlockState().setValue(KineticBlock.VERTICAL, true);
        for (int i = 1; i <= 63; i++) level.setBlockAndUpdate(base.above(i), vertical);
        test.assertTrue(KineticNetwork.scan(level, base).status().equals("length"), "65 members ran");
        level.removeBlock(base.above(63), false);
        test.assertTrue(KineticNetwork.scan(level, base.above(62)).rpm() == 32, "64 members failed to restart");
        for (int i = 62; i >= 0; i--) level.removeBlock(base.above(i), false);
        level.removeBlock(base.west(), false);
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void forgeSteelDriveCrankWindow(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(pos, HAND_CRANK.defaultBlockState());
        level.setBlockAndUpdate(pos.east(), GEARBOX.defaultBlockState());
        level.setBlockAndUpdate(pos.east(2), DRIVE_SHAFT.defaultBlockState());
        var crank = (KineticBlockEntity) level.getBlockEntity(pos);
        var shaft = (KineticBlockEntity) level.getBlockEntity(pos.east(2));
        crank.crank();
        int angle = shaft.angle();
        KineticBlockEntity.serverTick(level, pos.east(2), shaft.getBlockState(), shaft);
        test.assertTrue(shaft.speed() == 32 && shaft.angle() == angle && KineticNetwork.scan(level, pos).supply() == 4,
                "Gearbox changed phase or shaft advanced twice");
        crank.crank(true);
        test.assertTrue(shaft.speed() == -32, "Reverse crank failed");
        test.runAfterDelay(9, () -> test.assertTrue(shaft.powered(), "Crank expired early"));
        test.runAfterDelay(10, () -> {
            test.assertTrue(!shaft.powered() && shaft.speed() == 0, "Crank exceeded ten ticks");
            for (int i = 0; i < 3; i++) level.removeBlock(pos.east(i), false);
            test.succeed();
        });
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void forgeSteelDriveWheelTorque(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(0, 3, 0));
        var falling = Fluids.FLOWING_WATER.getFlowing(8, true).createLegacyBlock();
        level.setBlockAndUpdate(pos, WATER_WHEEL.defaultBlockState());
        level.setBlockAndUpdate(pos.south(), Blocks.LAVA.defaultBlockState());
        test.assertTrue(!KineticNetwork.scan(level, pos).running(), "Lava drove wheel");
        level.setBlockAndUpdate(pos.south(), Blocks.WATER.defaultBlockState());
        test.assertTrue(!KineticNetwork.scan(level, pos).running(), "Still water drove wheel");
        level.setBlockAndUpdate(pos.south(), falling);
        var line = KineticNetwork.scan(level, pos);
        test.assertTrue(line.supply() == 16 && line.rpm() == 32, "Wrong falling water torque");
        level.setBlockAndUpdate(pos.south(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos.north(), falling);
        test.assertTrue(KineticNetwork.scan(level, pos).rpm() == -32, "Flow did not reverse");
        level.setBlockAndUpdate(pos.above(), Blocks.STONE.defaultBlockState());
        test.assertTrue(KineticNetwork.scan(level, pos).status().equals("blocked"), "Obstructed rim ran");
        level.removeBlock(pos.above(), false);
        level.setBlockAndUpdate(pos.north(), Blocks.AIR.defaultBlockState());
        test.assertTrue(!KineticNetwork.scan(level, pos).running(), "Dry wheel ran");
        level.removeBlock(pos, false);
        test.succeed();
    }

    @GameTest(template = "empty", batch = BATCH)
    public static void forgeSteelDriveSplitLoad(GameTestHelper test) {
        var level = test.getLevel();
        var socket = test.absolutePos(new BlockPos(0, 2, 0));
        level.setBlockAndUpdate(socket, DRIVE_SHAFT.defaultBlockState());
        level.setBlockAndUpdate(socket.west(), HAND_CRANK.defaultBlockState());
        var crank = (KineticBlockEntity) level.getBlockEntity(socket.west());
        var furnace = place(test, socket.east(2), Direction.NORTH);
        furnace.inventory().setStackInSlot(INPUT, new ItemStack(Items.IRON_INGOT));
        furnace.inventory().setStackInSlot(AUXILIARY, new ItemStack(Items.COAL));
        furnace.fluidHandler().fill(new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), 125),
                IFluidHandler.FluidAction.EXECUTE);
        crank.crank();
        tick(furnace);
        test.assertTrue(furnace.progress() == 1, "Crank failed to drive furnace via shaft");
        var second = place(test, socket.north(2), Direction.WEST);
        var line = KineticNetwork.scan(level, socket);
        tick(furnace);
        test.assertTrue(line.overloaded() && line.load() == 8 && line.supply() == 4
                && furnace.progress() == 1 && furnace.fluidAmount() == 125, "Overload consumed a batch");
        level.setBlockAndUpdate(socket.west(2), HAND_CRANK.defaultBlockState());
        var assist = (KineticBlockEntity) level.getBlockEntity(socket.west(2));
        assist.crank(true);
        test.assertTrue(KineticNetwork.scan(level, socket).status().equals("conflict"), "Opposing sources ran");
        assist.crank();
        tick(furnace);
        test.assertTrue(furnace.progress() == 2 && KineticNetwork.scan(level, socket).supply() == 8,
                "Aligned sources did not share load");
        level.removeBlock(socket.west(2), false);
        level.removeBlock(second.getBlockPos(), false);
        tick(furnace);
        test.assertTrue(furnace.progress() == 3 && KineticNetwork.scan(level, socket).load() == 4,
                "Detached furnace retained load");
        level.setBlockAndUpdate(socket.west(), WATER_WHEEL.defaultBlockState());
        level.setBlockAndUpdate(socket.west().south(), Fluids.FLOWING_WATER.getFlowing(8, true).createLegacyBlock());
        tick(furnace);
        test.assertTrue(furnace.progress() == 4, "Wheel did not resume steel batch");
        level.setBlockAndUpdate(socket.west().south(), Blocks.AIR.defaultBlockState());
        tick(furnace);
        test.assertTrue(furnace.progress() == 4, "Dry wheel advanced steel batch");
        level.setBlockAndUpdate(socket.west().south(), Fluids.FLOWING_WATER.getFlowing(8, true).createLegacyBlock());
        for (int i = 4; i < 120; i++) tick(furnace);
        test.assertTrue(furnace.completedBatches() == 1 && furnace.getItem(OUTPUT).is(PYRION_STEEL_INGOT)
                && furnace.fluidAmount() == 0, "Wheel failed to finish the paused batch");
        level.setBlockAndUpdate(socket.west().south(), Blocks.AIR.defaultBlockState());
        level.removeBlock(socket.west(), false);
        level.removeBlock(socket, false);
        level.removeBlock(furnace.getBlockPos(), false);
        test.succeed();
    }

    private static SteelFurnaceBlockEntity place(GameTestHelper test, BlockPos root, Direction front) {
        var level = test.getLevel();
        var state = PYRION_BLAST_FURNACE.defaultBlockState().setValue(WorkshopFrame.FACING, front);
        level.setBlockAndUpdate(root, state);
        PYRION_BLAST_FURNACE.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        return (SteelFurnaceBlockEntity) level.getBlockEntity(root);
    }

    private static void tick(SteelFurnaceBlockEntity furnace) {
        var state = furnace.getBlockState();
        var level = furnace.getLevel();
        state.getTicker(level, PYRION_BLAST_FURNACE_BLOCK_ENTITY).tick(level, furnace.getBlockPos(), state, furnace);
    }
}

package dev.kansamu.pyrion.forge.machine;

import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.forge.TankBlockEntity;
import dev.kansamu.pyrion.forge.machine.kinetics.KineticBlockEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static dev.kansamu.pyrion.forge.PyrionForgeMachineRegistries.*;
import static dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.PYRION_STEEL_INGOT;
import static dev.kansamu.pyrion.forge.machine.WorkshopMachine.*;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class KilnSupplyGameTests {
    private static KilnBlockEntity kiln(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        level.setBlockAndUpdate(pos, KILN_CORE.defaultBlockState());
        var kiln = (KilnBlockEntity) level.getBlockEntity(pos);
        var ore = new SimpleContainer(new ItemStack(PyrionForgeRegistries.RAW_PYRION.get()));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, ore, level).orElseThrow();
        var crystal = recipe.assemble(ore, level.registryAccess());
        test.assertTrue(crystal.is(PyrionForgeRegistries.PYRION_CRYSTAL.get()), "Raw ore must smelt to a crystal");
        test.assertTrue(kiln.inventory().insertItem(INPUT, crystal.copyWithCount(2), false).isEmpty()
                && kiln.inventory().insertItem(AUXILIARY, new ItemStack(Items.COAL), false).isEmpty(), "Kiln inputs");
        return kiln;
    }

    private static void run(KilnBlockEntity kiln, int ticks) {
        for (int i = 0; i < ticks; i++)
            serverTick(kiln.getLevel(), kiln.getBlockPos(), kiln.getBlockState(), kiln);
    }

    @GameTest(template = "empty", batch = "kiln_delivery")
    public static void blockedTankAndReload(GameTestHelper test) {
        var pos = test.absolutePos(new BlockPos(1, 2, 1));
        var kiln = kiln(test, pos);
        run(kiln, 110);
        test.assertTrue(kiln.getItem(AUXILIARY).is(Items.COAL) && kiln.progress() == 0, "Disconnected kiln burnt fuel");
        test.getLevel().setBlockAndUpdate(pos.east(), PyrionForgeRegistries.TANK.get().defaultBlockState());
        var tank = (TankBlockEntity) test.getLevel().getBlockEntity(pos.east());
        run(kiln, 60);
        kiln.load(kiln.saveWithoutMetadata());
        run(kiln, 40);
        test.assertTrue(tank.fluidAmount() == 250 && kiln.completedBatches() == 1, "Missing first batch after reload");
        tank.setFluid(tank.fluidId(), 4000);
        run(kiln, 100);
        test.assertTrue(kiln.getItem(INPUT).getCount() == 1 && kiln.progress() == 0, "Consumed a blocked crystal");
        tank.setFluid(tank.fluidId(), 3900);
        run(kiln, 100);
        test.assertTrue(tank.fluidAmount() == 4000 && kiln.fluidAmount() == 150, "Lost partial batch");
        kiln.load(kiln.saveWithoutMetadata());
        tank.setFluid(tank.fluidId(), 0);
        run(kiln, 4);
        test.assertTrue(tank.fluidAmount() == 150 && kiln.fluidAmount() == 0, "Lost or duplicated residue");
        test.succeed();
    }

    @GameTest(template = "empty", batch = "kiln_to_steel")
    public static void oreToSteelThroughTank(GameTestHelper test) {
        var level = test.getLevel();
        var root = test.absolutePos(new BlockPos(1, 2, 1));
        var state = PYRION_BLAST_FURNACE.defaultBlockState().setValue(WorkshopFrame.FACING, Direction.NORTH);
        level.setBlockAndUpdate(root, state);
        PYRION_BLAST_FURNACE.setPlacedBy(level, root, state, null, ItemStack.EMPTY);
        var furnace = (SteelFurnaceBlockEntity) level.getBlockEntity(root);
        var port = SteelFurnaceBlock.location(root, Direction.NORTH, SteelFurnaceBlock.PORT);
        level.setBlockAndUpdate(port.east(), PyrionForgeRegistries.TANK.get().defaultBlockState());
        var tank = (TankBlockEntity) level.getBlockEntity(port.east());
        var kiln = kiln(test, port.east(2));
        run(kiln, 100);
        test.assertTrue(tank.fluidAmount() == 250, "No fuel arrived at furnace tank");
        var motor = root.west(2);
        level.setBlockAndUpdate(motor, HAND_CRANK.defaultBlockState());
        var crank = (KineticBlockEntity) level.getBlockEntity(motor);
        furnace.inventory().insertItem(INPUT, new ItemStack(Items.IRON_INGOT, 2), false);
        furnace.inventory().insertItem(AUXILIARY, new ItemStack(Items.COAL, 2), false);
        for (int i = 0; i < 250; i++) {
            if (i % 10 == 0) crank.crank();
            KineticBlockEntity.serverTick(level, motor, crank.getBlockState(), crank);
            SteelFurnaceBlockEntity.tick(level, root, furnace.getBlockState(), furnace);
        }
        test.assertTrue(furnace.getItem(OUTPUT).is(PYRION_STEEL_INGOT) && furnace.getItem(OUTPUT).getCount() == 2
                && tank.fluidAmount() == 0 && furnace.fluidAmount() == 0, "One crystal must fund exactly two ingots");
        test.succeed();
    }
}

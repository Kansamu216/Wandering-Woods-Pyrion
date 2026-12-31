package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Pyrion.ID)
@PrefixGameTestTemplate(false)
public final class CookeryHeatGameTest {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("kaleidoscope_cookery", path);
    }

    // Use the optional mod's live block entity, including its 23-tick heating cadence.
    @GameTest(template = "kiln_test", timeoutTicks = 650)
    public static void ventBrewsForestTea(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("kaleidoscope_cookery")) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        var pot = BuiltInRegistries.BLOCK.getOptional(id("teapot")).orElseThrow();
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, pot.defaultBlockState());
        var kettle = level.getBlockEntity(pos);
        var api = kettle.getClass();
        var status = api.getMethod("getStatus");
        var timer = api.getMethod("getCurrentTick");
        var result = api.getMethod("getResult");
        test.assertTrue((boolean)api.getMethod("receiveDripstoneFluid", Fluid.class).invoke(kettle, Fluids.WATER),
                "No water in kettle");
        var port = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        var flowers = new ItemStack(BuiltInRegistries.ITEM.getOptional(Pyrion.id("peach_bell")).orElseThrow(), 2);
        test.assertTrue(port != null && port.insertItem(0, flowers, true).getCount() == 1
                && port.getStackInSlot(0).isEmpty() && port.insertItem(0, flowers, false).getCount() == 1
                && port.insertItem(0, flowers, false).getCount() == 2, "Tea input must accept only one flower");
        int initial = (int) timer.invoke(kettle);
        test.runAfterDelay(46, () -> {
            try {
                test.assertTrue((int)timer.invoke(kettle) == initial, "Kettle heated on stone");
                level.setBlockAndUpdate(pos.below(), HorizonMaterials.STEAM_VENT.get().defaultBlockState());
            } catch (ReflectiveOperationException e) { test.fail(e.toString()); }
        });
        test.runAfterDelay(600, () -> {
            try {
                var tea = (ItemStack)result.invoke(kettle);
                // The recipe displays one cup. Cookery's TeapotRecipe.assemble makes twelve per pot.
                test.assertTrue((int)status.invoke(kettle) == 2 && tea.getCount() == 12
                        && tea.is(BuiltInRegistries.ITEM.getOptional(id("flower_tea")).orElseThrow()),
                        "Expected finished flower tea over vent, got " + tea + " status " + status.invoke(kettle));
                test.succeed();
            } catch (ReflectiveOperationException e) { test.fail(e.toString()); }
        });
    }
}

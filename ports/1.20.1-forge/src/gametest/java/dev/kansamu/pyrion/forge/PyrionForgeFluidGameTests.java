package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeFluidGameTests {
    private PyrionForgeFluidGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_fluid")
    public static void pyrionFluidCapabilitySupportsSimulationAndExecution(GameTestHelper test) {
        var handler = PyrionForgeCapabilities.createTankHandler(() -> {
        });
        FluidStack pyrion = new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), 1000);

        int simulatedFill = handler.fill(pyrion, IFluidHandler.FluidAction.SIMULATE);
        test.assertTrue(simulatedFill == 1000, "Pyrion fluid simulation did not accept 1000 mB");
        test.assertTrue(handler.getFluidAmount() == 0, "Simulation changed the fluid amount");

        int executedFill = handler.fill(pyrion, IFluidHandler.FluidAction.EXECUTE);
        test.assertTrue(executedFill == 1000, "Pyrion fluid execution did not accept 1000 mB");
        test.assertTrue(handler.getFluid().getFluid() == PyrionForgeFluidRegistries.PYRION.get(),
                "Tank stored the wrong fluid");

        int simulatedDrain = handler.drain(250, IFluidHandler.FluidAction.SIMULATE).getAmount();
        test.assertTrue(simulatedDrain == 250, "Pyrion fluid simulation drain was incorrect");
        test.assertTrue(handler.getFluidAmount() == 1000, "Simulation drain changed the fluid amount");
        test.succeed();
    }
}

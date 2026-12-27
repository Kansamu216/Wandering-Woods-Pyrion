package dev.kansamu.pyrion.forge;

import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;

import java.util.Objects;

/**
 * Forge capability helpers for the port's machine block entities.
 */
public final class PyrionForgeCapabilities {
    public static final int TANK_CAPACITY = 4_000;
    public static final Fluid TANK_FLUID = Fluids.WATER;

    public static boolean isAcceptedFluid(Fluid fluid) {
        return fluid == TANK_FLUID || fluid == PyrionForgeFluidRegistries.PYRION.get();
    }

    public static TankFluidHandler createTankHandler(Runnable contentsChanged) {
        return new TankFluidHandler(contentsChanged);
    }

    public static final class TankFluidHandler extends FluidTank {
        private final Runnable contentsChanged;

        private TankFluidHandler(Runnable contentsChanged) {
            super(TANK_CAPACITY, stack -> isAcceptedFluid(stack.getFluid()));
            this.contentsChanged = Objects.requireNonNull(contentsChanged);
        }

        @Override
        protected void onContentsChanged() {
            contentsChanged.run();
        }

        public void setStoredFluid(FluidStack stack) {
            if (stack.isEmpty() || !isFluidValid(stack)) {
                setFluid(FluidStack.EMPTY);
                return;
            }
            setFluid(new FluidStack(stack, Math.min(getCapacity(), stack.getAmount())));
        }
    }

    private PyrionForgeCapabilities() {
    }
}

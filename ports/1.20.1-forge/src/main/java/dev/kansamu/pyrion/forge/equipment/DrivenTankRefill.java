package dev.kansamu.pyrion.forge.equipment;

import dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries;
import dev.kansamu.pyrion.forge.TankBlockEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID)
public final class DrivenTankRefill {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTank(PlayerInteractEvent.RightClickBlock event) {
        var stack = event.getItemStack();
        var level = event.getLevel();
        if (event.getEntity().isSpectator() || event.getUseBlock() == Event.Result.DENY
                || event.getUseItem() == Event.Result.DENY || !ForgeEquipmentState.canUse(stack)
                || !level.mayInteract(event.getEntity(), event.getPos())
                || !(level.getBlockEntity(event.getPos()) instanceof TankBlockEntity tank)) return;
        if (!level.isClientSide) {
            tank.getCapability(ForgeCapabilities.FLUID_HANDLER).ifPresent(source -> transfer(level, stack, source));
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
    }

    static void transfer(Level level, ItemStack stack, IFluidHandler source) {
        if (level.isClientSide || !ForgeEquipmentState.canUse(stack)) return;
        int space = ForgeEquipmentState.read(stack).charge().freeCapacity();
        if (space <= 0) return;
        var request = new FluidStack(PyrionForgeFluidRegistries.PYRION.get(), space);
        var taken = source.drain(request, IFluidHandler.FluidAction.EXECUTE);
        if (!taken.isEmpty()) ForgeEquipmentState.refill(level, stack, taken.getAmount());
    }
}

package dev.kansamu.pyrion.forge.research.flask;

import dev.kansamu.pyrion.forge.PyrionForgeFluidRegistries;
import dev.kansamu.pyrion.forge.TankBlockEntity;
import dev.kansamu.pyrion.forge.alchemy.FieldFlask;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fluids.capability.templates.FluidHandlerItemStack;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = PyrionIds.MOD_ID)
public final class ResearchFieldFlask extends FieldFlask {
    private static final int CAPACITY = 1000;

    public ResearchFieldFlask() {
        super(0);
    }

    private static final class Reservoir extends FluidHandlerItemStack {
        Reservoir(ItemStack stack) {
            super(stack, CAPACITY);
        }

        @Override public boolean isFluidValid(int tank, FluidStack fluid) {
            return tank == 0 && fluid.getFluid() == PyrionForgeFluidRegistries.PYRION.get() && !fluid.hasTag();
        }

        @Override public boolean canFillFluidType(FluidStack fluid) {
            return isFluidValid(0, fluid);
        }

        @Override public FluidStack getFluid() {
            var stored = super.getFluid();
            return !stored.isEmpty() && stored.getAmount() <= CAPACITY && isFluidValid(0, stored)
                    ? stored : FluidStack.EMPTY;
        }
    }

    @Override public ICapabilityProvider initCapabilities(ItemStack stack, CompoundTag nbt) {
        return new Reservoir(stack);
    }

    /** Execute only on a staged copy. A partial drain must never count as a dose. */
    public static boolean drainDose(ItemStack stack, int amount, FluidAction action) {
        if (!(stack.getItem() instanceof ResearchFieldFlask) || stack.getCount() != 1) return false;
        var flask = new Reservoir(stack);
        if (amount <= 0 || flask.getFluid().getAmount() < amount) return false;
        return flask.drain(amount, action).getAmount() == amount;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTank(PlayerInteractEvent.RightClickBlock event) {
        var stack = event.getItemStack();
        var player = event.getEntity();
        var level = event.getLevel();
        if (!(stack.getItem() instanceof ResearchFieldFlask) || player.isSpectator()
                || event.getUseBlock() == Event.Result.DENY || event.getUseItem() == Event.Result.DENY
                || !level.mayInteract(player, event.getPos())
                || !(level.getBlockEntity(event.getPos()) instanceof TankBlockEntity tank)) return;
        if (!level.isClientSide) {
            tank.getCapability(ForgeCapabilities.FLUID_HANDLER).ifPresent(port -> {
                var flask = new Reservoir(stack);
                if (player.isShiftKeyDown()) FluidUtil.tryFluidTransfer(port, flask, CAPACITY, true);
                else FluidUtil.tryFluidTransfer(flask, port, CAPACITY, true);
            });
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
    }

    private static int amount(ItemStack stack) {
        return new Reservoir(stack).getFluid().getAmount();
    }

    @Override public boolean isBarVisible(ItemStack stack) { return amount(stack) > 0; }
    @Override public int getBarWidth(ItemStack stack) { return Math.max(1, Math.round(13f * amount(stack) / CAPACITY)); }
    @Override public int getBarColor(ItemStack stack) { return 0xE86876; }

    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatableWithFallback("pyrion.armor.amount", "%s / %s mB", amount(stack), CAPACITY));
    }

    // Preserve the port's FieldFlask type without inheriting the disposable tonic behavior.
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) { return stack; }
    @Override public int getUseDuration(ItemStack stack) { return 0; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.NONE; }
}

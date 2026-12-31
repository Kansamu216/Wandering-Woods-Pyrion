package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;

final class FieldFlask extends Item {
    static final int CAPACITY = 1000;
    private static final List<EquipmentSlot> PRIORITY = List.of(
            EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.FEET, EquipmentSlot.LEGS);

    FieldFlask() { super(new Properties().stacksTo(1)); }

    static final class Reservoir extends FluidHandlerItemStack {
        Reservoir(ItemStack stack) { super(Pyrion.FLASK_CONTENT, stack, CAPACITY); }

        @Override public boolean isFluidValid(int tank, FluidStack fluid) {
            return tank == 0 && FluidStack.isSameFluidSameComponents(fluid, new FluidStack(Pyrion.SOURCE.get(), 1));
        }

        @Override public boolean canFillFluidType(FluidStack fluid) { return isFluidValid(0, fluid); }
    }

    static int amount(ItemStack stack) {
        return stack.getOrDefault(Pyrion.FLASK_CONTENT.get(), SimpleFluidContent.EMPTY).getAmount();
    }

    private static Component gauge(ItemStack stack) {
        return Component.translatable("pyrion.armor.amount", amount(stack), CAPACITY);
    }

    @Override public boolean isBarVisible(ItemStack stack) { return amount(stack) > 0; }
    @Override public int getBarWidth(ItemStack stack) { return Math.max(1, Math.round(13f * amount(stack) / CAPACITY)); }
    @Override public int getBarColor(ItemStack stack) { return 0xE86876; }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> text, TooltipFlag flag) {
        text.add(gauge(stack));
        text.add(Component.translatable("pyrion.flask.tank"));
        text.add(Component.translatable("pyrion.flask.use"));
    }

    static void transfer(Player player, ItemStack stack, IFluidHandler tank) {
        var flask = new Reservoir(stack);
        var moved = player.isShiftKeyDown() ? FluidUtil.tryFluidTransfer(tank, flask, CAPACITY, true)
                : FluidUtil.tryFluidTransfer(flask, tank, CAPACITY, true);
        if (!moved.isEmpty() && PyrionSounds.ready(player, PyrionSounds.GEAR_FLASK.get(), 15)) {
            player.level().playSound(null, player.blockPosition(), PyrionSounds.GEAR_FLASK.get(),
                    SoundSource.PLAYERS, .58f, player.isShiftKeyDown() ? .9f : 1.1f);
        }
    }

    static void drawOnTable(Player player, ResearchPiece piece, Tank tank) {
        var flask = new Reservoir(piece.sample.copy());
        var moved = FluidUtil.tryFluidTransfer(flask, tank.playerPort(player), CAPACITY, true);
        if (moved.isEmpty()) return;
        piece.top.transmute(piece, flask.getContainer());
        sound(player);
    }

    private static void sound(Player player) {
        player.level().playSound(null, player.blockPosition(), PyrionSounds.GEAR_REFILL.get(), SoundSource.PLAYERS, .65f, 1.15f);
    }

    // A deliberate tank refill can service the worn set without moving armour into inventory.
    // Only the held item may withdraw from the manually reserved flask.
    static boolean service(Player player, ItemStack held, Tank tank) {
        if (player.isSpectator() || !GearCharge.accepts(held)) return false;
        int before = GearCharge.stored(held);
        GearCharge.refill(held, tank.playerPort(player));
        boolean moved = GearCharge.stored(held) > before;
        if (!player.isShiftKeyDown() || player.isFakePlayer()) return moved;
        for (int i = 0; i < PRIORITY.size(); i++) {
            var piece = refillTarget(player, ItemStack.EMPTY);
            if (piece.isEmpty() || GearCharge.stored(piece) >= GearCharge.capacity(piece)) break;
            int prior = GearCharge.stored(piece);
            GearCharge.refill(piece, tank.port());
            if (GearCharge.stored(piece) == prior) break;
            moved = true;
        }
        return moved;
    }

    private static ItemStack refillTarget(Player player, ItemStack other) {
        boolean heldGear = GearCharge.accepts(other);
        if (heldGear && GearCharge.stored(other) < GearCharge.capacity(other)) return other;
        // Keep one full item for the existing "full" hint when no target has room.
        ItemStack target = heldGear ? other : ItemStack.EMPTY;
        int least = Integer.MAX_VALUE;
        for (var slot : PRIORITY) {
            var piece = player.getItemBySlot(slot);
            if (!(piece.getItem() instanceof PyrionArmor armor) || armor.getEquipmentSlot() != slot) continue;
            int current = GearCharge.stored(piece);
            if (target.isEmpty()) target = piece;
            if (current < GearCharge.capacity(piece) && current < least) {
                target = piece;
                least = current;
            }
        }
        return target;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var flask = player.getItemInHand(hand);
        if (!level.isClientSide && !player.getCooldowns().isOnCooldown(this)) {
            var other = hand == InteractionHand.MAIN_HAND ? player.getOffhandItem() : player.getMainHandItem();
            var piece = refillTarget(player, other);
            if (piece.isEmpty()) {
                WorkshopReading.note(player, this, player.blockPosition(), Component.translatable("pyrion.flask.no_armor"));
            } else if (amount(flask) == 0) {
                WorkshopReading.note(player, this, player.blockPosition(), Component.translatable("pyrion.flask.empty"));
            } else if (GearCharge.stored(piece) >= GearCharge.capacity(piece)) {
                WorkshopReading.note(player, this, player.blockPosition(), Component.translatable("pyrion.flask.full"));
            } else {
                int before = amount(flask);
                GearCharge.refill(piece, new Reservoir(flask));
                if (amount(flask) < before) {
                    sound(player);
                    player.getCooldowns().addCooldown(this, 15);
                }
            }
        }
        return InteractionResultHolder.sidedSuccess(flask, level.isClientSide);
    }
}

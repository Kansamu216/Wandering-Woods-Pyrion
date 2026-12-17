package dev.kansamu.pyrion;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

@EventBusSubscriber(modid = Pyrion.ID)
final class WoodlandCurio extends Item implements ICurioItem {
    private static final AttributeModifier SOFT_LANDING = new AttributeModifier(
            Pyrion.id("wind_pendant"), 5, AttributeModifier.Operation.ADD_VALUE);
    private static final AttributeModifier STRIDE = new AttributeModifier(
            Pyrion.id("wind_pendant"), .12, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final AttributeModifier TEMPO = new AttributeModifier(
            Pyrion.id("ring_iron_cuff"), .15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    WoodlandCurio() { super(new Item.Properties().stacksTo(1)); }

    static boolean wearing(Player player, Item curio) {
        // Item lookups cache misses for the whole tick, even across an equipment change.
        return CuriosApi.getCuriosInventory(player).filter(slots -> slots.isEquipped(stack -> stack.is(curio))).isPresent();
    }

    @Override public boolean canEquipFromUse(SlotContext slot, ItemStack stack) { return true; }

    @Override public Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(
            SlotContext slot, ResourceLocation id, ItemStack stack) {
        if (this == Pyrion.WIND_PENDANT.get()) {
            return ImmutableMultimap.of(Attributes.SAFE_FALL_DISTANCE, SOFT_LANDING, Attributes.MOVEMENT_SPEED, STRIDE);
        }
        if (this == Pyrion.RING_IRON_CUFF.get()) return ImmutableMultimap.of(Attributes.ATTACK_SPEED, TEMPO);
        return ImmutableMultimap.of();
    }

    @SubscribeEvent
    static void onWounded(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide
                || !player.isAlive() || event.getNewDamage() <= 0 || player.getHealth() > player.getMaxHealth() * .4f) return;
        var pendant = Pyrion.ANTLER_PENDANT.get();
        if (player.getCooldowns().isOnCooldown(pendant) || !wearing(player, pendant)) return;
        player.getCooldowns().addCooldown(pendant, 1200);
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160, 1, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, false, false));
        player.level().playSound(null, player.blockPosition(), PyrionSounds.STAG_BLOOM.get(), SoundSource.PLAYERS, .45f, 1.3f);
    }

    static void onPerfectBlock(Player player) {
        var cuff = Pyrion.RING_IRON_CUFF.get();
        if (player.getHealth() >= player.getMaxHealth() || player.getCooldowns().isOnCooldown(cuff)
                || !wearing(player, cuff)) return;
        player.getCooldowns().addCooldown(cuff, 160);
        player.heal(4);
    }

    private static boolean mining(Player player, ItemStack tool, BlockState block) {
        return !player.isCreative() && !player.isSpectator() && block.is(BlockTags.MINEABLE_WITH_PICKAXE)
                && tool.is(ItemTags.PICKAXES) && tool.isCorrectToolForDrops(block)
                && wearing(player, Pyrion.AMBER_BRACELET.get());
    }

    @SubscribeEvent
    static void mine(PlayerEvent.BreakSpeed event) {
        var player = event.getEntity();
        if (mining(player, player.getMainHandItem(), event.getState())) {
            event.setNewSpeed(event.getNewSpeed() * 1.35f);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void gather(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof Player player) || player.isShiftKeyDown()
                || !mining(player, event.getTool(), event.getState())) return;
        // Move the original drops before spawning. Ownership, loot modifiers and full inventories still apply.
        for (var drop : event.getDrops()) {
            drop.setPos(player.position());
            drop.setDeltaMovement(0, 0, 0);
            drop.setNoPickUpDelay();
        }
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> text, TooltipFlag flag) {
        // Curios already displays the safe fall attribute on the wooden pendant.
        if (this != Pyrion.WIND_PENDANT.get()) {
            text.add(Component.translatable(getDescriptionId() + ".effect").withStyle(ChatFormatting.GRAY));
        }
    }
}

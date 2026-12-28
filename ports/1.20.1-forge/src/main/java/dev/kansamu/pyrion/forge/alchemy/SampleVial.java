package dev.kansamu.pyrion.forge.alchemy;

import dev.kansamu.pyrion.forge.PyrionForgeRegistries;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class SampleVial extends Item {
    private final MobEffectInstance effect;

    public SampleVial(MobEffectInstance effect) {
        super(new Item.Properties().stacksTo(16));
        this.effect = effect;
    }

    public static SampleVial glow() {
        return new SampleVial(new MobEffectInstance(MobEffects.NIGHT_VISION, 1200));
    }

    public static SampleVial tide() {
        return new SampleVial(new MobEffectInstance(MobEffects.WATER_BREATHING, 900));
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return new ItemStack(PyrionForgeRegistries.SEALED_VIAL.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatableWithFallback(getDescriptionId() + ".effect", "%s (%s s)",
                Component.translatable(effect.getEffect().getDescriptionId()), effect.getDuration() / 20));
    }

    static void open(Player player, InteractionHand hand, int cooldown, String sound) {
        ItemStack held = player.getItemInHand(hand);
        Item item = held.getItem();
        if (!player.getAbilities().instabuild) {
            player.setItemInHand(hand, ItemUtils.createFilledResult(held, player,
                    new ItemStack(PyrionForgeRegistries.SEALED_VIAL.get())));
        }
        player.getCooldowns().addCooldown(item, cooldown);
        player.level().playSound(null, player.blockPosition(), SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, sound)), SoundSource.PLAYERS, .52F, 1F);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSpectator() || player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.pass(stack);
        }
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!player.addEffect(new MobEffectInstance(effect))) return InteractionResultHolder.fail(stack);
        open(player, hand, 30, "brew.drink");
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }
}

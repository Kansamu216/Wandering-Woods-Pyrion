package dev.kansamu.pyrion.forge.alchemy;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public class SampleVial extends Item {
    private final MobEffectInstance effect;

    public SampleVial(MobEffectInstance effect) {
        super(new Item.Properties().stacksTo(16));
        this.effect = effect;
    }

    public static SampleVial glow() {
        return new SampleVial(new MobEffectInstance(MobEffects.GLOWING, 20 * 45, 0, false, true));
    }

    public static SampleVial tide() {
        return new SampleVial(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 20 * 45, 0, false, true));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        entity.addEffect(new MobEffectInstance(effect));
        if (entity instanceof Player player && !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 24;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }
}

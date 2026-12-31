package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A short swim call. A deliberate second-hand offering carries one extra effect to nearby divers. */
final class TideConch extends Item {
    private static final int OFFERING_TICKS = 900;

    TideConch() { super(new Properties().stacksTo(1).rarity(Rarity.RARE)); }

    static Holder<MobEffect> offering(ItemStack stack) {
        if (stack.is(Pyrion.TWIN_CREST.get())) return MobEffects.WATER_BREATHING;
        if (stack.is(Pyrion.SLUICE_PIN.get())) return MobEffects.DIG_SPEED;
        if (stack.is(Pyrion.STORM_BARB.get())) return MobEffects.NIGHT_VISION;
        return null;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var held = player.getItemInHand(hand);
        if (!player.isInWaterOrBubble() || player.isSpectator() || player.getCooldowns().isOnCooldown(this))
            return InteractionResultHolder.fail(held);
        if (level instanceof ServerLevel server) {
            var item = player.getOffhandItem();
            var extra = hand == InteractionHand.MAIN_HAND && player.isShiftKeyDown() ? offering(item) : null;
            boolean spent = sound(player, extra);
            for (var diver : server.players()) {
                if (diver != player && diver.isAlive() && diver.isInWaterOrBubble() && !diver.isSpectator()
                        && diver.distanceToSqr(player) <= 64 && player.hasLineOfSight(diver)) spent |= sound(diver, extra);
            }
            if (spent && !player.hasInfiniteMaterials()) item.shrink(1);
            player.getCooldowns().addCooldown(this, 20 * 30);
            BreathGarden.guide(server, player);
            server.playSound(null, player.blockPosition(), AudioBank.get("under.conch"), SoundSource.PLAYERS, .86f, 1);
            server.sendParticles(ParticleTypes.NAUTILUS, player.getX(), player.getY() + .6, player.getZ(),
                    26, .8, .45, .8, .25);
        }
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
    }

    private static boolean sound(Player diver, Holder<MobEffect> effect) {
        diver.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 240, 0, false, false));
        if (effect == null) return false;
        var current = diver.getEffect(effect);
        if (current != null && (current.getAmplifier() > 0 || !current.endsWithin(OFFERING_TICKS - 1))) return false;
        return diver.addEffect(new MobEffectInstance(effect, OFFERING_TICKS, 0, false, false));
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("pyrion.conch.call"));
        lines.add(Component.translatable("pyrion.conch.garden"));
        lines.add(Component.translatable("pyrion.conch.offer"));
    }
}

package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.registries.DeferredItem;

final class PyrionShield extends ShieldItem {
    static final DeferredItem<PyrionShield> STEEL = Pyrion.ITEMS.register("pyrion_steel_shield", () -> new PyrionShield(600));
    static final DeferredItem<PyrionShield> DRIVEN = Pyrion.ITEMS.register("driven_shield", () -> new PyrionShield(896));
    static final int RECOIL_COST = 25;

    private PyrionShield(int durability) {
        super(new Properties().durability(durability));
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PyrionShield::block);
    }

    @Override public boolean isValidRepairItem(ItemStack shield, ItemStack repair) {
        return repair.is(SteelGear.INGOT.get());
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("pyrion.shield.timing"));
        if (stack.is(DRIVEN.get())) {
            lines.add(GearCharge.readout(stack));
            lines.add(Component.translatable("pyrion.shield.recoil", RECOIL_COST));
            GearModule.describe(stack, lines);
            lines.add(Component.translatable("pyrion.armor.refill"));
        }
    }

    // The hit travels with this one hurt call, even for simultaneous attacks or nested damage events.
    private static final class Strike extends DamageSource {
        final BossBalance.Hit hit;
        final BossBalance balance;
        final boolean waterBlade;

        Strike(DamageSource source, BossBalance.Hit hit, BossBalance balance) {
            super(source.typeHolder(), source.getDirectEntity(), source.getEntity(), source.sourcePositionRaw());
            this.hit = hit;
            this.balance = balance;
            this.waterBlade = source instanceof LossaDuet.BladeDamage && hit==BossBalance.Hit.NORMAL;
        }
    }

    static boolean strike(LivingEntity victim, DamageSource source, float damage, BossBalance.Hit hit, BossBalance balance) {
        return strike(victim, source, damage, hit, balance, false);
    }

    // A discrete impact is consumed by the encounter before the dodge check.
    // Persistent arena hazards must still force movement.
    static boolean strike(LivingEntity victim, DamageSource source, float damage, BossBalance.Hit hit,
                          BossBalance balance, boolean pulse) {
        if (victim instanceof Player player && BossCombat.avoided(player, hit, pulse)) return false;
        return victim.hurt(new Strike(source, hit, balance), damage);
    }

    private static void block(LivingShieldBlockEvent event) {
        var source = event.getDamageSource();
        if (source instanceof Strike strike && strike.hit == BossBalance.Hit.UNBLOCKABLE) {
            event.setBlocked(false);
            return;
        }
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide
                || !player.isUsingItem() || !(player.getUseItem().getItem() instanceof PyrionShield)
                || player.getTicksUsingItem() >= EFFECTIVE_BLOCK_DELAY || !facesAttack(player, source)) return;

        // Vanilla takes over from tick 5. Resolve the opening frames here, before durability and knockback.
        event.setBlocked(true);
        event.setShieldDamage(0);
        var shield = player.getUseItem();
        boolean melee = source.getDirectEntity() instanceof LivingEntity attacker && attacker != player
                && !source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypeTags.IS_EXPLOSION)
                && event.getBlockedDamage() > 0;
        if (melee) WoodlandCurio.onPerfectBlock(player);
        // Heavy parries already fill the meter. Keep a charged shield's secondary strikes without billing recoil.
        boolean heavy = source instanceof Strike strike && strike.hit == BossBalance.Hit.HEAVY;
        boolean driven = melee && shield.is(DRIVEN.get()) && (heavy
                ? GearCharge.stored(shield) >= RECOIL_COST
                : GearCharge.spend(shield, RECOIL_COST, player.level().getGameTime()));
        if (source instanceof Strike strike && (melee || strike.waterBlade && event.getBlockedDamage()>0)) {
            strike.balance.parry(player, strike.hit, driven);
        } else if (driven && source.getDirectEntity() instanceof LivingEntity attacker) {
            attacker.knockback(InlayCore.AMPLIFY.active(shield) ? 1.2 : .7,
                    player.getX() - attacker.getX(), player.getZ() - attacker.getZ());
        }
        if (driven && source.getDirectEntity() instanceof LivingEntity attacker) InlayCore.strike(shield, player, attacker);
        player.level().playSound(null, player.blockPosition(), AudioBank.get("weapon.block"),
                SoundSource.PLAYERS, .85f, driven ? 1.45f : 1.2f);
        if (driven) player.level().playSound(null, player.blockPosition(), AudioBank.get("weapon.recoil"),
                SoundSource.PLAYERS, .48f, .82f);
    }

    // Match LivingEntity.isDamageSourceBlocked except for the five-tick raise delay.
    private static boolean facesAttack(Player player, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_SHIELD)
                || source.getDirectEntity() instanceof AbstractArrow arrow && arrow.getPierceLevel() > 0) return false;
        Vec3 origin = source.getSourcePosition();
        return origin != null && player.position().vectorTo(origin)
                .dot(Vec3.directionFromRotation(0, player.getYHeadRot())) > 0;
    }
}

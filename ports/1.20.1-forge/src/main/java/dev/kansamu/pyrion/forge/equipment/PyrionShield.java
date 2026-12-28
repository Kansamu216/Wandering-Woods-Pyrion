package dev.kansamu.pyrion.forge.equipment;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import static dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.*;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = dev.kansamu.pyrion.shared.PyrionIds.MOD_ID)
public final class PyrionShield extends ShieldItem {
    public PyrionShield(int durability) { super(new Properties().durability(durability)); }

    @Override public int getMaxDamage(ItemStack stack) {
        return stack.is(DRIVEN_SHIELD) ? ForgeEquipmentState.durability(stack, getMaxDamage()) : getMaxDamage();
    }

    @Override public boolean isValidRepairItem(ItemStack shield, ItemStack repair) {
        return repair.is(PYRION_STEEL_INGOT);
    }

    // ShieldBlockEvent only fires after vanilla's five-tick raise delay.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void opening(LivingAttackEvent event) {
        var source = event.getSource();
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide || event.getAmount() <= 0
                || !player.isUsingItem() || !(player.getUseItem().getItem() instanceof PyrionShield)
                || player.getTicksUsingItem() >= 5 || !facesAttack(player, source)) return;
        event.setCanceled(true);
        var shield = player.getUseItem();
        if (source.getDirectEntity() instanceof LivingEntity attacker && attacker != player
                && !source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypeTags.IS_EXPLOSION)
                && ForgeEquipmentState.spend(player.level(), shield, 25, player.level().getGameTime())) {
            attacker.knockback(InlayCore.AMPLIFY.active(shield) ? 1.2 : .7,
                    player.getX() - attacker.getX(), player.getZ() - attacker.getZ());
            InlayCore.strike(shield, player, attacker);
        }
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

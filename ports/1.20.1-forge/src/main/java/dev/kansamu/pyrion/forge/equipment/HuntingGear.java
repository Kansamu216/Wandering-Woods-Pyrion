package dev.kansamu.pyrion.forge.equipment;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import static dev.kansamu.pyrion.forge.PyrionForgeEquipmentRegistries.*;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = dev.kansamu.pyrion.shared.PyrionIds.MOD_ID)
public final class HuntingGear {
    public static Item spear(SteelVariant variant) { return new Spear(variant); }
    public static Item bow(SteelVariant variant) { return new Bow(variant); }
    public static Item crossbow(SteelVariant variant) { return new Crossbow(variant); }

    // Player.attack resets strength before hurtEnemy in 1.20.1.
    private record Attack(int tick, int target, ItemStack spear) {}
    private static final java.util.Map<Player, Attack> ready = new java.util.WeakHashMap<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void attack(AttackEntityEvent event) {
        var player = event.getEntity();
        if (player.level().isClientSide) return;
        ready.remove(player);
        if (player.getMainHandItem().is(DRIVEN_SPEAR) && player.getAttackStrengthScale(.5f) >= 1) {
            ready.put(player, new Attack(player.tickCount, event.getTarget().getId(), player.getMainHandItem()));
        }
    }

    static final class Spear extends SwordItem {
        Spear(SteelVariant variant) {
            super(variant.tier(), variant == SteelVariant.STEEL ? 4 : 3, -2.8f, new Properties());
        }

        @Override public int getMaxDamage(ItemStack stack) {
            return getTier() == SteelGear.DRIVEN_TIER ? ForgeEquipmentState.durability(stack, getMaxDamage()) : getMaxDamage();
        }

        @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            if (attacker instanceof Player player && !player.level().isClientSide && stack.is(DRIVEN_SPEAR)) {
                Attack hit = ready.remove(player);
                if (hit != null && hit.tick == player.tickCount && hit.target == target.getId() && hit.spear == stack
                        && target.isAlive() && ForgeEquipmentState.stored(stack) >= 20) {
                    boolean slowed = target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                            InlayCore.AMPLIFY.active(stack) ? 80 : 40, 1), player);
                    if ((slowed || InlayCore.SPREAD.active(stack) || InlayCore.CHAIN.active(stack))
                            && ForgeEquipmentState.spend(player.level(), stack, 20, player.level().getGameTime())) {
                        InlayCore.strike(stack, player, target);
                    }
                }
            }
            return super.hurtEnemy(stack, target, attacker);
        }
    }

    // Forge 1.20 has no weapon on arrows. Scope the exact firing stack to vanilla's synchronous launch.
    private record Shot(LivingEntity shooter, ItemStack weapon) {}
    private static final ThreadLocal<Shot> shot = new ThreadLocal<>();

    static final class Bow extends BowItem {
        Bow(SteelVariant variant) { super(new Properties().durability(variant == SteelVariant.STEEL ? 560 : 1800)); }
        @Override public int getMaxDamage(ItemStack stack) {
            return stack.is(DRIVEN_BOW) ? ForgeEquipmentState.durability(stack, getMaxDamage()) : getMaxDamage();
        }
        @Override public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
            return repair.is(PYRION_STEEL_INGOT);
        }
        @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity shooter, int left) {
            int duration = getUseDuration(stack);
            int ticks = Math.min(18, duration - left);
            Shot previous = shot.get();
            shot.set(new Shot(shooter, stack));
            try {
                super.releaseUsing(stack, level, shooter, duration - ticks * 20 / 18);
            } finally {
                shot.set(previous);
            }
        }
    }

    static final class Crossbow extends CrossbowItem {
        Crossbow(SteelVariant variant) { super(new Properties().durability(variant == SteelVariant.STEEL ? 600 : 1800)); }
        @Override public int getMaxDamage(ItemStack stack) {
            return stack.is(DRIVEN_CROSSBOW) ? ForgeEquipmentState.durability(stack, getMaxDamage()) : getMaxDamage();
        }
        @Override public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
            return repair.is(PYRION_STEEL_INGOT);
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!isCharged(stack)) return super.use(level, player, hand);
            Shot previous = shot.get();
            shot.set(new Shot(player, stack));
            try {
                return super.use(level, player, hand);
            } finally {
                shot.set(previous);
            }
        }
    }

    private static final String PULSE = "pyrion_powered_arrow";
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void launch(EntityJoinLevelEvent event) {
        Shot firing = shot.get();
        if (firing == null || event.getLevel().isClientSide || !(event.getEntity() instanceof AbstractArrow arrow)
                || arrow.getOwner() != firing.shooter) return;
        var stack = firing.weapon;
        boolean bolt = stack.getItem() instanceof Crossbow;
        if (bolt != arrow.shotFromCrossbow()) return;
        double speed = bolt ? 1.1 : 1.05;
        if ((bolt || arrow.isCritArrow()) && ForgeEquipmentState.spend(event.getLevel(), stack,
                bolt ? 15 : 25, event.getLevel().getGameTime())) {
            boolean amplify = InlayCore.AMPLIFY.active(stack);
            if (bolt) arrow.setSecondsOnFire(amplify ? 10 : 5);
            else speed *= amplify ? 1.4 : 1.2;
            var pulse = new net.minecraft.nbt.CompoundTag();
            pulse.putInt("wet", bolt ? (amplify ? 4 : 2) : 0);
            pulse.putBoolean("chain", InlayCore.CHAIN.active(stack));
            pulse.putBoolean("spread", InlayCore.SPREAD.active(stack));
            arrow.getPersistentData().put(PULSE, pulse);
        }
        arrow.setDeltaMovement(arrow.getDeltaMovement().scale(speed));
    }

    @SubscribeEvent
    public static void submerged(LivingHurtEvent event) {
        if (event.getAmount() > 0 && event.getEntity().isInWaterOrBubble()
                && event.getSource().getDirectEntity() instanceof AbstractArrow arrow
                && arrow.getPersistentData().contains(PULSE)) {
            event.setAmount(event.getAmount() + arrow.getPersistentData().getCompound(PULSE).getInt("wet"));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void impact(LivingDamageEvent event) {
        if (event.getAmount() <= 0 || !(event.getSource().getDirectEntity() instanceof AbstractArrow arrow)
                || !arrow.getPersistentData().contains(PULSE)) return;
        var pulse = arrow.getPersistentData().getCompound(PULSE);
        arrow.getPersistentData().remove(PULSE);
        if (arrow.getOwner() instanceof LivingEntity owner) {
            InlayCore.strike(pulse.getBoolean("chain"), pulse.getBoolean("spread"), owner, event.getEntity());
        }
    }

    public enum SteelVariant {
        STEEL(SteelGear.STEEL_TIER),
        DRIVEN(SteelGear.DRIVEN_TIER);

        private final net.minecraft.world.item.Tier tier;

        SteelVariant(net.minecraft.world.item.Tier tier) {
            this.tier = tier;
        }

        public net.minecraft.world.item.Tier tier() {
            return tier;
        }
    }
}

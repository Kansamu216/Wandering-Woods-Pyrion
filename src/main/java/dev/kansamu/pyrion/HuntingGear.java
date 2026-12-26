package dev.kansamu.pyrion;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredItem;

final class HuntingGear {
    static final DeferredItem<Spear> SPEAR = Pyrion.ITEMS.register("pyrion_steel_spear", () -> new Spear(SteelGear.TIER.getUses()));
    static final DeferredItem<Bow> BOW = Pyrion.ITEMS.register("pyrion_steel_bow", () -> new Bow(560));
    static final DeferredItem<Crossbow> CROSSBOW = Pyrion.ITEMS.register("pyrion_steel_crossbow", () -> new Crossbow(600));
    static final DeferredItem<Spear> DRIVEN_SPEAR = Pyrion.ITEMS.register("driven_spear", () -> new Spear(GearCharge.DURABILITY));
    static final DeferredItem<Bow> DRIVEN_BOW = Pyrion.ITEMS.register("driven_bow", () -> new Bow(GearCharge.DURABILITY));
    static final DeferredItem<Crossbow> DRIVEN_CROSSBOW = Pyrion.ITEMS.register("driven_crossbow", () -> new Crossbow(GearCharge.DURABILITY));
    static final int DRAW_TICKS = 18;
    private static final String POWERED_ARROW = "pyrion_powered_arrow";
    private static final int SPEAR_COST = 20;
    private static final int BOW_COST = 25;
    private static final int CROSSBOW_COST = 15;

    static void register() {
        NeoForge.EVENT_BUS.addListener(HuntingGear::describe);
        NeoForge.EVENT_BUS.addListener(HuntingGear::submergedHit);
        NeoForge.EVENT_BUS.addListener(HuntingGear::impact);
    }

    static boolean driven(ItemStack stack) {
        return stack.is(DRIVEN_SPEAR.get()) || stack.is(DRIVEN_BOW.get()) || stack.is(DRIVEN_CROSSBOW.get());
    }

    private static int cost(ItemStack stack) {
        if (stack.is(DRIVEN_SPEAR.get())) return SPEAR_COST;
        return stack.is(DRIVEN_BOW.get()) ? BOW_COST : CROSSBOW_COST;
    }

    static boolean ready(ItemStack stack) {
        return GearCharge.stored(stack) >= cost(stack);
    }

    private static void describe(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (!driven(stack)) return;
        var lines = event.getToolTip();
        lines.add(GearCharge.readout(stack));
        lines.add(Component.translatable(stack.getDescriptionId() + ".skill", cost(stack)));
        GearModule.describe(stack, lines);
        lines.add(Component.translatable("pyrion.armor.refill"));
    }

    private static boolean pulse(ItemStack stack, LivingEntity user) {
        if (!(user.level() instanceof ServerLevel level) || !driven(stack)
                || !GearCharge.spend(stack, cost(stack), level.getGameTime())) return false;
        level.playSound(null, user.blockPosition(), AudioBank.get(stack.is(DRIVEN_SPEAR.get()) ? "weapon.spear" : "weapon.loose"), SoundSource.PLAYERS, .62f, 1);
        return true;
    }

    // Use the same arrow hit before armor and shield reductions. The first damaging hit
    // consumes the paid pulse in impact(), including for piercing crossbows.
    private static void submergedHit(LivingIncomingDamageEvent event) {
        if (event.getAmount() <= 0 || !(event.getSource().getDirectEntity() instanceof AbstractArrow arrow)
                || !arrow.getTags().contains(POWERED_ARROW) || !event.getEntity().isInWaterOrBubble()) return;
        var weapon = arrow.getWeaponItem();
        if (weapon != null && weapon.is(DRIVEN_CROSSBOW.get())) {
            event.setAmount(event.getAmount() + (InlayCore.AMPLIFY.active(weapon) ? 4 : 2));
        }
    }

    private static void impact(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0 || !(event.getSource().getDirectEntity() instanceof AbstractArrow arrow)
                || !arrow.removeTag(POWERED_ARROW) || !(arrow.getOwner() instanceof LivingEntity owner)) return;
        var weapon = arrow.getWeaponItem();
        if (weapon != null) InlayCore.strike(weapon, owner, event.getEntity());
    }

    static final class Spear extends Item {
        Spear(int durability) {
            super(new Properties().durability(durability).attributes(
                    SwordItem.createAttributes(SteelGear.TIER, 4f, -2.8f).withModifierAdded(
                            Attributes.ENTITY_INTERACTION_RANGE,
                            new AttributeModifier(Pyrion.id("spear_reach"), 1, AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.MAINHAND)));
        }

        @Override public int getEnchantmentValue() { return 16; }
        @Override public boolean isValidRepairItem(ItemStack stack, ItemStack repair) { return repair.is(SteelGear.INGOT.get()); }
        @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) { return true; }

        @Override public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            if (stack.is(DRIVEN_SPEAR.get()) && attacker instanceof Player player && player.level() instanceof ServerLevel
                    && player.getAttackStrengthScale(.5f) >= 1 && target.isAlive() && ready(stack)) {
                boolean slowed = target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                        InlayCore.AMPLIFY.active(stack) ? 80 : 40, 1), player);
                if ((slowed || InlayCore.SPREAD.active(stack) || InlayCore.CHAIN.active(stack))
                        && pulse(stack, player)) {
                    InlayCore.strike(stack, player, target);
                }
            }
            stack.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
        }
    }

    static final class Bow extends BowItem {
        Bow(int durability) { super(new Properties().durability(durability)); }

        @Override public boolean isValidRepairItem(ItemStack stack, ItemStack repair) { return repair.is(SteelGear.INGOT.get()); }

        @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity shooter, int timeLeft) {
            int duration = getUseDuration(stack, shooter);
            int draw = Math.min(DRAW_TICKS, duration - timeLeft);
            super.releaseUsing(stack, level, shooter, duration - draw * MAX_DRAW_DURATION / DRAW_TICKS);
        }

        @Override protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float speed,
                                                  float scatter, float angle, @Nullable LivingEntity target) {
            // Vanilla bow draws cap at 3. Only this shot's paid pulse can cross that threshold.
            if (speed > 3 && projectile instanceof AbstractArrow arrow) arrow.addTag(POWERED_ARROW);
            super.shootProjectile(shooter, projectile, index, speed * 1.05f, scatter, angle, target);
        }

        @Override protected void shoot(ServerLevel level, LivingEntity shooter, InteractionHand hand, ItemStack weapon,
                                      List<ItemStack> shots, float speed, float scatter, boolean fullDraw, @Nullable LivingEntity target) {
            // Vanilla has validated ammunition and the NeoForge release event at this point.
            if (fullDraw && !shots.isEmpty() && pulse(weapon, shooter)) {
                speed *= InlayCore.AMPLIFY.active(weapon) ? 1.4f : 1.2f;
                scatter *= .5f;
            }
            super.shoot(level, shooter, hand, weapon, shots, speed, scatter, fullDraw, target);
        }
    }

    static final class Crossbow extends CrossbowItem {
        Crossbow(int durability) {
            super(new Properties().durability(durability).component(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY));
        }

        @Override public boolean isValidRepairItem(ItemStack stack, ItemStack repair) { return repair.is(SteelGear.INGOT.get()); }

        @Override protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float speed,
                                                  float scatter, float angle, @Nullable LivingEntity target) {
            super.shootProjectile(shooter, projectile, index, projectile instanceof AbstractArrow ? speed * 1.1f : speed,
                    scatter, angle, target);
        }

        // Called per arrow at discharge. Loading, switching hands and firing fireworks cost no fluid.
        @Override public AbstractArrow customArrow(AbstractArrow arrow, ItemStack ammo, ItemStack weapon) {
            if (arrow.getOwner() instanceof LivingEntity shooter && pulse(weapon, shooter)) {
                arrow.igniteForSeconds(InlayCore.AMPLIFY.active(weapon) ? 10 : 5);
                arrow.addTag(POWERED_ARROW);
            }
            return arrow;
        }
    }
}

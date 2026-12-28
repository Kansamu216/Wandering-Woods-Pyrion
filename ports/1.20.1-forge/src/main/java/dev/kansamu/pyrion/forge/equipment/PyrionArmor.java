package dev.kansamu.pyrion.forge.equipment;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = dev.kansamu.pyrion.shared.PyrionIds.MOD_ID)
public final class PyrionArmor extends ArmorItem {
    private static final Map<ServerPlayer, WearState> WEARERS = new WeakHashMap<>();
    private static final AttributeModifier LIGHT_STEP = new AttributeModifier(
            java.util.UUID.fromString("b38899c2-f0aa-4fa5-97ab-81725ec71c08"),
            "pyrion.light_step", .05, AttributeModifier.Operation.MULTIPLY_TOTAL);

    // ServerPlayer.xo/zo are reset immediately before player ticks. Compare consecutive
    // server positions instead, keeping movement out of saved data.
    private static final class WearState {
        private Vec3 previous;
        private int previousTick;

        boolean moved(ServerPlayer player) {
            Vec3 position = player.position();
            boolean moved = previous != null && player.tickCount == previousTick + 1
                    && position.subtract(previous).horizontalDistanceSqr() > 1.0e-4;
            previous = position;
            previousTick = player.tickCount;
            return moved;
        }

    }

    private static WearState wearState(ServerPlayer player) {
        return WEARERS.computeIfAbsent(player, ignored -> new WearState());
    }

    public PyrionArmor(ArmorMaterial material, Type type) {
        super(material, type, new Properties().durability(material.getDurabilityForType(type)));
    }

    private static boolean activate(ServerPlayer wearer, EquipmentSlot slot, int cost) {
        var stack = wearer.getItemBySlot(slot);
        if (!(stack.getItem() instanceof PyrionArmor armor) || armor.getEquipmentSlot() != slot
                || ForgeEquipmentState.stored(stack) < cost) return false;
        if (slot == EquipmentSlot.LEGS
                && !wearer.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40,
                        InlayCore.AMPLIFY.active(stack) ? 1 : 0, false, false))) return false;
        return ForgeEquipmentState.spend(wearer.level(), stack, cost, wearer.level().getGameTime());
    }

    private static boolean canUse(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isCreative() && !player.getAbilities().invulnerable;
    }

    private static boolean complete(Player player) {
        for (var slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.ARMOR &&
                    (!(player.getItemBySlot(slot).getItem() instanceof PyrionArmor piece)
                            || piece.getEquipmentSlot() != slot)) return false;
        }
        return true;
    }

    private static void updateSetBonus(ServerPlayer player) {
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (complete(player)) {
            if (!speed.hasModifier(LIGHT_STEP)) speed.addTransientModifier(LIGHT_STEP);
        } else if (speed.hasModifier(LIGHT_STEP)) speed.removeModifier(LIGHT_STEP);
    }

    // Run the same surface correction on the local client and on the server.
    // Never replace lava blocks or move a submerged player through a ceiling.
    private static void walkOnLava(Player player) {
        if (player.isShiftKeyDown() || player.isPassenger() || player.getAbilities().flying
                || player.isSpectator() || player.getDeltaMovement().y > 0) return;
        var feet = player.getItemBySlot(EquipmentSlot.FEET);
        if (!InlayCore.FIRE.active(feet) || ForgeEquipmentState.stored(feet) < 50 && !player.hasEffect(MobEffects.FIRE_RESISTANCE)) return;
        var pos = BlockPos.containing(player.getX(), player.getY() - .12, player.getZ());
        var level = player.level();
        var fluid = level.getFluidState(pos);
        if (!fluid.is(FluidTags.LAVA) || level.getFluidState(pos.above()).is(FluidTags.LAVA)) return;
        double surface = pos.getY() + fluid.getHeight(level, pos);
        double lift = surface - player.getY();
        if (lift < -.13 || lift > .5 || !level.noCollision(player, player.getBoundingBox().move(0, lift, 0))) return;
        player.setPos(player.getX(), surface, player.getZ());
        player.setDeltaMovement(player.getDeltaMovement().multiply(1, 0, 1));
        player.setOnGround(true);
        player.fallDistance = 0;
    }

    private static void protect(ServerPlayer player) {
        long time = player.level().getGameTime();
        var legs = player.getItemBySlot(EquipmentSlot.LEGS);
        if (player.getTicksFrozen() >= 40 && InlayCore.WARMTH.active(legs) && ForgeEquipmentState.spend(player.level(), legs, 10, time)) {
            player.setTicksFrozen(0);
        }
        if (player.isOnFire() || player.isInLava() || player.level().getFluidState(player.blockPosition()).is(FluidTags.LAVA)) {
            insulate(player);
        }
    }

    private static boolean insulate(ServerPlayer player) {
        var feet = player.getItemBySlot(EquipmentSlot.FEET);
        if (!InlayCore.FIRE.active(feet) || player.hasEffect(MobEffects.FIRE_RESISTANCE)
                || ForgeEquipmentState.stored(feet) < 50 || !player.addEffect(
                        new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80, 0, false, false))) return false;
        ForgeEquipmentState.spend(player.level(), feet, 50, player.level().getGameTime());
        player.clearFire();
        return true;
    }

    @SubscribeEvent
    public static void onHeat(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && canUse(player) && event.getAmount() > 0
                && event.getSource().is(DamageTypeTags.IS_FIRE) && insulate(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (event.player.isLocalPlayer() || event.player instanceof ServerPlayer) walkOnLava(event.player);
        if (!(event.player instanceof ServerPlayer player)) return;
        updateSetBonus(player);
        if (!canUse(player)) return;
        protect(player);
        var helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        boolean continuous = InlayCore.TIDE.active(helmet);
        if (player.isUnderWater() && (continuous || player.getAirSupply() <= 60)
                && player.getAirSupply() < player.getMaxAirSupply()
                && !MobEffectUtil.hasWaterBreathing(player) && player.canDrownInFluidType(player.getEyeInFluidType())
                && !player.level().getBlockState(BlockPos.containing(player.getEyePosition())).is(Blocks.BUBBLE_COLUMN)
                && activate(player, EquipmentSlot.HEAD, 25)) {
            player.setAirSupply(player.getMaxAirSupply());
            if (continuous || InlayCore.AMPLIFY.active(helmet)) {
                player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, continuous ? 36 * 20 : 100, 0, false, false));
            }
            player.serverLevel().sendParticles(ParticleTypes.BUBBLE, player.getX(), player.getEyeY()-.12,
                    player.getZ(), 5, .19, .04, .19, .015);
        }
        if (player.getAbilities().flying || player.isPassenger() || player.isFallFlying()
                || player.isInWaterOrBubble() || player.isInLava()) return;
        if (player.onGround()) {
            if (player.isSprinting() && player.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof PyrionArmor
                    && wearState(player).moved(player) && !player.hasEffect(MobEffects.MOVEMENT_SPEED)) {
                activate(player, EquipmentSlot.LEGS, 10);
            }
            return;
        }
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        // Bridge consecutive thrusts with vanilla lift so clients and dedicated servers
        // agree on airborne motion. A pulse expires naturally if the chest is removed.
        if (player.isShiftKeyDown() && player.tickCount % 4 == 0
                && !player.onClimbable() && activate(player, EquipmentSlot.CHEST, 10)) {
            var lift = player.getEffect(MobEffects.LEVITATION);
            if (lift == null || (lift.getAmplifier() == 0 && lift.endsWithin(1))) {
                player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 5, 0, false, false, false));
            }
            var motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x, InlayCore.AMPLIFY.active(chest) ? .7 : .52, motion.z);
            player.hurtMarked = true;
            player.fallDistance = 0;
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !canUse(player)
                || player.getAbilities().mayfly || player.isInvulnerableTo(player.damageSources().fall())
                || event.getDamageMultiplier() <= 0) return;
        if (complete(player)) event.setDamageMultiplier(event.getDamageMultiplier() * .85f);
        if (event.getDistance() > 3 && activate(player, EquipmentSlot.FEET, 20)) {
            int cushion = InlayCore.AMPLIFY.active(player.getItemBySlot(EquipmentSlot.FEET)) ? 15 : 10;
            event.setDistance(Math.max(0, event.getDistance() - cushion));
        }
    }
}

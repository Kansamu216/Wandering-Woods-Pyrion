package dev.kansamu.pyrion;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Each forged piece keeps its own reservoir, including while unequipped. */
final class PyrionArmor extends ArmorItem {
    private static final ResourceLocation TEXTURE = Pyrion.id("textures/models/armor/driven.png");
    private static final Map<ServerPlayer, WearState> WEARERS = new WeakHashMap<>();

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

    PyrionArmor(Holder<ArmorMaterial> material, Type type) {
        super(material, type, new Properties().durability(type.getDurability(28)));
    }

    @Override public ResourceLocation getArmorTexture(ItemStack stack, Entity wearer, EquipmentSlot slot,
                                                       ArmorMaterial.Layer layer, boolean inner) {
        return TEXTURE;
    }

    private static boolean activate(ServerPlayer wearer, EquipmentSlot slot, int base) {
        var stack = wearer.getItemBySlot(slot);
        if (!(stack.getItem() instanceof PyrionArmor armor) || armor.getEquipmentSlot() != slot) return false;
        long now = wearer.level().getGameTime();
        GearCharge.State before = GearCharge.state(stack, now, 0);
        int cost = GearCharge.cost(stack, base);
        if (before.amount() < cost) {
            PyrionSounds.depleted(wearer);
            return false;
        }
        if (slot == EquipmentSlot.LEGS
                && !wearer.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 0, false, false))) return false;
        if (!GearCharge.spend(stack, base, now)) return false;
        if (before.amount() - cost < cost) PyrionSounds.depleted(wearer);
        boolean lifting = slot == EquipmentSlot.CHEST && before.age() <= 4;
        if (slot != EquipmentSlot.CHEST || PyrionSounds.ready(wearer, PyrionSounds.GEAR_BOOST.get(), 12)) {
            var sound = switch (slot) {
                case HEAD -> PyrionSounds.GEAR_AIR;
                case CHEST -> PyrionSounds.GEAR_BOOST;
                case LEGS -> PyrionSounds.GEAR_DASH;
                case FEET -> PyrionSounds.GEAR_LAND;
                default -> throw new IllegalArgumentException("Not an armour slot");
            };
            wearer.level().playSound(null, wearer.blockPosition(), sound.get(),
                    net.minecraft.sounds.SoundSource.PLAYERS, lifting ? .29f : .61f, 1);
        }
        return true;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> text, TooltipFlag flag) {
        super.appendHoverText(stack, context, text, flag);
        text.add(GearCharge.readout(stack));
        int base = switch (getType()) {
            case HELMET -> 25;
            case CHESTPLATE -> 50;
            case LEGGINGS -> 10;
            case BOOTS -> 20;
            default -> 0;
        };
        text.add(Component.translatable(getDescriptionId() + ".skill", GearCharge.cost(stack, base)));
        GearModule.describe(stack, text);
        text.add(Component.translatable("pyrion.armor.refill"));
    }

    private static boolean canUse(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isCreative()
                && !player.getAbilities().invulnerable && !player.getAbilities().flying;
    }

    private static void protect(ServerPlayer player) {
        long time = player.level().getGameTime();
        var legs = player.getItemBySlot(EquipmentSlot.LEGS);
        if (player.getTicksFrozen() >= 40 && Infusion.RIME.active(legs) && GearCharge.spend(legs, 10, time)) {
            player.setTicksFrozen(0);
            player.level().playSound(null, player.blockPosition(), PyrionSounds.GEAR_DASH.get(),
                    net.minecraft.sounds.SoundSource.PLAYERS, .32f, .72f);
        }
        var feet = player.getItemBySlot(EquipmentSlot.FEET);
        if (player.isOnFire() && !player.hasEffect(MobEffects.FIRE_RESISTANCE) && Infusion.CINDER.active(feet)
                && GearCharge.stored(feet) >= 50 && player.addEffect(
                        new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80, 0, false, false))) {
            GearCharge.spend(feet, 50, time);
            player.clearFire();
            player.level().playSound(null, player.blockPosition(), PyrionSounds.GEAR_LAND.get(),
                    net.minecraft.sounds.SoundSource.PLAYERS, .43f, 1.35f);
        }
    }

    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !canUse(player)) return;
        protect(player);
        if (player.isUnderWater() && player.getAirSupply() <= 60 && player.getAirSupply() < player.getMaxAirSupply()
                && !MobEffectUtil.hasWaterBreathing(player) && player.canDrownInFluidType(player.getEyeInFluidType())
                && !player.level().getBlockState(BlockPos.containing(player.getEyePosition())).is(Blocks.BUBBLE_COLUMN)
                && activate(player, EquipmentSlot.HEAD, 25)) {
            player.setAirSupply(player.getMaxAirSupply());
            if (Infusion.TIDE.active(player.getItemBySlot(EquipmentSlot.HEAD))) {
                player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 240, 0, false, false));
            }
            player.serverLevel().sendParticles(ParticleTypes.BUBBLE, player.getX(), player.getEyeY()-.12,
                    player.getZ(), 5, .19, .04, .19, .015);
        }
        if (player.isPassenger() || player.isFallFlying() || player.isInWaterOrBubble() || player.isInLava()) return;
        if (player.onGround()) {
            if (player.isSprinting() && player.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof PyrionArmor
                    && wearState(player).moved(player) && !player.hasEffect(MobEffects.MOVEMENT_SPEED)) {
                activate(player, EquipmentSlot.LEGS, 10);
            }
            return;
        }
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (player.fallDistance > 3 && !player.isShiftKeyDown() && !player.onClimbable()
                && !player.hasEffect(MobEffects.SLOW_FALLING) && Infusion.DRIFT.active(chest)
                && GearCharge.stored(chest) >= 20 && player.addEffect(
                        new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false))) {
            GearCharge.spend(chest, 20, player.level().getGameTime());
            player.fallDistance = 0;
            player.level().playSound(null, player.blockPosition(), PyrionSounds.GEAR_AIR.get(),
                    net.minecraft.sounds.SoundSource.PLAYERS, .42f, .85f);
        }
        // Bridge consecutive thrusts with vanilla lift so clients and dedicated servers
        // agree on airborne motion. A pulse expires naturally if the chest is removed.
        if (player.isShiftKeyDown() && player.tickCount % 4 == 0
                && !player.onClimbable() && activate(player, EquipmentSlot.CHEST, 10)) {
            var lift = player.getEffect(MobEffects.LEVITATION);
            if (lift == null || (lift.getAmplifier() == 0 && lift.endsWithin(1))) {
                player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 5, 0, false, false, false));
            }
            var motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x, .52, motion.z);
            player.hurtMarked = true;
            player.fallDistance = 0;
        }
    }

    static void onFall(LivingFallEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player) || !canUse(player)
                || player.mayFly() || player.isInvulnerableTo(player.damageSources().fall())
                || player.getType().is(EntityTypeTags.FALL_DAMAGE_IMMUNE)) return;
        if (event.getDistance() > player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE)
                && event.getDamageMultiplier() > 0 && player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER) > 0
                && activate(player, EquipmentSlot.FEET, 20)) {
            event.setDistance(Math.max(0, event.getDistance() - 10));
        }
    }
}

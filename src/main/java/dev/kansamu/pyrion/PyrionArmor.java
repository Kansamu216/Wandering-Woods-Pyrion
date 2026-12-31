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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Each forged piece keeps its own reservoir, including while unequipped. */
public final class PyrionArmor extends ArmorItem {
    private static final ResourceLocation TEXTURE = Pyrion.id("textures/models/armor/driven.png");
    private static final Map<ServerPlayer, WearState> WEARERS = new WeakHashMap<>();
    private static final AttributeModifier LIGHT_STEP = new AttributeModifier(Pyrion.id("light_step"),
            .05, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final AttributeModifier SOFT_LANDING = new AttributeModifier(Pyrion.id("soft_landing"),
            -.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    private static final AttributeModifier FLIGHT = new AttributeModifier(Pyrion.id("chest_flight"),
            1, AttributeModifier.Operation.ADD_VALUE);

    // ServerPlayer.xo/zo are reset immediately before player ticks. Compare consecutive
    // server positions instead, keeping movement out of saved data.
    private static final class WearState {
        private Vec3 previous;
        private int previousTick;
        private boolean wasFlying;
        private int safeLandingTick = Integer.MIN_VALUE;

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

    private static boolean activate(ServerPlayer wearer, EquipmentSlot slot, int cost) {
        var stack = wearer.getItemBySlot(slot);
        if (!(stack.getItem() instanceof PyrionArmor armor) || armor.getEquipmentSlot() != slot) return false;
        long now = wearer.level().getGameTime();
        GearCharge.State before = GearCharge.state(stack, now, 0);
        if (before.amount() < cost) {
            PyrionSounds.depleted(wearer);
            return false;
        }
        if (slot == EquipmentSlot.HEAD && !ExpeditionGear.supplyAir(wearer, stack)) return false;
        if (slot == EquipmentSlot.LEGS
                && !wearer.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40,
                        InlayCore.AMPLIFY.active(stack) ? 1 : 0, false, false))) return false;
        if (!GearCharge.spend(stack, cost, now)) return false;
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
        text.add(Component.translatable(getDescriptionId() + ".skill", base));
        GearModule.describe(stack, text);
        text.add(Component.translatable("pyrion.armor.refill"));
    }

    private static boolean canUse(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isCreative() && !player.getAbilities().invulnerable;
    }

    private static void updateSetBonus(ServerPlayer player) {
        boolean complete = true;
        for (var slot : EquipmentSlot.values()) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            if (!(player.getItemBySlot(slot).getItem() instanceof ArmorItem piece)
                    || piece.getEquipmentSlot() != slot || !SteelGear.isSteelArmor(piece)) {
                complete = false;
                break;
            }
        }
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        var fall = player.getAttribute(Attributes.FALL_DAMAGE_MULTIPLIER);
        if (complete) {
            speed.addOrUpdateTransientModifier(LIGHT_STEP);
            fall.addOrUpdateTransientModifier(SOFT_LANDING);
        } else {
            speed.removeModifier(LIGHT_STEP);
            fall.removeModifier(SOFT_LANDING);
        }
    }

    private static void updateFlight(ServerPlayer player) {
        var attribute = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        var abilities = player.getAbilities();
        boolean available = player.isAlive() && !player.isCreative() && !player.isSpectator()
                && !abilities.mayfly && InlayCore.FLIGHT.active(chest) && GearCharge.stored(chest) > 0;
        if (available) attribute.addOrUpdateTransientModifier(FLIGHT);

        boolean powered = available && abilities.flying && !independentFlight(attribute);
        if (powered) {
            GearCharge.spend(chest, 1, player.level().getGameTime());
            available = GearCharge.stored(chest) > 0;
        }
        boolean stopped = !available && attribute.removeModifier(FLIGHT.id())
                && abilities.flying && !player.mayFly();
        if (stopped) {
            abilities.flying = false;
            player.onUpdateAbilities();
        }

        // A landing packet can follow the flight toggle in the same tick. Discard flight descent
        // on shutdown, then let a new fall accumulate normally even if the chest is still charged.
        var state = powered || stopped ? wearState(player) : WEARERS.get(player);
        if (state != null && (powered || stopped || state.wasFlying)) {
            state.wasFlying = powered && !stopped;
            state.safeLandingTick = player.tickCount;
            player.resetFallDistance();
        }
    }

    // BooleanAttribute clamps every positive value to one. Evaluate other grants without
    // temporarily removing the live modifier or changing the player's synced abilities.
    private static boolean independentFlight(AttributeInstance flight) {
        if (flight.getModifiers().size() == 1) return flight.getBaseValue() > 0;
        var other = new AttributeInstance(NeoForgeMod.CREATIVE_FLIGHT, ignored -> {});
        other.replaceFrom(flight);
        other.removeModifier(FLIGHT.id());
        return other.getValue() > 0;
    }

    public static boolean flightProtectsLanding(Player player, boolean mayFly) {
        if (player instanceof ServerPlayer server) {
            var state = WEARERS.get(server);
            if (state != null && state.safeLandingTick == server.tickCount) return true;
        }
        if (!mayFly || player.getAbilities().flying || player.getAbilities().mayfly
                || player.isCreative() || player.isSpectator()) return mayFly;
        var flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        return !flight.hasModifier(FLIGHT.id()) || independentFlight(flight);
    }

    // Run the same surface correction on the local client and on the server.
    // Never replace lava blocks or move a submerged player through a ceiling.
    private static void walkOnLava(Player player) {
        if (player.isShiftKeyDown() || player.isPassenger() || player.getAbilities().flying
                || player.isSpectator() || player.getDeltaMovement().y > 0) return;
        var feet = player.getItemBySlot(EquipmentSlot.FEET);
        if (!InlayCore.FIRE.active(feet) || GearCharge.stored(feet) < 50 && !player.hasEffect(MobEffects.FIRE_RESISTANCE)) return;
        var pos = BlockPos.containing(player.getX(), player.getY() - .12, player.getZ());
        var level = player.level();
        if (!level.hasChunkAt(pos)) return;
        var fluid = level.getFluidState(pos);
        if (!fluid.is(FluidTags.LAVA) || level.getFluidState(pos.above()).is(FluidTags.LAVA)) return;
        double surface = pos.getY() + fluid.getHeight(level, pos);
        double lift = surface - player.getY();
        if (lift < -.13 || lift > .5 || !level.noCollision(player, player.getBoundingBox().move(0, lift, 0))) return;
        // A shallow step can avoid lava contact. Require the same paid interval as direct heat.
        if (player instanceof ServerPlayer server && canUse(server)
                && !server.hasEffect(MobEffects.FIRE_RESISTANCE) && !insulate(server)) return;
        player.setPos(player.getX(), surface, player.getZ());
        player.setDeltaMovement(player.getDeltaMovement().multiply(1, 0, 1));
        player.setOnGround(true);
        player.fallDistance = 0;
    }

    private static void protect(ServerPlayer player) {
        long time = player.level().getGameTime();
        var legs = player.getItemBySlot(EquipmentSlot.LEGS);
        if (player.getTicksFrozen() >= 40 && InlayCore.WARMTH.active(legs)
                && player.canFreeze() && GearCharge.spend(legs, 10, time)) {
            player.setTicksFrozen(0);
            player.level().playSound(null, player.blockPosition(), PyrionSounds.GEAR_DASH.get(),
                    net.minecraft.sounds.SoundSource.PLAYERS, .32f, .72f);
        }
        if (player.isOnFire() || player.isInLava() || (player.level().hasChunkAt(player.blockPosition())
                && player.level().getFluidState(player.blockPosition()).is(FluidTags.LAVA))) {
            insulate(player);
        }
    }

    private static boolean insulate(ServerPlayer player) {
        var feet = player.getItemBySlot(EquipmentSlot.FEET);
        if (!InlayCore.FIRE.active(feet) || player.hasEffect(MobEffects.FIRE_RESISTANCE)
                || GearCharge.stored(feet) < 50 || !player.addEffect(
                        new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 80, 0, false, false))) return false;
        GearCharge.spend(feet, 50, player.level().getGameTime());
        player.clearFire();
        player.level().playSound(null, player.blockPosition(), PyrionSounds.GEAR_LAND.get(),
                net.minecraft.sounds.SoundSource.PLAYERS, .43f, 1.35f);
        return true;
    }

    static void onHeat(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && canUse(player) && event.getAmount() > 0
                && event.getSource().is(DamageTypeTags.IS_FIRE) && insulate(player)) event.setCanceled(true);
    }

    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity().isLocalPlayer() || event.getEntity() instanceof ServerPlayer) walkOnLava(event.getEntity());
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        updateSetBonus(player);
        boolean wasFlying = player.getAbilities().flying;
        updateFlight(player);
        if (!canUse(player)) return;
        protect(player);
        var helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        boolean continuous = InlayCore.TIDE.active(helmet);
        if (player.isUnderWater() && (continuous || player.getAirSupply() <= ExpeditionGear.EMERGENCY_AIR)
                && player.getAirSupply() < player.getMaxAirSupply()
                && !MobEffectUtil.hasWaterBreathing(player) && player.canDrownInFluidType(player.getEyeInFluidType())
                && player.level().hasChunkAt(player.blockPosition())
                && !player.level().getBlockState(BlockPos.containing(player.getEyePosition())).is(Blocks.BUBBLE_COLUMN)
                && activate(player, EquipmentSlot.HEAD, 25)) {
            player.setAirSupply(player.getMaxAirSupply());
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
        // Descending on the shutdown tick isn't a thrust request for the replacement chest.
        if (!wasFlying && player.isShiftKeyDown() && player.tickCount % 4 == 0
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

    static void onFall(LivingFallEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player) || !canUse(player)
                || flightProtectsLanding(player, player.mayFly()) || player.isInvulnerableTo(player.damageSources().fall())
                || player.getType().is(EntityTypeTags.FALL_DAMAGE_IMMUNE)) return;
        if (event.getDistance() > player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE)
                && event.getDamageMultiplier() > 0 && player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER) > 0
                && activate(player, EquipmentSlot.FEET, 20)) {
            int cushion = InlayCore.AMPLIFY.active(player.getItemBySlot(EquipmentSlot.FEET)) ? 15 : 10;
            event.setDistance(Math.max(0, event.getDistance() - cushion));
        }
    }
}

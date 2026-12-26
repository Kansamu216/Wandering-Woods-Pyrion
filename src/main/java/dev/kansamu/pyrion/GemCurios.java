package dev.kansamu.pyrion;

import static dev.kansamu.pyrion.WoodlandCurio.wearing;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;

@EventBusSubscriber(modid = Pyrion.ID)
final class GemCurios {
    static final DeferredItem<WoodlandCurio> JADE = Pyrion.ITEMS.register("jade_pendant", WoodlandCurio::new);
    static final DeferredItem<WoodlandCurio> TIDE = Pyrion.ITEMS.register("tide_bracelet", WoodlandCurio::new);
    static final DeferredItem<WoodlandCurio> FEATHER = Pyrion.ITEMS.register("feather_belt", WoodlandCurio::new);
    static final DeferredItem<WoodlandCurio> ICE = Pyrion.ITEMS.register("ice_pendant", WoodlandCurio::new);
    static final DeferredItem<WoodlandCurio> GARNET = Pyrion.ITEMS.register("garnet_bracer", WoodlandCurio::new);
    static final List<DeferredItem<WoodlandCurio>> ALL = List.of(JADE, TIDE, FEATHER, ICE, GARNET);
    private static final Set<Player> JUMPED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<Player, LivingEntity> CRITICAL = new WeakHashMap<>();
    private static final String ICE_READY = "pyrion_ice_pendant_ready";
    private static final int ICE_COOLDOWN = 5 * 60 * 20;

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, GemCurios::replant);
        NeoForge.EVENT_BUS.addListener(GemCurios::mining);
        NeoForge.EVENT_BUS.addListener(GemCurios::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, GemCurios::rescue);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, GemCurios::critical);
        NeoForge.EVENT_BUS.addListener(GemCurios::ignite);
    }

    static void display(CreativeModeTab.Output output) {
        for (var item : ALL) output.accept(item.get());
    }

    private static void replant(BlockDropsEvent event) {
        if (!(event.getState().getBlock() instanceof CropBlock crop) || !crop.isMaxAge(event.getState())
                || !(event.getBreaker() instanceof Player player) || player.isCreative() || player.isSpectator()
                || !player.mayBuild() || !wearing(player, JADE.get())) return;
        var level = event.getLevel();
        var pos = event.getPos();
        var seedling = crop.getStateForAge(0);
        if (!level.isEmptyBlock(pos) || !level.mayInteract(player, pos) || !seedling.canSurvive(level, pos)) return;
        var seed = crop.getCloneItemStack(level, pos, event.getState());
        var drops = event.getDrops().iterator();
        while (drops.hasNext()) {
            var stack = drops.next().getItem();
            if (stack.isEmpty() || !stack.is(seed.getItem())) continue;
            var before = BlockSnapshot.create(level.dimension(), level, pos);
            if (!level.setBlockAndUpdate(pos, seedling)) return;
            if (EventHooks.onBlockPlace(player, before, Direction.UP)) {
                before.restore();
                return;
            }
            stack.shrink(1);
            if (stack.isEmpty()) drops.remove();
            return;
        }
    }

    private static void mining(PlayerEvent.BreakSpeed event) {
        var player = event.getEntity();
        if (!player.isEyeInFluidType(NeoForgeMod.WATER_TYPE.value()) || !wearing(player, TIDE.get())) return;
        float submerged = (float) player.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED);
        if (submerged <= 0) return;
        // Vanilla applies the water penalty and the airborne penalty independently.
        event.setNewSpeed(event.getNewSpeed() / submerged * (player.onGround() ? 1 : 5));
    }

    record AirJump() implements CustomPacketPayload {
        static final Type<AirJump> TYPE = new Type<>(Pyrion.id("feather_jump"));
        static final AirJump REQUEST = new AirJump();
        @Override public Type<AirJump> type() { return TYPE; }
    }

    @SubscribeEvent
    static void network(RegisterPayloadHandlersEvent event) {
        event.registrar("5").playToServer(AirJump.TYPE, StreamCodec.unit(AirJump.REQUEST),
                (request, context) -> jump(context.player()));
    }

    static boolean canJump(Player player) {
        return player.isAlive() && !player.onGround() && !player.isSpectator() && !player.mayFly()
                && !player.isPassenger() && !player.isFallFlying() && !player.onClimbable()
                && !player.isInWaterOrBubble() && !player.isInLava() && wearing(player, FEATHER.get());
    }

    static boolean jump(Player player) {
        if (player.level().isClientSide || JUMPED.contains(player) || !canJump(player)) return false;
        JUMPED.add(player);
        player.jumpFromGround();
        player.hurtMarked = true;
        player.resetFallDistance();
        if (player instanceof ServerPlayer server) {
            server.serverLevel().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(),
                    6, .16, .04, .16, .02);
        }
        return true;
    }

    private static void tick(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (player.level().isClientSide) return;
        if (player.onGround()) JUMPED.remove(player);
        CRITICAL.remove(player);
    }

    private static void rescue(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide || !player.isAlive()
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        float health = player.getHealth();
        float absorption = player.getAbsorptionAmount();
        if (event.getNewDamage() < health + absorption || !wearing(player, ICE.get())) return;
        long now = player.level().getGameTime();
        if (player.getCooldowns().isOnCooldown(ICE.get()) || player.getPersistentData().getLong(ICE_READY) > now) return;
        player.getPersistentData().putLong(ICE_READY, now + ICE_COOLDOWN);
        player.getCooldowns().addCooldown(ICE.get(), ICE_COOLDOWN);
        if (health < 2) player.setHealth(2);
        event.setNewDamage(Math.max(0, health - 2) + absorption);
    }

    private static void critical(CriticalHitEvent event) {
        var player = event.getEntity();
        if (player.level().isClientSide) return;
        CRITICAL.remove(player);
        if (event.isCriticalHit() && event.getTarget() instanceof LivingEntity target && wearing(player, GARNET.get())) {
            CRITICAL.put(player, target);
        }
    }

    // Wait for damage to land so blocked or canceled critical hits cannot set a target on fire.
    private static void ignite(LivingDamageEvent.Post event) {
        if (event.getNewDamage() > 0 && event.getSource().is(DamageTypes.PLAYER_ATTACK)
                && event.getSource().getDirectEntity() instanceof Player player && !player.level().isClientSide
                && CRITICAL.remove(player, event.getEntity())) event.getEntity().igniteForSeconds(4);
    }
}

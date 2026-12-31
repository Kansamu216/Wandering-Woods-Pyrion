package dev.kansamu.pyrion;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

final class SampleVial extends Item {
    private static final String ECHO_UNTIL = "pyrion:echo_until";
    private static final int ECHO_SECONDS = 60;
    private static final int SALVAGE_TICKS = 15 * 20;
    private static final int SALVAGE_RADIUS = 5;
    final int tint;
    final Alchemy.Essence essence;
    private final Predicate<Player> drink;

    private SampleVial(int tint, Predicate<Player> drink) {
        super(new Properties().stacksTo(16).craftRemainder(Pyrion.VIAL.get()));
        this.tint = tint;
        this.drink = drink;
        this.essence = null;
    }

    SampleVial(Alchemy.Essence essence) {
        super(new Properties().stacksTo(16).craftRemainder(Pyrion.VIAL.get()));
        this.essence = essence;
        this.tint = essence.tint;
        this.drink = null;
    }

    static SampleVial glow() {
        return new SampleVial(0xe9f67a, player -> player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 1200)));
    }

    static SampleVial from(ItemStack sample) {
        if (sample.is(Items.GLOW_BERRIES)) return Pyrion.GLOW_VIAL.get();
        var signature = Infusion.of(sample);
        return signature == null ? null : signature.vial.get();
    }

    SampleVial(Infusion contents) {
        this(contents.tint, player -> switch (contents) {
            case TIDE -> player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 900));
            case DRIFT -> player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400));
            case RIME -> {
                boolean cold = player.getTicksFrozen() > 0;
                player.setTicksFrozen(0);
                yield player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160)) || cold;
            }
            case CINDER -> player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600));
            case ECHO -> false;
        });
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> text, TooltipFlag flag) {
        String hint = essence == null ? getDescriptionId() + ".effect" : "pyrion.essence.use";
        if (essence != null && essence.tool == null) hint = "pyrion.essence.use." + essence.key();
        text.add(Component.translatable(hint));
        if (this == Infusion.ECHO.vial.get()) text.add(Component.translatable("pyrion.echo.trail", ECHO_SECONDS));
        text.add(Component.translatable("pyrion.vial.study"));
    }

    private void open(Player player, InteractionHand hand) {
        if (!player.getAbilities().instabuild) {
            player.setItemInHand(hand, ItemUtils.createFilledResult(player.getItemInHand(hand), player,
                    new ItemStack(Pyrion.VIAL.get())));
        }
        player.getCooldowns().addCooldown(this, essence == Alchemy.Essence.BUBBLE ? SALVAGE_TICKS : 30);
        player.level().playSound(null, player.blockPosition(), essence == Alchemy.Essence.BUBBLE
                || essence == Alchemy.Essence.EMBER || this == Infusion.ECHO.vial.get()
                ? AudioBank.get("brew.stopper") : AudioBank.get("brew.drink"), SoundSource.PLAYERS, .52f, 1f);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || player.isSpectator()
                || player.getCooldowns().isOnCooldown(this)) return InteractionResult.PASS;
        if (essence == Alchemy.Essence.BUBBLE) return use(context.getLevel(), player, context.getHand()).getResult();
        boolean warmth = essence == Alchemy.Essence.EMBER;
        if (this != Infusion.ECHO.vial.get() && !warmth) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        var pos = context.getClickedPos();
        if (warmth) {
            if (!level.getBlockState(pos).is(Blocks.ICE) || !player.mayBuild() || !level.mayInteract(player, pos)
                    || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) return InteractionResult.FAIL;
            var thawed = level.dimensionType().ultraWarm() ? Blocks.AIR : Blocks.WATER;
            if (!level.setBlockAndUpdate(pos, thawed.defaultBlockState())) return InteractionResult.FAIL;
            level.sendParticles(ParticleTypes.CLOUD, pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, 4, .21, .12, .21, .01);
        } else {
            if (!SpellPage.seek(level, context, true)) return InteractionResult.FAIL;
            player.getPersistentData().putLong(ECHO_UNTIL, level.getGameTime() + 20L * ECHO_SECONDS);
        }
        open(player, context.getHand());
        return InteractionResult.CONSUME;
    }

    static boolean echoActive(Player player, long tick) {
        return tick < player.getPersistentData().getLong(ECHO_UNTIL);
    }

    // The vial cooldown is the whole salvage window. Normal contact still handles pickup and inventory limits.
    static void salvage(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level) || player.tickCount % 10 != 0
                || !player.getCooldowns().isOnCooldown(Alchemy.Essence.BUBBLE.vial.get())
                || !player.isAlive() || player.isSpectator() || !player.isUnderWater()) return;
        var center = player.getBoundingBox().getCenter();
        for (var drop : level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(SALVAGE_RADIUS))) {
            if (!drop.isAlive() || !drop.isInWater() || drop.hasPickUpDelay()) continue;
            var target = drop.getTarget();
            if (target != null && !target.equals(player.getUUID())) continue;
            var offset = center.subtract(drop.position());
            if (offset.lengthSqr() > SALVAGE_RADIUS * SALVAGE_RADIUS || !player.hasLineOfSight(drop)) continue;
            drop.setDeltaMovement(offset.scale(.1));
            drop.hurtMarked = true;
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, drop.getX(), drop.getY(), drop.getZ(),
                    3, .14, .2, .14, .02);
        }
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        boolean bubble = essence == Alchemy.Essence.BUBBLE;
        if ((bubble ? !player.isUnderWater() : drink == null) || this == Infusion.ECHO.vial.get()
                || player.isSpectator() || player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.pass(stack);
        }
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!bubble && !drink.test(player)) return InteractionResultHolder.fail(stack);
        open(player, hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }
}

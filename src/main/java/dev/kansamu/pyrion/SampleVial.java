package dev.kansamu.pyrion;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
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
import net.minecraft.world.phys.AABB;

final class SampleVial extends Item {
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
        text.add(Component.translatable("pyrion.vial.study"));
    }

    private void open(Player player, InteractionHand hand) {
        if (!player.getAbilities().instabuild) {
            player.setItemInHand(hand, ItemUtils.createFilledResult(player.getItemInHand(hand), player,
                    new ItemStack(Pyrion.VIAL.get())));
        }
        player.getCooldowns().addCooldown(this, 30);
        player.level().playSound(null, player.blockPosition(), PyrionSounds.RESEARCH_BLOOM.get(),
                SoundSource.PLAYERS, .52f, 1.25f);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || player.isSpectator()
                || player.getCooldowns().isOnCooldown(this)) return InteractionResult.PASS;
        boolean tide = essence == Alchemy.Essence.BUBBLE;
        boolean warmth = essence == Alchemy.Essence.EMBER;
        if (this != Infusion.ECHO.vial.get() && !tide && !warmth) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        var pos = context.getClickedPos();
        if (tide) {
            if (!liftItems(level, pos)) return InteractionResult.FAIL;
        } else if (warmth) {
            if (!level.getBlockState(pos).is(Blocks.ICE) || !player.mayBuild() || !level.mayInteract(player, pos)
                    || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) return InteractionResult.FAIL;
            var thawed = level.dimensionType().ultraWarm() ? Blocks.AIR : Blocks.WATER;
            if (!level.setBlockAndUpdate(pos, thawed.defaultBlockState())) return InteractionResult.FAIL;
            level.sendParticles(ParticleTypes.CLOUD, pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, 4, .21, .12, .21, .01);
        } else if (!SpellPage.seek(level, context, true)) return InteractionResult.FAIL;
        open(player, context.getHand());
        return InteractionResult.CONSUME;
    }

    private static boolean liftItems(ServerLevel level, BlockPos pos) {
        boolean lifted = false;
        for (var drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2.5, 1.5, 2.5))) {
            if (!drop.isAlive() || !drop.isInWater()) continue;
            var above = drop.blockPosition().above();
            if (!level.getFluidState(above).is(FluidTags.WATER) || !level.noCollision(drop, drop.getBoundingBox().move(0, 1, 0))) {
                continue;
            }
            drop.setDeltaMovement(0, .42, 0);
            drop.hurtMarked = true;
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, drop.getX(), drop.getY(), drop.getZ(),
                    12, .14, .2, .14, .02);
            lifted = true;
        }
        return lifted;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (drink == null || this == Infusion.ECHO.vial.get() || player.isSpectator() || player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.pass(stack);
        }
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!drink.test(player)) return InteractionResultHolder.fail(stack);
        open(player, hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }
}

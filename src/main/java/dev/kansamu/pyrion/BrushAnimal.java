package dev.kansamu.pyrion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

final class BrushAnimal extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> TUFT = SynchedEntityData.defineId(BrushAnimal.class, EntityDataSerializers.BOOLEAN);
    private long nextTuft;

    BrushAnimal(EntityType<? extends BrushAnimal> type, Level level) { super(type, level); }
    boolean boar() { return getType() == WoodlandFauna.BOAR.get(); }
    boolean tufted() { return entityData.get(TUFT); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(TUFT, true);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        if (boar()) {
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, false));
        } else {
            goalSelector.addGoal(1, new PanicGoal(this, 1.45));
            goalSelector.addGoal(3, new WildGroupGoal(this, 2));
        }
        goalSelector.addGoal(2, new TemptGoal(this, 1.1, Ingredient.of(boar() ? Items.BEETROOT : Items.CARROT), false));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, .86));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 5));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (!tufted() && level().getGameTime() >= nextTuft) entityData.set(TUFT, true);
        if (boar() && getTarget() != null && tickCount - getLastHurtByMobTimestamp() > 240) setTarget(null);
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (boar() || !held.is(Items.SHEARS) || !tufted() || !isAlive() || player.isSpectator()) {
            return super.mobInteract(player, hand);
        }
        if (!level().isClientSide) {
            nextTuft = level().getGameTime() + 4800;
            entityData.set(TUFT, false);
            player.getInventory().placeItemBackInInventory(new ItemStack(Pyrion.LOOM_SILK.get()));
            held.hurtAndBreak(1, player, getSlotForHand(hand));
            playSound(PyrionSounds.ANIMAL_SHEAR.get(), .65f, 1.26f);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("NextTuft", nextTuft);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        nextTuft = tag.getLong("NextTuft");
        entityData.set(TUFT, level().getGameTime() >= nextTuft);
    }
    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return boar() ? PyrionSounds.ANIMAL_BOAR.get() : PyrionSounds.ANIMAL_HARE.get();
    }

    @Override public int getAmbientSoundInterval() { return boar() ? 280 : 540; }
}

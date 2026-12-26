package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.neoforged.neoforge.event.EventHooks;

final class MossBadger extends PathfinderMob {
    private int fedUntil;

    MossBadger(EntityType<? extends MossBadger> type, Level world) { super(type, world); }

    @Override protected void registerGoals() {
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15, false));
        goalSelector.addGoal(2, new TemptGoal(this, 1, Ingredient.of(Pyrion.LANTERN_BED.get()), false));
        goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Player.class, 4, 1, 1.25));
        goalSelector.addGoal(4, new Forage());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, .82));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide && getTarget() != null && tickCount - getLastHurtByMobTimestamp() > 200) setTarget(null);
    }

    private final class Forage extends MoveToBlockGoal {
        Forage() { super(MossBadger.this, .85, 9, 3); }

        @Override public boolean canUse() { return tickCount >= fedUntil && super.canUse(); }

        @Override protected boolean isValidTarget(LevelReader world, BlockPos ground) {
            return world.hasChunkAt(ground) && world.getBlockState(ground.above()) == GroveCutting.ripe(Pyrion.LANTERN_BED.get());
        }

        @Override public void tick() {
            super.tick();
            if (!isReachedTarget() || tickCount < fedUntil || !isValidTarget(level(), blockPos)) return;
            fedUntil = tickCount + 1600;
            if (EventHooks.canEntityGrief(level(), MossBadger.this)) {
                level().setBlockAndUpdate(blockPos.above(), Pyrion.LANTERN_BED.get().defaultBlockState().setValue(GroveCutting.AGE, 1));
            }
            heal(2);
            playSound(PyrionSounds.ANIMAL_FORAGE.get(), .55f, .8f);
        }
    }
    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return PyrionSounds.ANIMAL_BADGER.get();
    }

    @Override public int getAmbientSoundInterval() { return 280; }
}

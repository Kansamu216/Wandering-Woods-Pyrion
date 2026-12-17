package dev.kansamu.pyrion;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class ForestGrazer extends PathfinderMob {
    private int cooldown;

    ForestGrazer(EntityType<? extends ForestGrazer> type, Level level) { super(type, level); }

    private boolean doe() { return getType() == WoodlandFauna.DOE.get(); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new PanicGoal(this,1.45));
        goalSelector.addGoal(2,new TemptGoal(this,1,Ingredient.of(doe() ? Items.SWEET_BERRIES : Items.SEAGRASS),false));
        goalSelector.addGoal(3,new WaterAvoidingRandomStrollGoal(this,.75));
        goalSelector.addGoal(4,new LookAtPlayerGoal(this,Player.class,6));
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if (cooldown>0 || (doe() ? !stack.is(Items.SWEET_BERRIES) || level().dimension()!=GroveTravel.WOODS : !stack.is(Items.SHEARS))) {
            return super.mobInteract(player,hand);
        }
        if (level() instanceof ServerLevel world) {
            if (doe()) {
                stack.consume(1,player);
                playSound(PyrionSounds.ANIMAL_NIBBLE.get(),1,1);
                cooldown=120;
                guide(world);
            } else {
                cooldown=2400;
                stack.hurtAndBreak(1,player,getSlotForHand(hand));
                playSound(PyrionSounds.ANIMAL_SHEAR.get(),1,.85f);
                spawnAtLocation(ForestFlora.POND_STAR.block.get());
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void guide(ServerLevel world) {
        var direction=Vec3.atCenterOf(CrownStone.SITE).subtract(position()).multiply(1,0,1).normalize();
        getNavigation().stop();
        getLookControl().setLookAt(getX()+direction.x*5,getEyeY(),getZ()+direction.z*5);
        for (int i=1;i<=12;i++) {
            var p=position().add(direction.scale(.52*i));
            world.sendParticles(ParticleTypes.END_ROD,p.x,p.y+1+i*.1,p.z,1,.06,.06,.06,0);
        }
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (cooldown>0 && --cooldown>0 && doe() && cooldown%24==0 && level().dimension()==GroveTravel.WOODS) guide((ServerLevel)level());
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ForageTime", cooldown);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        cooldown=tag.getInt("ForageTime");
    }
    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return doe() ? PyrionSounds.ANIMAL_DOE.get() : PyrionSounds.ANIMAL_TURTLE.get();
    }

    @Override public int getAmbientSoundInterval() { return 280; }
}

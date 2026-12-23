package dev.kansamu.pyrion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

@EventBusSubscriber(modid = Pyrion.ID)
public final class CaveHunter extends Monster {
    private static final EntityDataAccessor<Integer> WINDUP = SynchedEntityData.defineId(CaveHunter.class, EntityDataSerializers.INT);
    private int rest = 25;
    private Vec3 leap = Vec3.ZERO;

    CaveHunter(EntityType<? extends CaveHunter> type, Level level) {
        super(type, level);
        xpReward = 5;
    }

    static AttributeSupplier attributes(boolean cap) {
        return traits(cap ? 22 : 14, cap ? 3 : 4, cap ? .19 : .29, 0);
    }

    static AttributeSupplier traits(int health, int damage, double speed, int armor) {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ATTACK_DAMAGE, damage)
                .add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.ARMOR, armor).add(Attributes.FOLLOW_RANGE, 18).build();
    }

    // Patrols, phantoms and other special spawners can bypass the biome monster list.
    @SubscribeEvent
    public static void surface(FinalizeSpawnEvent event) {
        if (event.getLevel().getLevel().dimension() != GroveTravel.WOODS || !(event.getEntity() instanceof Enemy)
                || event.getEntity() instanceof CrownStag || event.getEntity().getY() < 44) return;
        switch (event.getSpawnType()) {
            case NATURAL, CHUNK_GENERATION, PATROL, EVENT, REINFORCEMENT, JOCKEY, STRUCTURE -> event.setSpawnCancelled(true);
            default -> { }
        }
    }

    static boolean canSpawn(EntityType<CaveHunter> type, ServerLevelAccessor world, MobSpawnType reason,
                            BlockPos pos, RandomSource random) {
        if (world.getLevel().dimension() != GroveTravel.WOODS || pos.getY() >= 40 || ArenaBoundary.contains(pos) || world.canSeeSky(pos)) return false;
        var biome = world.getBiome(pos);
        if (!biome.is(Pyrion.id("hanging_forest")) && !biome.is(Pyrion.id("glowroot_grotto"))
                && !biome.is(Pyrion.id("underriver"))) return false;
        return world.getBrightness(LightLayer.BLOCK, pos) <= 8 && world.getBrightness(LightLayer.SKY, pos) < 5
                && checkAnyLightMonsterSpawnRules(type, world, reason, pos, random);
    }

    @Override public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return 8 - level.getBrightness(LightLayer.BLOCK, pos);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(WINDUP, 0);
    }

    int winding() { return entityData.get(WINDUP); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, false) {
            @Override public boolean canUse() { return winding() == 0 && super.canUse(); }
            @Override public boolean canContinueToUse() { return winding() == 0 && super.canContinueToUse(); }
        });
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, .7));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // Existing caves may already have a patrol pursuing a player when the seal lights.
    @Override public boolean canAttack(net.minecraft.world.entity.LivingEntity target) {
        return !ArenaBoundary.protectedPlayer(target) && super.canAttack(target);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (level().dimension() == GroveTravel.WOODS && getY() >= 44 && getSpawnType() == MobSpawnType.NATURAL) {
            discard();
            return;
        }
        if (ArenaBoundary.protectedPlayer(getTarget())) {
            entityData.set(WINDUP, 0);
            setTarget(null);
            getNavigation().stop();
        }
        boolean cap = getType() == WoodlandFauna.SPORECAP.get();
        var target = getTarget();
        if (rest > 0) { rest--; return; }
        if (!cap && getType() != WoodlandFauna.SKITTER.get()) {
            specialAttack((ServerLevel)level(), target);
            return;
        }
        if (winding() == 0) {
            if (target == null || !onGround() || !hasLineOfSight(target)) return;
            double distance = distanceToSqr(target);
            if (cap ? distance > 13 : distance < 6 || distance > 35) return;
            leap = target.position().subtract(position()).multiply(1, 0, 1).normalize();
            entityData.set(WINDUP, cap ? 22 : 11);
            playSound(cap ? PyrionSounds.HUNTER_CAP.get() : PyrionSounds.HUNTER_SKITTER.get(), .85f, 1.35f);
        }
        getNavigation().stop();
        int remaining = winding() - 1;
        entityData.set(WINDUP, remaining);
        var world = (ServerLevel) level();
        if (cap && remaining % 3 == 0) {
            world.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getY() + 1, getZ(), 7, .6, .24, .6, .02);
        }
        if (remaining > 0) return;
        rest = cap ? 110 : 67;
        if (!cap) {
            setDeltaMovement(leap.scale(.71).add(0, .35, 0));
            hasImpulse = true;
            return;
        }
        world.sendParticles(ParticleTypes.POOF, getX(), getY() + .8, getZ(), 33, 1.3, .34, 1.3, .045);
        playSound(PyrionSounds.HUNTER_SPORE.get(), 1.1f, .7f);
        for (var player : world.getEntitiesOfClass(Player.class, getBoundingBox().inflate(4))) {
            if (canAttack(player) && distanceToSqr(player) < 16 && hasLineOfSight(player)) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 55, 0), this);
                player.hurt(damageSources().mobAttack(this), 3);
            }
        }
    }

    private void specialAttack(ServerLevel world, net.minecraft.world.entity.LivingEntity target) {
        boolean slate = getType() == WoodlandFauna.SLATEBACK.get();
        boolean thorn = getType() == WoodlandFauna.THORNTONGUE.get();
        double reach = slate ? 3.5 : thorn ? 9 : 7;
        if (target == null || !canAttack(target)) {
            entityData.set(WINDUP, 0);
            return;
        }
        if (winding() == 0) {
            if (distanceToSqr(target) > reach*reach || !hasLineOfSight(target)) return;
            leap = target.getEyePosition().subtract(getEyePosition()).normalize();
            entityData.set(WINDUP, slate ? 24 : 20);
            playSound(slate ? PyrionSounds.HUNTER_SLATE.get() : thorn ? PyrionSounds.HUNTER_THORN.get() : PyrionSounds.HUNTER_WRAITH.get(), 1, .7f);
        }
        getNavigation().stop();
        entityData.set(WINDUP, winding()-1);
        if (thorn && winding()%4 == 0) {
            for (int i=1; i<=9; i++) {
                var p = getEyePosition().add(leap.scale(i));
                world.sendParticles(ParticleTypes.COMPOSTER, p.x,p.y,p.z, 1, .08,.08,.08,0);
            }
        }
        if (winding()>0) return;
        rest = slate ? 84 : thorn ? 90 : 180;
        if (distanceToSqr(target) > reach*reach || !hasLineOfSight(target)) return;
        if (slate) {
            world.sendParticles(ParticleTypes.POOF,getX(),getY()+.24,getZ(),20,1,.1,1,.05);
            if (target.hurt(damageSources().mobAttack(this), 7)) target.knockback(1.3,getX()-target.getX(),getZ()-target.getZ());
        } else if (thorn) {
            var aim = getEyePosition().add(leap.scale(reach));
            if (target.getBoundingBox().inflate(.3).clip(getEyePosition(), aim).isPresent()
                    && target.hurt(damageSources().mobAttack(this), 2)) {
                target.addEffect(new MobEffectInstance(MobEffects.POISON, 50), this);
            }
        } else if (target.getLookAngle().dot(position().subtract(target.position()).normalize()) > .55) {
            target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 65), this);
        }
    }
}

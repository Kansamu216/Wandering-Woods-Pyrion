package dev.kansamu.pyrion;

import dev.kansamu.boss.CombatRead;
import dev.kansamu.boss.AttackMemory;
import dev.kansamu.boss.Encounter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class CrownStag extends Monster {
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(CrownStag.class, EntityDataSerializers.INT);
    private final EncounterBar bar = new EncounterBar(this, BossEvent.BossBarColor.GREEN);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(CrownStag.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> AIM = SynchedEntityData.defineId(CrownStag.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(CrownStag.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BROKEN_ROOTS = SynchedEntityData.defineId(CrownStag.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> DEFLECTED = SynchedEntityData.defineId(CrownStag.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> STRAIN = SynchedEntityData.defineId(CrownStag.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<org.joml.Vector3f> SOW_ORIGIN =
            SynchedEntityData.defineId(CrownStag.class,EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> HARVEST = SynchedEntityData.defineId(CrownStag.class, EntityDataSerializers.INT);
    private static final StagMove[] MOVES = StagMove.values();
    private final Encounter<StagMove> fight = StagMove.create();
    private final ArenaPresence arena = new ArenaPresence();
    private final BossBalance balance = new BossBalance(fight, this::parried, arena::contribute);
    private int recovery = 35, cycle;
    private int markedTarget = -1, observedTarget = -1;
    private CombatRead read = new CombatRead();
    private AttackMemory<StagMove> outcomes = new AttackMemory<>(220);
    private boolean connected;
    private StagMove previous = StagMove.IDLE;

    CrownStag(EntityType<? extends CrownStag> type, Level level) {
        super(type, level);
        xpReward = 45;
    }

    static AttributeSupplier attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 160).add(Attributes.ARMOR, 5)
                .add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.FOLLOW_RANGE, 44)
                .add(Attributes.KNOCKBACK_RESISTANCE, .8).add(Attributes.STEP_HEIGHT, 1.25)
                .add(Attributes.MOVEMENT_SPEED, .31).build();
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(ACTION, 0);
        data.define(START, 0L);
        data.define(AIM, 0f);
        data.define(SOW_ORIGIN,new org.joml.Vector3f());
        data.define(HARVEST, 0);
        data.define(PHASE, 0);
        data.define(BROKEN_ROOTS, 0);
        data.define(DEFLECTED, 0L);
        data.define(STRAIN, 0);
    }

    StagMove move() { return MOVES[entityData.get(ACTION)]; }
    float aim() { return entityData.get(AIM); }
    boolean enraged() { return entityData.get(PHASE) > 0; }
    Vec3 sowOrigin() { return new Vec3(entityData.get(SOW_ORIGIN)); }
    int harvest() { return entityData.get(HARVEST); }
    int brokenRoots() { return entityData.get(BROKEN_ROOTS); }
    float recoil(float partial) {
        return BossBalance.recoil(level().getGameTime()-entityData.get(DEFLECTED)+partial, entityData.get(STRAIN));
    }
    float elapsed(float partial) {
        return dev.kansamu.boss.AttackWindow.age(level().getGameTime(),entityData.get(START),partial,move().duration());
    }

    @Override public void tick() {
        float lastHeading=yBodyRot;
        super.tick();
        if (level().isClientSide && move()!=StagMove.IDLE && isAlive()) {
            yBodyRotO=lastHeading;
            yBodyRot=Mth.approachDegrees(lastHeading,-aim()*Mth.RAD_TO_DEG,32);
            yHeadRot=yBodyRot;
        }
    }

    private void publish() {
        var frame = fight.frame();
        if (frame.transforming() || frame.move()==StagMove.STAGGER) {
            resetBalance();
            markedTarget = -1;
        } else if (frame.move()==StagMove.IDLE) markedTarget=-1;
        if (frame.move()==StagMove.SOW) entityData.set(SOW_ORIGIN,position().toVector3f());
        entityData.set(HARVEST,0);
        entityData.set(PHASE, frame.phase());
        entityData.set(AIM, frame.yaw());
        entityData.set(START, frame.start());
        entityData.set(ACTION, frame.move().ordinal());
        entityData.set(BROKEN_ROOTS, fight.pressure());
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        // A pending channel must be telegraphed again on reload, never silently skipped or resolved.
        tag.putInt("CrownPhase", fight.frame().phase() - (move() == StagMove.RENEW ? 1 : 0));
        tag.putInt("CrownCycle", cycle);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        resetBalance();
        fight.restore(tag.getInt("CrownPhase"));
        cycle = Math.max(0, tag.getInt("CrownCycle"));
        publish();
    }

    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    float damageLimit() {
        if (move() == StagMove.EVOLVE || move() == StagMove.RENEW) return 0;
        if (fight.nextThreshold() == 0) return Float.MAX_VALUE;
        return Math.max(0, getHealth() - (float)(getMaxHealth() * fight.nextThreshold()));
    }

    private void resetBalance() {
        balance.reset();
        entityData.set(STRAIN, 0);
    }

    private void parried(int strength) {
        long tick = level().getGameTime();
        if (strength == BossBalance.LIMIT) {
            if (fight.interrupt(fight.frame(), tick, StagMove.STAGGER)) stagger();
            return;
        }
        entityData.set(DEFLECTED, tick);
        entityData.set(STRAIN, strength);
        playSound(PyrionSounds.STAG_SAP.get(), 1.6f, .78f + .32f * strength);
    }

    private void stagger() {
        publish();
        getNavigation().stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        bar.setColor(BossEvent.BossBarColor.WHITE);
        playSound(PyrionSounds.STAG_BREAK.get(), 2, .65f);
        invulnerableTime = 0;
    }

    private boolean counter(DamageSource source, float damage) {
        if (!(level() instanceof ServerLevel world) || !(source.getEntity() instanceof Player player)
                || !player.isAlive() || player.isSpectator() || player.level() != world) return false;
        boolean fruit = source.getDirectEntity() instanceof Snowball ball && ball.getItem().is(Pyrion.RESONANT_FRUIT.get());
        if (!fruit && (damage < 4 || source.getDirectEntity() != player && !source.is(DamageTypeTags.IS_PROJECTILE))) return false;
        int power = fruit ? StagMove.ROOT_BIND.focus() : 1;
        var outcome = fight.counter(StagMove.ROOT_BIND, world.getGameTime(), power);
        if (outcome == Encounter.Counter.MISSED) return false;
        arena.contribute(player);
        if (outcome == Encounter.Counter.WEAKENED) {
            entityData.set(BROKEN_ROOTS, fight.pressure());
            playSound(PyrionSounds.STAG_SAP.get(), 2, .9f + .35f * fight.pressure());
            return true;
        }
        stagger();
        return super.hurt(source, fruit ? 24 : damage);
    }

    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.getEntity() instanceof Player player && (!player.isAlive() || player.isSpectator()
                || player.level() != level() || !CrownStone.inside(player.blockPosition()))) return false;
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (move() == StagMove.EVOLVE) return false;
            if (move() == StagMove.RENEW) return counter(source, damage);
            if (damageLimit() <= 0) return false;
            if (source.getDirectEntity() instanceof Snowball ball && ball.getItem().is(Pyrion.RESONANT_FRUIT.get())) return false;
            if (move() == StagMove.STAGGER) damage *= 1.5f;
            if (move() == StagMove.TIDE && elapsed(0) >= 68) damage *= 1.3f;
        }
        boolean landed = super.hurt(source, damage);
        if (landed && damage > 0 && source.getEntity() instanceof Player player) arena.contribute(player);
        return landed;
    }

    @Override public void die(DamageSource source) {
        if (dead) return;
        super.die(source);
        if (dead && level() instanceof ServerLevel world) {
            HuntTrophies.award(world, this, source, arena);
            resetBalance();
            playSound(PyrionSounds.STAG_FADE.get(), 1.8f, 1);
            bar.removeAllPlayers();
            CrownStone.finish(world);
        }
    }

    @Override public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel world) {
            bar.removeAllPlayers();
            CrownStone.finish(world);
        }
        super.remove(reason);
    }

    private Player opponent(ServerLevel world) {
        Player nearest = null;
        for (var player : world.players()) {
            if (player.isAlive() && !player.isSpectator() && CrownStone.inside(player.blockPosition())) {
                bar.addPlayer(player);
                if (!canAttack(player)) continue;
                arena.include(player);
                if (nearest == null || distanceToSqr(player) < distanceToSqr(nearest)) nearest = player;
            } else bar.removePlayer(player);
        }
        return nearest;
    }

    private CombatRead.Habit observe(Player player,long tick) {
        if (player.getId()!=observedTarget) {
            observedTarget=player.getId();
            read=new CombatRead();
            outcomes=new AttackMemory<>(220);
        }
        return read.observeTarget(tick,getX(),getZ(),player.getX(),player.getZ(),
                player.isBlocking(),MinecraftCombat.restoring(player));
    }

    private void track(ServerLevel world, long tick, int age) {
        if (markedTarget==-1 || !(world.getEntity(markedTarget) instanceof Player player)
                || !canAttack(player) || !CrownStone.inside(player.blockPosition()) || !hasLineOfSight(player)) return;
        var habit=observe(player,tick);
        double dx=player.getX()-getX(), dz=player.getZ()-getZ();
        float heading=move().steer(age,aim(),(float)Math.atan2(dx,dz));
        if (heading!=aim() && fight.steer(fight.frame(),heading)) entityData.set(AIM,heading);
        if (move()!=StagMove.SWEEP || age!=StagMove.DECIDE) return;
        var next=move().finish(enraged(),age,dx,dz,aim(),habit);
        if (fight.branch(fight.frame(),tick,next)) entityData.set(ACTION,next.ordinal());
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        var world = (ServerLevel) level();
        long tick = world.getGameTime();
        var before = fight.frame();
        int severed=before.move()==StagMove.RENEW ? fight.pressure() : 0;
        if (!fight.advance(tick, (double)getHealth() / getMaxHealth())) return;
        if (before != fight.frame()) {
            if (fight.frame().move()==StagMove.IDLE && markedTarget>=0 && markedTarget==observedTarget
                    && world.getEntity(markedTarget) instanceof Player player && canAttack(player)
                    && CrownStone.inside(player.blockPosition()) && hasLineOfSight(player))
                outcomes.finish(previous,tick,connected);
            publish();
            if (move() == StagMove.RENEW) {
                getNavigation().stop();
                setDeltaMovement(0, getDeltaMovement().y, 0);
                playSound(PyrionSounds.STAG_BLOOM.get(), 1.7f, .75f);
            } else if (before.move() == StagMove.RENEW) {
                heal(getMaxHealth()*StagMove.renewFraction(severed));
                playSound(PyrionSounds.STAG_BLOOM.get(), 1.5f, 1.2f);
                recovery = 14;
            } else if (move() == StagMove.EVOLVE) {
                cycle = 0;
                recovery = 0;
                getNavigation().stop();
                setDeltaMovement(0, getDeltaMovement().y, 0);
                playSound(PyrionSounds.STAG_BLOOM.get(), 2, .5f);
            } else recovery = before.transforming() ? 6 : enraged() ? 11 : 19;
        }
        bar.setProgress(getHealth() / getMaxHealth());
        bar.setColor(switch (move()) {
            case RENEW -> BossEvent.BossBarColor.RED;
            case STAGGER -> BossEvent.BossBarColor.WHITE;
            default -> enraged() ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.GREEN;
        });
        if (move() == StagMove.RENEW) {
            int age = (int)elapsed(0);
            if (age > 0 && age % (age >= 80 ? 10 : 20) == 0) playSound(PyrionSounds.STAG_SAP.get(), 2, .6f + age * .012f);
        }
        if (!CrownStone.inside(blockPosition())) {
            var home = CrownStone.SITE.north(7);
            teleportTo(home.getX() + .5, home.getY(), home.getZ() + .5);
            resetBalance();
            if (!fight.frame().transforming()) stopCast(tick);
        }
        var target = opponent(world);
        if (target == null) {
            getNavigation().stop();
            if (arena.firstEmptyTick() && !fight.frame().transforming()) {
                resetBalance();
                observedTarget=-1;
                stopCast(tick);
            }
            if (arena.expired(world)) discard();
            return;
        }
        arena.resume();
        if (move() != StagMove.IDLE) {
            int age=(int)(tick-fight.frame().start());
            track(world,tick,age);
            perform(world,age);
            return;
        }
        getLookControl().setLookAt(target, 28, 25);
        double range = distanceTo(target);
        if (range > 3.5 && tickCount % 6 == 0) getNavigation().moveTo(target, enraged() ? 1.25 : 1.05);
        if (range <= 3.5) getNavigation().stop();
        var habit=hasLineOfSight(target) ? observe(target,tick) : null;
        if (recovery > 0) { recovery--; return; }
        if (range > 17 || habit==null) return;
        var next = StagMove.select(enraged(), cycle, range, habit,previous);
        next=StagMove.adjust(next,previous,range,habit,outcomes.misses(previous,tick));
        float angle = (float)Math.atan2(target.getX()-getX(), target.getZ()-getZ());
        // Aim inwards near the boundary. A seed must be reachable without leaving the arena.
        if (next==StagMove.SOW && !roomForSeeds(angle)) {
            angle=(float)Math.atan2(CrownStone.SITE.getX()+.5-getX(),CrownStone.SITE.getZ()+.5-getZ());
            if (!roomForSeeds(angle)) next=StagMove.ECHO;
        }
        if (!fight.cast(next,tick,angle)) return;
        connected=false;
        markedTarget=target.getId();
        previous=next;
        cycle++;
        getNavigation().stop();
        publish();
        switch (next) {
            case CHARGE -> playSound(PyrionSounds.STAG_BREATH.get(), 1.1f, 1.15f);
            case SOW, BLOOM, FORK, TIDE -> playSound(PyrionSounds.STAG_SAP.get(), 2, next==StagMove.TIDE ? .5f : 1.3f);
            case HEAVY, ECHO -> playSound(PyrionSounds.STAG_BELLOW.get(), 1, .79f);
            default -> playSound(PyrionSounds.STAG_BREATH.get(), 1, 1.2f);
        }
        perform(world,0);
    }

    private boolean roomForSeeds(float angle) {
        for (var cue:StagMove.SEEDS) {
            var p=position().add(new Vec3(StagMove.seedX(cue.pulse()),0,StagMove.seedZ(cue.pulse())).yRot(angle));
            if (!CrownStone.within((int)Math.floor(p.x),(int)Math.floor(p.z),23)) return false;
        }
        return true;
    }

    private boolean harvestSeeds(ServerLevel world,int age) {
        if (age<StagMove.SPROUT) return false;
        for (var cue:StagMove.SEEDS) {
            int lane=cue.pulse();
            if ((harvest() & (1<<lane))!=0) continue;
            if (age==cue.impact()) playSound(PyrionSounds.STAG_ROOTS.get(),1.4f,1.12f+.17f*lane);
            if (!StagMove.ripe(lane,age,harvest())) continue;
            for (var player:world.players()) {
                if (!canAttack(player) || !CrownStone.inside(player.blockPosition()) || !player.onGround()) continue;
                var p=player.position().subtract(sowOrigin()).yRot(-aim());
                if (!StagMove.tread(lane,age,harvest(),p.x,p.z,p.y)) continue;
                int mask=harvest() | (1<<lane);
                entityData.set(HARVEST,mask);
                arena.contribute(player);
                playSound(PyrionSounds.STAG_SAP.get(),1.5f,1.52f);
                if (Integer.bitCount(mask)>=2 && fight.interrupt(fight.frame(),world.getGameTime(),StagMove.STAGGER)) {
                    stagger();
                    return true;
                }
                break;
            }
        }
        return false;
    }

    private void stopCast(long tick) {
        fight.cancel(tick);
        publish();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        getNavigation().stop();
        recovery = 24;
    }

    private void perform(ServerLevel world, int age) {
        var move = move();
        if (move == StagMove.RENEW || move == StagMove.STAGGER) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            return;
        }
        if (move == StagMove.EVOLVE) {
            if (age == 30) playSound(PyrionSounds.STAG_BELLOW.get(), 1.25f, .65f);
            return;
        }
        setYRot((float)-Math.toDegrees(aim()));
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        if (move==StagMove.SOW && harvestSeeds(world,age)) return;
        if (move==StagMove.BLOOM && age==StagMove.CANOPY.get(1).impact())
            playSound(PyrionSounds.STAG_BLOOM.get(),1.65f,.75f);
        int hoofImpact = move.hoofImpact(age);
        boolean heavy = move.heavy(hoofImpact == StagMove.REBOUND ? 1 : 0);
        if (move.stomp() && age == hoofImpact-6)
            playSound(PyrionSounds.STAG_BREATH.get(), 1.35f, heavy ? .58f : .88f);
        if ((move == StagMove.CHARGE && age == move.impact-7) || (move == StagMove.BUCK && age == move.secondHit()-7))
            playSound(PyrionSounds.STAG_BELLOW.get(), 1.3f, .72f);
        if (age == hoofImpact && move!=StagMove.SOW) {
            switch (move) {
                case SWEEP, RETURN, BUCK, BOUND -> playSound(PyrionSounds.STAG_SWEEP.get(), 1, .7f);
                case CHARGE -> playSound(PyrionSounds.STAG_RUSH.get(), 1, .72f);
                case STAMP, HEAVY, ECHO -> playSound(PyrionSounds.STAG_STAMP.get(), 2, heavy ? .82f : 1.04f);
                default -> playSound(PyrionSounds.STAG_ROOTS.get(), 2, .58f);
            }
        }
        if (move.antlerOpener() && move!=StagMove.SWEEP && age==move.secondHit()) {
            switch (move) {
                case RETURN -> playSound(PyrionSounds.STAG_SWEEP.get(),1.25f,1.19f);
                case BUCK -> playSound(PyrionSounds.STAG_RUSH.get(),1.3f,.84f);
                case BOUND -> playSound(PyrionSounds.STAG_STAMP.get(),1.8f,.62f);
                default -> { }
            }
        }
        float forward=move.travel(age)-move.travel(age-1);
        float up=move.airborne(age)-move.airborne(age-1);
        setDeltaMovement(0, up==0 ? getDeltaMovement().y : 0, 0);
        if (forward!=0 || up!=0) {
            var delta=new Vec3(0,up,forward).yRot(aim());
            if (!CrownStone.within((int)Math.floor(getX()+delta.x), (int)Math.floor(getZ()+delta.z), 23)) {
                stopCast(world.getGameTime());
                return;
            }
            move(MoverType.SELF,delta);
            if (horizontalCollision || up>0 && verticalCollision) {
                stopCast(world.getGameTime());
                return;
            }
        }
        if (age < move.impact) return;
        var frame = fight.frame();
        var origin=move==StagMove.SOW ? sowOrigin() : position();
        for (var cue : move.cues(age)) {
            if (!cue.live(age) || move==StagMove.SOW && (harvest() & (1<<cue.pulse()))!=0) continue;
            var type = BossBalance.hit(move, cue);
            var targets = world.players().stream()
                    .filter(player -> CrownStone.inside(player.blockPosition()) && canAttack(player))
                    .filter(player -> move.connects(cue, age, player.getX()-origin.x, player.getZ()-origin.z,
                            player.getY()-origin.y, aim()) && hasLineOfSight(player))
                    .sorted(BossBalance.DEFENDERS_FIRST).toList();
            for (var player : targets) {
                if (!balance.contact(player, cue)) continue;
                boolean hit = PyrionShield.strike(player, damageSources().mobAttack(this), cue.damage(), type, balance);
                if (fight.frame() != frame || !isAlive()) return;
                if (hit && player.getId()==markedTarget) connected=true;
                if (hit) player.knockback(.68, getX()-player.getX(), getZ()-player.getZ());
            }
        }
    }
}

package dev.kansamu.pyrion;

import dev.kansamu.boss.CombatRead;
import dev.kansamu.boss.AttackMemory;
import dev.kansamu.boss.Encounter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.phys.AABB;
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
    private static final EntityDataAccessor<Integer> LAST_POD = SynchedEntityData.defineId(CrownStag.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> TREAD_TIME = SynchedEntityData.defineId(CrownStag.class, EntityDataSerializers.LONG);
    private static final StagMove[] MOVES = StagMove.values();
    private final Encounter<StagMove> fight = StagMove.create();
    private final ArenaPresence arena = new ArenaPresence();
    private final BossBalance balance = new BossBalance(fight, this::parried, arena::contribute);
    private int recovery = 35, cycle;
    // 1 = reannounce the whole retaliation, 2 = only the second warning is still owed.
    private int pendingStomp;
    private int markedTarget = -1, observedTarget = -1;
    private CombatRead read = new CombatRead();
    private final StagMove.Pressure pressure = new StagMove.Pressure();
    private float castLead;
    private AttackMemory<StagMove> outcomes = new AttackMemory<>(220);
    private boolean connected;
    private StagMove previous = StagMove.IDLE;

    CrownStag(EntityType<? extends CrownStag> type, Level level) {
        super(type, level);
        xpReward = 45;
    }

    static AttributeSupplier attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 320).add(Attributes.ARMOR, 5)
                .add(Attributes.ATTACK_DAMAGE, 11).add(Attributes.FOLLOW_RANGE, 44)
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
        data.define(LAST_POD,-1);
        data.define(TREAD_TIME,0L);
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
    int lastPod() { return entityData.get(LAST_POD); }
    float treadAge(float partial) { return level().getGameTime()-entityData.get(TREAD_TIME)+partial; }
    int brokenRoots() { return entityData.get(BROKEN_ROOTS); }
    float recoil(float partial) {
        if (lastPod()>=0) return BossBalance.recoil(treadAge(partial),move()==StagMove.STAGGER ? 2 : 1);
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
            pressure.forget();
            resetBalance();
            markedTarget = -1;
        } else if (frame.move()==StagMove.IDLE) markedTarget=-1;
        if (frame.move().sows()) entityData.set(SOW_ORIGIN,position().toVector3f());
        entityData.set(LAST_POD,-1);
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
        int phase = move() == StagMove.RENEW ? 1 : fight.frame().phase();
        tag.putInt("CrownPhase", phase);
        tag.putBoolean("CrownFruitBreak", phase == 2);
        tag.putInt("CrownCycle", cycle);
        tag.putInt("CrownStomp", unspentStomp(elapsed(0)));
    }

    private int unspentStomp(float age) {
        if (move() != StagMove.REND) return pendingStomp;
        return age < StagMove.REND.impact ? 1 : age < StagMove.REBOUND ? 2 : 0;
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        observedTarget = -1;
        pressure.forget();
        resetBalance();
        // Old phase 2 also meant a missed channel. Only a confirmed fruit break retires the gate.
        int phase = tag.getInt("CrownPhase");
        fight.restore(tag.getBoolean("CrownFruitBreak") ? phase : Math.min(phase, 1));
        int pending = tag.getInt("CrownStomp");
        pendingStomp = fight.frame().phase() == 1 && (pending == 1 || pending == 2) ? pending : 0;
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
            if (fight.interrupt(fight.frame(), tick, StagMove.STAGGER)) {
                stagger();
                playSound(PyrionSounds.STAG_BREAK.get(), 2, 1);
            }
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
        invulnerableTime = 0;
    }

    private static boolean thrownFruit(DamageSource source) {
        return source.getDirectEntity() instanceof Snowball ball && ball.getItem().is(Pyrion.RESONANT_FRUIT.get());
    }

    private boolean interruptRenewal(DamageSource source) {
        if (!(level() instanceof ServerLevel world) || !(source.getEntity() instanceof Player player)
                || !thrownFruit(source)) return false;
        if (fight.counter(StagMove.ROOT_BIND, world.getGameTime(), 1) != Encounter.Counter.BROKEN) return false;
        arena.contribute(player);
        stagger();
        playSound(AudioBank.get("boss.stag.interrupt"), 2, 1);
        // The fruit opens the window for the whole party, including a swing on this tick.
        boolean landed = super.hurt(source, getMaxHealth() * StagMove.FRUIT_DAMAGE_FRACTION);
        invulnerableTime = 0;
        return landed;
    }

    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.getEntity() instanceof Player player && (!player.isAlive() || player.isSpectator()
                || player.level() != level() || !CrownStone.inside(player.blockPosition()))) return false;
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (move() == StagMove.EVOLVE) return false;
            if (move() == StagMove.RENEW) return interruptRenewal(source);
            if (damageLimit() <= 0) return false;
            if (thrownFruit(source)) return false;
            if (source.getEntity() instanceof Player && move().braced(elapsed(0))) damage *= .55f;
            if (move() == StagMove.STAGGER) damage *= fight.frame().phase() == 2 ? 2.25f : 1.5f;
            if (move() == StagMove.TIDE && elapsed(0) >= StagMove.TIDE_END) damage *= 1.3f;
        }
        boolean landed = super.hurt(source, damage);
        if (landed && damage > 0 && source.getEntity() instanceof Player player) {
            arena.contribute(player);
            if (source.getDirectEntity() == player && player.getId() == observedTarget
                    && distanceToSqr(player) <= 4.6 * 4.6 && hasLineOfSight(player))
                pressure.melee(player.getId(), level().getGameTime());
        }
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
            previous=StagMove.IDLE;
            read=new CombatRead();
            outcomes=new AttackMemory<>(220);
        }
        var habit = read.observeTarget(tick,getX(),getZ(),player.getX(),player.getZ(),
                player.isBlocking(),MinecraftCombat.restoring(player));
        pressure.observe(player.getId(), tick, distanceTo(player), habit);
        return habit;
    }

    private void track(ServerLevel world, long tick, int age) {
        if (markedTarget==-1 || !(world.getEntity(markedTarget) instanceof Player player)
                || !canAttack(player) || !CrownStone.inside(player.blockPosition()) || !hasLineOfSight(player)) return;
        var habit=observe(player,tick);
        double dx=player.getX()-getX(), dz=player.getZ()-getZ();
        float heading=move().steer(age,aim(),(float)Math.atan2(dx,dz) + castLead);
        if (heading!=aim() && fight.steer(fight.frame(),heading)) entityData.set(AIM,heading);
        if (move()!=StagMove.SWEEP || age!=StagMove.DECIDE) return;
        var next=move().finish(enraged(),age,dx,dz,aim(),habit);
        if (fight.branch(fight.frame(),tick,next)) {
            // An intercepted sweep's lead belongs only to its antler pass, never to the leap.
            castLead = 0;
            entityData.set(ACTION,next.ordinal());
        }
    }

    boolean advanceFight(ServerLevel world, long tick) {
        var before = fight.frame();
        // Keep the damage cap live, but let both warned impacts finish before the next channel.
        boolean stomping = pendingStomp != 0 || before.move() == StagMove.REND
                && tick - before.start() < StagMove.REND.duration();
        // Compare at the same float precision as damageLimit, including custom maximum health.
        double threshold = fight.nextThreshold();
        boolean reached = getHealth() <= (float)(getMaxHealth() * threshold);
        if (!fight.advance(tick, !stomping && reached ? threshold : 1)) return false;
        if (before != fight.frame()) {
            if (fight.frame().move()==StagMove.IDLE && markedTarget>=0 && markedTarget==observedTarget
                    && world.getEntity(markedTarget) instanceof Player player && canAttack(player)
                    && CrownStone.inside(player.blockPosition()) && hasLineOfSight(player))
                outcomes.finish(previous,tick,connected);
            if (before.move()==StagMove.RENEW && fight.frame().move()==StagMove.IDLE) {
                // Only the fruit counter keeps phase 2. Re-arm the same threshold before healing.
                fight.restore(1);
                fight.advance(tick, 1);
                fight.cast(StagMove.REND,tick,before.yaw());
                heal(getMaxHealth() * StagMove.RENEW_FRACTION);
                playSound(AudioBank.get("boss.stag.renew"), 1.8f, 1);
            }
            publish();
            if (move() == StagMove.RENEW) {
                getNavigation().stop();
                setDeltaMovement(0, getDeltaMovement().y, 0);
                playSound(PyrionSounds.STAG_BLOOM.get(), 1.7f, .75f);
            } else if (move() == StagMove.EVOLVE) {
                cycle = 0;
                recovery = 0;
                getNavigation().stop();
                setDeltaMovement(0, getDeltaMovement().y, 0);
                playSound(AudioBank.get("boss.stag.molt"), 2, 1);
            } else recovery = before.transforming() ? 6 : enraged() ? 5 : 8;
        }
        return true;
    }

    // Resume only with an opponent present. Never heal twice or replay a hit which already went out.
    void resumeStomp(long tick) {
        if (pendingStomp == 0) return;
        long start = tick - (pendingStomp == 2 ? StagMove.RESET_HOOVES : 0);
        if (fight.cast(StagMove.REND, start, aim())) {
            pendingStomp = 0;
            publish();
        }
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        var world = (ServerLevel) level();
        long tick = world.getGameTime();
        if (!advanceFight(world, tick)) return;
        bar.setProgress(getHealth() / getMaxHealth());
        bar.setColor(switch (move()) {
            case RENEW, REND -> BossEvent.BossBarColor.RED;
            case STAGGER -> BossEvent.BossBarColor.WHITE;
            default -> enraged() ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.GREEN;
        });
        if (move() == StagMove.RENEW) {
            int age = (int)elapsed(0);
            if (age == 36 || age == StagMove.ROOT_WARNING)
                playSound(PyrionSounds.STAG_SAP.get(), 1.6f, age == 36 ? 1 : 1.25f);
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
                pressure.forget();
                stopCast(tick);
            }
            if (arena.expired(world)) discard();
            return;
        }
        arena.resume();
        resumeStomp(tick);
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
        var response = pressure.choose(target.getId(), tick, enraged(), range, next, previous);
        if (response != null) next = response.move();
        float angle = (float)Math.atan2(target.getX()-getX(), target.getZ()-getZ());
        if (next.sows() && !roomForSeeds(next,angle)) {
            if (roomForSeeds(next,angle+StagMove.SEED_TURN)) angle+=StagMove.SEED_TURN;
            else if (roomForSeeds(next,angle-StagMove.SEED_TURN)) angle-=StagMove.SEED_TURN;
            else next=enraged() ? StagMove.ECHO : StagMove.STAMP;
        }
        beginCast(next,target,tick,angle,response);
    }

    void beginCast(StagMove next,Player target,long tick,float angle) {
        beginCast(next,target,tick,angle,null);
    }

    private void beginCast(StagMove next, Player target, long tick, float angle, StagMove.Response response) {
        float lead = response == null ? 0 : response.lead();
        if (!fight.cast(next,tick,angle + lead)) return;
        castLead = lead;
        pressure.committed(tick, response);
        if (response != null) BossPressure.note(this, target.getId(), response.strategy(), next);
        connected=false;
        markedTarget=target.getId();
        previous=next;
        cycle++;
        getNavigation().stop();
        publish();
        switch (next) {
            case CHARGE -> playSound(PyrionSounds.STAG_BREATH.get(), 1.1f, 1.15f);
            case SOW, BLOOM, FORK, TIDE -> playSound(PyrionSounds.STAG_SAP.get(), 2, next==StagMove.TIDE ? .5f : 1.3f);
            case HEAVY, ECHO -> playSound(PyrionSounds.STAG_BELLOW.get(), 1, 1.15f);
            case STAMP -> { } // The hoof warning plays six ticks before impact.
            default -> playSound(PyrionSounds.STAG_BREATH.get(), 1, 1.2f);
        }
        perform((ServerLevel)level(),0);
    }

    private boolean roomForSeeds(StagMove next,float angle) {
        for (var cue:StagMove.SEEDS) {
            if (next.seedDeadline(cue.pulse())==0) continue;
            var p=position().add(new Vec3(StagMove.seedX(cue.pulse()),0,StagMove.seedZ(cue.pulse())).yRot(angle));
            var floor=BlockPos.containing(p).below();
            if (!CrownStone.within(floor.getX(),floor.getZ(),23)
                    || !level().getBlockState(floor).isFaceSturdy(level(),floor,Direction.UP)
                    || !level().noCollision(AABB.ofSize(p.add(0,.91,0),.62,1.8,.62))) return false;
        }
        return true;
    }

    void stepOnSeed(Player player,long tick) {
        var frame=fight.frame();
        if (!frame.move().sows() || !player.onGround() || !canAttack(player)
                || !CrownStone.inside(player.blockPosition())) return;
        var p=player.position().subtract(sowOrigin()).yRot(-aim());
        int lane=frame.move().seedAt(tick-frame.start(),harvest(),p.x,p.z,p.y);
        if (lane<0) return;
        int mask=harvest() | (1<<lane);
        entityData.set(HARVEST,mask);
        arena.contribute(player);
        if (mask == (1 << lane) || tick - entityData.get(TREAD_TIME) >= 8)
            playSound(AudioBank.get("boss.stag.crush"), 1.55f, 1);
        if ((frame.move()==StagMove.BLOOM || Integer.bitCount(mask)>=2)
                && fight.interrupt(frame,tick,StagMove.STAGGER)) stagger();
        entityData.set(LAST_POD,lane);
        entityData.set(TREAD_TIME,tick);
    }

    private void stopCast(long tick) {
        // Leaving the arena before impact defers the warning just like an unload.
        pendingStomp = unspentStomp(tick - fight.frame().start());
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
        if (move == StagMove.EVOLVE) return;
        setYRot((float)-Math.toDegrees(aim()));
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        if (move.sows() && age>=StagMove.SPROUT) {
            for (var player:world.players()) {
                stepOnSeed(player,world.getGameTime());
                if (move()!=move) return;
            }
            if (age == StagMove.SPROUT && harvest() == 0)
                playSound(AudioBank.get("boss.stag.sprout"), 1.25f, 1);
            if (move==StagMove.SOW) for (var cue:StagMove.SEEDS)
                if (age==cue.impact() && (harvest() & (1<<cue.pulse()))==0)
                    playSound(AudioBank.get("boss.stag.burst"), 1.5f, 1 + .05f * cue.pulse());
        }
        if (move==StagMove.BLOOM && age==StagMove.CANOPY.get(1).impact())
            playSound(PyrionSounds.STAG_BLOOM.get(),1.65f,.75f);
        int hoofImpact = move.hoofImpact(age);
        boolean heavy = move==StagMove.REND || move.heavy(hoofImpact == StagMove.REBOUND ? 1 : 0);
        if (move == StagMove.BOUND && age == StagMove.LAND_LOCK)
            playSound(PyrionSounds.STAG_BREATH.get(), 1.35f, .58f);
        if (move.stomp() && age == hoofImpact-6)
            playSound(PyrionSounds.STAG_BREATH.get(), 1.35f, heavy ? .95f : 1.12f);
        if ((move == StagMove.CHARGE && age == move.impact-7) || (move == StagMove.BUCK && age == move.secondHit()-7))
            playSound(PyrionSounds.STAG_BELLOW.get(), 1.15f, 1.2f);
        if (age == hoofImpact && move!=StagMove.SOW) {
            switch (move) {
                case SWEEP, RETURN, BUCK, BOUND -> playSound(PyrionSounds.STAG_SWEEP.get(), 1, .7f);
                case CHARGE -> playSound(PyrionSounds.STAG_RUSH.get(), 1, .72f);
                case REND -> playSound(age == StagMove.REBOUND ? AudioBank.get("boss.stag.wave")
                        : AudioBank.get("boss.stag.rend"), 2, 1);
                case STAMP, HEAVY, ECHO -> playSound(PyrionSounds.STAG_STAMP.get(), 2, heavy ? .82f : 1.04f);
                default -> playSound(PyrionSounds.STAG_ROOTS.get(), 2, .58f);
            }
        }
        if (move.antlerOpener() && move!=StagMove.SWEEP && age==move.secondHit()) {
            switch (move) {
                case RETURN -> playSound(AudioBank.get("boss.stag.return"), 1.25f, 1);
                case BUCK -> playSound(AudioBank.get("boss.stag.kick"), 1.3f, 1);
                case BOUND -> playSound(AudioBank.get("boss.stag.land"), 1.8f, 1);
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
        var origin=move.sows() ? sowOrigin() : position();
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
                // Hard scales mob attacks by 1.5 before armor. Leave a full-health hunter alive.
                float damage = world.getDifficulty() == net.minecraft.world.Difficulty.HARD
                        ? Math.min(13, cue.damage()) : cue.damage();
                boolean hit = PyrionShield.strike(player, damageSources().mobAttack(this), damage, type, balance, true);
                if (fight.frame() != frame || !isAlive()) return;
                if (hit && player.getId()==markedTarget) connected=true;
                if (hit) player.knockback(.68, getX()-player.getX(), getZ()-player.getZ());
            }
        }
    }
}

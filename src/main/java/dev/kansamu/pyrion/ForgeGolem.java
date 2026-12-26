package dev.kansamu.pyrion;

import dev.kansamu.boss.CombatRead;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.Encounter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static dev.kansamu.pyrion.WardenMove.*;

final class ForgeGolem extends Monster {
    static final int WAKE_TICKS = 54;
    private static final EntityDataAccessor<Long> AWAKENED = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.LONG);
    private static final ResourceKey<DamageType> SURGE = ResourceKey.create(Registries.DAMAGE_TYPE, Pyrion.id("forge_surge"));
    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> INTERRUPTS = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> VALVE = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> HELD = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.INT);
    private int operator = -1;
    private static final EntityDataAccessor<Long> DEFLECTED = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> STRAIN = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> DRIVE_START = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> AIM = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ENTRY = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> STRIDE = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> OUTGOING = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CUT_AT = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SEEKER_START = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Vector3f> SEEKER_POS = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> SEEKER_VEL = SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.VECTOR3);
    private static final List<EntityDataAccessor<Vector3f>> LANDINGS = List.of(
            SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.VECTOR3),
            SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.VECTOR3),
            SynchedEntityData.defineId(ForgeGolem.class, EntityDataSerializers.VECTOR3));
    private static final WardenMove[] ACTIONS = values();
    private final Encounter<WardenMove> fight = WardenMove.create();
    private final ArenaPresence arena = new ArenaPresence();
    private final BossBalance balance = new BossBalance(fight, this::parried, arena::contribute);
    private final ForgeTactics tactics = new ForgeTactics();
    private final EncounterBar bar = new EncounterBar(this, BossEvent.BossBarColor.YELLOW);
    private int cycle, recovery = 32;
    private WardenMove previous = IDLE;
    private int markedTarget = -1;
    private final Map<UUID,CombatRead> reads = new HashMap<>();
    private long nextIntercept, nextShot, nextStep;
    private long nextSeeker;
    private int seekerTarget;
    private ForgeSalvo.Guidance guidance;
    private int lastStep;
    private boolean connected;
    private float lastAim, currentAim;
    private long aimStart = Long.MIN_VALUE;
    private Vec3 previousFlight = Vec3.ZERO;
    private Vec3 currentFlight = Vec3.ZERO;

    ForgeGolem(EntityType<? extends ForgeGolem> type, Level level) {
        super(type, level);
        xpReward = 90;
    }

    static AttributeSupplier attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.ARMOR, 7)
                .add(Attributes.FOLLOW_RANGE, 46).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.STEP_HEIGHT, 1.25).add(Attributes.MOVEMENT_SPEED, .32).build();
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(AWAKENED, -1L);
        data.define(MOVE, 0);
        data.define(PHASE, 0);
        data.define(INTERRUPTS, 0);
        data.define(VALVE, BlockPos.ZERO);
        data.define(HELD, 0);
        data.define(DEFLECTED, 0L);
        data.define(STRAIN, 0);
        data.define(START, 0L);
        data.define(DRIVE_START, 0L);
        data.define(AIM, 0f);
        data.define(ENTRY, 0f);
        data.define(STRIDE, 0f);
        data.define(OUTGOING, 0);
        data.define(CUT_AT, 0);
        data.define(SEEKER_START, -1L);
        data.define(SEEKER_POS, new Vector3f());
        data.define(SEEKER_VEL, new Vector3f());
        for (var slot:LANDINGS) data.define(slot,new Vector3f());
    }
    List<ForgeSalvo.Landing> wave(int pulse) {
        var point=entityData.get(LANDINGS.get(pulse));
        return point.y==0 ? ForgeSalvo.wave(pulse) : ForgeSalvo.aimedWave(pulse,point.x,point.z);
    }
    WardenMove move() { return ACTIONS[entityData.get(MOVE)]; }
    WardenMove outgoing() { return ACTIONS[entityData.get(OUTGOING)]; }
    int cutAt() { return entityData.get(CUT_AT); }
    int phase() { return entityData.get(PHASE); }
    int interrupts() { return entityData.get(INTERRUPTS); }
    BlockPos valve() { return entityData.get(VALVE); }
    boolean hasValve() { return !valve().equals(BlockPos.ZERO); }
    int held() { return entityData.get(HELD); }
    float recoil(float partial) {
        return BossBalance.recoil(level().getGameTime()-entityData.get(DEFLECTED)+partial, entityData.get(STRAIN));
    }
    float aim() { return entityData.get(AIM); }
    float stride() { return entityData.get(STRIDE); }
    float seekerAge(float partial) {
        long start = entityData.get(SEEKER_START);
        return start<0 ? -1 : level().getGameTime()-start+partial;
    }
    Vec3 seekerVelocity() { return new Vec3(entityData.get(SEEKER_VEL)); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key==SEEKER_VEL && level().isClientSide) {
            previousFlight=currentFlight;
            currentFlight=seekerVelocity();
        }
    }
    private Vec3 flightEntry() {
        return previousFlight.lengthSqr()>.01 ? previousFlight : seekerVelocity();
    }
    Vec3 seekerDirection(float partial) {
        float age=seekerAge(partial);
        float fraction=age-(int)age;
        return flightEntry().lerp(seekerVelocity(),Curve.ease(fraction,0,1));
    }
    Vec3 seekerPosition(float partial) {
        var velocity=seekerVelocity();
        // Hermite segment with the incoming tangent from the last sync.
        // Both ends coincide with the server's traced segment.
        return new Vec3(entityData.get(SEEKER_POS)).add(velocity.scale(partial-1))
                .add(flightEntry().subtract(velocity).scale(partial*(1-partial)*(1-partial)));
    }

    void awaken() {
        entityData.set(AWAKENED, level().getGameTime());
        recovery = 16;
    }

    float wakeAge(float partial) {
        long start = entityData.get(AWAKENED);
        return start < 0 ? WAKE_TICKS + 20 + tickCount + partial : Math.max(0, level().getGameTime() - start + partial);
    }

    @Override public boolean isPushable() { return wakeAge(0)>=WAKE_TICKS && !move().transforming() && super.isPushable(); }

    @Override protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (move()==IDLE && wakeAge(0)>=WAKE_TICKS) playSound(PyrionSounds.GOLEM_STEP.get(),1.35f,.95f);
    }
    @Override public void knockback(double strength, double x, double z) {
        if (wakeAge(0)>=WAKE_TICKS && !move().transforming()) super.knockback(strength,x,z);
    }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            long start=entityData.get(START);
            lastAim=start==aimStart ? currentAim : aim();
            currentAim=aim();
            aimStart=start;
        }
    }
    float facing(float partial) {
        float heading = level().isClientSide && aimStart==entityData.get(START)
                ? Mth.lerp(partial,lastAim,currentAim) : aim();
        if (move()==IDLE) heading=-Mth.rotLerp(partial,yBodyRotO,yBodyRot)*Mth.DEG_TO_RAD;
        float delta = (float)Math.IEEEremainder(entityData.get(ENTRY)-heading,2*Math.PI);
        float age=level().getGameTime()-entityData.get(START)+partial;
        return heading+delta*(1-Curve.ease(age,0,5));
    }
    float elapsed(float partial) {
        return Math.clamp(level().getGameTime() - entityData.get(START) + partial, 0f, (float)move().duration());
    }
    float driveAge(float partial) {
        return phase() < 2 ? 0 : Math.max(0,level().getGameTime()-entityData.get(DRIVE_START)+partial);
    }
    private void publish() {
        var frame = fight.frame();
        int age=(int)elapsed(0);
        boolean carry=move()!=IDLE && age<move().duration() && frame.move()!=IDLE && move()!=frame.move();
        entityData.set(OUTGOING,carry ? move().ordinal() : 0);
        entityData.set(CUT_AT,carry ? age : 0);
        entityData.set(ENTRY,facing(0));
        entityData.set(MOVE, frame.move().ordinal());
        if (frame.phase()==2 && phase()<2) entityData.set(DRIVE_START,level().getGameTime());
        entityData.set(PHASE, frame.phase());
        entityData.set(START, frame.start());
        entityData.set(AIM, frame.yaw());
        entityData.set(INTERRUPTS, fight.pressure());
        if (move()!=INFUSE && !(move()==EXPOSED && held()==ForgeCourt.HOLD_TICKS)) {
            operator = -1;
            entityData.set(VALVE, BlockPos.ZERO);
            entityData.set(HELD, 0);
        }
        if (frame.transforming() || move()==EXPOSED) resetBalance();
        if (frame.transforming() || move()==EXPOSED || move()==INFUSE) stopSeeker();
        getNavigation().stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        bar.setColor(move() == EXPOSED ? BossEvent.BossBarColor.WHITE : phase() == 2 ? BossEvent.BossBarColor.RED
                : phase() == 1 ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.YELLOW);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        if (wakeAge(0)<WAKE_TICKS+16) tag.putLong("ForgeAwakened",entityData.get(AWAKENED));
        tag.putInt("ForgePhase", fight.frame().phase());
        tag.putInt("ForgeStep", move() == INFUSE && elapsed(0) < IGNITION ? 5 : cycle);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        if (tag.contains("ForgeAwakened")) {
            entityData.set(AWAKENED, Math.min(level().getGameTime(),tag.getLong("ForgeAwakened")));
            recovery = Math.clamp(WAKE_TICKS+16-(int)wakeAge(0),0,16);
        }
        stopSeeker();
        resetBalance();
        markedTarget = -1;
        fight.restore(tag.getInt("ForgePhase"));
        cycle = Math.max(0, tag.getInt("ForgeStep"));
        publish();
    }
    float damageLimit() {
        if (wakeAge(0)<WAKE_TICKS || fight.frame().transforming()) return 0;
        return Math.max(0, getHealth() - (float)(getMaxHealth() * fight.nextThreshold()));
    }
    private void resetBalance() {
        balance.reset();
        entityData.set(STRAIN, 0);
    }

    private void parried(int strength) {
        long tick = level().getGameTime();
        if (strength == BossBalance.LIMIT) {
            if (fight.interrupt(fight.frame(), tick, EXPOSED)) vent();
            return;
        }
        entityData.set(DEFLECTED, tick);
        entityData.set(STRAIN, strength);
        playSound(PyrionSounds.GOLEM_GUARD.get(), 1.6f, .84f + .25f * strength);
    }

    private void vent() {
        markedTarget = -1;
        publish();
        playSound(PyrionSounds.GOLEM_VENT.get(), 1.75f, 1);
        invulnerableTime = 0;
    }
    private float counterDamage(float amount) {
        return move() == EXPOSED ? amount * 1.75f : amount;
    }

    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        if (move().transforming()) return false;
        if (level().isClientSide || damageLimit() <= 0 || !(source.getEntity() instanceof Player player)
                || player.level()!=level() || player.isSpectator() || !player.isAlive()
                || damage<=0 || !CrownStone.inForge(player.blockPosition())) return false;
        long tick = level().getGameTime();
        if (source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile) {
            tactics.ranged(player.getId(),tick);
            var volley=tactics.volley(player.getId());
            boolean hit=super.hurt(source,counterDamage(damage*volley.multiplier(tick)));
            if (hit) {
                arena.contribute(player);
                volley.hit(tick);
                playSound(PyrionSounds.GOLEM_GUARD.get(),1.4f,.81f);
            }
            return hit;
        }
        // A large opponent can be hit on the near face while its centre is out of reach.
        if (player != source.getDirectEntity() || (distanceToSqr(player) > POSTURE.reach() * POSTURE.reach()
                && !player.canInteractWithEntity(this, 0))
                || !hasLineOfSight(player)) return false;
        if (move() == INFUSE && elapsed(0) < IGNITION) {
            if (damage < 4) return false;
            var result = fight.counter(VENT,tick,1);
            if (result == Encounter.Counter.MISSED) return false;
            arena.contribute(player);
            if (result == Encounter.Counter.WEAKENED) {
                tactics.struck(player.getId(),tick);
                entityData.set(INTERRUPTS, fight.pressure());
                playSound(PyrionSounds.GOLEM_GUARD.get(), 1, 1.13f);
                return true;
            }
            vent();
        } else if (move() == GUARD && elapsed(0) < GUARD.combo.beats().getFirst().cue().impact()) {
            if (!POSTURE.behind(player.getX()-getX(),player.getZ()-getZ(),aim())) return false;
            if (!fight.interrupt(fight.frame(), tick, EXPOSED)) return false;
            arena.contribute(player);
            vent();
        }
        boolean landed=super.hurt(source, counterDamage(damage));
        if (landed) {
            arena.contribute(player);
            tactics.struck(player.getId(), tick);
        }
        return landed;
    }
    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }
    @Override public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel world && reason.shouldDestroy()) {
            bar.removeAllPlayers();
            CrownStone.releaseForge(world);
        }
        super.remove(reason);
    }
    @Override public void die(DamageSource source) {
        if (dead) return;
        super.die(source);
        if (dead && level() instanceof ServerLevel world) {
            HuntTrophies.award(world, this, source, arena);
            resetBalance();
            stopSeeker();
            playSound(PyrionSounds.GOLEM_DOWN.get(),2,1);
            bar.removeAllPlayers();
            CrownStone.releaseForge(world);
        }
    }
    private static boolean restoring(Player player) {
        if (!player.isUsingItem() || player.getHealth() >= player.getMaxHealth()) return false;
        var item = player.getUseItem();
        if (item.has(DataComponents.FOOD)) return true;
        var potion = item.get(DataComponents.POTION_CONTENTS);
        if (potion == null) return false;
        for (var effect : potion.getAllEffects()) {
            if (effect.is(MobEffects.HEAL) || effect.is(MobEffects.REGENERATION)) return true;
        }
        return false;
    }

    private CombatRead.Habit observe(Player player, long tick) {
        return reads.computeIfAbsent(player.getUUID(),id -> new CombatRead())
                .observeTarget(tick,getX(),getZ(),player.getX(),player.getZ(),player.isBlocking(),restoring(player));
    }

    private Player opponent(ServerLevel world) {
        Player closest = null;
        Player healing = null;
        Player shooter = null;
        long tick = world.getGameTime();
        if (tickCount%100==0) {
            reads.keySet().removeIf(id -> world.getPlayerByUUID(id)==null);
            tactics.forgetExpired(tick);
        }
        for (var player : world.players()) {
            if (!player.isAlive() || player.isSpectator() || !CrownStone.inForge(player.blockPosition())) {
                bar.removePlayer(player);
                reads.remove(player.getUUID());
                continue;
            }
            bar.addPlayer(player);
            if (!canAttack(player)) continue;
            arena.include(player);
            if (closest == null || distanceToSqr(player) < distanceToSqr(closest)) closest = player;
            if (!hasLineOfSight(player)) continue;
            var habit = observe(player,tick);
            if (distanceToSqr(player)>36 && player.isUsingItem() && player.getTicksUsingItem()>=6
                    && player.getUseItem().getItem() instanceof ProjectileWeaponItem) {
                tactics.ranged(player.getId(),tick);
            }
            if (tactics.pursuing(player.getId(),tick) && distanceToSqr(player)>25) shooter=player;
            if (habit.recovering() && tick>=nextIntercept && tick>=nextShot && distanceToSqr(player)<=24*24
                    && (healing==null || distanceToSqr(player)<distanceToSqr(healing))) healing = player;
        }
        if (move()==IDLE && recovery==0 && healing!=null) return healing;
        return shooter!=null ? shooter : closest;
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        var world = (ServerLevel)level();
        long tick = world.getGameTime();
        bar.setProgress(getHealth()/getMaxHealth());
        var before = fight.frame();
        if (!fight.advance(tick, (double)getHealth()/getMaxHealth())) return;
        if (before != fight.frame()) {
            if (!fight.frame().transforming() && !before.move().combo.beats().isEmpty()) {
                tactics.finish(markedTarget,previous,tick,connected);
            }
            publish();
            recovery = before.move().sidestep()!=0 ? 0 : 12 - phase()*5;
            if (fight.frame().transforming()) {
                for (var slot:LANDINGS) entityData.set(slot,new Vector3f());
                cycle = 2;
                previous = IDLE;
                markedTarget = -1;
                playSound(PyrionSounds.GOLEM_VENT.get(), 2, .81f);
            }
        }
        if (!CrownStone.inForge(blockPosition())) {
            var center = CrownStone.FLOOR_CENTER;
            teleportTo(center.getX()+.5, center.getY(), center.getZ()+.5);
            markedTarget = -1;
            resetBalance();
            stopSeeker();
            fight.cancel(tick);
            publish();
            recovery = 20;
        }
        int wake=(int)wakeAge(0);
        if (wake==1) playSound(PyrionSounds.GOLEM_AWAKEN.get(),2.4f,1);
        if (wake==38) playSound(PyrionSounds.GOLEM_LOCK.get(),2.1f,1);
        var target = opponent(world);
        if (target == null) {
            markedTarget = -1;
            stopSeeker();
            getNavigation().stop();
            if (arena.firstEmptyTick() && !fight.frame().transforming()) {
                resetBalance();
                fight.cancel(tick);
                publish();
                recovery = 25;
            }
            if (arena.expired(world)) discard();
            return;
        }
        arena.resume();
        if (wake<WAKE_TICKS) {
            getNavigation().stop();
            if (wake>=25) {
                float yaw=(float)Math.toDegrees(Math.atan2(getX()-target.getX(),target.getZ()-getZ()));
                setYRot(Mth.approachDegrees(getYRot(),yaw,5));
                setYBodyRot(getYRot());
                setYHeadRot(getYRot());
            }
            return;
        }
        updateSeeker(world,tick);
        if (move().transforming()) {
            for (var beat:move().combo.beats()) {
                if (elapsed(0)!=beat.cue().impact()-ForgeSalvo.FLIGHT-ForgeSalvo.FUSE) continue;
                var center=CrownStone.FLOOR_CENTER;
                entityData.set(LANDINGS.get(beat.cue().pulse()),new Vector3f(
                        (float)(target.getX()-center.getX()-.5),1,(float)(target.getZ()-center.getZ()-.5)));
            }
        }
        // The marked player owns the wind-up even when someone else moves closer.
        if (before.move()==DRAW && move()==IDLE && markedTarget!=-1) {
            var marked = world.getEntity(markedTarget);
            if (marked instanceof Player player && canAttack(player) && CrownStone.inForge(player.blockPosition())
                    && hasLineOfSight(player) && fight.cast(release(distanceTo(player)),tick,before.yaw())) {
                entityData.set(STRIDE,(float)Math.clamp(distanceTo(player)-2.8,0,4.7));
                publish();
            }
        } else if (move()!=IDLE && !fight.frame().transforming() && markedTarget!=-1) {
            var marked = world.getEntity(markedTarget);
            if (marked instanceof Player player && canAttack(player) && CrownStone.inForge(player.blockPosition())
                    && hasLineOfSight(player)) {
                int age=(int)elapsed(0);
                double x=player.getX()-getX(), z=player.getZ()-getZ();
                var habit=observe(player,tick);
                float bearing=move().handShot() ? ForgeTactics.aimShot(move(),x,z,habit)
                        : (float)Math.atan2(x,z);
                float heading=move().steer(age,aim(),bearing);
                if (heading!=aim() && fight.steer(fight.frame(),heading)) entityData.set(AIM,heading);
                var follow=tactics.reply(move(),phase(),age,x,z,aim(),habit,markedTarget,tick);
                if (follow!=IDLE && fight.interrupt(fight.frame(),tick,follow)) {
                    if (follow==FLASH) tactics.flashed(phase(),tick);
                    publish();
                } else if (phase()>0 && move().deciding(age)) {
                    var finish = move().finish(age,x,z,aim(),habit);
                    // The new finish shares the opener. Keep its start, stride and entry pose.
                    if (fight.branch(fight.frame(),tick,finish)) entityData.set(MOVE,finish.ordinal());
                }
            }
        }
        if (move() == IDLE) {
            getLookControl().setLookAt(target, 40, 25);
            double distance = distanceTo(target);
            float angle = (float)Math.atan2(target.getX()-getX(),target.getZ()-getZ());
            // Spend recovery finding a new angle after a miss. A stagger or
            // phase change always leaves the entire punish window open.
            boolean reset = !before.move().combo.beats().isEmpty() && before.move()!=INFUSE
                    && !before.transforming() && !connected && !tactics.pursuing(target.getId(),tick)
                    && random.nextInt(3)>=phase();
            if (reset && tick>=nextStep && distance>2 && distance<7.5 && onGround() && hasLineOfSight(target)
                    && !restoring(target) && circle(world,target,tick,angle)) return;
            if (distance <= 3.8) getNavigation().stop();
            else if (tickCount % 5 == 0 || getNavigation().isDone()) {
                double pace = 1.12 + .11*phase() + (distance>9 ? .32 : 0);
                getNavigation().moveTo(target, Mth.lerp(Curve.ease(wake,WAKE_TICKS,WAKE_TICKS+18),.38,pace));
            }
            if (recovery > 0) { recovery--; return; }
            if (distance > 29 || !hasLineOfSight(target)) return;
            var next = tactics.choose(phase(), cycle, distance, previous, observe(target,tick),
                    tick>=nextIntercept && tick>=nextShot, tick>=nextShot, random.nextInt(100),target.getId(),tick);
            if (next==IDLE) return;
            if (!fight.cast(next, tick, angle)) return;
            markedTarget = target.getId();
            tactics.opened(previous,random.nextInt(100));
            if (next==FLASH) tactics.flashed(phase(),tick);
            connected = false;
            entityData.set(STRIDE,(float)Math.clamp(distance-2.8,0,4.7));
            previous = next;
            if (next==INTERCEPT) nextIntercept = tick+140;
            if (next.handShot()) nextShot = tick+80-phase()*8;
            else if (next==INFUSE) {
                cycle = 0;
                entityData.set(VALVE, ForgeCourt.valve(world, target.position(), position()));
            }
            else cycle = Math.min(5,cycle+1);
            publish();
        }
        perform(world, (int)elapsed(0));
    }

    private void stopSeeker() {
        entityData.set(SEEKER_START,-1L);
        guidance=null;
    }

    // A single shoulder pod fires independently of the current melee cast.
    // The server owns the flight. Clients only interpolate its last step.
    private void updateSeeker(ServerLevel world, long tick) {
        long start=entityData.get(SEEKER_START);
        if (start<0) {
            if (phase()==0 || tick<nextSeeker || tick<nextShot
                    || !(world.getEntity(markedTarget) instanceof Player target) || !canAttack(target)
                    || !CrownStone.inForge(target.blockPosition())
                    || !ForgeSalvo.canPrime(move(),(int)elapsed(0),distanceTo(target)) || !hasLineOfSight(target)) return;
            entityData.set(SEEKER_START,tick);
            entityData.set(SEEKER_VEL,new Vector3f());
            seekerTarget=target.getId();
            nextSeeker=tick+(phase()==2 ? 82 : 112);
            playSound(PyrionSounds.GOLEM_LOCK.get(),1.3f,1.26f);
            return;
        }
        int flight=(int)(tick-start)-ForgeSalvo.PRIME;
        if (flight<0) return;
        if (flight>=ForgeSalvo.LIFE || flight>0 && guidance==null
                || !(world.getEntity(seekerTarget) instanceof Player marked)
                || !canAttack(marked) || !CrownStone.inForge(marked.blockPosition())) {
            stopSeeker();
            return;
        }
        Vec3 from;
        if (flight==0) {
            from=position().add(new Vec3(-1.12,3.47,0).yRot(aim()));
            var read=reads.get(marked.getUUID());
            double dx=marked.getX()-from.x, dz=marked.getZ()-from.z;
            double lead=Math.min(6,Math.hypot(dx,dz)*.54);
            if (read!=null && Math.hypot(read.velocityX(),read.velocityZ())<=.6) {
                dx+=read.velocityX()*lead;
                dz+=read.velocityZ()*lead;
            }
            float yaw=(float)Math.atan2(dx,dz);
            guidance=new ForgeSalvo.Guidance(yaw,false);
            playSound(PyrionSounds.GOLEM_LAUNCH.get(),1.7f,1.17f);
        } else {
            from=new Vec3(entityData.get(SEEKER_POS));
        }
        double dx=marked.getX()-from.x, dz=marked.getZ()-from.z;
        guidance=guidance.steer(flight,dx,dz);
        double speed=.59+.24*Curve.ease(flight,0,9);
        double descent=flight==0 || !guidance.locked()
                ? Math.clamp((marked.getY()+1-from.y)*speed/Math.max(2,Math.hypot(dx,dz)),-.61,.14)
                : seekerVelocity().y;
        if (from.y<=CrownStone.FLOOR_CENTER.getY()+1.15) descent=0;
        var velocity=new Vec3(0,descent,speed).yRot(guidance.yaw());
        Vec3 to=from.add(velocity);
        var obstacle=world.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
        if (obstacle.getType()!=HitResult.Type.MISS) to=obstacle.getLocation();
        Player first=null;
        double nearest=Double.POSITIVE_INFINITY;
        for (var player:world.players()) {
            if (!canAttack(player) || !CrownStone.inForge(player.blockPosition())) continue;
            var bounds=player.getBoundingBox().inflate(.26);
            var hit=bounds.contains(from) ? from : bounds.clip(from,to).orElse(null);
            if (hit!=null && from.distanceToSqr(hit)<nearest) {
                nearest=from.distanceToSqr(hit);
                first=player;
            }
        }
        if (first != null && first.hurt(damageSources().mobProjectile(this, this), 10)) missileHit(first);
        if (first!=null || obstacle.getType()!=HitResult.Type.MISS || !CrownStone.inForge(BlockPos.containing(to))) {
            stopSeeker();
            return;
        }
        entityData.set(SEEKER_POS,to.toVector3f());
        entityData.set(SEEKER_VEL,velocity.toVector3f());
    }

    private boolean circle(ServerLevel world, Player target, long tick, float angle) {
        var sideways = new Vec3(Math.cos(angle),0,-Math.sin(angle));
        double drift = target.getDeltaMovement().dot(sideways);
        int side = Math.abs(drift)>.07 ? (drift>0 ? 1 : -1) : -lastStep;
        if (side==0) side=random.nextBoolean() ? 1 : -1;
        if (!clearStep(world,sideways.scale(side))) {
            side=-side;
            if (!clearStep(world,sideways.scale(side))) return false;
        }
        if (!fight.cast(side<0 ? STEP_LEFT : STEP_RIGHT,tick,angle)) return false;
        lastStep=side;
        markedTarget=-1;
        nextStep=tick+58-8*phase();
        publish();
        return true;
    }

    private boolean clearStep(ServerLevel world, Vec3 step) {
        return supported(world,step) && supported(world,step.scale(2))
                && world.noCollision(this,getBoundingBox().expandTowards(step.scale(2)));
    }

    private boolean supported(ServerLevel world, Vec3 step) {
        var end=BlockPos.containing(position().add(step));
        var floor=end.below();
        return CrownStone.inForge(end) && world.getBlockState(floor).isFaceSturdy(world,floor,Direction.UP);
    }

    private void missileHit(Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,18,0,false,false,true),this);
        tactics.missileHit(player.getId(),level().getGameTime());
    }

    private boolean pressValve(ServerLevel world) {
        ServerPlayer standing = null;
        for (var player : world.players()) {
            if (!player.isAlive() || !player.onGround() || !ForgeCourt.onValve(valve(), player.position()) || !canAttack(player)) continue;
            standing = player;
            if (player.getId() == operator) break;
        }
        if (standing == null) {
            operator = -1;
            entityData.set(HELD, 0);
            return false;
        }
        int progress = standing.getId() == operator ? held() + 1 : 1;
        operator = standing.getId();
        entityData.set(HELD, progress);
        if (progress == 1) playSound(PyrionSounds.GOLEM_LOCK.get(), 1.1f, .78f);
        if (progress < ForgeCourt.HOLD_TICKS || !fight.interrupt(fight.frame(), world.getGameTime(), EXPOSED)) return false;
        arena.contribute(standing);
        vent();
        return true;
    }

    private void perform(ServerLevel world, int age) {
        if (move()==INFUSE && hasValve() && age < IGNITION && pressValve(world)) return;
        setYRot((float)-Math.toDegrees(aim()));
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        if (age==move().ignition()) playSound(PyrionSounds.GOLEM_JET.get(),1.8f,move()==VAULT ? .89f : 1.07f);
        if (move().rushing() && age==14) playSound(PyrionSounds.GOLEM_STEP.get(),1.45f,.86f);
        if (move().handShot() && age==move().combo.beats().getFirst().cue().impact()-9)
            playSound(PyrionSounds.GOLEM_LOCK.get(),1.6f,1.2f);
        if (move().sidestep()!=0 && (age==7 || age==11)) playSound(PyrionSounds.GOLEM_STEP.get(),1.12f,1.1f);
        float forward=move().advance(age,stride())-move().advance(age-1,stride());
        float side=move().lateral(age)-move().lateral(age-1);
        float up=move().airborne(age)-move().airborne(age-1);
        if (up!=0) {
            var offset = new Vec3(side,up,forward).yRot(aim());
            var floor=BlockPos.containing(getX()+offset.x,CrownStone.FLOOR_CENTER.getY(),getZ()+offset.z);
            setDeltaMovement(Vec3.ZERO);
            if (!CrownStone.inForge(floor) || !world.getBlockState(floor.below()).isFaceSturdy(world,floor.below(),Direction.UP)) {
                fight.cancel(world.getGameTime());
                publish();
                recovery=14;
                return;
            }
            move(MoverType.SELF,offset);
            if (horizontalCollision || up>0 && verticalCollision) {
                fight.cancel(world.getGameTime());
                publish();
                recovery=14;
                return;
            }
        } else if (forward!=0 || side!=0) {
            var offset = new Vec3(side,0,forward).yRot(aim());
            if (supported(world,offset)) move(MoverType.SELF,offset);
        }
        if (move().transforming()) {
            if (age==8 || age==21) playSound(PyrionSounds.GOLEM_LOCK.get(),1.8f,age==8 ? .75f : .98f);
            for (var wave:move().combo.beats()) {
                if (age==wave.cue().impact()-ForgeSalvo.FUSE-ForgeSalvo.FLIGHT) {
                    playSound(PyrionSounds.GOLEM_LAUNCH.get(),2,.8f);
                }
                if (age==wave.cue().impact()-ForgeSalvo.FUSE) playSound(PyrionSounds.GOLEM_GUARD.get(),1.65f,1.24f);
            }
        }
        var beat = move().combo.active(age);
        if (beat == null) return;
        var cue = beat.cue();
        if (move().heavy(cue) && age==cue.impact()-10)
            playSound(PyrionSounds.GOLEM_LOCK.get(),1.5f,.68f);
        if (move().swings(beat) && age==cue.impact()-(move()==FLASH ? 1 : 2)) {
            playSound(PyrionSounds.GOLEM_SWING.get(),1.45f,move()==FLASH ? 1.48f : cue.damage()>=11 ? .84f : 1.08f);
        }
        if (!cue.live(age)) return;
        if (age == cue.impact()) {
            if (move().slam(beat)) playSound(PyrionSounds.GOLEM_SLAM.get(),1.85f,move()==VAULT ? .82f : 1);
            else if (!move().swings(beat)) {
                switch (beat.kind()) {
                    case BOLT -> playSound(PyrionSounds.GOLEM_LAUNCH.get(),2.1f,.96f);
                    case BARRAGE, SURGE -> playSound(PyrionSounds.GOLEM_BURST.get(),2,.91f);
                    case OUTER -> playSound(PyrionSounds.GOLEM_VENT.get(),1.85f,.86f);
                    default -> playSound(PyrionSounds.GOLEM_SWING.get(),1.4f,.88f);
                }
            }
            if (move()==INFUSE) heal(36);
        }
        var center=CrownStone.FLOOR_CENTER;
        var targets = world.players().stream().filter(player -> canAttack(player) && CrownStone.inForge(player.blockPosition()))
                .filter(player -> beat.kind()==Edge.BARRAGE
                        ? ForgeSalvo.hits(wave(cue.pulse()),player.getX()-center.getX()-.5,player.getY()-center.getY(),player.getZ()-center.getZ()-.5)
                        : move().connects(beat,age,player.getX()-getX(),player.getZ()-getZ(),player.getY()-getY(),aim())
                        && hasLineOfSight(player)).sorted(BossBalance.DEFENDERS_FIRST).toList();
        var frame = fight.frame();
        var type = BossBalance.hit(frame.move(), beat);
        DamageSource source;
        if (type == BossBalance.Hit.UNBLOCKABLE) {
            source = new DamageSource(world.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SURGE), this);
        } else if (beat.kind() == Edge.BOLT) {
            source = damageSources().mobProjectile(this, this);
        } else {
            source = damageSources().mobAttack(this);
        }
        for (var player : targets) {
            if (!balance.contact(player, cue)) continue;
            boolean hit = PyrionShield.strike(player, source, cue.damage(), type, balance);
            if (fight.frame() != frame || !isAlive()) return;
            if (hit) {
                if (beat.kind()==Edge.BOLT || beat.kind()==Edge.BARRAGE) missileHit(player);
                if (player.getId()==markedTarget) connected=true;
                player.knockback(.55,getX()-player.getX(),getZ()-player.getZ());
            }
        }
    }
}

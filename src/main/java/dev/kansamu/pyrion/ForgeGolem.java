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
import net.minecraft.world.damagesource.DamageTypes;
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
    private final WardenValve plate = new WardenValve();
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
    private static final int INFUSION_INTERVAL = 4;
    private int cycle, recovery = 32;
    private WardenMove previous = IDLE;
    private int markedTarget = -1;
    private final Map<UUID,CombatRead> reads = new HashMap<>();
    private long nextIntercept, nextShot, nextStep;
    private long nextSeeker;
    private long nextValveSound;
    private int seekerTarget;
    private ForgeSalvo.Guidance guidance;
    private int lastStep;
    private boolean connected, pressureCast;
    private boolean vented;
    private float lastAim, currentAim;
    private long aimStart = Long.MIN_VALUE;
    private Vec3 previousFlight = Vec3.ZERO;
    private Vec3 currentFlight = Vec3.ZERO;

    ForgeGolem(EntityType<? extends ForgeGolem> type, Level level) {
        super(type, level);
        xpReward = 90;
    }

    static AttributeSupplier attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 555).add(Attributes.ARMOR, 7)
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
        return dev.kansamu.boss.AttackWindow.age(level().getGameTime(),entityData.get(START),partial,move().duration());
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
        if (move()!=INFUSE && move()!=VALVE_BREAK) clearValve();
        if (frame.transforming() || move().exposed()) resetBalance();
        if (frame.transforming() || move().exposed() || move()==INFUSE) {
            stopSeeker();
            tactics.watch(-1);
        }
        getNavigation().stop();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        bar.setColor(move().exposed() ? BossEvent.BossBarColor.WHITE : phase() == 2 ? BossEvent.BossBarColor.RED
                : phase() == 1 ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.YELLOW);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        if (wakeAge(0)<WAKE_TICKS+16) tag.putLong("ForgeAwakened",entityData.get(AWAKENED));
        tag.putInt("ForgePhase", fight.frame().phase());
        tag.putBoolean("ForgeVented", vented);
        tag.putInt("ForgeStep", move() == INFUSE && elapsed(0) < IGNITION ? INFUSION_INTERVAL : cycle);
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
        tactics.watch(-1);
        fight.restore(tag.getInt("ForgePhase"));
        vented = tag.getBoolean("ForgeVented");
        cycle = Math.clamp(tag.getInt("ForgeStep"), 0, INFUSION_INTERVAL);
        publish();
    }
    float damageLimit() {
        if (wakeAge(0)<WAKE_TICKS || fight.frame().transforming()) return 0;
        double floor = vented ? fight.nextThreshold() : Math.max(.2, fight.nextThreshold());
        return Math.max(0, getHealth() - (float)(getMaxHealth() * floor));
    }
    boolean infusionDue(double distance) {
        if (distance > 10) return false;
        return cycle >= INFUSION_INTERVAL || !vented && (phase()==0 && cycle>=2
                || phase()==2 && getHealth()<=getMaxHealth()*.25f);
    }

    private void resetBalance() {
        balance.reset();
        entityData.set(STRAIN, 0);
    }

    private void parried(int strength) {
        long tick = level().getGameTime();
        if (strength == BossBalance.LIMIT) {
            // The strike loop owns the defender and settles the break after shield resolution.
            fight.interrupt(fight.frame(), tick, EXPOSED);
            return;
        }
        entityData.set(DEFLECTED, tick);
        entityData.set(STRAIN, strength);
        playSound(PyrionSounds.GOLEM_GUARD.get(), 1.6f, .84f + .25f * strength);
    }

    private boolean vent(Player player, DamageSource source, float openingHit) {
        vented = true;
        markedTarget = -1;
        publish();
        if (move() == VALVE_BREAK) playSound(PyrionSounds.GOLEM_VENT.get(), 1.75f, 1);
        else if (openingHit > 0) playSound(AudioBank.get("boss.forge.backbreak"), 1.8f, 1);
        else playSound(AudioBank.get("boss.forge.exposed"), 1.75f, 1);
        invulnerableTime = 0;
        // Combine the opener and pressure release into one attributed hit. CrownStone
        // still caps the result after armor, even for a fully charged critical strike.
        boolean hit = super.hurt(source, move().ventDamage(getMaxHealth()) + move().counterDamage(openingHit));
        if (openingHit == 0) invulnerableTime = 0;
        else if (hit) tactics.struck(player.getId(), level().getGameTime());
        return hit;
    }

    @Override public boolean hurt(DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, damage);
        if (level().isClientSide || wakeAge(0)<WAKE_TICKS || move().transforming()
                || !(source.getEntity() instanceof Player player)
                || player.level()!=level() || player.isSpectator() || !player.isAlive()
                || damage<=0 || !CrownStone.inForge(player.blockPosition())) return false;
        // A counter at the floor must resolve before the damage cap is applied.
        boolean infusing = move()==INFUSE && elapsed(0)<IGNITION;
        boolean guarding = move()==GUARD && elapsed(0)<GUARD.combo.beats().getFirst().cue().impact();
        boolean locked = damageLimit()<=0;
        if (locked && (phase()!=2 || !infusing && !guarding)) return false;
        long tick = level().getGameTime();
        if (source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile) {
            if (locked) return false;
            tactics.ranged(player.getId(),tick);
            var volley=tactics.volley(player.getId());
            boolean hit=super.hurt(source,move().counterDamage(damage*volley.multiplier(tick)));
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
        if ((infusing || guarding) && !source.is(DamageTypes.PLAYER_ATTACK)) return false;
        if (infusing) {
            if (damage < 4) return false;
            var result = strikeVent(fight,tick,player.getX()-getX(),player.getZ()-getZ());
            if (result == Encounter.Counter.MISSED) return false;
            arena.contribute(player);
            if (result == Encounter.Counter.WEAKENED) {
                tactics.struck(player.getId(),tick);
                entityData.set(INTERRUPTS, fight.pressure());
                playSound(PyrionSounds.GOLEM_GUARD.get(), 1, 1.13f);
                return true;
            }
            return vent(player,source,damage);
        } else if (guarding) {
            if (!POSTURE.behind(player.getX()-getX(),player.getZ()-getZ(),aim())) return false;
            if (!fight.interrupt(fight.frame(), tick, EXPOSED)) return false;
            arena.contribute(player);
            return vent(player,source,damage);
        }
        boolean landed=super.hurt(source, move().counterDamage(damage));
        if (landed) {
            arena.contribute(player);
            tactics.struck(player.getId(), tick);
            if (player.getId()==markedTarget && source.is(DamageTypes.PLAYER_ATTACK)
                    && !move().transforming() && move()!=INFUSE && move()!=EXPOSED && move()!=VALVE_BREAK) {
                tactics.cut(markedTarget,tick);
                if (POSTURE.behind(player.getX()-getX(),player.getZ()-getZ(),aim())) tactics.rearHit(markedTarget,tick);
            }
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
    private CombatRead.Habit observe(Player player, long tick) {
        return reads.computeIfAbsent(player.getUUID(),id -> new CombatRead())
                .observeTarget(tick,getX(),getZ(),player.getX(),player.getZ(),player.isBlocking(),MinecraftCombat.restoring(player));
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
                // Offer a vent before the next melee combo after the three-wave barrage.
                cycle = move()==OVERDRIVE ? INFUSION_INTERVAL : INFUSION_INTERVAL - 1;
                previous = IDLE;
                markedTarget = -1;
                playSound(PyrionSounds.GOLEM_VENT.get(), 2, .81f);
            }
        }
        if (!CrownStone.inForge(blockPosition())) {
            var center = CrownStone.FLOOR_CENTER;
            teleportTo(center.getX()+.5, center.getY(), center.getZ()+.5);
            tactics.watch(-1);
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
            tactics.watch(-1);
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
        // A sidestep clears markedTarget but retains the same visible opponent's approach.
        if (move()==IDLE || move().sidestep()!=0)
            tactics.retainTarget(hasLineOfSight(target) ? target.getId() : -1);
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
                var beat=move().combo.active(age);
                if (beat!=null && age==beat.cue().impact()) tactics.impact(markedTarget,habit);
                var follow=pressureCast ? IDLE : tactics.reply(move(),phase(),age,x,z,aim(),habit,markedTarget,tick);
                if (follow!=IDLE && fight.interrupt(fight.frame(),tick,follow)) {
                    if (follow==FLASH) tactics.flashed(phase(),tick);
                    publish();
                } else if (phase()>0 && move().deciding(age)) {
                    var finish = move().finish(age,x,z,aim(),habit);
                    // The new finish shares the opener. Keep its start, stride and entry pose.
                    if (fight.branch(fight.frame(),tick,finish)) entityData.set(MOVE,finish.ordinal());
                }
            } else tactics.watch(-1);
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
                    && !MinecraftCombat.restoring(target) && circle(world,target,tick,angle)) return;
            if (distance <= 3.8) getNavigation().stop();
            else if (tickCount % 5 == 0 || getNavigation().isDone()) {
                double pace = 1.12 + .11*phase() + (distance>9 ? .32 : 0);
                getNavigation().moveTo(target, Mth.lerp(Curve.ease(wake,WAKE_TICKS,WAKE_TICKS+18),.38,pace));
            }
            if (recovery > 0) { recovery--; return; }
            if (distance > 29 || !hasLineOfSight(target)) return;
            // Pressure takes priority over recovery reads, including on a retry at the floor.
            var habit=observe(target,tick);
            var next = infusionDue(distance)
                    ? INFUSE : tactics.choose(phase(), cycle, distance, previous, habit,
                    tick>=nextIntercept && tick>=nextShot, tick>=nextShot, random.nextInt(100),target.getId(),tick);
            boolean behind=POSTURE.behind(target.getX()-getX(),target.getZ()-getZ(),aim());
            var response=tactics.pressure(target.getId(),tick,phase(),distance,behind,habit,next);
            if (response!=null) {
                next=response.move;
                // BACKDRAFT strikes behind the locked body, not behind a newly turned body.
                if (next==BACKDRAFT) angle=aim();
            }
            float sweepLead=ForgeTactics.sweepLead(next,distance,habit);
            if (!beginAttack(next,target,tick,angle+sweepLead)) return;
            if (Math.abs(sweepLead)>.01) BossPressure.note(this,target.getId(),"forge-cutoff",next);
            if (response!=null) {
                pressureCast=true;
                tactics.watch(-1);
                BossPressure.note(this,target.getId(),response.strategy,next);
            }
        }
        perform(world, (int)elapsed(0));
    }

    boolean beginAttack(WardenMove next, Player target, long tick, float angle) {
        if (next==IDLE || !fight.cast(next,tick,angle)) return false;
        markedTarget = target.getId();
        pressureCast=false;
        tactics.watch(markedTarget);
        tactics.opened(previous,random.nextInt(100));
        if (next==FLASH) tactics.flashed(phase(),tick);
        connected = false;
        entityData.set(STRIDE,(float)Math.clamp(distanceTo(target)-2.8,0,4.7));
        previous = next;
        if (next==INTERCEPT) nextIntercept = tick+140;
        if (next.handShot()) nextShot = tick+80-phase()*8;
        else if (next==INFUSE) {
            cycle = 0;
            entityData.set(VALVE, ForgeCourt.valve((ServerLevel)level(), target.position(), position()));
        }
        else cycle = Math.min(INFUSION_INTERVAL,cycle+1);
        publish();
        return true;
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
        if (first != null && !BossCombat.avoided(first, BossBalance.Hit.NORMAL, true)
                && first.hurt(damageSources().mobProjectile(this, this), 13)) missileHit(first);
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

    private void clearValve() {
        plate.reset();
        entityData.set(VALVE, BlockPos.ZERO);
        entityData.set(HELD, 0);
    }

    private boolean pressValve(ServerLevel world, int age) {
        ServerPlayer standing = null;
        for (var player : world.players()) {
            if (!player.isAlive() || !player.onGround() || !ForgeCourt.onValve(valve(), player.position()) || !canAttack(player)) continue;
            standing = player;
            if (plate.operating(player.getId())) break;
        }
        boolean opened = plate.sample(fight,world.getGameTime(),standing == null ? -1 : standing.getId());
        if (!opened && !plate.canFinish(age)) {
            clearValve();
            return false;
        }
        int progress = plate.held();
        entityData.set(HELD, progress);
        if (progress == 1 && world.getGameTime() >= nextValveSound) {
            playSound(AudioBank.get("boss.forge.hold"), 1.1f, 1);
            nextValveSound = world.getGameTime() + ForgeCourt.HOLD_TICKS;
        }
        if (!opened) return false;
        arena.contribute(standing);
        vent(standing,damageSources().playerAttack(standing),0);
        return true;
    }

    private void perform(ServerLevel world, int age) {
        if (move()==INFUSE && hasValve() && age < IGNITION && pressValve(world,age)) return;
        if (move()==VALVE_BREAK && age==move().duration()-12)
            playSound(PyrionSounds.GOLEM_LOCK.get(),1.3f,.7f);
        setYRot((float)-Math.toDegrees(aim()));
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        if (move() == DRAW && age == 0) playSound(AudioBank.get("boss.forge.draw"), 1.35f, 1);
        if (move() == INFUSE && age == 0 && held() == 0) playSound(PyrionSounds.GOLEM_JET.get(), 1.65f, 1);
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
                tactics.watch(-1);
                fight.cancel(world.getGameTime());
                publish();
                recovery=14;
                return;
            }
            move(MoverType.SELF,offset);
            if (horizontalCollision || up>0 && verticalCollision) {
                tactics.watch(-1);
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
            if (age == 8) playSound(PyrionSounds.GOLEM_LOCK.get(), 1.8f, .85f);
            for (var wave:move().combo.beats()) {
                if (age==wave.cue().impact()-ForgeSalvo.FUSE-ForgeSalvo.FLIGHT) {
                    if (move() == OVERDRIVE && wave.cue().pulse() == 0)
                        playSound(AudioBank.get("boss.forge.salvo"), 2, 1);
                    else playSound(PyrionSounds.GOLEM_LAUNCH.get(), 1.7f, 1.1f);
                }
                if (age == wave.cue().impact() - ForgeSalvo.FUSE)
                    playSound(AudioBank.get("boss.forge.warning"), 1.65f, 1.2f);
            }
        }
        var beat = move().combo.active(age);
        if (beat == null) return;
        var cue = beat.cue();
        if ((move()==PRESS || move()==REHEAT && !move().heavy(cue) || beat.kind()==Edge.LINE) && age==cue.impact()-7)
            playSound(PyrionSounds.GOLEM_LOCK.get(),1.25f,.85f);
        if (move()==INFUSE && age==IGNITION-8) playSound(PyrionSounds.GOLEM_LOCK.get(),1.6f,1.38f);
        if (move().heavy(cue) && age==cue.impact()-10)
            playSound(PyrionSounds.GOLEM_LOCK.get(),1.5f,.68f);
        if (move().swings(beat) && age==cue.impact()-(move()==FLASH ? 1 : 2)) {
            if (move() == FLASH) playSound(AudioBank.get("boss.forge.flash"), 1.45f, 1);
            else if (beat.kind() == Edge.LOW_EDGE) playSound(AudioBank.get("boss.forge.low"), 1.45f, 1);
            else playSound(PyrionSounds.GOLEM_SWING.get(), 1.45f, cue.damage() >= 11 ? .84f : 1.08f);
        }
        if (!cue.live(age)) return;
        if (age == cue.impact()) {
            if (move() == ECLIPSE && beat.kind() == Edge.RED)
                playSound(AudioBank.get("boss.forge.reverse"), 1.85f, 1);
            else if (move().slam(beat)) playSound(PyrionSounds.GOLEM_SLAM.get(),1.85f,move()==VAULT ? .82f : 1);
            else if (!move().swings(beat)) {
                switch (beat.kind()) {
                    case BOLT -> playSound(move() == SPLIT ? AudioBank.get("boss.forge.split")
                            : PyrionSounds.GOLEM_LAUNCH.get(), 2.1f, .96f);
                    case BARRAGE -> playSound(PyrionSounds.GOLEM_BURST.get(), 2, 1);
                    case SURGE -> playSound(AudioBank.get("boss.forge.surge"), 2, 1);
                    case THRUST -> playSound(AudioBank.get("boss.forge.thrust"), 1.45f, 1);
                    case LOW_EDGE -> playSound(AudioBank.get("boss.forge.low"), 1.45f, 1);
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
            boolean hit = PyrionShield.strike(player, source, move().strikeDamage(cue), type, balance, true);
            if (!isAlive()) return;
            if (fight.frame() != frame) {
                if (fight.frame().move()==EXPOSED) vent(player,damageSources().playerAttack(player),0);
                return;
            }
            if (hit) {
                if (beat.kind()==Edge.BOLT || beat.kind()==Edge.BARRAGE) missileHit(player);
                if (player.getId()==markedTarget) connected=true;
                player.knockback(.55,getX()-player.getX(),getZ()-player.getZ());
            }
        }
    }
}

package dev.kansamu.pyrion;

import dev.kansamu.boss.Cue;
import dev.kansamu.boss.Encounter;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.fluids.FluidType;
import org.joml.Vector3f;

final class LossaGuardian extends Monster {
    enum Kind {
        MARLIN(340, 8, 16),
        GUARD(400, 10, 17),
        EEL(440, 9, 18);

        final int health;
        final int armor;
        final int attack;

        Kind(int health, int armor, int attack) {
            this.health = health;
            this.armor = armor;
            this.attack = attack;
        }
    }

    enum Move implements Encounter.Move {
        SWIM(36), AIM(32), DASH(14), SHELL(40), WAVE(38), HUNT(46), CHARGE(32), SHOCK(8), RECOVER(34),
        THROW(45), PURSUIT(24), DIVE(40), BREACH(48), STUN(38), COIL(86), ABYSS(58), BITE(18),
        TIDECALL(240), FLOOD(24), BROKEN(80), PRESS(15), SWEEP(30), CLEAVE(30), RESET(14),
        RUPTURE(86), RIPOSTE(26), UPPERCUT(30);

        final int ticks;
        Move(int ticks) { this.ticks = ticks; }
        @Override public int duration() { return ticks; }
    }

    private static final Move[] MOVES = Move.values();
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> GUARD_PITCH = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DOUBLE_WAVE = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<BlockPos> ANCHOR = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Boolean> BREACHED = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> SLUICE = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> CORE_HIT = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.LONG);
    private static final Encounter.BreakRule<Move> DISCHARGE = new Encounter.BreakRule<>(Move.CHARGE, Move.RECOVER, 2, 8);
    private static final EntityDataAccessor<Float> REACH = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.FLOAT);
    private static final List<EntityDataAccessor<Vector3f>> SPINE = java.util.stream.IntStream.range(0, LossaEel.LINKS)
            .mapToObj(i -> SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.VECTOR3)).toList();
    static final int RING_TICKS = Move.WAVE.ticks / 2;
    private final Kind kind;
    private final EncounterBar bar = new EncounterBar(this, BossEvent.BossBarColor.BLUE);
    private final Encounter<Move> fight;
    private final ArenaPresence arena = new ArenaPresence();
    private final BossBalance balance;
    final LossaTrials site;
    final LossaBehavior behavior;
    BlockPos center;
    Vec3 heading = Vec3.ZERO;
    int cycle;

    LossaGuardian(EntityType<? extends LossaGuardian> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        fight = new Encounter<>(Move.SWIM, kind == Kind.GUARD
                ? List.of(new Encounter.Threshold<>(.5, Move.RUPTURE)) : List.of());
        balance = new BossBalance(fight, this::parried);
        site = LossaTrials.valueOf(kind.name());
        center = site.center;
        behavior = switch (kind) {
            case GUARD -> new LossaGuardCombat(this);
            case MARLIN -> new LossaMarlin(this);
            case EEL -> new LossaEel(this);
        };
        if (isMultipartEntity()) setId(ENTITY_COUNTER.getAndAdd(getParts().length + 1) + 1);
        setNoGravity(true);
        setPersistenceRequired();
    }

    static AttributeSupplier.Builder attributes(Kind kind) {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, kind.health).add(Attributes.ARMOR, kind.armor)
                .add(Attributes.ATTACK_DAMAGE, kind.attack).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, 32).add(Attributes.MOVEMENT_SPEED, .28);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(ACTION, 0);
        data.define(START, 0L);
        data.define(GUARD_PITCH, 0f);
        data.define(DOUBLE_WAVE, false);
        data.define(ANCHOR, BlockPos.ZERO);
        data.define(BREACHED, false);
        data.define(SLUICE, 0);
        data.define(CORE_HIT, -100L);
        data.define(REACH, 0f);
        for (var axis : SPINE) data.define(axis, new Vector3f());
    }

    @Override public void setId(int id) {
        super.setId(id);
        if (isMultipartEntity()) {
            var parts = getParts();
            for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
        }
    }

    @Override public boolean isMultipartEntity() {
        return behavior instanceof LossaEel || behavior instanceof LossaGuardCombat;
    }
    @Override public PartEntity<?>[] getParts() {
        if (behavior instanceof LossaGuardCombat guard) return guard.tide.parts;
        return behavior instanceof LossaEel eel ? eel.links : super.getParts();
    }

    @Override public AABB getBoundingBoxForCulling() {
        if (behavior instanceof LossaEel eel) return eel.bounds();
        if (breached() || move() == Move.TIDECALL || move() == Move.FLOOD || move() == Move.BROKEN)
            return new AABB(center).inflate(radius() + 3);
        double extra = move() == Move.THROW || move() == Move.PURSUIT ? reach() : 0;
        return super.getBoundingBoxForCulling().inflate(4 + extra);
    }

    Vec3 linkOffset(int index) { return new Vec3(entityData.get(SPINE.get(index))); }
    void linkOffset(int index, Vec3 offset) { entityData.set(SPINE.get(index), offset.toVector3f()); }
    void guardPitch(float pitch) { entityData.set(GUARD_PITCH, pitch); }
    void reach(float distance) { entityData.set(REACH, distance); }
    float reach() { return entityData.get(REACH); }
    boolean breached() { return entityData.get(BREACHED); }
    int sluice() { return entityData.get(SLUICE); }
    void sluice(int index) { entityData.set(SLUICE, index); }
    long coreHit() { return entityData.get(CORE_HIT); }
    void coreHit(long tick) { entityData.set(CORE_HIT, tick); }

    int bottom() { return center.getY() + site.bottom - site.center.getY(); }
    int top() { return center.getY() + site.top - site.center.getY(); }
    int radius() { return site.radius; }

    Kind kind() { return kind; }
    private SoundEvent attackSound() {
        return switch (kind) {
            case GUARD -> PyrionSounds.LOSSA_GUARD_ATTACK.get();
            case EEL -> PyrionSounds.LOSSA_EEL_ATTACK.get();
            case MARLIN -> PyrionSounds.LOSSA_MARLIN_ATTACK.get();
        };
    }
    private SoundEvent waveSound() {
        return switch (kind) {
            case GUARD -> PyrionSounds.LOSSA_GUARD_WAVE.get();
            case EEL -> PyrionSounds.LOSSA_EEL_SHOCK.get();
            case MARLIN -> PyrionSounds.LOSSA_MARLIN_WAVE.get();
        };
    }
    Move move() { return MOVES[entityData.get(ACTION)]; }
    float guardPitch() { return entityData.get(GUARD_PITCH); }
    boolean doubleWave() { return entityData.get(DOUBLE_WAVE); }
    boolean enraged() { return getHealth() <= getMaxHealth() * .5f; }
    float elapsed(float partialTick) {
        return Math.clamp(level().getGameTime() - entityData.get(START) + partialTick, 0f, (float)move().ticks);
    }
    float progress(float partialTick) { return elapsed(partialTick) / move().ticks; }

    void anchor(BlockPos pos) {
        center = pos.immutable();
        entityData.set(ANCHOR, center);
        begin(Move.SWIM);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == ANCHOR) center = entityData.get(ANCHOR);
    }

    @Override public boolean canDrownInFluidType(FluidType type) { return false; }
    @Override public boolean isPushedByFluid(FluidType type) { return false; }
    @Override public boolean isPushable() { return false; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (center != null) tag.putLong("TrialCenter", center.asLong());
        tag.putInt("TrialCycle", cycle);
        if (kind == Kind.GUARD) tag.putBoolean("SluiceBreached", breached());
        arena.save(tag);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        cycle = tag.getInt("TrialCycle");
        if (kind == Kind.GUARD) fight.restore(tag.getBoolean("SluiceBreached") ? 1 : 0);
        // Replay the approach and windup when the arena reloads.
        if (tag.contains("TrialCenter")) anchor(BlockPos.of(tag.getLong("TrialCenter")));
    }

    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override public void remove(RemovalReason reason) {
        bar.removeAllPlayers();
        super.remove(reason);
    }

    @Override public void die(DamageSource source) {
        if (dead) return;
        super.die(source);
        if (!dead || !(level() instanceof ServerLevel)) return;
        bar.removeAllPlayers();
        if (source.getEntity() instanceof Player player && participant(player)) LossaTrials.victory(this, center);
    }

    boolean inside(Vec3 point) {
        return point.subtract(center.getCenter()).horizontalDistanceSqr() <= radius() * radius()
                && point.y >= bottom() && point.y < top() + 1;
    }

    boolean vulnerable(Player player) {
        return player.level() == level() && player.isAlive() && !player.isSpectator()
                && !player.isCreative() && !player.getAbilities().invulnerable;
    }

    boolean participant(Player player) {
        return vulnerable(player) && inside(player.getBoundingBox().getCenter()) && player.isInWaterOrBubble();
    }

    @Override public boolean hurt(DamageSource source, float damage) {
        return hurtLink(source, damage, -1);
    }

    float damageLimit() {
        if (move() == Move.RUPTURE) return 0;
        if (fight.nextThreshold() == 0) return Float.MAX_VALUE;
        return Math.max(0, getHealth() - (float)(fight.nextThreshold() * getMaxHealth()));
    }

    boolean hurtLink(DamageSource source, float damage, int link) {
        if (!(source.getEntity() instanceof Player player)) {
            return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, damage);
        }
        if (!participant(player) || !inside(position())) return false;
        boolean weak = link >= 0 && LossaEel.node(link);
        if (link >= 0) damage *= weak ? 1.35f : .65f;
        if (move() == Move.STUN) damage *= 1.5f;
        if (behavior instanceof LossaGuardCombat guard) {
            if (damageLimit() <= 0) return false;
            if (guard.tide.strikeCore(source, damage, player)) return true;
            damage *= guard.defense(source, player);
        }
        if (kind == Kind.GUARD && move() == Move.RECOVER) damage *= 1.25f;
        if (move() == Move.BROKEN) damage *= 1.5f;
        boolean landed = super.hurt(source, damage);
        if (landed && isAlive() && move() == Move.CHARGE && damage >= 2 && source.getDirectEntity() == player) {
            var counter = fight.counter(DISCHARGE, level().getGameTime(), weak ? 2 : 1);
            if (counter == Encounter.Counter.BROKEN) {
                publish();
                playSound(SoundEvents.CONDUIT_DEACTIVATE, 1.3f, 1.4f);
            } else if (counter == Encounter.Counter.WEAKENED) playSound(SoundEvents.TRIDENT_HIT, .8f, 1.6f);
        }
        return landed;
    }

    private void parried(int strength) {
        if (strength == BossBalance.LIMIT && fight.interrupt(fight.frame(), level().getGameTime(), Move.RECOVER)) {
            publish();
            playSound(SoundEvents.TRIDENT_HIT, 1, .65f);
        }
    }

    private Player opponent(ServerLevel world) {
        Player nearest = null;
        Player retreating = null;
        var tide = move() == Move.TIDECALL && behavior instanceof LossaGuardCombat guard ? guard.tide : null;
        for (var player : world.players()) {
            if (!participant(player) || !canAttack(player)) {
                if (tide != null && tide.bound(player)) {
                    retreating = player;
                    continue;
                }
                bar.removePlayer(player);
                continue;
            }
            if (tide != null) tide.bind(player);
            bar.addPlayer(player);
            arena.include(player);
            if (nearest == null || distanceToSqr(player) < distanceToSqr(nearest)) nearest = player;
        }
        // Keep the countdown alive even when the last swimmer leaves the cylinder.
        return nearest != null ? nearest : retreating;
    }

    private void publish() {
        entityData.set(ACTION, fight.frame().move().ordinal());
        entityData.set(START, fight.frame().start());
        if (behavior instanceof LossaGuardCombat guard) {
            entityData.set(BREACHED, fight.frame().phase() > 0);
            guard.tide.enter(move());
        }
        if (move() == Move.WAVE) entityData.set(DOUBLE_WAVE, enraged());
        if ((move() == Move.SWIM || move() == Move.PRESS) && kind == Kind.GUARD) {
            entityData.set(GUARD_PITCH, 0f);
            reach(0);
        }
        setDeltaMovement(Vec3.ZERO);
    }

    void begin(Move next) {
        long now = level().getGameTime();
        fight.cancel(now);
        if (next != Move.SWIM) fight.cast(next, now, getYRot());
        publish();
        switch (next) {
            case AIM -> playSound(attackSound(), 1, .75f);
            case DASH -> playSound(attackSound(), 1.4f, kind == Kind.EEL ? .55f : 1.3f);
            case SHELL -> playSound(attackSound(), 1.25f, .7f);
            case WAVE -> playSound(waveSound(), 1.2f, .65f);
            case HUNT, COIL -> playSound(attackSound(), 1, .65f);
            case ABYSS -> playSound(waveSound(), 1.35f, .55f);
            case THROW -> playSound(attackSound(), 1, .85f);
            case SWEEP, CLEAVE, UPPERCUT -> playSound(attackSound(), 1, next == Move.SWEEP ? 1.2f : .58f);
            case RIPOSTE -> playSound(PyrionSounds.LOSSA_GUARD_ATTACK.get(), 1, 1.2f);
            case DIVE -> playSound(attackSound(), 1, .65f);
            case CHARGE -> playSound(waveSound(), 1.1f, 1.35f);
            case SHOCK -> playSound(PyrionSounds.LOSSA_EEL_SHOCK.get(), 1.5f, .7f);
            case TIDECALL -> playSound(PyrionSounds.LOSSA_GUARD_WAVE.get(), 1.6f, .65f);
            case BROKEN -> playSound(PyrionSounds.MATERIAL_ORE_BREAK.get(), 1.5f, .82f);
            case FLOOD -> playSound(PyrionSounds.LOSSA_GUARD_WAVE.get(), 2, .55f);
            default -> {}
        }
    }

    @Override protected void customServerAiStep() {
        var world = (ServerLevel) level();
        if (world.getDifficulty() == Difficulty.PEACEFUL || center == null) {
            discard();
            return;
        }
        if (move() != Move.BREACH && (!inside(position()) || !world.isWaterAt(blockPosition()))) {
            if (!world.isWaterAt(center)) {
                discard();
                return;
            }
            teleportTo(center.getX() + .5, center.getY() + .5, center.getZ() + .5);
            begin(Move.SWIM);
        }
        var target = opponent(world);
        if (target == null) {
            if (arena.firstEmptyTick()) begin(Move.SWIM);
            if (arena.expired(world)) discard();
            return;
        }
        if (!arena.firstEmptyTick()) begin(Move.SWIM);
        arena.resume();
        engage(world, target);
        bar.setProgress(getHealth() / getMaxHealth());
        bar.setColor(move() == Move.RECOVER || move() == Move.STUN || move() == Move.BROKEN ? BossEvent.BossBarColor.WHITE :
                enraged() ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.BLUE);
    }

    void engage(ServerLevel world, Player target) {
        long now = world.getGameTime();
        if (!fight.advance(now, getHealth() / getMaxHealth())) return;
        if (fight.frame().transforming() && move() != Move.RUPTURE) {
            balance.reset();
            publish();
            playSound(PyrionSounds.GOLEM_GUARD.get(), 1.8f, .58f);
        }
        if (move() != Move.TIDECALL && now - entityData.get(START) > move().ticks) begin(Move.SWIM);
        if (elapsed(0) >= move().ticks) {
            var next = behavior.nextMove();
            if (move() == Move.RECOVER || move() == Move.STUN || move() == Move.BROKEN || move() == Move.RESET) cycle++;
            begin(next);
        }
        var offset = target.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter());
        behavior.engage(world, target, (int) elapsed(0), offset);
    }

    void steer(Vec3 delta, double speed) {
        if (delta.lengthSqr() < .01) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        heading = delta.normalize();
        setDeltaMovement(heading.scale(Math.min(speed, delta.length())));
    }

    @Override public void travel(Vec3 input) {
        if (!(level() instanceof ServerLevel world) || !isEffectiveAi() || center == null || !isAlive()) return;
        if (heading.lengthSqr() > .01) {
            float yaw = (float)(-Math.atan2(heading.x, heading.z) * Mth.RAD_TO_DEG);
            float turn = move() == Move.SHELL ? 4 : move() == Move.RIPOSTE ? 24 : 16;
            setYRot(kind == Kind.GUARD ? Mth.approachDegrees(getYRot(), yaw, turn) : yaw);
            setYHeadRot(getYRot());
            setXRot(kind == Kind.GUARD ? 0 : (float)(-Math.atan2(heading.y, heading.horizontalDistance()) * Mth.RAD_TO_DEG));
        }
        var before = getBoundingBox().getCenter();
        var requested = getDeltaMovement();
        boolean breach = move() == Move.BREACH;
        double upper = top() + (breach ? 9 : 1) - getBbHeight();
        var step = new Vec3(requested.x, Mth.clamp(requested.y, bottom() - getY(), upper - getY()), requested.z);
        var destination = position().add(step);
        var offset = destination.subtract(center.getCenter());
        double radius = radius() - getBbWidth() * .5;
        if (offset.horizontalDistanceSqr() > radius * radius) {
            double scale = radius / offset.horizontalDistance();
            destination = new Vec3(center.getX() + .5 + offset.x * scale, destination.y,
                    center.getZ() + .5 + offset.z * scale);
            step = destination.subtract(position());
        }
        if (!world.isWaterAt(BlockPos.containing(destination)) && !(breach && destination.y >= top())) {
            step = Vec3.ZERO;
        }
        setDeltaMovement(step);
        move(MoverType.SELF, step);
        boolean blocked = getBoundingBox().getCenter().subtract(before).distanceToSqr(requested) > .0001;
        behavior.afterMove(world, before, blocked);
    }

    void strike(ServerLevel world, Cue cue, BossBalance.Hit hit, Predicate<Vec3> touches) {
        if (!cue.live(elapsed(0))) return;
        var frame = fight.frame();
        var origin = getBoundingBox().getCenter();
        for (var player : world.players()) {
            if (!participant(player) || !canAttack(player)) continue;
            var delta = player.getBoundingBox().getCenter().subtract(origin);
            if (!touches.test(delta) || !hasLineOfSight(player) || !balance.contact(player, cue)) continue;
            hitPlayer(player, damageSources().mobAttack(this), cue.damage(), hit);
            if (fight.frame() != frame || !isAlive()) return;
        }
    }

    void hitPlayer(Player player, DamageSource source, float damage, BossBalance.Hit hit) {
        PyrionShield.strike(player, source, damage, hit, balance);
    }

    @Override public void tick() {
        super.tick();
        yBodyRot = getYRot();
        if (behavior instanceof LossaEel eel && isAlive()) eel.updateSpine();
        if (behavior instanceof LossaGuardCombat guard && move() == Move.TIDECALL) {
            guard.tide.positionCore();
        }
        if (level().isClientSide && isAlive()) behavior.effects((int)elapsed(0));
    }
}

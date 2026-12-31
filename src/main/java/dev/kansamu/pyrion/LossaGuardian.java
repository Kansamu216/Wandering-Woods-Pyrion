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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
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
        MARLIN(650, 8, 19),
        GUARD(800, 10, 15),
        EEL(800, 9, 17);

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
        SWIM(36), AIM(32), DASH(14), SHELL(40), WAVE(38), HUNT(46), CHARGE(60), SHOCK(8), RECOVER(34),
        THROW(45), PURSUIT(24), DIVE(40), BREACH(48), STUN(38), COIL(86), ABYSS(82), BITE(18),
        TIDECALL(240), FLOOD(24), BROKEN(80), PRESS(15), SWEEP(30), CLEAVE(30), RESET(14),
        RUPTURE(86), RIPOSTE(26), UPPERCUT(30),
        TAIL_SWEEP(80), WATER_BLADES(80), PAS(112), SPIRAL(64), REPRISE(64), SHORT_VOLLEY(80),
        REFLOW(132), FAN(38), REBOUND(34);

        final int ticks;
        int blades() { return this==WATER_BLADES ? LossaDuet.COUNT : this==SHORT_VOLLEY ? 2 : 0; }
        Move(int ticks) { this.ticks = ticks; }
        // The encounter must accept counters through the longest retry. The synced tell ends shorter casts.
        @Override public int duration() { return this == CHARGE ? ticks + LossaEel.MAX_EXTENSION : ticks; }
    }

    private static final Move[] MOVES = Move.values();
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> GUARD_PITCH = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DOUBLE_WAVE = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<BlockPos> ANCHOR = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Boolean> BREACHED = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> ELECTRODES = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SLUICE = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> CORE_HIT = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.LONG);
    private static final Encounter.BreakRule<Move> DISCHARGE = new Encounter.BreakRule<>(Move.CHARGE, Move.RECOVER, 1, 8);
    private static final EntityDataAccessor<Float> REACH = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DOWN_SLOT = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SHARED = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> WARD = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> MARK = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.INT);
    static final float DUET_HEALTH = 840, WARD_CAPACITY = 72;
    private int brokenWards;
    private int wardSince;
    private boolean migratingPair;
    private static final EntityDataAccessor<Long> DUO_END = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.LONG);
    private static final List<EntityDataAccessor<Vector3f>> BLADES = java.util.stream.IntStream.range(0, 2 * LossaDuet.COUNT)
            .mapToObj(i -> SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.VECTOR3)).toList();
    private static final List<EntityDataAccessor<Vector3f>> SPINE = java.util.stream.IntStream.range(0, LossaEel.LINKS)
            .mapToObj(i -> SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.VECTOR3)).toList();
    private static final EntityDataAccessor<Integer> OUTGOING = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CUT_AGE = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CHARGE_EXTENSION = SynchedEntityData.defineId(LossaGuardian.class, EntityDataSerializers.INT);
    static final int RING_TICKS = Move.WAVE.ticks / 2;
    private final Kind kind;
    private final EncounterBar bar = new EncounterBar(this, BossEvent.BossBarColor.BLUE);
    private final Encounter<Move> fight;
    private final ArenaPresence arena = new ArenaPresence();
    private final BossBalance balance;
    final LossaTrials site;
    final LossaBehavior behavior;
    final LossaAudio audio = new LossaAudio(this);
    BlockPos center;
    Vec3 heading = Vec3.ZERO;
    int cycle;
    private int missingPartnerTicks;

    LossaGuardian(EntityType<? extends LossaGuardian> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        fight = new Encounter<>(Move.SWIM, kind == Kind.GUARD
                ? List.of(new Encounter.Threshold<>(.5, Move.RUPTURE)) : List.of());
        balance = new BossBalance(fight, this::parried, this::perfectGuard);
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
        data.define(ELECTRODES, -1);
        data.define(CORE_HIT, -100L);
        data.define(REACH, 0f);
        data.define(DOWN_SLOT, -1);
        data.define(SHARED, false);
        data.define(WARD, -1f);
        data.define(MARK, -1);
        data.define(DUO_END, 0L);
        for (var point : BLADES) data.define(point, new Vector3f());
        for (var axis : SPINE) data.define(axis, new Vector3f());
        data.define(OUTGOING, 0);
        data.define(CUT_AGE, 0);
        data.define(CHARGE_EXTENSION, 0);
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
        if (move() == Move.REFLOW || move().blades()>0 || move() == Move.PAS || move() == Move.REPRISE || move() == Move.SPIRAL)
            return new AABB(center).inflate(radius() + 3);
        if (behavior instanceof LossaEel eel) return eel.bounds();
        if (breached() || move() == Move.TIDECALL || move() == Move.FLOOD || move() == Move.BROKEN)
            return new AABB(center).inflate(radius() + 3);
        double extra = move() == Move.THROW || move() == Move.PURSUIT ? reach() : 0;
        return super.getBoundingBoxForCulling().inflate(4 + extra);
    }

    Vec3 linkOffset(int index) { return new Vec3(entityData.get(SPINE.get(index))); }
    // The dance origin is a world position, the normal is a direction. Keep the origin
    // relative to the synced arena anchor so a distant arena cannot round a warning by a block.
    private boolean danceOrigin(int index) { return index == 0 && LossaDance.paired(move()); }
    Vec3 bladePoint(int index) {
        var point = new Vec3(entityData.get(BLADES.get(index)));
        // Lightning rods are block centres. Store offsets from the anchor's lower corner
        // to keep the half-block even in far arenas and reserve zero for "no conductor".
        if (kind == Kind.EEL && index == 3 && point.lengthSqr() != 0)
            return Vec3.atLowerCornerOf(center).add(point);
        return danceOrigin(index) ? center.getCenter().add(point) : point;
    }
    void bladePoint(int index, Vec3 point) {
        var stored = danceOrigin(index) ? point.subtract(center.getCenter()) : point;
        if (kind == Kind.EEL && index == 3 && point.lengthSqr() != 0)
            stored = point.subtract(Vec3.atLowerCornerOf(center));
        entityData.set(BLADES.get(index), stored.toVector3f());
    }
    void linkOffset(int index, Vec3 offset) { entityData.set(SPINE.get(index), offset.toVector3f()); }
    void guardPitch(float pitch) { entityData.set(GUARD_PITCH, pitch); }
    void reach(float distance) { entityData.set(REACH, distance); }
    float reach() { return entityData.get(REACH); }
    boolean breached() { return entityData.get(BREACHED); }
    private int chargeExtension() { return move() == Move.CHARGE ? entityData.get(CHARGE_EXTENSION) : 0; }
    void chargeExtension(int ticks) { entityData.set(CHARGE_EXTENSION, ticks); }
    int electrodes() { return entityData.get(ELECTRODES); }
    void electrodes(int mask) { entityData.set(ELECTRODES, mask); }
    int sluice() { return entityData.get(SLUICE); }
    void sluice(int index) { entityData.set(SLUICE, index); }
    long coreHit() { return entityData.get(CORE_HIT); }
    void coreHit(long tick) { entityData.set(CORE_HIT, tick); }

    int bottom() { return center.getY() + site.bottom - site.center.getY(); }
    int top() { return center.getY() + site.top - site.center.getY(); }
    int radius() { return site.radius; }

    Kind kind() { return kind; }
    Move move() { return MOVES[entityData.get(ACTION)]; }
    float guardPitch() { return entityData.get(GUARD_PITCH); }
    boolean doubleWave() { return entityData.get(DOUBLE_WAVE); }
    // The choreographed paths can cross multiple vanilla swim thresholds each second.
    // Their own movement and attack cues already describe the water displacement.
    @Override
    protected void playSwimSound(float volume) {
        if (site != LossaTrials.MARLIN && site != LossaTrials.EEL) super.playSwimSound(volume);
    }

    boolean duo() { return site.duo() && site.matches(this); }
    int duoSlot() { return !duo() ? -1 : getUUID().equals(site.guardianId(0)) ? 0 : 1; }
    int downSlot() { return entityData.get(DOWN_SLOT); }
    boolean duoLocked() { return downSlot() >= 0 && downSlot() == duoSlot(); }
    boolean duoEnraged() { return downSlot() >= 0 && downSlot() != duoSlot(); }
    long duoWindowEnd() { return entityData.get(DUO_END); }
    int duoWindow() { return Math.clamp(duoWindowEnd() - level().getGameTime(), 0, LossaTrials.DUO_WINDOW_TICKS); }

    @Override public net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        return sharedLife() ? net.minecraft.world.entity.EntityDimensions.scalable(.9f, 1.8f)
                : super.getDefaultDimensions(pose);
    }

    boolean sharedLife() { return entityData.get(SHARED); }

    void credit(Player player) { arena.contribute(player); }
    boolean contributed(Player player) { return arena.contributed(player); }

    Move outgoing() { return MOVES[entityData.get(OUTGOING)]; }
    int cutAge() { return entityData.get(CUT_AGE); }

    void reflow(long start, boolean carry) {
        entityData.set(OUTGOING, carry ? move().ordinal() : Move.SWIM.ordinal());
        entityData.set(CUT_AGE, carry ? (int)elapsed(0) : 0);
        var momentum = getDeltaMovement();
        begin(Move.REFLOW, start);
        if (carry) setDeltaMovement(momentum);
    }

    boolean counterOpen() {
        return sharedLife() && move() == Move.REFLOW && LossaDuetReflow.open(elapsed(0));
    }

    float ward() { return entityData.get(WARD); }
    int marked() { return entityData.get(MARK); }
    int wardAge() { return tickCount - wardSince; }

    private void ward(float value, int mark) {
        entityData.set(WARD, value);
        entityData.set(MARK, mark);
    }

    // Keep the next threshold separate from the active shield. A broken ward still reads zero
    // during the duet's return animation. Only accepted damage can start another exchange.
    float absorbTide(float amount) {
        if (!sharedLife() || amount <= 0 || brokenWards >= 2 || !(level() instanceof ServerLevel world)) return amount;
        float toWard = Math.max(0, getHealth() - getMaxHealth() * (brokenWards == 0 ? .75f : .35f));
        if (ward() <= 0 && amount < toWard) return amount;
        var other = LossaTrials.companion(world, this);
        if (other == null) return 0;
        boolean raising = ward() <= 0;
        float before = raising ? WARD_CAPACITY : ward();
        float absorbed = raising ? amount - toWard : amount;
        int mark = raising ? -1 : duoSlot();
        boolean repeated = !raising && marked() == duoSlot();
        boolean crossed = !raising && marked() >= 0 && marked() != duoSlot();
        // The last strand is a link between dancers. Brute force cannot skip the exchange.
        float left = crossed ? 0 : Math.max(1, before - absorbed);
        ward(left, left == 0 ? -1 : mark);
        other.ward(left, marked());
        if (left == 0) {
            other.brokenWards = ++brokenWards;
            playSound(AudioBank.get("boss.duet.break"), 1.6f, 1);
        } else if (raising) playSound(AudioBank.get("boss.duet.ward"), 1.4f, 1);
        else if (repeated) audio.contact(position(), AudioBank.get("boss.duet.repeat"));
        else playSound(mark == 0 ? AudioBank.get("boss.duet.mark_surge") : AudioBank.get("boss.duet.mark_depth"), 1.1f, 1);
        return raising ? toWard : 0;
    }

    void configureDuo(boolean shared) {
        ((LossaMarlin)behavior).duet.reset();
        entityData.set(SHARED, shared);
        ward(-1, -1);
        brokenWards = 0;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(shared ? DUET_HEALTH : 240);
        if (shared) bar.setName(net.minecraft.network.chat.Component.translatable("pyrion.lossa_marlin.duo"));
        duoPhase(-1, 0);
        setHealth(getMaxHealth());
        bar.setProgress(1);
    }

    // Upgrade the old two 240-point pools once both saved entities are available.
    void reconcileLife(LossaGuardian other) {
        if (!sharedLife() || !other.sharedLife()) return;
        float hp = migratingPair && other.migratingPair ? getHealth() + other.getHealth()
                : migratingPair ? other.getHealth() : other.migratingPair ? getHealth() : Math.min(getHealth(), other.getHealth());
        migratingPair = other.migratingPair = false;
        if (getHealth() != hp) setHealth(hp);
        if (other.getHealth() != hp) other.setHealth(hp);
        // A later round outranks an earlier break. Within a round an active shield outranks
        // the idle value, then the smallest remaining capacity wins across chunk saves.
        if (brokenWards != other.brokenWards || ward() != other.ward() || marked() != other.marked()) {
            boolean adopt = brokenWards < other.brokenWards || brokenWards == other.brokenWards
                    && other.ward() > 0 && (ward() <= 0 || other.ward() < ward());
            if (adopt) ward(other.ward(), other.marked());
            else other.ward(ward(), marked());
            brokenWards = other.brokenWards = Math.max(brokenWards, other.brokenWards);
        }
        if (ward() == 0) LossaDuet.reconcile(this, other);
        bar.setProgress(getHealth() / getMaxHealth());
        other.bar.setProgress(other.getHealth() / other.getMaxHealth());
    }

    // Both members carry the same deadline and slot, so either tracking packet can draw the HUD.
    void duoPhase(int down, long end) {
        entityData.set(DOWN_SLOT, down);
        entityData.set(DUO_END, end);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(duoEnraged() ? 21 : 14);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(duoEnraged() ? .42 : .28);
        heading = Vec3.ZERO;
        if (duoLocked()) setHealth(1);
        begin(duoLocked() ? Move.STUN : duoEnraged() ? Move.WAVE : Move.SWIM);
        bar.setProgress(getHealth() / getMaxHealth());
    }

    boolean enraged() { return getHealth() <= getMaxHealth() * .5f; }
    float elapsed(float partialTick) {
        int extra = chargeExtension();
        float age = dev.kansamu.boss.AttackWindow.age(level().getGameTime(), entityData.get(START), partialTick, move().ticks + extra);
        return extra == 0 ? age : LossaEel.chargeAge(age, extra);
    }
    float progress(float partialTick) { return elapsed(partialTick) / move().ticks; }

    void anchor(BlockPos pos) {
        center = pos.immutable();
        entityData.set(ANCHOR, center);
        // The same slot identifies each twin on spawn and when loading an existing trial.
        if (duo()) {
            setCustomName(LossaTrials.duoName(duoSlot()));
            bar.setName(getName());
        }
        begin(Move.SWIM);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == SHARED) refreshDimensions();
        if (key == ANCHOR) center = entityData.get(ANCHOR);
        if (key == WARD && ward() > 0 && marked() < 0) wardSince = tickCount;
    }

    @Override public boolean canDrownInFluidType(FluidType type) { return false; }
    @Override public boolean isPushedByFluid(FluidType type) { return false; }
    @Override public boolean isPushable() { return false; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (center != null) tag.putLong("TrialCenter", center.asLong());
        tag.putInt("TrialCycle", cycle);
        if (behavior instanceof LossaEel eel) {
            tag.putBoolean("CircuitGrounded", eel.grounded);
            tag.putBoolean("RiftCarapaceBroken", eel.carapaceBroken);
        }
        if (duo() && !migratingPair) tag.putBoolean("SharedLife", sharedLife());
        if (sharedLife()) {
            tag.putInt("BrokenWards", brokenWards);
            tag.putFloat("TideWard", ward());
            tag.putInt("TideMark", marked());
            ((LossaMarlin)behavior).duet.save(tag);
        }
        if (downSlot() >= 0) {
            tag.putInt("DuoDownSlot", downSlot());
            tag.putLong("DuoWindowEnd", duoWindowEnd());
        }
        if (kind == Kind.GUARD) tag.putBoolean("SluiceBreached", breached());
        arena.save(tag);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        cycle = tag.getInt("TrialCycle");
        if (behavior instanceof LossaEel eel) {
            eel.grounded = tag.getBoolean("CircuitGrounded");
            eel.carapaceBroken = tag.getBoolean("RiftCarapaceBroken");
        }
        if (kind == Kind.GUARD) fight.restore(tag.getBoolean("SluiceBreached") ? 1 : 0);
        // Replay the approach and windup when the arena reloads.
        if (tag.contains("TrialCenter")) anchor(BlockPos.of(tag.getLong("TrialCenter")));
        if (duo()) {
            float hp = getHealth();
            migratingPair = !tag.contains("SharedLife") && site.sharedLife();
            configureDuo(migratingPair || tag.getBoolean("SharedLife"));
            setHealth(hp);
            if (sharedLife() && tag.contains("TideWard")) ward(tag.getFloat("TideWard"), tag.getInt("TideMark"));
            if (sharedLife()) {
                // A spent single ward in a prior save has already earned the kill.
                brokenWards = tag.contains("BrokenWards") ? Mth.clamp(tag.getInt("BrokenWards"), 0, 2)
                        : ward() == 0 ? 2 : ward() > 0 || hp <= getMaxHealth() * .5f ? 1 : 0;
                if (ward() == 0) ((LossaMarlin)behavior).duet.load(tag);
            }
            if (!sharedLife() && tag.contains("DuoDownSlot")) duoPhase(tag.getInt("DuoDownSlot"), tag.getLong("DuoWindowEnd"));
        }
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
        if (source.getEntity() instanceof Player player && participant(player)) LossaTrials.victory(this, source);
    }

    // Settle the disabled member's normal loot only on a linked victory, without a second cache callback.
    void finishDuo(DamageSource source) {
        if (source.getEntity() instanceof Player player) {
            setLastHurtByPlayer(player);
            lastHurtByPlayerTime = 100;
        }
        setHealth(0);
        super.die(source);
        bar.removeAllPlayers();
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

    @Override public void heal(float amount) {
        if (duoLocked()) return;
        if (sharedLife() && level() instanceof ServerLevel world) {
            var other = LossaTrials.companion(world, this);
            if (other == null) return;
            reconcileLife(other);
            super.heal(amount);
            other.setHealth(getHealth());
        } else super.heal(amount);
    }

    @Override public boolean hurt(DamageSource source, float damage) {
        return hurtLink(source, damage, -1);
    }

    float damageLimit() {
        if (behavior instanceof LossaEel eel) return eel.damageLimit();
        if (duo() && !sharedLife() && !duoEnraged()) return Math.max(0, getHealth() - 1) + getAbsorptionAmount();
        if (move() == Move.RUPTURE) return 0;
        if (fight.nextThreshold() == 0) return Float.MAX_VALUE;
        return Math.max(0, getHealth() - (float)(fight.nextThreshold() * getMaxHealth()));
    }

    boolean hurtLink(DamageSource source, float damage, int link) {
        if (!(level() instanceof ServerLevel world)) return false;
        if (!(source.getEntity() instanceof Player player)) {
            return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, damage);
        }
        if (!(damage > 0) || !participant(player) || !inside(position())) return false;
        var other = duo() ? LossaTrials.companion(world, this) : null;
        if (duo() && (other == null || LossaTrials.resetIfExpired(this, other) || duoLocked())) return false;
        if (sharedLife() && other != null) reconcileLife(other);
        boolean weak = link >= 0 && behavior instanceof LossaEel circuit && circuit.activeNode(link);
        if (link >= 0) damage *= weak ? 1.35f : .65f;
        boolean ground = weak && move() == Move.CHARGE && damage >= 2 && source.getDirectEntity() == player;
        if (behavior instanceof LossaEel eel && eel.damageLimit() <= 0) {
            // The circuit is still hittable at the floor even when no health can be removed.
            if (!ground || isInvulnerableTo(source) || !groundCircuit(eel)) return false;
            credit(player);
            return true;
        }
        if (move() == Move.STUN) damage *= 1.5f;
        if (behavior instanceof LossaEel eel && eel.interrupted()) damage *= 2.5f;
        if (behavior instanceof LossaGuardCombat guard) {
            if (damageLimit() <= 0) return false;
            if (guard.tide.strikeCore(source, damage, player)) return true;
            damage *= guard.defense(source, player);
            if (damage <= 0) return false;
        }
        if (kind == Kind.GUARD && move() == Move.RECOVER) damage *= 1.25f;
        if (move() == Move.BROKEN) damage *= 1.5f;
        var team = source.getDirectEntity()==player && source.is(DamageTypes.PLAYER_ATTACK) ? teamCombat(world) : null;
        var strike = team == null ? null : team.melee(player);
        if (team != null && counterOpen() && MinecraftCombat.inReach(this,player)) damage *= 2.1f;
        boolean switching = sharedLife() && ward() > 0 && marked() == 1 - duoSlot();
        float healthBefore = getHealth();
        float absorptionBefore = getAbsorptionAmount();
        boolean landed = false;
        try {
            landed = super.hurt(source, strike == null ? damage : strike.damage(damage));
        } finally {
            if (strike != null) strike.finish(landed);
        }
        // Vanilla can accept a hit without damage. Core and ward hits have their own credit paths.
        if (landed && (getHealth() < healthBefore || getAbsorptionAmount() < absorptionBefore)) credit(player);
        if (switching && ward() == 0 && isAlive() && other != null && other.isAlive()) {
            // Pay once to the shared pool and leave the last hit to an ordinary credited attack.
            float hp = Math.max(1, Math.min(getHealth(), other.getHealth()) - .20f * getMaxHealth());
            setHealth(hp);
            other.setHealth(hp);
            LossaDuet.breakWard(this, other, player);
        }
        if (landed && sharedLife() && other != null && isAlive()) {
            reconcileLife(other);
        } else if (landed && other != null && isAlive() && getHealth() <= 1 && downSlot() < 0) {
            LossaTrials.lockDuo(this, other);
        }
        if (landed && isAlive() && behavior instanceof LossaEel eel) {
            boolean stopped = ground && groundCircuit(eel);
            if (stopped) credit(player);
            else if (move() == Move.CHARGE && LossaEel.node(link)) {
                audio.contact(eel.links[link].getBoundingBox().getCenter(),
                        weak ? AudioBank.get("boss.eel.hit") : AudioBank.get("boss.eel.dark"));
            }
        }
        return landed;
    }

    private boolean groundCircuit(LossaEel eel) {
        if (elapsed(0) >= Move.CHARGE.ticks) return false;
        if (fight.counter(DISCHARGE, level().getGameTime(), 1) != Encounter.Counter.BROKEN) return false;
        boolean broken = eel.carapaceBroken;
        eel.ground();
        publish();
        playSound(!broken && eel.carapaceBroken ? AudioBank.get("boss.eel.break") : AudioBank.get("boss.eel.ground"), 1.5f, 1);
        return true;
    }

    // Slot zero owns the per-player windows, even when the dancers exchange lanes.
    private MinecraftCombat teamCombat(ServerLevel world) {
        if (!sharedLife()) return null;
        var lead = duoSlot()==0 ? this : LossaTrials.companion(world,this);
        return lead!=null && lead.behavior instanceof LossaMarlin marlin ? marlin.duet.combat : null;
    }

    private void perfectGuard(Player player) {
        if (level() instanceof ServerLevel world) {
            var team = teamCombat(world);
            if (team!=null) {
                team.parry(player);
                ((LossaMarlin)behavior).duet.exchange.parried(player.getUUID());
            }
        }
    }

    private void parried(int strength) {
        if (sharedLife()) return;
        if (strength == BossBalance.LIMIT && fight.interrupt(fight.frame(), level().getGameTime(), Move.RECOVER)) {
            publish();
            // PyrionShield already plays the parry impact.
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
            if (!sharedLife() || duoSlot() == 0) bar.addPlayer(player);
            arena.include(player);
            if (nearest == null || distanceToSqr(player) < distanceToSqr(nearest)) nearest = player;
        }
        if (sharedLife() && behavior instanceof LossaMarlin marlin) {
            var locked=marlin.duet.exchange.target();
            if (locked!=null && world.getEntity(locked) instanceof Player preferred
                    && participant(preferred) && canAttack(preferred) && hasLineOfSight(preferred)) return preferred;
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

    void begin(Move next) { begin(next, level().getGameTime()); }

    private void begin(Move next, long now) {
        if (next == Move.CHARGE) chargeExtension(0);
        if (next == Move.SWIM && behavior instanceof LossaEel eel) eel.resetRetries();
        fight.cancel(now);
        if (next != Move.SWIM) fight.cast(next, now, getYRot());
        publish();
        if (kind == Kind.GUARD) {
            switch (next) {
                case SHELL -> playSound(AudioBank.get("boss.guard.shield"), 1.25f, 1);
                case WAVE -> playSound(AudioBank.get("boss.guard.wave"), 1.4f, 1);
                case TIDECALL -> playSound(AudioBank.get("boss.guard.tide"), 1.6f, 1);
                case BROKEN -> playSound(AudioBank.get("boss.guard.break"), 1.5f, 1);
                case FLOOD -> playSound(AudioBank.get("boss.guard.flood"), 1.65f, 1);
                case AIM, THROW, SWEEP, CLEAVE, UPPERCUT, RIPOSTE ->
                        playSound(PyrionSounds.MATERIAL_BRONZE_HIT.get(), .78f, next == Move.SWEEP ? 1.2f : .85f);
                default -> {}
            }
        } else if (kind == Kind.EEL) {
            switch (next) {
                case DASH -> playSound(AudioBank.get("boss.eel.rush"), 1.35f, 1);
                case ABYSS -> playSound(AudioBank.get("boss.eel.dive"), 1.4f, 1);
                case SHOCK -> playSound(AudioBank.get("boss.eel.shock"), 1.6f, 1);
                default -> {}
            }
        } else if (!sharedLife()) switch (next) {
            case AIM -> playSound(SoundEvents.DOLPHIN_ATTACK, 1, .75f);
            case DASH -> playSound(SoundEvents.DOLPHIN_SPLASH, 1.4f, 1.3f);
            case WAVE -> playSound(SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.2f, .65f);
            case DIVE -> playSound(SoundEvents.DOLPHIN_SWIM, 1, .65f);
            default -> {}
        }
    }

    @Override protected void customServerAiStep() {
        var world = (ServerLevel) level();
        if (world.getDifficulty() == Difficulty.PEACEFUL || center == null) {
            discard();
            return;
        }
        if (world.dimension() == GroveTravel.WOODS && site.matches(this) && site.center.equals(center)
                && world.isLoaded(site.cache) && !LossaTrials.guarded(world, site.cache)) {
            discard();
            return;
        }
        if (duo()) {
            var other = LossaTrials.companion(world, this);
            if (other == null) {
                // Adjacent chunks can finish loading on different ticks. Never run a solo trial.
                setDeltaMovement(Vec3.ZERO);
                bar.removeAllPlayers();
                if (!site.arenaLoaded(world)) missingPartnerTicks = 1;
                else if (++missingPartnerTicks >= 100) site.abandon(world, this);
                return;
            }
            missingPartnerTicks = 0;
            if (sharedLife()) reconcileLife(other);
            LossaTrials.resetIfExpired(this, other);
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
            if (arena.firstEmptyTick() && !duoLocked()) begin(Move.SWIM);
            if (arena.expired(world)) site.abandon(world, this);
            return;
        }
        if (duoLocked()) {
            arena.resume();
            heading = Vec3.ZERO;
            setDeltaMovement(Vec3.ZERO);
            bar.setProgress(1 / getMaxHealth());
            bar.setColor(BossEvent.BossBarColor.WHITE);
            return;
        }
        if (!arena.firstEmptyTick()) begin(duoEnraged() ? Move.WAVE : Move.SWIM);
        arena.resume();
        engage(world, target);
        bar.setProgress(getHealth() / getMaxHealth());
        bar.setColor(counterOpen() || move() == Move.RECOVER || move() == Move.STUN || move() == Move.BROKEN ? BossEvent.BossBarColor.WHITE :
                duoEnraged() || enraged() ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.BLUE);
    }

    void engage(ServerLevel world, Player target) {
        if (duoLocked()) return;
        long now = world.getGameTime();
        if (!fight.advance(now, getHealth() / getMaxHealth())) return;
        if (duo() && downSlot() < 0 && behavior instanceof LossaMarlin marlin) {
            marlin.duet.engage(world, target);
            return;
        }
        if (fight.frame().transforming() && move() != Move.RUPTURE) {
            balance.reset();
            publish();
            playSound(PyrionSounds.GOLEM_GUARD.get(), 1.8f, .58f);
        }
        int deadline = move().ticks + chargeExtension();
        if (move() != Move.TIDECALL && now - entityData.get(START) > deadline) begin(Move.SWIM);
        if (elapsed(0) >= move().ticks) {
            var next = behavior.nextMove(target);
            if (move() == Move.RECOVER || move() == Move.REBOUND || move() == Move.STUN || move() == Move.BROKEN || move() == Move.RESET) cycle++;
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

    void faceHeading() {
        if (heading.lengthSqr() > .01) {
            float yaw = (float)(-Math.atan2(heading.x, heading.z) * Mth.RAD_TO_DEG);
            float turn = move() == Move.SHELL ? 4 : move() == Move.RIPOSTE ? 24 : 16;
            float pitch = (float)(-Math.atan2(heading.y, heading.horizontalDistance()) * Mth.RAD_TO_DEG);
            if (kind == Kind.EEL && move() != Move.FAN && move() != Move.DASH && move() != Move.BITE) {
                // Bank through direction changes. Leave the active sweep and the locked lane exact.
                float speed = move() == Move.AIM ? 15 : 10;
                yaw = Mth.approachDegrees(getYRot(), yaw, speed);
                pitch = Mth.approachDegrees(getXRot(), pitch, speed * .8f);
            }
            setYRot(kind == Kind.GUARD ? Mth.approachDegrees(getYRot(), yaw, turn) : yaw);
            setYHeadRot(getYRot());
            setXRot(kind == Kind.GUARD ? 0 : pitch);
        }
    }

    @Override public void travel(Vec3 input) {
        if (!(level() instanceof ServerLevel world) || !isEffectiveAi() || center == null || !isAlive()) return;
        if (duoLocked() || missingPartnerTicks > 0) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        faceHeading();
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
        strike(world, cue, hit, getBoundingBox().getCenter(), damageSources().mobAttack(this), touches);
    }

    void strike(ServerLevel world, Cue cue, BossBalance.Hit hit, Vec3 origin, DamageSource source, Predicate<Vec3> touches) {
        if (!cue.live(elapsed(0))) return;
        var frame = fight.frame();
        for (var player : world.players()) {
            if (!participant(player) || !canAttack(player)) continue;
            var delta = player.getBoundingBox().getCenter().subtract(origin);
            if (!touches.test(delta) || (source.getDirectEntity() == this && !hasLineOfSight(player))) continue;
            resolveContact(player,source,cue,hit);
            if (fight.frame() != frame || !isAlive()) return;
        }
    }

    void resolveContact(Player player, DamageSource source, Cue cue, BossBalance.Hit hit) {
        if (balance.contact(player,cue)) hitPlayer(player,source,cue.damage(),hit,true);
    }

    void hitPlayer(Player player, DamageSource source, float damage, BossBalance.Hit hit) {
        hitPlayer(player,source,damage,hit,false);
    }

    private void hitPlayer(Player player, DamageSource source, float damage, BossBalance.Hit hit, boolean pulse) {
        var team = level() instanceof ServerLevel world ? teamCombat(world) : null;
        long now = level().getGameTime();
        // The cue already owns this contact. A second body cannot bank a hit for
        // the first tick after protection expires, or strip a successful parry.
        if (team!=null && team.windows.protectedAt(player.getUUID(),now)) return;
        if (PyrionShield.strike(player, source, damage, hit, balance, pulse) && team!=null) {
            team.windows.contact(player.getUUID(),now,8,0);
            ((LossaMarlin)behavior).duet.exchange.landed(player.getUUID());
        }
    }

    @Override public void tick() {
        super.tick();
        yBodyRot = getYRot();
        if (behavior instanceof LossaEel eel && isAlive()) eel.updateSpine();
        if (behavior instanceof LossaGuardCombat guard && move() == Move.TIDECALL) {
            guard.tide.positionCore();
        }
        if (sharedLife() && isAlive() && behavior instanceof LossaMarlin marlin) marlin.updateBank();
        if (level().isClientSide && isAlive()) behavior.effects((int)elapsed(0));
    }
}

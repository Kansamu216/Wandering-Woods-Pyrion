package dev.kansamu.pyrion;

import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/**
 * The boatyard boss. Geometry comes from the boatyard structure: the dry dock
 * centre is the block the player stands in, the ring bell is twelve blocks
 * south of it, the grandstand overlooks the north rim, and the four
 * stripped-oak pillars sit on the diagonals.
 *
 * <p>The server state machine here is deliberately independent of pathfinding:
 * the crab scuttles sideways, slams with one claw, and uses the pillars as
 * collision stops rather than relying on a large pathfinder in a small pool.</p>
 */
public final class FerryCrab extends PathfinderMob {
    public static final String ID = "ferry_crab";
    public static final int STATE_DORMANT = 0;
    public static final int STATE_WAKING = 1;
    public static final int STATE_FIGHTING = 2;
    public static final int STATE_RESTING = 3;

    public static final int ACTION_NONE = 0;
    public static final int ACTION_IDLE = 1;
    public static final int ACTION_TELEGRAPH = 2;
    public static final int ACTION_DASH = 3;
    public static final int ACTION_STUN = 4;
    public static final int ACTION_RECOVER = 5;
    public static final int ACTION_SLAM = 6;
    public static final int ACTION_SHED = 7;
    public static final int ACTION_VICTORY = 8;

    static final int WAKE_TICKS = 60;
    static final int TELEGRAPH_TICKS = 28;
    static final int TELEGRAPH_LOCK_TICK = 20;
    static final int STUN_TICKS = 80;
    static final int RECOVER_TICKS = 30;
    static final int SHED_TICKS = 40;
    static final int SLAM_HIT_TICK = 12;
    static final int SLAM_END_TICK = 26;
    static final int ECHO_TICK = SLAM_HIT_TICK + 16;
    private static final double ECHO_INNER = 4.5;
    private static final double ECHO_OUTER = 9.0;
    static final int EMPTY_RESET_TICKS = 600;
    static final int RING_BELL_Z = 12;
    /**
     * The grandstand overlooks the dry dock from the north, so the dormant crab
     * faces north and presents the shell to the audience.
     */
    static final float HOME_YAW = 180.0F;
    static final int ARENA_X = BoatyardLayout.POOL_MAX_X - BoatyardLayout.CENTER_X;
    static final int ARENA_Z = BoatyardLayout.POOL_MAX_Z - BoatyardLayout.CENTER_Z;
    static final int PILLAR_X = 11;
    static final int PILLAR_Z = 9;
    static final double MAX_HEALTH = 220.0;
    static final String REWARD_FLAG = "pyrion_ferry_crab_bell";

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Pyrion.ID);
    public static final java.util.function.Supplier<EntityType<FerryCrab>> TYPE = TYPES.register(ID,
            () -> EntityType.Builder.<FerryCrab>of(FerryCrab::new, MobCategory.MONSTER)
                    .sized(3.6F, 2.6F)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build(Pyrion.id(ID).toString()));

    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(FerryCrab.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(FerryCrab.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_TICK =
            SynchedEntityData.defineId(FerryCrab.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(FerryCrab.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SHELL =
            SynchedEntityData.defineId(FerryCrab.class, EntityDataSerializers.BOOLEAN);

    private final Set<UUID> participants = new LinkedHashSet<>();
    private final Map<UUID, Player> liveParticipants = new HashMap<>();
    private final Set<UUID> slamHits = new HashSet<>();
    private final Set<UUID> dashHits = new HashSet<>();

    private int state = STATE_DORMANT;
    private int action = ACTION_NONE;
    private int actionTick;
    private int phase = 1;
    private boolean shellShed;
    private boolean cleared;
    private int emptyTicks;
    private int actionCooldown;
    private int slamCooldown;
    private int barTick;
    private int participantTick;
    @Nullable private BlockPos center;
    @Nullable private ServerBossEvent bossBar;
    @Nullable private Vec3 dashTarget;
    private boolean dashLocked;
    private int dashSide = 1;

    public FerryCrab(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        this.noCulling = true;
        this.xpReward = 0;
    }

    static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener(FerryCrab::attributes);
        NeoForge.EVENT_BUS.addListener(FerryCrab::onBellInteract);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(TYPE.get(), Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.23)
                .add(Attributes.STEP_HEIGHT, 1.15)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .build());
    }

    /**
     * Called once from the boatyard centre chunk while the structure is placed.
     * The entity is written into the centre chunk and has no reason to read any
     * neighbouring block or scan for players here.
     */
    public static void place(WorldGenLevel world, BlockPos center) {
        if (world.isClientSide()) return;
        FerryCrab crab = new FerryCrab(TYPE.get(), world.getLevel());
        crab.center = center.immutable();
        crab.setPos(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
        crab.faceGrandstand();
        crab.state = STATE_DORMANT;
        crab.action = ACTION_NONE;
        crab.actionTick = 0;
        crab.phase = 1;
        crab.shellShed = false;
        crab.cleared = false;
        crab.setHealth(crab.getMaxHealth());
        crab.setDeltaMovement(Vec3.ZERO);
        crab.syncVisual();
        if (!world.addFreshEntity(crab)) {
            LOGGER.warn("Could not place ferry crab at {}", center);
        }
    }

    /**
     * Turns the crab towards the grandstand and keeps the head, body and the
     * previous-tick rotation on that yaw. The spawn packet carries the head yaw
     * separately from the entity yaw, so all of them have to agree or the first
     * frame shows the eyes and the shell pointing in different directions.
     */
    private void faceGrandstand() {
        setYRot(HOME_YAW);
        setYHeadRot(HOME_YAW);
        yBodyRot = HOME_YAW;
        setOldPosAndRot();
        yHeadRotO = HOME_YAW;
        yBodyRotO = HOME_YAW;
    }

    public BlockPos designatedBellPos() {
        return center == null ? null : center.offset(0, 0, RING_BELL_Z);
    }

    boolean isDesignatedBell(BlockPos pos) {
        return center != null && center.offset(0, 0, RING_BELL_Z).equals(pos);
    }

    private static void onBellInteract(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || event.getLevel().isClientSide) return;
        Player player = event.getEntity();
        if (player.isSpectator()) return;
        BlockPos pos = event.getPos();
        BlockState state = event.getLevel().getBlockState(pos);
        if (!(state.getBlock() instanceof BellBlock)) return;
        for (FerryCrab crab : event.getLevel().getEntitiesOfClass(FerryCrab.class, new AABB(pos).inflate(48.0))) {
            if (!crab.isDesignatedBell(pos)) continue;
            if (crab.isValidTarget(player)) {
                crab.activate(player);
            } else {
                player.displayClientMessage(Component.translatable("arena.pyrion.boatyard.enter"), true);
            }
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STATE, STATE_DORMANT);
        builder.define(DATA_ACTION, ACTION_NONE);
        builder.define(DATA_ACTION_TICK, 0);
        builder.define(DATA_PHASE, 1);
        builder.define(DATA_SHELL, false);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (center != null && !isValidTarget(player)) return InteractionResult.PASS;
        if (state == STATE_DORMANT || state == STATE_RESTING) {
            activate(player);
            return InteractionResult.CONSUME;
        }
        if (state == STATE_WAKING || state == STATE_FIGHTING) addParticipant(player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return false;
        Entity attacker = source.getEntity();
        if (attacker instanceof Player player && !isValidTarget(player)) return false;
        if (attacker instanceof Player player && (state == STATE_WAKING || state == STATE_FIGHTING)) {
            addParticipant(player);
        }
        if (state != STATE_FIGHTING || action == ACTION_SHED) return false;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (amount >= getHealth()) {
            setHealth(1.0F);
            win();
            return true;
        }
        boolean result = super.hurt(source, amount);
        if (result && !shellShed && action != ACTION_SHED && getHealth() <= getMaxHealth() * 0.5F) {
            beginShed();
        }
        updateBarProgress();
        return result;
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && state == STATE_FIGHTING) {
            setHealth(1.0F);
            win();
            return;
        }
        super.die(source);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (bossBar != null) bossBar.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    protected void registerGoals() {
        // The encounter drives its own movement. No vanilla goal may open the fight
        // or pull the crab out of the dry dock.
    }

    @Override
    protected void customServerAiStep() {
        if (level().isClientSide) return;
        if (actionTick < 1_000_000) actionTick++;
        syncVisual();
        if (actionCooldown > 0) actionCooldown--;
        if (slamCooldown > 0) slamCooldown--;
        switch (state) {
            case STATE_DORMANT -> tickDormant();
            case STATE_WAKING -> tickWaking();
            case STATE_FIGHTING -> tickFighting();
            case STATE_RESTING -> tickResting();
            default -> { }
        }
        if (--barTick <= 0) {
            barTick = 10;
            refreshBarPlayers();
            updateBarProgress();
        }
        if (--participantTick <= 0) {
            participantTick = 20;
            joinNearbyPlayers();
        }
        if (state == STATE_WAKING || state == STATE_FIGHTING) tickEmptyArena();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (state == STATE_FIGHTING && action == ACTION_DASH) {
            BlockPos pillar = pillarHit();
            if (pillar != null) {
                pillarStun(pillar);
            } else if (dashTarget != null
                    && (position().distanceToSqr(dashTarget) < 0.42 || actionTick >= 24)) {
                beginRecover();
            }
        }
        clampToArena();
    }

    private void tickDormant() {
        stopHorizontal();
        if (center != null && tickCount % 80 == 0) {
            BlockPos bell = designatedBellPos();
            for (Player player : level().getEntitiesOfClass(Player.class, new AABB(bell).inflate(4),
                    p -> p.isAlive() && !p.isSpectator())) {
                String key = isValidTarget(player) ? "arena.pyrion.boatyard.ready" : "arena.pyrion.boatyard.enter";
                player.displayClientMessage(Component.translatable(key), true);
            }
        }
        if (center != null && tickCount % 200 == 0) {
            playAt(designatedBellPos(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.22F, 1.45F);
        }
    }

    private void tickWaking() {
        stopHorizontal();
        if (actionTick == 15 || actionTick == 30 || actionTick == 45) {
            playAt(blockPosition(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 0.45F, 1.15F);
            groundParticles(4, 0.8F);
        }
        if (actionTick >= WAKE_TICKS) {
            setState(STATE_FIGHTING);
            setAction(ACTION_IDLE);
            emptyTicks = 0;
            playAt(blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.0F, 0.8F);
            refreshBarPlayers();
            updateBarProgress();
        }
    }

    private void tickResting() {
        stopHorizontal();
        if (action == ACTION_VICTORY && actionTick >= 30) setAction(ACTION_IDLE);
    }

    private void tickFighting() {
        if (center == null) center = blockPosition();
        switch (action) {
            case ACTION_IDLE -> tickIdle();
            case ACTION_TELEGRAPH -> tickTelegraph();
            case ACTION_DASH -> tickDash();
            case ACTION_STUN -> tickStun();
            case ACTION_RECOVER -> tickRecover();
            case ACTION_SLAM -> tickSlam();
            case ACTION_SHED -> tickShed();
            default -> setAction(ACTION_IDLE);
        }
    }

    private void tickIdle() {
        stopHorizontal();
        Player target = nearestPlayer(32.0);
        if (target != null) {
            faceTowards(target.getX(), target.getZ(), 2.5F);
        }
        if (actionCooldown > 0) return;
        if (target == null) {
            actionCooldown = 20;
            return;
        }
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        Vec3 forward = Vec3.directionFromRotation(0.0F, getYRot());
        double forwardDot = dx * forward.x + dz * forward.z;
        double distanceSqr = dx * dx + dz * dz;
        if (slamCooldown <= 0 && distanceSqr <= 42.25 && forwardDot > 0.0) {
            beginSlam();
        } else {
            beginTelegraph();
        }
    }

    private void beginTelegraph() {
        setAction(ACTION_TELEGRAPH);
        actionCooldown = 0;
        slamHits.clear();
        dashHits.clear();
        dashSide = random.nextBoolean() ? 1 : -1;
        playAt(blockPosition(), SoundEvents.RAVAGER_AMBIENT, SoundSource.HOSTILE, 0.75F, 0.7F);
        groundParticles(8, 1.1F);
    }

    private void tickTelegraph() {
        stopHorizontal();
        Player target = nearestPlayer(32.0);
        if (target != null && !dashLocked) faceTowards(target.getX(), target.getZ(), 9.0F);
        int lock = phase >= 2 ? 13 : TELEGRAPH_LOCK_TICK;
        int length = phase >= 2 ? 18 : TELEGRAPH_TICKS;
        if (actionTick >= lock && !dashLocked) {
            lockDash(target);
            playAt(blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.35F, 1.6F);
            groundParticles(6, 0.7F);
        }
        if (actionTick >= length) {
            if (dashTarget == null) lockDash(target);
            beginDash();
        }
    }

    void lockDash(@Nullable Player target) {
        if (dashLocked && dashTarget != null) return;
        dashLocked = true;
        dashTarget = chooseDashTarget(target);
        sandMarks(dashTarget);
    }

    @Nullable Vec3 lockedDestination() {
        return dashLocked ? dashTarget : null;
    }

    private Vec3 chooseDashTarget(@Nullable Player target) {
        double halfX = getBbWidth() * 0.5;
        double halfZ = getBbWidth() * 0.5;
        double minX = arenaMinX(halfX);
        double maxX = arenaMaxX(halfX);
        double minZ = arenaMinZ(halfZ);
        double maxZ = arenaMaxZ(halfZ);
        // Close gaps on a fixed line. A player stepping aside after the bell can bait a post.
        if (target != null) {
            double dx = target.getX() - getX();
            double dz = target.getZ() - getZ();
            double range = Math.hypot(dx, dz);
            if (range > 4.0) {
                double reach = Math.min(range + 1.25, phase >= 2 ? 10.0 : 12.0);
                return new Vec3(clamp(getX() + dx * reach / range, minX, maxX), getY(),
                        clamp(getZ() + dz * reach / range, minZ, maxZ));
            }
        }
        double distance = phase >= 2 ? 3.8 : 5.8;
        double yaw = Math.toRadians(getYRot());
        double perpX = Math.cos(yaw);
        double perpZ = Math.sin(yaw);
        Vec3 a = new Vec3(clamp(getX() + perpX * distance, minX, maxX), getY(),
                clamp(getZ() + perpZ * distance, minZ, maxZ));
        Vec3 b = new Vec3(clamp(getX() - perpX * distance, minX, maxX), getY(),
                clamp(getZ() - perpZ * distance, minZ, maxZ));
        Vec3 chosen = dashSide > 0 ? a : b;
        Vec3 other = dashSide > 0 ? b : a;
        if (chosen.distanceToSqr(position()) < 1.0 && other.distanceToSqr(position()) > chosen.distanceToSqr(position())) {
            dashSide = -dashSide;
            chosen = other;
        }
        return chosen;
    }

    private void beginDash() {
        setAction(ACTION_DASH);
        dashHits.clear();
        playAt(blockPosition(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 0.8F, 0.85F);
    }

    private void tickDash() {
        if (dashTarget == null) {
            beginRecover();
            return;
        }
        Vec3 delta = dashTarget.subtract(position());
        delta = new Vec3(delta.x, 0.0, delta.z);
        if (delta.lengthSqr() < 1.0E-4) {
            stopHorizontal();
            return;
        }
        delta = delta.normalize();
        double speed = phase >= 2 ? 0.78 : 0.66;
        setDeltaMovement(delta.x * speed, getDeltaMovement().y, delta.z * speed);
        faceTowards(dashTarget.x, dashTarget.z, 12.0F);
        for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.7), this::isValidTarget)) {
            addParticipant(player);
            if (dashHits.add(player.getUUID())) {
                player.hurt(level().damageSources().mobAttack(this), 6.0F);
                player.knockback(0.7, getX() - player.getX(), getZ() - player.getZ());
            }
        }
    }

    private void tickStun() {
        stopHorizontal();
        if (actionTick >= STUN_TICKS) beginIdle(phase >= 2 ? 18 : 28);
    }

    private void tickRecover() {
        stopHorizontal();
        if (actionTick >= (phase >= 2 ? 18 : RECOVER_TICKS)) beginIdle(phase >= 2 ? 8 : 16);
    }

    private void beginRecover() {
        setAction(ACTION_RECOVER);
        stopHorizontal();
        playAt(blockPosition(), SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 0.55F, 1.1F);
    }

    private void pillarStun(BlockPos pillar) {
        setAction(ACTION_STUN);
        stopHorizontal();
        actionCooldown = 35;
        playAt(pillar, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
        playAt(blockPosition(), SoundEvents.RAVAGER_HURT, SoundSource.HOSTILE, 0.9F, 0.9F);
        serverParticles(ParticleTypes.POOF, getX(), getY() + 0.5, getZ(), 18, 1.2, 0.8, 1.2, 0.02);
    }

    private void beginSlam() {
        setAction(ACTION_SLAM);
        stopHorizontal();
        slamHits.clear();
        slamCooldown = phase >= 2 ? 70 : 100;
        actionCooldown = 20;
        playAt(blockPosition(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 0.7F, 0.75F);
    }

    private void tickSlam() {
        stopHorizontal();
        if (actionTick == SLAM_HIT_TICK) slamImpact();
        if (phase >= 2) {
            if (actionTick == SLAM_HIT_TICK) {
                playAt(blockPosition(), Pyrion.ECHO_WINDUP.get(), SoundSource.HOSTILE, 1.0F, 1.0F);
            }
            if (actionTick == SLAM_HIT_TICK || actionTick == ECHO_TICK - 8) {
                showEchoRing(ECHO_INNER, ParticleTypes.CRIT);
                showEchoRing(ECHO_OUTER, ParticleTypes.CRIT);
            }
            if (actionTick == ECHO_TICK) echoImpact();
        }
        int end = phase >= 2 ? ECHO_TICK + 14 : SLAM_END_TICK;
        if (actionTick >= end) beginIdle(phase >= 2 ? 18 : 28);
    }

    private void showEchoRing(double radius, ParticleOptions particle) {
        int samples = (int) Math.ceil(radius * 4);
        for (int i = 0; i < samples; i++) {
            double angle = i * (2.0 * Math.PI / samples);
            double x = getX() + radius * Math.cos(angle);
            double z = getZ() + radius * Math.sin(angle);
            if (arenaBounds().contains(x, getY(), z)) {
                serverParticles(particle, x, getY() + 0.12, z, 2, 0.06, 0.03, 0.06, 0.01);
            }
        }
    }

    // The shell-less claw strikes the boards a second time. A low ray lets a mooring
    // post or a player's own barricade leave a sheltered strip behind it.
    boolean echoReaches(Vec3 feet) {
        if (!arenaBounds().contains(feet) || Math.abs(feet.y - getY()) > 0.65) return false;
        double distance = feet.subtract(position()).horizontalDistanceSqr();
        if (distance < ECHO_INNER * ECHO_INNER || distance > ECHO_OUTER * ECHO_OUTER) return false;
        var ray = new net.minecraft.world.level.ClipContext(position().add(0, 0.45, 0),
                feet.add(0, 0.45, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, this);
        return level().clip(ray).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    private void echoImpact() {
        playAt(blockPosition(), Pyrion.ECHO_STRIKE.get(), SoundSource.HOSTILE, 1.1F, 1.0F);
        showEchoRing((ECHO_INNER + ECHO_OUTER) * 0.5, ParticleTypes.CLOUD);
        for (Player player : level().getEntitiesOfClass(Player.class, arenaBounds(), this::isValidTarget)) {
            if (!echoReaches(player.position())) continue;
            addParticipant(player);
            if (player.hurt(level().damageSources().mobAttack(this), 5.0F)) {
                player.knockback(0.55, getX() - player.getX(), getZ() - player.getZ());
            }
        }
    }

    private void slamImpact() {
        Vec3 forward = Vec3.directionFromRotation(0.0F, getYRot());
        double impactX = getX() + forward.x * 3.0;
        double impactZ = getZ() + forward.z * 3.0;
        playAt(BlockPos.containing(impactX, getY(), impactZ), SoundEvents.IRON_GOLEM_ATTACK, SoundSource.HOSTILE, 1.0F, 0.75F);
        serverParticles(ParticleTypes.CLOUD, impactX, getY() + 0.15, impactZ, 30, 1.8, 0.15, 1.8, 0.02);
        serverParticles(ParticleTypes.CRIT, impactX, getY() + 0.3, impactZ, 14, 1.2, 0.3, 1.2, 0.05);
        for (Player player : level().getEntitiesOfClass(Player.class, arenaBounds(), this::isValidTarget)) {
            Vec3 delta = player.position().subtract(position());
            double along = delta.x * forward.x + delta.z * forward.z;
            double lateral = Math.abs(delta.x * forward.z - delta.z * forward.x);
            if (along < 1.2 || along > 7.0 || lateral > 3.2) continue;
            if (Math.abs(player.getY() - getY()) > 3.0) continue;
            if (!hasLineOfSight(player) || !slamHits.add(player.getUUID())) continue;
            addParticipant(player);
            player.hurt(level().damageSources().mobAttack(this), 7.0F);
            player.knockback(0.9, getX() - player.getX(), getZ() - player.getZ());
        }
    }

    private void beginShed() {
        setAction(ACTION_SHED);
        stopHorizontal();
        slamHits.clear();
        playAt(blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 1.2F, 0.65F);
        playAt(blockPosition(), SoundEvents.RAVAGER_HURT, SoundSource.HOSTILE, 0.8F, 1.15F);
    }

    private void tickShed() {
        stopHorizontal();
        if (actionTick == 20) {
            playAt(blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.NEUTRAL, 0.55F, 1.3F);
        }
        if (actionTick >= SHED_TICKS) {
            shellShed = true;
            phase = 2;
            syncVisual();
            playAt(blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.5F, 1.5F);
            serverParticles(ParticleTypes.POOF, getX(), getY() + 1.0, getZ(), 24, 1.8, 0.6, 1.8, 0.02);
            beginIdle(30);
        }
    }

    private void beginIdle(int cooldown) {
        setAction(ACTION_IDLE);
        actionCooldown = cooldown;
        stopHorizontal();
    }

    private void win() {
        if (state != STATE_FIGHTING) return;
        setState(STATE_RESTING);
        setAction(ACTION_VICTORY);
        shellShed = true;
        cleared = true;
        syncVisual();
        stopHorizontal();
        slamHits.clear();
        dashHits.clear();
        hideBar();
        rewardParticipants();
        BlockPos bell = designatedBellPos();
        if (bell != null) playAt(bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.5F, 0.8F);
        playAt(blockPosition(), SoundEvents.RAVAGER_DEATH, SoundSource.HOSTILE, 0.8F, 0.75F);
    }

    private boolean activate(Player player) {
        if (level().isClientSide || player.isSpectator()) return false;
        if (center != null && !isValidTarget(player)) return false;
        if (state == STATE_WAKING || state == STATE_FIGHTING) {
            addParticipant(player);
            return false;
        }
        if (center == null) center = blockPosition();
        resetBattle();
        participants.clear();
        liveParticipants.clear();
        setState(STATE_WAKING);
        setAction(ACTION_IDLE);
        emptyTicks = 0;
        ensureBar();
        bossBar.setVisible(true);
        addParticipant(player);
        for (Player nearby : level().getEntitiesOfClass(Player.class, arenaBounds(), this::isValidTarget)) {
            addParticipant(nearby);
        }
        refreshBarPlayers();
        updateBarProgress();
        playAt(blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.8F, 0.75F);
        BlockPos bell = designatedBellPos();
        if (bell != null) playAt(bell, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.8F, 0.9F);
        return true;
    }

    private void resetBattle() {
        setHealth(getMaxHealth());
        phase = 1;
        shellShed = false;
        actionCooldown = 0;
        slamCooldown = 0;
        emptyTicks = 0;
        slamHits.clear();
        dashHits.clear();
        dashTarget = null;
        dashLocked = false;
        syncVisual();
        stopHorizontal();
    }

    private void resetEncounter() {
        if (state == STATE_RESTING) return;
        setState(STATE_DORMANT);
        setAction(ACTION_IDLE);
        resetBattle();
        participants.clear();
        liveParticipants.clear();
        hideBar();
        if (center != null) {
            setPos(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
        }
        faceGrandstand();
        setDeltaMovement(Vec3.ZERO);
        syncVisual();
        playAt(blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 0.25F, 1.35F);
    }

    private void tickEmptyArena() {
        if (level().getEntitiesOfClass(Player.class, arenaBounds(), this::isValidTarget).isEmpty()) {
            if (++emptyTicks >= EMPTY_RESET_TICKS) resetEncounter();
        } else {
            emptyTicks = 0;
        }
    }

    private void addParticipant(Player player) {
        if (!isValidTarget(player)) return;
        UUID id = player.getUUID();
        if (participants.add(id)) {
            player.displayClientMessage(Component.translatable("arena.pyrion.boatyard.start"), true);
        }
        liveParticipants.put(id, player);
        if (state == STATE_WAKING || state == STATE_FIGHTING) {
            ensureBar();
            bossBar.setVisible(true);
            if (player instanceof ServerPlayer serverPlayer) bossBar.addPlayer(serverPlayer);
        }
    }

    private void joinNearbyPlayers() {
        if (state != STATE_WAKING && state != STATE_FIGHTING) return;
        for (Player player : level().getEntitiesOfClass(Player.class, arenaBounds(), this::isValidTarget)) {
            addParticipant(player);
        }
    }

    @Nullable
    private Player findPlayer(UUID id) {
        Player live = liveParticipants.get(id);
        if (live != null && !live.isRemoved() && live.level() == level()) return live;
        if (level() instanceof ServerLevel serverLevel) {
            return serverLevel.getServer().getPlayerList().getPlayer(id);
        }
        return null;
    }

    private void rewardParticipants() {
        for (UUID id : List.copyOf(participants)) {
            Player player = findPlayer(id);
            if (player == null || !isValidTarget(player)) continue;
            player.displayClientMessage(Component.translatable("arena.pyrion.boatyard.won"), true);
            CompoundTag persistent = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            if (persistent.getBoolean(REWARD_FLAG)) continue;
            ItemStack bell = new ItemStack(Items.BELL);
            if (!player.addItem(bell) && !bell.isEmpty()) dropAtFeet(player, bell);
            persistent.putBoolean(REWARD_FLAG, true);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persistent);
        }
    }

    private void dropAtFeet(Player player, ItemStack stack) {
        ItemEntity item = new ItemEntity(level(), player.getX(), player.getY() + 0.1, player.getZ(), stack);
        item.setPickUpDelay(10);
        item.setDeltaMovement(0.0, 0.05, 0.0);
        level().addFreshEntity(item);
    }

    private void ensureBar() {
        if (bossBar != null || level().isClientSide) return;
        bossBar = new ServerBossEvent(Component.translatable("entity.pyrion." + ID),
                BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        bossBar.setVisible(false);
    }

    private void hideBar() {
        if (bossBar == null) return;
        bossBar.setVisible(false);
        bossBar.removeAllPlayers();
    }

    private void refreshBarPlayers() {
        if (bossBar == null || !bossBar.isVisible()) return;
        for (ServerPlayer player : List.copyOf(bossBar.getPlayers())) {
            if (!participants.contains(player.getUUID()) || !isValidTarget(player)) {
                bossBar.removePlayer(player);
            }
        }
        for (UUID id : participants) {
            Player player = findPlayer(id);
            if (player instanceof ServerPlayer serverPlayer && isValidTarget(serverPlayer)) {
                bossBar.addPlayer(serverPlayer);
            }
        }
    }

    private void updateBarProgress() {
        if (bossBar == null || !bossBar.isVisible()) return;
        bossBar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0F, 1.0F));
    }

    @Nullable
    private Player nearestPlayer(double range) {
        Player best = null;
        double bestDistance = range * range;
        for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(range), this::isValidTarget)) {
            double distance = player.distanceToSqr(this);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = player;
            }
        }
        return best;
    }

    boolean isValidTarget(Player player) {
        return center != null && player.level() == level() && !player.isSpectator()
                && player.isAlive() && !player.isRemoved() && arenaBounds().contains(player.position());
    }

    private void faceTowards(double x, double z, float maxStep) {
        double dx = x - getX();
        double dz = z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float wanted = (float) (Math.atan2(-dx, dz) * (180.0 / Math.PI));
        float difference = Mth.wrapDegrees(wanted - getYRot());
        setYRot(getYRot() + Mth.clamp(difference, -maxStep, maxStep));
        setYHeadRot(getYRot());
        yBodyRot = getYRot();
    }

    private void stopHorizontal() {
        setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
        setXxa(0.0F);
        setZza(0.0F);
    }

    private void clampToArena() {
        if (center == null) return;
        double halfX = getBbWidth() * 0.5;
        double halfZ = getBbWidth() * 0.5;
        double x = clamp(getX(), arenaMinX(halfX), arenaMaxX(halfX));
        double z = clamp(getZ(), arenaMinZ(halfZ), arenaMaxZ(halfZ));
        if (x != getX() || z != getZ()) {
            setPos(x, getY(), z);
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
        }
        if (getY() < center.getY() - 6.0) {
            setPos(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
            setDeltaMovement(Vec3.ZERO);
        }
    }

    private double arenaMinX(double half) {
        return center == null ? getX() : center.getX() + 0.5 - ARENA_X + half;
    }

    private double arenaMaxX(double half) {
        return center == null ? getX() : center.getX() + 0.5 + ARENA_X - half;
    }

    private double arenaMinZ(double half) {
        return center == null ? getZ() : center.getZ() + 0.5 - ARENA_Z + half;
    }

    private double arenaMaxZ(double half) {
        return center == null ? getZ() : center.getZ() + 0.5 + ARENA_Z - half;
    }

    private AABB arenaBounds() {
        if (center == null) return getBoundingBox().inflate(32.0);
        // Foot position counts, including all outer tiles. The grandstand is seven blocks up.
        return new AABB(center.getX() - ARENA_X, center.getY() - 0.5, center.getZ() - ARENA_Z,
                center.getX() + ARENA_X + 1, center.getY() + 6, center.getZ() + ARENA_Z + 1);
    }

    @Nullable
    private BlockPos pillarHit() {
        if (center == null) return null;
        AABB body = getBoundingBox().inflate(0.1);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int px = center.getX() + sx * PILLAR_X;
                int pz = center.getZ() + sz * PILLAR_Z;
                for (int dy = -1; dy <= 2; dy++) {
                    BlockPos pos = new BlockPos(px, center.getY() + dy, pz);
                    BlockState state = level().getBlockState(pos);
                    if (state.is(BlockTags.LOGS) && body.intersects(new AABB(px, pos.getY(), pz, px + 1, pos.getY() + 1, pz + 1))) {
                        return pos;
                    }
                }
            }
        }
        return null;
    }

    private void playAt(@Nullable BlockPos pos, SoundEvent sound, SoundSource source, float volume, float pitch) {
        if (pos == null) return;
        level().playSound(null, pos, sound, source, volume, pitch);
    }

    private void serverParticles(ParticleOptions type, double x, double y, double z, int count,
                                 double xOffset, double yOffset, double zOffset, double speed) {
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(type, x, y, z, count, xOffset, yOffset, zOffset, speed);
        }
    }

    private void groundParticles(int count, float radius) {
        serverParticles(ParticleTypes.CLOUD, getX(), getY() + 0.12, getZ(), count, radius, 0.05, radius, 0.01);
    }

    private void sandMarks(Vec3 end) {
        Vec3 offset = end.subtract(position());
        double length = offset.horizontalDistance();
        if (length < 0.01) return;
        double dx = offset.x / length;
        double dz = offset.z / length;
        int steps = (int) Math.ceil(length);
        for (int i = 1; i <= steps; i++) {
            double distance = length * i / steps;
            for (int side = -1; side <= 1; side += 2) {
                double x = getX() + dx * distance + dz * side * 1.5;
                double z = getZ() + dz * distance - dx * side * 1.5;
                serverParticles(ParticleTypes.CLOUD, x, getY() + 0.08, z, 3, 0.16, 0.02, 0.16, 0.01);
            }
        }
    }

    private void syncVisual() {
        entityData.set(DATA_STATE, state);
        entityData.set(DATA_ACTION, action);
        entityData.set(DATA_ACTION_TICK, actionTick);
        entityData.set(DATA_PHASE, phase);
        entityData.set(DATA_SHELL, shellShed);
    }

    private void setState(int next) {
        if (state == next) return;
        state = next;
        entityData.set(DATA_STATE, next);
    }

    private void setAction(int next) {
        if (next != ACTION_DASH) {
            dashLocked = false;
            dashTarget = null;
        }
        action = next;
        actionTick = 0;
        entityData.set(DATA_ACTION, next);
        entityData.set(DATA_ACTION_TICK, 0);
    }

    public int stateId() {
        return entityData.get(DATA_STATE);
    }

    public int actionId() {
        return entityData.get(DATA_ACTION);
    }

    public int actionAge() {
        return entityData.get(DATA_ACTION_TICK);
    }

    public int phaseId() {
        return entityData.get(DATA_PHASE);
    }

    public boolean shellGone() {
        return entityData.get(DATA_SHELL);
    }

    boolean bossBarVisible() {
        return bossBar != null && bossBar.isVisible();
    }

    int participantCount() {
        return participants.size();
    }

    boolean hasCleared() {
        return cleared;
    }

    @Nullable
    BlockPos centerPos() {
        return center;
    }

    void setCenterForTest(BlockPos pos) {
        center = pos.immutable();
    }

    void setEmptyTicksForTest(int ticks) {
        emptyTicks = ticks;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (center != null) tag.put("FCenter", NbtUtils.writeBlockPos(center));
        tag.putInt("FState", state);
        tag.putInt("FAction", action);
        tag.putInt("FActionTick", actionTick);
        if (dashLocked && dashTarget != null) {
            tag.putDouble("FDashX", dashTarget.x);
            tag.putDouble("FDashZ", dashTarget.z);
        }
        tag.putInt("FPhase", phase);
        tag.putBoolean("FShell", shellShed);
        tag.putBoolean("FCleared", cleared);
        tag.putInt("FEmpty", emptyTicks);
        tag.putInt("FCooldown", actionCooldown);
        tag.putInt("FSlam", slamCooldown);
        ListTag players = new ListTag();
        for (UUID id : participants) players.add(NbtUtils.createUUID(id));
        tag.put("FPlayers", players);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        center = NbtUtils.readBlockPos(tag, "FCenter").orElse(null);
        if (center == null) center = blockPosition();
        state = Mth.clamp(tag.getInt("FState"), STATE_DORMANT, STATE_RESTING);
        action = Mth.clamp(tag.getInt("FAction"), ACTION_NONE, ACTION_VICTORY);
        actionTick = Math.max(0, tag.getInt("FActionTick"));
        dashLocked = (action == ACTION_TELEGRAPH || action == ACTION_DASH)
                && tag.contains("FDashX", Tag.TAG_DOUBLE) && tag.contains("FDashZ", Tag.TAG_DOUBLE)
                && Double.isFinite(tag.getDouble("FDashX")) && Double.isFinite(tag.getDouble("FDashZ"));
        double half = getBbWidth() * 0.5;
        dashTarget = dashLocked ? new Vec3(clamp(tag.getDouble("FDashX"), arenaMinX(half), arenaMaxX(half)),
                getY(), clamp(tag.getDouble("FDashZ"), arenaMinZ(half), arenaMaxZ(half))) : null;
        phase = tag.getInt("FPhase") >= 2 ? 2 : 1;
        shellShed = tag.getBoolean("FShell");
        cleared = tag.getBoolean("FCleared");
        emptyTicks = Math.max(0, tag.getInt("FEmpty"));
        actionCooldown = Math.max(0, tag.getInt("FCooldown"));
        slamCooldown = Math.max(0, tag.getInt("FSlam"));
        participants.clear();
        liveParticipants.clear();
        ListTag players = tag.getList("FPlayers", Tag.TAG_INT_ARRAY);
        for (int i = 0; i < players.size(); i++) {
            try {
                participants.add(NbtUtils.loadUUID(players.get(i)));
            } catch (RuntimeException exception) {
                LOGGER.warn("Ignoring malformed ferry crab participant at index {}", i);
            }
        }
        if (state == STATE_DORMANT && action == ACTION_NONE) action = ACTION_IDLE;
        if (state == STATE_DORMANT) faceGrandstand();
        syncVisual();
        ensureBar();
        if (bossBar != null) {
            boolean active = state == STATE_WAKING || state == STATE_FIGHTING;
            bossBar.setVisible(active);
            if (active) bossBar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0F, 1.0F));
        }
        setPersistenceRequired();
    }

    private static double clamp(double value, double min, double max) {
        return value < min ? min : Math.min(value, max);
    }
}

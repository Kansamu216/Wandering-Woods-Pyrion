package dev.kansamu.pyrion;

import dev.kansamu.pyrion.LossaGuardian.Kind;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

enum LossaTrials {
    MARLIN(Kind.MARLIN, "sunfin_marlin", -49, 46, 1, 24, 31, 62, 1.22f, .82f, true),
    GUARD(Kind.GUARD, "lossa_guard", 55, 26, 12, 24, 9, 46, 2.2f, 3.6f),
    EEL(Kind.EEL, "rift_eel", -6, -25, 100, 27, -50, -6, 3.4f, 2.65f);

    static final LossaTrials[] SITES = values();
    static final int DUO_WINDOW_TICKS = 15 * 20;
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Pyrion.ID);
    static final DeferredBlock<LossaCache> CACHE = Pyrion.BLOCKS.register("lossa_cache", LossaCache::new);

    final Kind kind;
    final BlockPos center;
    final BlockPos cache;
    final int radius;
    final int bottom;
    final int top;
    final ResourceKey<LootTable> loot;
    private final UUID guardianId;
    private final UUID companionId;
    private final String id;
    private final float width;
    private final float height;
    private final boolean duo;
    private Supplier<EntityType<LossaGuardian>> guardian;

    LossaTrials(Kind kind, String id, int u, int y, int v, int radius, int bottom, int top,
                float width, float height) {
        this(kind, id, u, y, v, radius, bottom, top, width, height, false);
    }

    LossaTrials(Kind kind, String id, int u, int y, int v, int radius, int bottom, int top,
                float width, float height, boolean duo) {
        this.kind = kind;
        this.id = id;
        this.radius = radius;
        this.bottom = bottom;
        this.top = top;
        this.width = width;
        this.height = height;
        center = new BlockPos(Lossa.X + u, y, Lossa.Z + v);
        cache = center.offset(0, -8, -8);
        loot = ResourceKey.create(Registries.LOOT_TABLE, Pyrion.id("chests/" + id));
        guardianId = UUID.nameUUIDFromBytes(Pyrion.id("trial/" + id).toString().getBytes(StandardCharsets.UTF_8));
        companionId = UUID.nameUUIDFromBytes(Pyrion.id("trial/" + id + "/companion").toString().getBytes(StandardCharsets.UTF_8));
        this.duo = duo;
    }

    static void register(IEventBus bus) {
        for (var site : SITES) {
            site.guardian = TYPES.register(site.id, () -> EntityType.Builder.<LossaGuardian>of(
                    (type, level) -> new LossaGuardian(type, level, site.kind), MobCategory.MONSTER)
                    .sized(site.width, site.height).clientTrackingRange(10).updateInterval(1)
                    .build(Pyrion.id(site.id).toString()));
        }
        TYPES.register(bus);
        bus.addListener(LossaTrials::attributes);
        NeoForge.EVENT_BUS.addListener(LossaTrials::swim);
        NeoForge.EVENT_BUS.addListener(LossaSeals::currents);
        NeoForge.EVENT_BUS.addListener(LossaTrials::ward);
    }

    private static void ward(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof LossaGuardian boss && boss.sharedLife()
                && event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player player
                && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            float before = event.getNewDamage();
            event.setNewDamage(boss.absorbTide(before));
            if (event.getNewDamage() < before && boss.ward() >= 0) boss.credit(player);
        }
    }

    private static void swim(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.serverLevel();
        var guard = level.dimension() == GroveTravel.WOODS && level.getEntity(GUARD.guardianId) instanceof LossaGuardian boss
                ? boss : null;
        LossaTide.current(player, guard);
        LossaSeals.tick(player);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        for (var site : SITES) event.put(site.type(), LossaGuardian.attributes(site.kind).build());
    }

    EntityType<LossaGuardian> type() { return guardian.get(); }

    static EntityType<LossaGuardian> type(Kind kind) {
        return valueOf(kind.name()).type();
    }

    boolean duo() { return duo; }
    boolean sharedLife() { return this == MARLIN; }

    UUID guardianId(int slot) { return slot == 0 ? guardianId : companionId; }

    static MutableComponent duoName(int slot) {
        return Component.translatable(slot == 0 ? "pyrion.lossa_marlin.duo.surge" : "pyrion.lossa_marlin.duo.depth");
    }

    boolean matches(LossaGuardian boss) {
        return boss.kind() == kind
                && (boss.getUUID().equals(guardianId) || duo && boss.getUUID().equals(companionId));
    }

    static boolean reserved(int x, int z) {
        for (var site : SITES) {
            int dx = x - site.center.getX(), dz = z - site.center.getZ();
            if (within(dx, dz, site.radius + 6) && LossaArena.clearance(site, dx, dz) > 0) return true;
        }
        return false;
    }

    private static boolean within(int dx, int dz, int reach) {
        return Math.abs(dx) <= reach && Math.abs(dz) <= reach && dx * dx + dz * dz <= reach * reach;
    }

    void placeCache(WorldGenLevel world) {
        if (world.getBlockState(cache).is(CACHE.get())) return;
        world.setBlock(cache, CACHE.get().defaultBlockState().setValue(RainCache.FACING, Direction.NORTH),
                Block.UPDATE_CLIENTS);
    }

    static LossaTrials at(BlockPos pos) {
        for (var site : SITES) if (site.cache.equals(pos)) return site;
        return null;
    }

    boolean containsArena(BlockPos pos) {
        return pos.getY() >= bottom - 2 && pos.getY() <= top + (this == MARLIN ? 8 : 1)
                && within(pos.getX() - center.getX(), pos.getZ() - center.getZ(), radius);
    }

    static boolean guarded(ServerLevel level, BlockPos pos) {
        for (var site : SITES) {
            if (!site.containsArena(pos) || !level.isLoaded(site.cache)) continue;
            var state = level.getBlockState(site.cache);
            if (state.is(CACHE.get()) && state.getValue(LossaCache.ACTIVE)) return true;
        }
        return false;
    }

    boolean occupied(ServerLevel level) {
        if (level.getEntity(guardianId) instanceof LossaGuardian boss && boss.isAlive()) return true;
        return duo && level.getEntity(companionId) instanceof LossaGuardian boss && boss.isAlive();
    }

    // The cache can tick before the separate entity files for the other chunks arrive.
    boolean arenaLoaded(ServerLevel level) {
        int minX = (center.getX() - radius) >> 4, maxX = (center.getX() + radius) >> 4;
        int minZ = (center.getZ() - radius) >> 4, maxZ = (center.getZ() + radius) >> 4;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!level.getChunkSource().hasChunk(x, z) || !level.areEntitiesLoaded(ChunkPos.asLong(x, z))) return false;
            }
        }
        return true;
    }

    static LossaGuardian companion(ServerLevel level, LossaGuardian boss) {
        if (!boss.duo()) return null;
        return level.getEntity(boss.site.guardianId(1 - boss.duoSlot())) instanceof LossaGuardian other
                && other.isAlive() && other.site == boss.site && other.center.equals(boss.center) ? other : null;
    }

    // A timeout ends the whole encounter. Otherwise the survivor waits for a partner
    // that was deliberately removed, potentially in a chunk that just stopped ticking.
    void abandon(ServerLevel level, LossaGuardian boss) {
        var other = companion(level, boss);
        if (other != null) other.discard();
        boss.discard();
        if (level.dimension() != GroveTravel.WOODS || !matches(boss) || !center.equals(boss.center)
                || !level.isLoaded(cache)) return;
        var state = level.getBlockState(cache);
        if (state.is(CACHE.get()) && state.getValue(LossaCache.ACTIVE))
            level.setBlockAndUpdate(cache, state.setValue(LossaCache.ACTIVE, false));
    }

    static void lockDuo(LossaGuardian locked, LossaGuardian other) {
        var level = (ServerLevel)locked.level();
        long end = level.getGameTime() + DUO_WINDOW_TICKS;
        locked.duoPhase(locked.duoSlot(), end);
        other.duoPhase(locked.duoSlot(), end);
        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, locked.getX(), locked.getY(), locked.getZ(),
                32, 1.2, .7, 1.2, .16);
        level.playSound(null, locked.blockPosition(), PyrionSounds.GROVE_SEAL.get(), SoundSource.HOSTILE, 1.4f, .9f);
    }

    // Resolve expiration before a hit as well as during AI. The deadline tick belongs to the next round.
    static boolean resetIfExpired(LossaGuardian boss, LossaGuardian other) {
        if (boss.sharedLife()) return false;
        if (boss.downSlot() == other.downSlot() && boss.duoWindowEnd() == other.duoWindowEnd()
                && (boss.downSlot() < 0 || boss.duoWindow() > 0)) return false;
        var level = (ServerLevel)boss.level();
        var revived = boss.duoLocked() ? boss : other;
        revived.setHealth(revived.getMaxHealth());
        boss.duoPhase(-1, 0);
        other.duoPhase(-1, 0);
        level.sendParticles(ParticleTypes.BUBBLE, revived.getX(), revived.getY(), revived.getZ(), 32, 1, .6, 1, .12);
        level.playSound(null, revived.blockPosition(), PyrionSounds.GROVE_CACHE.get(), SoundSource.HOSTILE, 1.1f, .72f);
        return true;
    }

    boolean start(ServerLevel level) {
        if (level.dimension() != GroveTravel.WOODS || level.getDifficulty() == Difficulty.PEACEFUL) return false;
        var state = level.getBlockState(cache);
        if (!state.is(CACHE.get()) || state.getValue(LossaCache.ACTIVE) || state.getValue(RainCache.STAGE) == 1
                || level.getEntity(guardianId) != null || duo && level.getEntity(companionId) != null
                || !Tidewillow.water(level.getBlockState(center))) return false;
        var first = spawn(level, 0);
        if (first == null) return false;
        var second = duo ? spawn(level, 1) : null;
        if (duo && second == null) {
            first.discard();
            return false;
        }
        if (!level.setBlockAndUpdate(cache, state.setValue(LossaCache.ACTIVE, true))) {
            first.discard();
            if (second != null) second.discard();
            return false;
        }
        level.scheduleTick(cache, CACHE.get(), 40);
        level.playSound(null, cache, AudioBank.get(switch (this) {
            case GUARD -> "under.east";
            case EEL -> "under.deep";
            case MARLIN -> "under.west";
        }), SoundSource.BLOCKS, 1.1f, 1);
        return true;
    }

    private static boolean placeEel(ServerLevel level, LossaGuardian boss, BlockPos opening, float yaw) {
        if (!level.isWaterAt(opening)) return false;
        var mouth = opening.getCenter();
        boss.moveTo(mouth.x, mouth.y - boss.getBbHeight() * .5, mouth.z, yaw, 0);
        return level.noCollision(boss);
    }

    private LossaGuardian spawn(ServerLevel level, int slot) {
        var boss = type().create(level);
        if (boss == null) return null;
        boss.setUUID(guardianId(slot));
        boss.anchor(center);
        if (duo) boss.configureDuo(sharedLife());
        int side = duo ? slot == 0 ? -7 : 7 : 0;
        boss.moveTo(center.getX() + .5 + side, center.getY(), center.getZ() + .5, slot == 0 ? 180 : 0, 0);
        if (this == EEL) {
            // A player build or a pre-rift save may obstruct either mouth. Never carve the save.
            if (!placeEel(level, boss, LossaRift.mouth(1), -90)
                    && !placeEel(level, boss, LossaRift.mouth(0), 90)
                    && !placeEel(level, boss, center, 180)) {
                boss.discard();
                return null;
            }
        }
        if (sharedLife()) {
            var start = center.getCenter().add(LossaDuet.path(slot, 0)).add(0, -5.5 - boss.getBbHeight() * .5, 0);
            boss.moveTo(start.x, start.y, start.z, LossaDuet.facing(LossaDuet.look(slot, 0)), 0);
        }
        if (!level.noCollision(boss) || !level.addFreshEntity(boss)) {
            boss.discard();
            return null;
        }
        return boss;
    }

    static void victory(LossaGuardian boss, DamageSource source) {
        if (!(boss.level() instanceof ServerLevel level) || level.dimension() != GroveTravel.WOODS) return;
        var site = boss.site;
        if (!site.center.equals(boss.center) || !site.matches(boss)) return;
        var state = level.getBlockState(site.cache);
        if (!state.is(CACHE.get()) || !state.getValue(LossaCache.ACTIVE)) return;
        var other = site.duo ? companion(level, boss) : null;
        if (site.duo) {
            if (other == null || other.sharedLife() != boss.sharedLife()) return;
            if (!boss.sharedLife() && (!other.duoLocked() || !boss.duoEnraged() || boss.duoWindow() == 0
                    || boss.duoWindowEnd() != other.duoWindowEnd())) return;
            other.finishDuo(source);
        }
        // Only signal the cache when there is a new reward to collect.
        boolean first = state.getValue(RainCache.STAGE) == 0;
        if (first) state = state.setValue(RainCache.STAGE, 1);
        if (!level.setBlockAndUpdate(site.cache, state.setValue(LossaCache.ACTIVE, false))) return;
        LossaSeals.victory(level, boss, other, source);
        if (!first) return;
        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, site.cache.getX() + .5, site.cache.getY() + 1,
                site.cache.getZ() + .5, 40, .4, .8, .4, .12);
        level.playSound(null, site.cache, PyrionSounds.GROVE_CACHE.get(), SoundSource.BLOCKS, 1.1f, 1.4f);
    }
}

package dev.kansamu.pyrion;

import dev.kansamu.pyrion.LossaGuardian.Kind;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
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
    MARLIN(Kind.MARLIN, "sunfin_marlin", -49, 46, 1, 24, 31, 62, 2.3f, 1.7f),
    GUARD(Kind.GUARD, "lossa_guard", 55, 26, 12, 24, 9, 46, 2.2f, 3.6f),
    EEL(Kind.EEL, "rift_eel", -6, -25, 100, 27, -50, -6, 2.6f, 1.9f);

    static final LossaTrials[] SITES = values();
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
    private final String id;
    private final float width;
    private final float height;
    private Supplier<EntityType<LossaGuardian>> guardian;

    LossaTrials(Kind kind, String id, int u, int y, int v, int radius, int bottom, int top,
                float width, float height) {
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
    }

    private static void swim(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var level = player.serverLevel();
        var guard = level.dimension() == GroveTravel.WOODS && level.getEntity(GUARD.guardianId) instanceof LossaGuardian boss
                ? boss : null;
        LossaTide.current(player, guard);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        for (var site : SITES) event.put(site.type(), LossaGuardian.attributes(site.kind).build());
    }

    EntityType<LossaGuardian> type() { return guardian.get(); }

    static EntityType<LossaGuardian> type(Kind kind) {
        return valueOf(kind.name()).type();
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

    static boolean guarded(ServerLevel level, BlockPos pos) {
        for (var site : SITES) {
            int dx = pos.getX() - site.center.getX(), dz = pos.getZ() - site.center.getZ();
            int ceiling = site.top + (site == MARLIN ? 8 : 1);
            if (pos.getY() < site.bottom - 2 || pos.getY() > ceiling ||
                    !within(dx, dz, site.radius) || !level.isLoaded(site.cache)) continue;
            var state = level.getBlockState(site.cache);
            if (state.is(CACHE.get()) && state.getValue(LossaCache.ACTIVE)) return true;
        }
        return false;
    }

    boolean occupied(ServerLevel level) {
        return level.getEntity(guardianId) instanceof LossaGuardian boss && boss.isAlive();
    }

    boolean start(ServerLevel level) {
        if (level.dimension() != GroveTravel.WOODS || level.getDifficulty() == Difficulty.PEACEFUL) return false;
        var state = level.getBlockState(cache);
        if (!state.is(CACHE.get()) || state.getValue(LossaCache.ACTIVE) || state.getValue(RainCache.STAGE) == 1
                || level.getEntity(guardianId) != null || !Tidewillow.water(level.getBlockState(center))) return false;
        var boss = type().create(level);
        if (boss == null) return false;
        boss.setUUID(guardianId);
        boss.anchor(center);
        boss.moveTo(center.getX() + .5, center.getY(), center.getZ() + .5, 180, 0);
        if (!level.noCollision(boss) || !level.addFreshEntity(boss)) return false;
        if (!level.setBlockAndUpdate(cache, state.setValue(LossaCache.ACTIVE, true))) {
            boss.discard();
            return false;
        }
        level.scheduleTick(cache, CACHE.get(), 40);
        level.playSound(null, cache, PyrionSounds.GROVE_SEAL.get(), SoundSource.BLOCKS, 1.2f, .65f);
        return true;
    }

    static void victory(LossaGuardian boss, BlockPos center) {
        if (!(boss.level() instanceof ServerLevel level) || level.dimension() != GroveTravel.WOODS) return;
        var site = valueOf(boss.kind().name());
        if (!site.center.equals(center) || !boss.getUUID().equals(site.guardianId)) return;
        var state = level.getBlockState(site.cache);
        if (!state.is(CACHE.get()) || !state.getValue(LossaCache.ACTIVE)) return;
        // Only signal the cache when there is a new reward to collect.
        boolean first = state.getValue(RainCache.STAGE) == 0;
        if (first) state = state.setValue(RainCache.STAGE, 1);
        level.setBlockAndUpdate(site.cache, state.setValue(LossaCache.ACTIVE, false));
        if (!first) return;
        level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, site.cache.getX() + .5, site.cache.getY() + 1,
                site.cache.getZ() + .5, 40, .4, .8, .4, .12);
        level.playSound(null, site.cache, PyrionSounds.GROVE_CACHE.get(), SoundSource.BLOCKS, 1.1f, 1.4f);
    }
}

package dev.kansamu.pyrion;

import java.util.Collection;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/** World route, personal field notes and the one-time cache have independent lifetimes. */
final class LossaSeals extends SavedData {
    private static final Factory<LossaSeals> FACTORY = new Factory<>(LossaSeals::new, LossaSeals::load);
    private static final String RIDE = "pyrion:lossa_ascent";
    private static final int DURATION = 20 * 12;
    private final EnumSet<LossaTrials> cleared = EnumSet.noneOf(LossaTrials.class);

    static String mark(LossaTrials site) {
        return switch (site) {
            case MARLIN -> "seal_duet";
            case GUARD -> "seal_guard";
            case EEL -> "seal_eel";
        };
    }

    static Item relic(LossaTrials site) {
        return switch (site) {
            case MARLIN -> Pyrion.TWIN_CREST.get();
            case GUARD -> Pyrion.SLUICE_PIN.get();
            case EEL -> Pyrion.STORM_BARB.get();
        };
    }

    static LossaSeals load(CompoundTag tag, HolderLookup.Provider registries) {
        var record = new LossaSeals();
        for (var site : LossaTrials.SITES) if (tag.getBoolean(mark(site))) record.cleared.add(site);
        return record;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        for (var site : cleared) tag.putBoolean(mark(site), true);
        return tag;
    }

    boolean record(LossaTrials site) {
        if (!cleared.add(site)) return false;
        setDirty();
        return true;
    }

    boolean duetReady() {
        return cleared.contains(LossaTrials.MARLIN)
                || cleared.contains(LossaTrials.GUARD) && cleared.contains(LossaTrials.EEL);
    }

    boolean open() { return cleared.size() == LossaTrials.SITES.length; }

    // Previous worlds only know the cache stage. Adopt cleared sites on a visit, without loading terrain.
    static LossaSeals visit(ServerLevel level) {
        var seals = level.getDataStorage().computeIfAbsent(FACTORY, "pyrion_lossa_seals");
        if (!seals.open()) for (var site : LossaTrials.SITES) {
            if (seals.cleared.contains(site) || !level.isLoaded(site.cache)) continue;
            var state = level.getBlockState(site.cache);
            if (state.is(LossaTrials.CACHE.get()) && state.getValue(RainCache.RICH)
                    && state.getValue(RainCache.STAGE) > 0) seals.record(site);
        }
        return seals;
    }

    static int count(Collection<String> discoveries) {
        int n = 0;
        for (var site : LossaTrials.SITES) if (discoveries.contains(mark(site))) n++;
        return n;
    }

    static void victory(ServerLevel level, LossaGuardian boss, LossaGuardian partner, DamageSource source) {
        var site = boss.site;
        var route = visit(level);
        route.record(site);
        boolean drops = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBLOOT);
        if (source.getEntity() instanceof ServerPlayer killer && boss.participant(killer))
            reward(killer, site, drops);
        for (var player : level.players()) {
            if (source.getEntity() == player || !boss.participant(player)) continue;
            if (boss.contributed(player) || partner != null && partner.contributed(player))
                reward(player, site, drops);
        }
    }

    static void reward(ServerPlayer player, LossaTrials site, boolean loot) {
        FieldJournal.remember(player, "lossa");
        FieldJournal.remember(player, mark(site));
        var music = switch (site) {
            case GUARD -> "phrase.guard";
            case EEL -> "phrase.eel";
            case MARLIN -> "phrase.duet";
        };
        player.playNotifySound(AudioBank.get(music), net.minecraft.sounds.SoundSource.MUSIC, .52f, 1);
        if (loot) {
            player.playNotifySound(AudioBank.get(switch (site) {
                case GUARD -> "under.pin";
                case EEL -> "under.fin";
                case MARLIN -> "under.badge";
            }), SoundSource.PLAYERS, .44f, 1);
            RainCache.give(player, new ItemStack(relic(site)));
        }
    }

    static boolean embark(ServerLevel level, BlockPos pos, Player player) {
        if (level.dimension() != GroveTravel.WOODS || !player.isAlive() || player.isSpectator()
                || player.isPassenger() || !player.isInWaterOrBubble() || LossaTrials.at(pos) == null
                || !visit(level).open()) return false;
        var ride = new CompoundTag();
        ride.putLong("From", pos.asLong());
        ride.putLong("Until", level.getGameTime() + DURATION);
        player.getPersistentData().put(RIDE, ride);
        if (player instanceof ServerPlayer rider)
            rider.playNotifySound(AudioBank.get("under.rising"), SoundSource.PLAYERS, .76f, 1);
        return true;
    }

    // One short stream per loaded site near a diver. No chunk tickets or block edits.
    static void currents(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != GroveTravel.WOODS
                || level.getGameTime() % 16 != 0 || level.players().isEmpty()) return;
        for (var site : LossaTrials.SITES) {
            var pos = site.cache;
            if (!level.isLoaded(pos) || level.getNearestPlayer(pos.getX()+.5, pos.getY()+1, pos.getZ()+.5, 28, false) == null) continue;
            var state = level.getBlockState(pos);
            if (!state.is(LossaTrials.CACHE.get()) || !state.getValue(RainCache.RICH)
                    || state.getValue(RainCache.STAGE) != 2 || state.getValue(LossaCache.ACTIVE) || !visit(level).open()) continue;
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, pos.getX()+.5, pos.getY()+1.25, pos.getZ()+.5,
                    7, .28, .16, .28, .06);
        }
    }

    static void tick(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.contains(RIDE)) return;
        var level = player.serverLevel();
        var ride = data.getCompound(RIDE);
        long left = ride.getLong("Until") - level.getGameTime();
        var pos = BlockPos.of(ride.getLong("From"));
        if (left <= 0 || left > DURATION || level.dimension() != GroveTravel.WOODS
                || !player.isAlive() || player.isSpectator() || player.isPassenger() || player.isShiftKeyDown()
                || !player.isInWater() || !player.isEyeInFluidType(net.neoforged.neoforge.common.NeoForgeMod.WATER_TYPE.value())
                || player.getEyeY() >= Lossa.SEA || LossaTrials.at(pos) == null
                || player.position().subtract(pos.getCenter()).horizontalDistanceSqr() > 100
                || !level.isLoaded(pos)) {
            data.remove(RIDE);
            return;
        }
        var state = level.getBlockState(pos);
        var v = player.getDeltaMovement();
        double lift = Math.clamp(v.y + .18, .38, .62);
        var box = player.getBoundingBox();
        if (!state.is(LossaTrials.CACHE.get()) || !state.getValue(RainCache.RICH)
                || state.getValue(RainCache.STAGE) != 2 || state.getValue(LossaCache.ACTIVE)
                || !level.noBlockCollision(player, box.expandTowards(0, lift, 0).setMinY(box.maxY))) {
            data.remove(RIDE);
            return;
        }
        player.setDeltaMovement(v.x, lift, v.z);
        player.hurtMarked = true;
        if ((left & 3) == 0) level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP,
                player.getX(), player.getY(), player.getZ(), 6, .27, .35, .27, .04);
    }
}

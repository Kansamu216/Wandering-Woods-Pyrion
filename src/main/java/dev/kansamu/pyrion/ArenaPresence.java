package dev.kansamu.pyrion;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

/** The grace period runs only while the arena is ticking. */
final class ArenaPresence {
    static final int GRACE = 20 * 20;
    private final Set<UUID> participants = new HashSet<>();
    private final Set<UUID> contributors = new HashSet<>();
    private int emptyTicks;

    void include(Player player) {
        participants.add(player.getUUID());
    }

    // Entering the arena alone is enough for the return timer. Victories require an active contribution.
    void contribute(Player player) {
        if (player.isAlive() && !player.isSpectator() && !player.isCreative()) contributors.add(player.getUUID());
    }

    boolean contributed(Player player) { return contributors.contains(player.getUUID()); }

    boolean qualifies(Player player, boolean stag) {
        if (!contributors.contains(player.getUUID()) || !player.isAlive() || player.isSpectator() || player.isCreative()) return false;
        return stag ? CrownStone.inside(player.blockPosition()) : CrownStone.inForge(player.blockPosition());
    }

    void shareVictory(ServerLevel world, boolean stag) {
        String id = stag ? "stag" : "golem";
        var advancement = world.getServer().getAdvancements().get(Pyrion.id("highwood/" + id));
        if (advancement == null) return;
        for (var player : world.players()) {
            if (qualifies(player, stag)) {
                player.getAdvancements().award(advancement, "killed_" + id);
                player.playNotifySound(AudioBank.get(stag ? "phrase.stag" : "phrase.forge"),
                        net.minecraft.sounds.SoundSource.MUSIC, .52f, 1);
            }
        }
    }

    boolean firstEmptyTick() { return emptyTicks == 0; }

    boolean expired(ServerLevel world) {
        if (firstEmptyTick()) {
            notifyPlayers(world, Component.translatable("pyrion.arena.return", GRACE / 20));
        }
        return ++emptyTicks >= GRACE;
    }

    void resume() {
        emptyTicks = 0;
    }

    private void notifyPlayers(ServerLevel world, Component message) {
        for (var id : participants) {
            var player = world.getServer().getPlayerList().getPlayer(id);
            if (player != null) player.displayClientMessage(message, true);
        }
    }

    void save(CompoundTag tag) {
        tag.putInt("EmptyTicks", emptyTicks);
        var ids = new ListTag();
        participants.forEach(id -> ids.add(NbtUtils.createUUID(id)));
        tag.put("Participants", ids);
        var credit = new ListTag();
        contributors.forEach(id -> credit.add(NbtUtils.createUUID(id)));
        tag.put("Contributors", credit);
    }

    void load(CompoundTag tag) {
        emptyTicks = Math.clamp(tag.getInt("EmptyTicks"), 0, GRACE - 1);
        contributors.clear();
        for (var id : tag.getList("Contributors", Tag.TAG_INT_ARRAY)) contributors.add(NbtUtils.loadUUID(id));
        participants.clear();
        for (var id : tag.getList("Participants", Tag.TAG_INT_ARRAY)) participants.add(NbtUtils.loadUUID(id));
    }
}

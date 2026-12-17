package dev.kansamu.pyrion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.saveddata.SavedData;

/** One ledger for the entire save, irrespective of which team wins a rematch. */
final class HuntTrophies extends SavedData {
    private static final Factory<HuntTrophies> FACTORY = new Factory<>(HuntTrophies::new, HuntTrophies::load);
    private static final String CHALLENGE = "pyrion:arena_challenge";
    private static final int REPEAT_ODDS = 200;
    private final Set<String> defeated = new HashSet<>();

    record Mark(long day, boolean first) {
        static final Codec<Mark> CODEC = RecordCodecBuilder.create(builder -> builder.group(
                Codec.LONG.fieldOf("day").forGetter(Mark::day),
                Codec.BOOL.fieldOf("first").forGetter(Mark::first)
        ).apply(builder, Mark::new));
    }

    static HuntTrophies load(CompoundTag tag, HolderLookup.Provider registries) {
        var ledger = new HuntTrophies();
        for (Tag id : tag.getList("Defeated", Tag.TAG_STRING)) ledger.defeated.add(id.getAsString());
        return ledger;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var ids = new ListTag();
        defeated.forEach(id -> ids.add(StringTag.valueOf(id)));
        tag.put("Defeated", ids);
        return tag;
    }

    static void enterChallenge(Mob boss) {
        boss.getPersistentData().putBoolean(CHALLENGE, true);
    }

    static void award(ServerLevel level, Mob boss, DamageSource source, ArenaPresence arena) {
        if (level.dimension() != GroveTravel.WOODS || !boss.getPersistentData().getBoolean(CHALLENGE)
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        var seal = boss instanceof CrownStag ? CrownStone.SITE : CrownStone.FORGE;
        if (!CrownStone.guarded(level, seal)) return;
        boss.getPersistentData().remove(CHALLENGE);
        arena.shareVictory(level, boss instanceof CrownStag);
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        var home = level.getServer().overworld();
        var ledger = home.getDataStorage().computeIfAbsent(FACTORY, "pyrion_hunt_trophies");
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(boss.getType()).toString();
        var item = boss instanceof CrownStag ? Pyrion.STAG_TROPHY : Pyrion.GOLEM_TROPHY;
        ledger.drop(level, id, new ItemStack(item.get()), boss.getX(), boss.getY(), boss.getZ(), level.random);
    }

    boolean drop(ServerLevel level, String id, ItemStack trophy, double x, double y, double z, RandomSource random) {
        boolean first = !defeated.contains(id);
        if (!first && random.nextInt(REPEAT_ODDS) != 0) return false;
        long day = level.getServer().overworld().getDayTime() / 24000L + 1;
        trophy.set(Pyrion.HUNT_MARK.get(), new Mark(day, first));
        var drop = new ItemEntity(level, x, y + .4, z, trophy);
        drop.setDefaultPickUpDelay();
        if (!level.addFreshEntity(drop)) return false;
        if (defeated.add(id)) setDirty();
        return true;
    }
}

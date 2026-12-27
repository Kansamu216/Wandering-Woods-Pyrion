package dev.kansamu.pyrion.forge.encounter;

import dev.kansamu.pyrion.forge.PyrionForgeContentCoverageRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeEntityRegistries;
import dev.kansamu.pyrion.forge.PyrionForgeExtendedRegistries;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** CrownStone and LossaTrials coordinates, including the offset between seal and arena. */
enum ChallengeSite {
    STAG("crown_stag", -104, 82, 232, 25, 71, 93),
    GOLEM("forge_golem", -104, -38, 232, 26, -52, -24),
    GUARD("lossa_guard", 23, 26, 910, 24, 7, 47),
    EEL("rift_eel", -38, -25, 998, 27, -52, -5),
    DUET("sunfin_marlin", -81, 46, 899, 24, 29, 70);

    static final ResourceKey<Level> WOODS = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(PyrionIds.MOD_ID, "wandering_woods"));
    static final ChallengeSite[] SITES = values();
    final BlockPos center, seal;
    final int radius, bottom, top;
    final UUID first, second;

    ChallengeSite(String id, int x, int y, int z, int radius, int bottom, int top) {
        center = new BlockPos(x, y, z);
        seal = switch (id) {
            case "crown_stag" -> center;
            case "forge_golem" -> center.south(14);
            default -> center.offset(0, -8, -8);
        };
        this.radius = radius;
        this.bottom = bottom;
        this.top = top;
        String path = PyrionIds.MOD_ID + ":trial/" + id;
        first = UUID.nameUUIDFromBytes(path.getBytes(StandardCharsets.UTF_8));
        second = UUID.nameUUIDFromBytes((path + "/companion").getBytes(StandardCharsets.UTF_8));
    }

    boolean water() {
        return this != STAG && this != GOLEM;
    }

    Block block() {
        return switch (this) {
            case STAG -> PyrionForgeExtendedRegistries.CROWN_STONE.get();
            case GOLEM -> PyrionForgeExtendedRegistries.FORGE_SEAL.get();
            default -> PyrionForgeContentCoverageRegistries.LOSSA_CACHE.get();
        };
    }

    EntityType<? extends PyrionBossEntity> type() {
        return switch (this) {
            case STAG -> PyrionForgeEntityRegistries.CROWN_STAG;
            case GOLEM -> PyrionForgeEntityRegistries.FORGE_GOLEM;
            case GUARD -> PyrionForgeEntityRegistries.LOSSA_GUARDIAN;
            case EEL -> PyrionForgeEntityRegistries.LOSSA_EEL;
            case DUET -> PyrionForgeEntityRegistries.LOSSA_MARLIN;
        };
    }

    static ChallengeSite at(Level level, BlockPos pos) {
        if (level.dimension() != WOODS) return null;
        for (ChallengeSite site : SITES) {
            if (site.seal.equals(pos) && level.getBlockState(pos).is(site.block())) return site;
        }
        return null;
    }

    boolean owns(PyrionBossEntity boss) {
        return boss.hasArena() && center.equals(boss.arenaCenter()) && boss.getType() == type()
                && (first.equals(boss.getUUID()) || this == DUET && second.equals(boss.getUUID()));
    }

    String start(ServerLevel level) {
        if (at(level, seal) != this) return "blocked";
        if (level.getDifficulty() == Difficulty.PEACEFUL) return "peaceful";
        if (level.getEntity(first) != null || this == DUET && level.getEntity(second) != null
                || !level.getEntitiesOfClass(PyrionBossEntity.class,
                new AABB(center).inflate(radius + 3, top - bottom, radius + 3),
                boss -> boss.getType() == type() && boss.isAlive()).isEmpty()) return "active";
        if (this == DUET && !TrialProgress.get(level).ready()) return "finale";
        if (!level.hasChunkAt(center) || water() && !level.isWaterAt(center)) return "blocked";
        PyrionBossEntity a = prepare(level, false);
        if (a == null) return "blocked";
        // The mainline finale is two marlins. Forge binds any two candidates in the same arena.
        PyrionBossEntity b = this == DUET ? prepare(level, true) : null;
        if (this == DUET && b == null) return "blocked";
        if (b != null) {
            a.setDuoPartner(second);
            b.setDuoPartner(first);
        }
        if (!level.addFreshEntity(a)) return "blocked";
        if (b != null && !level.addFreshEntity(b)) {
            a.discard();
            return "blocked";
        }
        return "start";
    }

    private PyrionBossEntity prepare(ServerLevel level, boolean companion) {
        var boss = type().create(level);
        if (boss == null) return null;
        boss.setUUID(companion ? second : first);
        boss.setArena(center, radius, bottom, top);
        boss.setPersistenceRequired();
        if (this == DUET) {
            // LossaDuet.path(slot, 0), adjusted for this port's entity height.
            int side = companion ? -1 : 1;
            double x = center.getX() + .5 - side * (1.405 - .064 * side);
            double y = center.getY() - 5 + .052 * side - boss.getBbHeight() * .5;
            boss.moveTo(x, y, center.getZ() + .5, -90 * side, 0);
            var pos = boss.blockPosition();
            return level.hasChunkAt(pos) && level.isWaterAt(pos) && level.noCollision(boss) ? boss : null;
        }
        BlockPos spawn = switch (this) {
            case STAG -> center.north(7);
            default -> center;
        };
        if (this == EEL && (place(level, boss, center.offset(21, -13, -4), -90)
                || place(level, boss, center.offset(-21, -13, -4), 90))) return boss;
        if (!place(level, boss, spawn, water() ? 180 : 0)) return null;
        if (!water()) {
            if (!level.getBlockState(spawn.below()).isSolidRender(level, spawn.below())) return null;
            boss.finalizeSpawn(level, level.getCurrentDifficultyAt(spawn), MobSpawnType.TRIGGERED, null, null);
        }
        return boss;
    }

    private boolean place(ServerLevel level, PyrionBossEntity boss, BlockPos pos, float yaw) {
        if (!level.hasChunkAt(pos) || water() && !level.isWaterAt(pos)) return false;
        boss.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, yaw, 0);
        return level.noCollision(boss);
    }
}

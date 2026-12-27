package dev.kansamu.pyrion.forge.combat;

import dev.kansamu.pyrion.forge.client.PyrionForgeParticleRegistries;
import dev.kansamu.pyrion.forge.entity.PyrionBossEntity;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side bridge from boss combat phases to the port's existing particles.
 *
 * The dispatcher deliberately keeps emission small and does not create new
 * resources. Particle sprites are selected by encounter kind so the combat
 * controller does not need to know about client particle registration details.
 */
public final class BossFxDispatcher {
    private BossFxDispatcher() {
    }

    public static void emitTelegraph(PyrionBossEntity boss,
                                     BossCombatController.Kind kind,
                                     Player target,
                                     int color,
                                     boolean pulse) {
        if (!pulse || !(boss.level() instanceof ServerLevel level)) {
            return;
        }

        Vec3 center = boss.getBoundingBox().getCenter();
        SimpleParticleType primary = primary(kind);
        if (primary != null) {
            level.sendParticles(primary, center.x, center.y, center.z,
                    2, .16, .16, .16, .018);
        }

        SimpleParticleType accent = accent(kind);
        if (accent != null) {
            level.sendParticles(accent, center.x, center.y, center.z,
                    1, .04, .04, .04, .006);
        }
    }

    public static void ring(PyrionBossEntity boss,
                            BossCombatController.Kind kind,
                            double radius,
                            int color) {
        if (!(boss.level() instanceof ServerLevel level)) {
            return;
        }

        Vec3 center = boss.position();
        int count = Math.min(24, Math.max(12, (int) Math.ceil(radius * 4.0D)));
        SimpleParticleType particle = ringParticle(kind);
        if (particle == null) {
            return;
        }

        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI * 2.0D / count;
            double x = center.x + radius * Math.cos(angle);
            double z = center.z + radius * Math.sin(angle);
            level.sendParticles(particle, x, center.y + .05D, z,
                    1, 0, .018, 0, .008);
        }
    }

    private static SimpleParticleType primary(BossCombatController.Kind kind) {
        return switch (kind) {
            case STAG -> PyrionForgeParticleRegistries.GROVE_FIREFLY;
            case GOLEM -> PyrionForgeParticleRegistries.FORGE_SPARK;
            case EEL -> PyrionForgeParticleRegistries.CONDENSATE;
            case MARLIN -> PyrionForgeParticleRegistries.BLADE_WAVE;
            case GUARDIAN -> PyrionForgeParticleRegistries.CONDENSATE;
        };
    }

    private static SimpleParticleType accent(BossCombatController.Kind kind) {
        return switch (kind) {
            case STAG -> PyrionForgeParticleRegistries.VEIL_MOTH;
            case GOLEM -> PyrionForgeParticleRegistries.PIPE_GLINT;
            case EEL -> PyrionForgeParticleRegistries.PIPE_GLINT;
            case MARLIN -> PyrionForgeParticleRegistries.CONDENSATE;
            case GUARDIAN -> PyrionForgeParticleRegistries.BLADE_WAVE;
        };
    }

    private static SimpleParticleType ringParticle(BossCombatController.Kind kind) {
        return switch (kind) {
            case STAG -> PyrionForgeParticleRegistries.GROVE_FIREFLY;
            case GOLEM -> PyrionForgeParticleRegistries.FORGE_SPARK;
            case EEL -> PyrionForgeParticleRegistries.CONDENSATE;
            case MARLIN -> PyrionForgeParticleRegistries.BLADE_WAVE;
            case GUARDIAN -> PyrionForgeParticleRegistries.CONDENSATE;
        };
    }
}

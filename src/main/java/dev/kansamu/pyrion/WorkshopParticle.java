package dev.kansamu.pyrion;

import dev.kansamu.fx.FxClip;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Condensate uses the supplied vector as travel to the intake. Sparks use it as velocity. */
final class WorkshopParticle extends TextureSheetParticle {
    private final boolean spark;
    private final double startX, startY, startZ;

    private WorkshopParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                              boolean spark, SpriteSet sprites) {
        super(level, x, y, z);
        this.spark = spark;
        startX = x;
        startY = y;
        startZ = z;
        setParticleSpeed(dx, dy, dz);
        hasPhysics = false;
        if (spark) {
            roll = oRoll = random.nextFloat() * (float) Math.PI;
            lifetime = 7 + random.nextInt(5);
            gravity = .52f;
            friction = .88f;
            quadSize = .058f + random.nextFloat() * .039f;
            setColor(1f, .9f, .44f);
        } else {
            lifetime = 15 + random.nextInt(8);
            quadSize = .095f + random.nextFloat() * .045f;
            setColor(.95f, .14f, .24f);
            setAlpha(0);
        }
        pickSprite(sprites);
    }

    @Override public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override protected int getLightColor(float partialTick) { return 240; }

    @Override public float getQuadSize(float partial) {
        float t = (age + partial) / lifetime;
        return quadSize * (spark ? 1.34f - FxClip.ease(t) : .62f + .48f * FxClip.envelope(t));
    }

    @Override public void tick() {
        if (spark) {
            super.tick();
            float t = Math.min(1f, (float) age / lifetime);
            setColor(1f, .9f - .72f * t, .44f * (1 - t));
            setAlpha(1 - t * t);
            return;
        }
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        float t = (float) age / lifetime;
        float drift = t * t;
        double bend = .32 * Math.sin(Math.PI * t);
        setPos(startX + xd * drift - zd * bend, startY + yd * drift, startZ + zd * drift + xd * bend);
        setAlpha(FxClip.envelope(t));
        setColor(.96f, .10f + .26f * t, .23f + .05f * t);
    }

    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double dx, double dy, double dz) {
            return new WorkshopParticle(level, x, y, z, dx, dy, dz, type == Pyrion.FORGE_SPARK.get(), sprites);
        }
    }
}

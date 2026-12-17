package dev.kansamu.pyrion;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** One buoyant fruit traces the actual clear distance from the water to an overhead bough. */
final class RisingFruit extends TextureSheetParticle {
    private final double originY, distance;
    private final float phase;

    private RisingFruit(ClientLevel level, double x, double y, double z, double distance, SpriteSet sprites) {
        super(level, x, y, z);
        originY = y;
        this.distance = distance;
        lifetime = 40 + (int) (distance * 5);
        phase = random.nextFloat() * Mth.TWO_PI;
        quadSize = .38f;
        pickSprite(sprites);
    }

    @Override public void tick() {
        if (++age >= lifetime) {
            remove();
            return;
        }
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        roll = .18f * Mth.sin(age * .09f + phase);
        double t = age / (double) lifetime;
        move(.011 * Mth.cos(age * .095f + phase), originY + distance * t * t * (3 - 2 * t) - y,
                .011 * Mth.sin(age * .095f + phase));
        setAlpha(Math.min(1, (lifetime - age) / 15f));
    }

    @Override protected int getLightColor(float partial) { return super.getLightColor(partial) | 0xB0; }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y,
                                                  double z, double dx, double dy, double dz) {
            return new RisingFruit(level, x, y, z, dy, sprites);
        }
    }
}

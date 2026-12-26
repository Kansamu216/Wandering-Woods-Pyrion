package dev.kansamu.pyrion;

import dev.kansamu.fx.FxClip;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** A warm, slowly blinking firefly. The provider is registered on the client only. */
final class GroveFirefly extends TextureSheetParticle {
    private final float phase;
    private final float blinkRate;
    private final float orbitRate;
    private final float scale;
    private final boolean spore;

    private GroveFirefly(ClientLevel level, double x, double y, double z, SpriteSet sprites, boolean spore) {
        super(level, x, y, z);
        this.spore = spore;
        this.phase = this.random.nextFloat() * Mth.TWO_PI;
        this.blinkRate = 0.035F + this.random.nextFloat() * 0.025F;
        this.orbitRate = (random.nextBoolean() ? 1 : -1) * (.032f + random.nextFloat() * .018f);
        this.scale = .84f + .35f * random.nextFloat();
        this.setAlpha(0);
        this.setLifetime((spore ? 100 : 60) + this.random.nextInt(41));
        this.setSize(.09f, .09f);
        this.pickSprite(sprites);
    }

    @Override public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    /** Keep the warm ivory readable in the dark under the grove canopy. */
    @Override protected int getLightColor(float partialTick) {
        return 240;
    }

    @Override public void tick() {
        float cycle = age * blinkRate + phase;
        float pulse = .2f + .8f * FxClip.ease(.46f + .54f * Mth.sin(cycle));
        // A slow arc around the perch, with a short lift as the light comes up.
        float orbit = phase + age * orbitRate;
        xd = .009 * Mth.cos(orbit);
        zd = .009 * Mth.sin(orbit);
        if (spore) {
            yd = -.023 + .008 * Mth.cos(cycle);
            quadSize = scale * .096f;
            pulse = .52f + .24f * pulse;
            if (y < 44) setColor(.48f, .94f, 1);
            else setColor(1, .85f, .54f);
        } else {
            yd = .005 * Mth.cos(cycle * 2);
            quadSize = scale * (.096f + .095f * pulse);
            setColor(1, .77f + .18f * pulse, .36f + .31f * pulse);
        }
        this.setAlpha(pulse * FxClip.envelope((age + 1f) / lifetime));
        super.tick();
        if (!removed && !level.noCollision(null, getBoundingBox().inflate(1.0E-3))) remove();
    }

    static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                                 double xSpeed, double ySpeed, double zSpeed) {
            return new GroveFirefly(level, x, y, z, sprites, type == Pyrion.CAP_SPORE.get());
        }
    }
}

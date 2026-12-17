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
    private static final float MAX_DRIFT = 0.65F;
    private final double originX;
    private final double originZ;
    private final float phase;
    private final float blinkRate;

    private GroveFirefly(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        this.originX = x;
        this.originZ = z;
        this.phase = this.random.nextFloat() * Mth.TWO_PI;
        this.blinkRate = 0.035F + this.random.nextFloat() * 0.025F;
        this.setAlpha(0);
        this.setLifetime(60 + this.random.nextInt(41));
        this.quadSize = 0.135F;
        this.gravity = 0.0F;
        this.friction = 1.0F;
        this.setColor(1.0F, 0.94F, 0.78F);
        float angle = this.random.nextFloat() * Mth.TWO_PI;
        float speed = 0.004F + this.random.nextFloat() * 0.0025F;
        this.setParticleSpeed(Mth.cos(angle) * speed, 0.0005, Mth.sin(angle) * speed);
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
        float pulse = .17f + .83f * FxClip.ease(.32f + .68f * Mth.sin(cycle));
        yd = .0023 * Mth.cos(cycle * 2);
        quadSize = .094f + .07f * pulse;
        setColor(1, .77f + .18f * pulse, .36f + .31f * pulse);
        this.setAlpha(pulse * FxClip.envelope((age + 1f) / lifetime));
        super.tick();
        if (this.removed) return;
        double dx = this.x - this.originX;
        double dz = this.z - this.originZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > MAX_DRIFT) {
            this.setPos(this.originX + dx / distance * MAX_DRIFT, this.y, this.originZ + dz / distance * MAX_DRIFT);
            this.xd = 0.0;
            this.zd = 0.0;
        }
        if (!this.level.noCollision(null, this.getBoundingBox().inflate(1.0E-3))) this.remove();
    }

    static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                                 double xSpeed, double ySpeed, double zSpeed) {
            return new GroveFirefly(level, x, y, z, this.sprites);
        }
    }
}

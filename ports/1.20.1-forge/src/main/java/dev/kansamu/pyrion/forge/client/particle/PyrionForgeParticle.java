package dev.kansamu.pyrion.forge.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Small sprite particle used by the Forge client slice. */
public final class PyrionForgeParticle extends TextureSheetParticle {
    private final float red;
    private final float green;
    private final float blue;

    private PyrionForgeParticle(ClientLevel level, double x, double y, double z,
                                double dx, double dy, double dz, SpriteSet sprites,
                                float red, float green, float blue) {
        super(level, x, y, z, dx, dy, dz);
        this.red = red;
        this.green = green;
        this.blue = blue;
        friction = .92F;
        gravity = -.005F;
        lifetime = 18 + random.nextInt(14);
        quadSize = .12F + random.nextFloat() * .08F;
        setSpriteFromAge(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void render(VertexConsumer consumer, net.minecraft.client.Camera camera,
                       float partialTick) {
        alpha = 1.0F - (age + partialTick) / lifetime;
        rCol = red;
        gCol = green;
        bCol = blue;
        super.render(consumer, camera, partialTick);
    }

    public record Provider(SpriteSet sprites, float red, float green, float blue)
            implements ParticleProvider<SimpleParticleType> {
        @Override
        public net.minecraft.client.particle.Particle createParticle(SimpleParticleType type,
                                                                       ClientLevel level,
                                                                       double x, double y, double z,
                                                                       double dx, double dy, double dz) {
            return new PyrionForgeParticle(level, x, y, z, dx, dy, dz, sprites,
                    red, green, blue);
        }
    }
}

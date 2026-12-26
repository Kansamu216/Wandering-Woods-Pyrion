package dev.kansamu.pyrion;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

final class DriftSeed extends TextureSheetParticle {
    private final float phase;
    private final boolean ascending;

    private DriftSeed(ClientLevel level, double x, double y, double z, SpriteSet sprites, boolean ascending, int index) {
        super(level, x, y, z);
        this.ascending = ascending;
        phase = ascending ? index * 2.4f : random.nextFloat() * Mth.TWO_PI;
        lifetime = ascending ? 160 + index * 2 : 86 + random.nextInt(44);
        quadSize = ascending ? .23f + .035f * (index % 3) : .14f + random.nextFloat() * .07f;
        setSize(.08f, .08f);
        pickSprite(sprites);
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override public void tick() {
        oRoll = roll;
        roll = .34f * Mth.sin(age * .12f + phase);
        xd = .018 + .021 * Mth.cos(age * .082f + phase);
        zd = .019 * Mth.sin(age * .067f + phase);
        yd = age < 17 ? -.012 : .024 + .006 * Mth.sin(age * .14f);
        if (ascending) {
            xd = .012 + .029 * Mth.cos(age*.056f + phase);
            zd = .028 * Mth.sin(age*.056f + phase);
            yd = .035 + .043 * Math.min(1, age/45.0) + .011 * Mth.sin(age*.07f + phase);
        }
        setAlpha(Math.min(1f, (lifetime - age) / 22f));
        super.tick();
    }

    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y,
                double z, double dx, double dy, double dz) { return new DriftSeed(level, x, y, z, sprites, type == Pyrion.ASCENT.get(), (int)dx); }
    }
}

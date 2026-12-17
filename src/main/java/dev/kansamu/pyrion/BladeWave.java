package dev.kansamu.pyrion;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.Vec3;

/** The server sends the clipped length in one particle packet. */
final class BladeWave extends TextureSheetParticle {
    private final Vec3 start;
    private final Vec3 end;

    private BladeWave(ClientLevel level, Vec3 start, Vec3 end, SpriteSet sprites) {
        super(level, start.x, start.y, start.z);
        this.start = start;
        this.end = end;
        lifetime = 3 + (int) (start.distanceTo(end) / 3);
        quadSize = .45f;
        roll = oRoll = -.52f;
        hasPhysics = false;
        pickSprite(sprites);
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partialTick) { return 240; }

    @Override public void tick() {
        if (++age >= lifetime) {
            remove();
            return;
        }
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        float t = (float) age / (lifetime - 1);
        Vec3 point = start.lerp(end, Math.min(1, t * 1.4));
        setPos(point.x, point.y, point.z);
        quadSize = .45f + .41f * t;
        roll += .075f;
        setAlpha(1 - t * t);
    }

    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double dx, double dy, double dz) {
            var origin = new Vec3(x, y, z);
            var travel = new Vec3(dx, dy, dz);
            var start = origin.add(travel.normalize().scale(Math.min(1.25, travel.length() * .75)));
            return new BladeWave(level, start, origin.add(travel), sprites);
        }
    }
}

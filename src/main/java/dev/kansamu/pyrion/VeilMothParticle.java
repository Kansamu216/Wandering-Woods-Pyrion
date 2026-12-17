package dev.kansamu.pyrion;

import dev.kansamu.fx.FxClip;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

final class VeilMothParticle extends TextureSheetParticle {
    private final Vec3 origin, delta;
    private final SpriteSet wings;
    private final boolean resting;
    private final float phase;

    private VeilMothParticle(ClientLevel level, double x, double y, double z, Vec3 delta, SpriteSet sprites) {
        super(level,x,y,z);
        this.delta = delta;
        origin = new Vec3(x,y,z);
        wings = sprites;
        resting = delta.lengthSqr() < .001;
        phase = (float)Math.floorMod((long)(x*137 + y*313 + z*71), 628)/100;
        lifetime = resting ? 76 : 112;
        quadSize = resting ? .115f : .15f;
        hasPhysics = false;
        setAlpha(0);
        setSprite(sprites.get(0, 2));
    }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partial) {
        float flap = .5f + .5f * Mth.sin((age + partial + phase) * 1.17f);
        return WorkshopGlow.light(super.getLightColor(partial), resting ? 7 : 9 + 4 * flap);
    }
    @Override public void tick() {
        xo=x; yo=y; zo=z;
        if (++age >= lifetime) { remove(); return; }
        setAlpha(FxClip.ease(age / 8f) * FxClip.ease((lifetime - age) / 12f));
        float time = age + phase;
        int frame = resting ? (age%37<4 ? 1 : 0) : Math.round(1 + Mth.sin(time*1.17f));
        setSprite(wings.get(frame, 2));
        if (resting) return;
        double t = Math.clamp(Math.min((age-phase)/38.0, (lifetime-age)/42.0), 0, 1);
        var point = origin.add(delta.scale(t*t*(3-2*t)));
        float arc = .08f + .28f * Mth.sin(Mth.PI * (float)t);
        oRoll = roll;
        roll = .31f*Mth.cos(time*.17f+phase) + .08f*Mth.sin(time*1.17f);
        setPos(point.x + arc*Mth.cos(time*.17f+phase), point.y + .1*Mth.sin(time*.27f+phase) + .5*arc,
                point.z + arc*Mth.sin(time*.17f+phase));
    }
    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y,
                double z, double dx, double dy, double dz) {
            return new VeilMothParticle(level,x,y,z,new Vec3(dx,dy,dz),sprites);
        }
    }
}

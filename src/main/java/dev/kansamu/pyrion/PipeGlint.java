package dev.kansamu.pyrion;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.Vec3;

/** A reflection moving over two ceramic sleeves. Keep the glint against the surface through elbows. */
final class PipeGlint extends TextureSheetParticle {
    private final BlockPos pipe;
    private final Vec3 center;
    private final Vec3 inlet;
    private final Vec3 outlet;
    private final Vec3 offset;
    private final int delay;

    private PipeGlint(ClientLevel level, Vec3 center, Direction from, Direction to, int delay, SpriteSet sprites) {
        super(level, center.x, center.y, center.z);
        this.center = center;
        this.pipe = BlockPos.containing(center);
        this.delay = delay;
        inlet = Vec3.atLowerCornerOf(from.getNormal());
        outlet = Vec3.atLowerCornerOf(to.getNormal());
        // Prefer the upper edge for horizontal runs and the visible face for risers.
        var camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 view = camera.subtract(center);
        if (from.getAxis().isHorizontal() && to.getAxis().isHorizontal()) {
            offset = new Vec3(0, view.y < -.25 ? -1 : 1, 0);
        } else if (from.getAxis() == Direction.Axis.X || to.getAxis() == Direction.Axis.X
                || (from.getAxis() == to.getAxis() && Math.abs(view.z) > Math.abs(view.x))) {
            offset = new Vec3(0, 0, view.z < 0 ? -1 : 1);
        } else {
            offset = new Vec3(view.x < 0 ? -1 : 1, 0, 0);
        }
        lifetime = delay + 7;
        hasPhysics = false;
        quadSize = .096f;
        setAlpha(0);
        pickSprite(sprites);
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partial) { return WorkshopGlow.light(super.getLightColor(partial), 13); }

    @Override public void tick() {
        int time = age++ - delay;
        if (time < 0) return;
        if (time >= 7 || !level.isLoaded(pipe) || !level.getBlockState(pipe).is(Pyrion.PIPE.get())) {
            remove();
            return;
        }
        double distance = Math.abs(time - 3) / 6.0;
        double radius = distance < .2 ? .205 : distance < .34 ? .17 : .145;
        Vec3 point = center.add((time < 3 ? inlet : outlet).scale(distance)).add(offset.scale(radius));
        xo = time == 0 ? point.x : x;
        yo = time == 0 ? point.y : y;
        zo = time == 0 ? point.z : z;
        setPos(point.x, point.y, point.z);
        float intensity = (float)Math.sin((time + .5) * Math.PI / 7);
        setColor(1, .32f + .44f * intensity, .25f + .14f * intensity);
        setAlpha(.86f * intensity);
    }

    record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                                 double from, double to, double delay) {
            return new PipeGlint(level, new Vec3(x, y, z), Direction.from3DDataValue((int)from),
                    Direction.from3DDataValue((int)to), Math.clamp((int)delay, 0, 255), sprites);
        }
    }
}

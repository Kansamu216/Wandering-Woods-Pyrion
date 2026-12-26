package dev.kansamu.pyrion;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kansamu.boss.Curve;
import dev.kansamu.fx.FxBatch;
import dev.kansamu.fx.FxFields;
import dev.kansamu.fx.FxPoint;
import dev.kansamu.fx.minecraft.FxCanvas;
import dev.kansamu.fx.minecraft.FxFieldShader;
import dev.kansamu.fx.minecraft.FxRadiance;
import dev.kansamu.pyrion.LossaGuardian.Move;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Rift eel. All paths are local to the interpolated head. The time seed is shared by both eyes/passes. */
final class LossaEelSignals {
    private static final Vec3 UP = new Vec3(0,1,0), EAST = new Vec3(1,0,0), SOUTH = new Vec3(0,0,1);
    private static final int DEEP = 0x3950bf, SEA = 0x27cbe7, ICE = 0x9bfffc, FLASH = 0xe8ffff, GOLD = 0xffdc73;
    private static final ResourceLocation LIGHT = Pyrion.id("textures/fx/radiance.png");
    private static final ResourceLocation WHITE = Pyrion.id("textures/" + PyrionEffects.INK.getPath() + ".png");
    private final FxBatch batch = new FxBatch(2048);
    private final Vec3[] joints = new Vec3[LossaEel.LINKS + 1];
    private FxFields fields;
    private FxRadiance light;
    private Vec3 eye;
    private float clock;
    private boolean packed;
    private int stride;

    void render(LossaGuardian boss, LossaEel eel, float partial, PoseStack pose, MultiBufferSource buffers) {
        if (RenderPolicy.shadowPass()) return;
        double height = boss.getBbHeight() * .5;
        var head = boss.getPosition(partial).add(0,height,0);
        eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(head);
        clock = boss.tickCount + partial;
        float age = boss.elapsed(partial);
        stride = Math.min(3, PyrionEffects.RADIANCE.stride() * (eye.lengthSqr() > 576 ? 2 : 1));
        packed = RenderPolicy.current().shaderPack() || !FxFieldShader.available() || !RenderPolicy.useFieldShader();
        fields = new FxFields(PyrionEffects.FIELDS, 1, FxFields.Style.PIXEL);
        light = FxRadiance.perspective(batch, PyrionEffects.RADIANCE, stride, eye);
        joints[0] = Vec3.ZERO;
        for (int i = 0; i < eel.links.length; i++) {
            joints[i+1] = eel.sample(i,partial).subtract(head);
        }
        pose.pushPose();
        try {
            pose.translate(0,height,0);
            var move = boss.move();
            if (move == Move.ABYSS) {
                var mouth = boss.bladePoint(2);
                if (mouth.lengthSqr() > 1) outflow(boss, head, mouth, age);
            }
            if (move == Move.AIM || move == Move.DASH) breach(boss,head,age);
            if (move == Move.FAN) fan(boss.bladePoint(0),age);
            if (move == Move.REBOUND) rebound(boss, eel, head, age);
            if (move == Move.CHARGE || move == Move.SHOCK || eel.interrupted())
                arcField(boss, eel, head, age);
            spine(move,age,eel.interrupted());
            if (packed) LossaWaterAtlas.emit(fields,batch);
            FxCanvas.submit(batch, packed ? LossaWaterAtlas.TEXTURE : WHITE, LIGHT, pose,buffers,eye,1.4,6.25);
            if (!packed && !fields.empty()) FxFieldShader.submit(fields,pose,buffers);
        } finally {
            batch.clear();
            fields = null;
            light = null;
            pose.popPose();
        }
    }

    private static FxPoint p(Vec3 v) { return new FxPoint(v.x, v.y, v.z); }
    private static Vec3 radial(Vec3 x, Vec3 y, double angle) {
        return x.scale(Math.cos(angle)).add(y.scale(Math.sin(angle)));
    }
    private static Vec3 across(Vec3 axis) {
        return Math.abs(axis.y) > .97 ? axis.cross(EAST).normalize() : axis.cross(UP).normalize();
    }
    private double clear(Vec3 at) {
        return Mth.clamp((eye.distanceToSqr(at) - .65) / 3.1, 0, 1);
    }

    private void filament(DoubleFunction<Vec3> path, double width, double strength, int color, int detail) {
        if (strength < .015) return;
        fields.ribbon(t -> {
            var at = path.apply(t);
            var forward = path.apply(Math.min(t+.03,1)).subtract(path.apply(Math.max(t-.03,0)));
            double taper = .3 + .7 * Math.sin(t*Math.PI);
            var side = forward.cross(eye.subtract(at)).normalize().scale(width*taper*clear(at));
            return new FxFields.Slice(p(at),p(side));
        }, detail, color, strength, clock, .08);
    }

    private void scale(Vec3 at, double angle, double size, int tint, double power) {
        fields.shard(p(at), size, size*1.65, angle, tint, power*clear(at));
    }

    // Three weighted offsets make a fork with a dark blue shoulder and a thin, hot core.
    // Animate continuously. Randomising vertices on render frames produces strobe at high FPS.
    private void bolt(Vec3 a, Vec3 b, double seed, double width, double power, int core, boolean fork) {
        if (power < .04 || a.distanceToSqr(b) < .08) return;
        var side = b.subtract(a).cross(eye.subtract(a)).normalize();
        double kink = Math.min(.64, a.distanceTo(b)*.17);
        double drift = .34 * Math.sin(clock*.61+seed*3);
        var u = a.lerp(b,.30).add(side.scale(kink*(.85+drift)));
        var v = a.lerp(b,.51).subtract(side.scale(kink*(.44-drift)));
        var w = a.lerp(b,.77).add(side.scale(kink*(.65-drift)));
        DoubleFunction<Vec3> channel = t -> t < .30 ? a.lerp(u,t/.30) : t < .51 ? u.lerp(v,(t-.30)/.21)
                : t < .77 ? v.lerp(w,(t-.51)/.26) : w.lerp(b,(t-.77)/.23);
        filament(channel,width*2.1,power*.62,DEEP,12);
        filament(channel,width,power,core,12);
        if (fork && stride < 3) {
            var end = u.add(b.subtract(a).scale(.37)).add(side.scale(kink*1.6));
            var split = v.lerp(end,.64);
            filament(t -> t < .55 ? u.lerp(split,t/.55) : split.lerp(end,(t-.55)/.45),width*.66,power*.85,ICE,7);
            scale(u,seed,width*.63,FLASH,power);
            light.spot(u,width*3.8,SEA,.37*power*clear(u));
        }
    }

    private Vec3 along(double u) {
        double t = Mth.clamp(u,0,joints.length-1);
        int i = Math.min(joints.length-2, (int)t);
        return joints[i].lerp(joints[i+1],t-i);
    }

    private void spine(Move move,float age,boolean broken) {
        if (broken || move == Move.SHOCK || move == Move.RECOVER || joints[1].lengthSqr() < .2) return;
        boolean charge = move == Move.CHARGE;
        boolean rush = move == Move.DASH || move == Move.ABYSS || move == Move.HUNT;
        double speed = rush ? .54 : .31;
        double pulse = charge ? .66 + .30*Curve.ease(age,0,Move.CHARGE.ticks) : rush ? .68 : .39;
        int length = joints.length - 1;
        double period = length + 3.8;
        for (int i = 0; i < 3; i++) {
            double front = (clock * speed + period * i / 3) % period;
            double peak = Math.min(1, Math.min(front, period - front) * .6);
            double offset = i*Math.TAU/3;
            DoubleFunction<Vec3> stream = t -> {
                double u = Mth.clamp(front - 3.8*t, .03, length - .03);
                if (charge) u = length - u;
                var axis = along(u+.13).subtract(along(u-.13)).normalize();
                var side = across(axis);
                var normal = radial(side,axis.cross(side),u*.49+offset+clock*.11);
                return along(u).add(normal.scale(.44 + LossaEel.thickness((int)u)*.46));
            };
            filament(stream, rush ? .30 : .21, pulse*peak, i==1 ? ICE : SEA,16);
            if (front < length) {
                scale(stream.apply(0),offset,.11,ICE,pulse);
                if (rush || charge) light.streak(stream.apply(0),stream.apply(0).subtract(stream.apply(.25)),.28,SEA,pulse*.5);
            }
        }
    }

    // Water pours out towards the trench. Keep the tunnel open between paired gill lips.
    private void outflow(LossaGuardian boss, Vec3 head, Vec3 mouth, float age) {
        var origin = mouth.subtract(head);
        // Both bores run east-west. Face inward with the broken upper tiles on the same local side.
        var axis = EAST.scale(Math.signum(boss.center.getX() + .5 - mouth.x));
        if (axis.lengthSqr() < .5) return;
        var side = UP.cross(axis);
        var up = axis.cross(side);
        double tide = Curve.hold(age, 0, 8, Move.ABYSS.ticks - 9, Move.ABYSS.ticks);
        double swell = .5 - .5 * Math.cos(age * Math.TAU / 16);
        for (int half = 0; half < 2; half++) {
            double start = half * Math.PI + Math.PI / 4 + .25;
            for (int lip = 0; lip < 2; lip++) {
                double radius = 5.48 - 1.42 * lip + .23 * swell;
                double z = .59 - 2.75 * lip + .55 * swell;
                filament(t -> {
                    double angle = start + (Math.PI - .5) * t;
                    return origin.add(axis.scale(z + .3 * Math.sin(Math.PI * t)))
                            .add(radial(side, up, angle).scale(radius));
                }, lip == 0 ? .31 : .19, tide * (.53 + .23 * swell), lip == 0 ? ICE : SEA, 28);
            }
        }
        light.spot(origin, 2.3, SEA, tide * (.22 + .16 * swell) * clear(origin));

        // Three pulses shed paired, trailing streams from the two lips.
        for (int wave = 0; wave < 3; wave++) {
            double t = (age - 16 * wave) / 25.0;
            if (t < 0 || t >= 1) continue;
            double power = tide * Math.sin(Math.PI * t);
            var crest = origin.add(axis.scale(.5 + 7.5 * t)).add(up.scale(1.25 * t * t));
            for (int flank = -1; flank <= 1; flank += 2) {
                double spread = flank * (4.4 - 2.3 * t);
                var tip = crest.add(side.scale(spread));
                filament(u -> tip.add(axis.scale(-Math.min(3, 7.5 * t) * u))
                        .add(side.scale(-spread * .33 * u)).add(up.scale(.42 * Math.sin(5 * u) - .52 * u)),
                        .32, .86 * power, SEA, 12);
                filament(u -> tip.add(side.scale(-spread * .62 * u)).add(axis.scale(.55 * Math.sin(u * Math.PI)))
                        .add(up.scale(.9 * u)), .18, power, ICE, 10);
                light.streak(tip, axis, .62, ICE, .55 * power * clear(tip));
                if (stride < 3) scale(tip, t * 5, .14, ICE, power);
            }
        }
    }

    private void breach(LossaGuardian boss,Vec3 head,float age) {
        boolean rush = boss.move() == Move.DASH;
        boolean locked = rush || age >= LossaEel.LOCK;
        var axis = locked ? boss.bladePoint(0) : Vec3.directionFromRotation(boss.getXRot(),boss.getYRot());
        if (axis.lengthSqr() < .8) return;
        var side = across(axis);
        var up = axis.cross(side);
        double radius = LossaEel.RUSH.clearance();
        var mark = locked ? boss.bladePoint(1).subtract(head) : axis.scale(1.5);
        double length = rush ? boss.reach()*(1-LossaEel.thrust(age)) : locked ? boss.reach() : 2;
        double focus = rush ? 1 : Curve.ease(age,0,LossaEel.LOCK);
        if (locked && mark.dot(axis) > -.4 && length > 0) {
            // Target depth is frozen on the lock tick. Broken crescents are perpendicular to the actual dash.
            for (int i = 0; i < 3; i++) {
                double a = i*Math.TAU/3+clock*.14;
                filament(t -> mark.add(radial(side,up,a+1.98*t).scale(radius)),.24,.92,ICE,14);
                var tooth = mark.add(radial(side,up,a).scale(radius));
                bolt(tooth.subtract(axis.scale(1.6)),tooth,i,.12,.86,GOLD,false);
            }
        }
        for (int i = 0; i < 3; i++) {
            double a = clock*.11 + i*Math.TAU/3;
            double arc = Math.max(1, length*.29);
            int spans = Math.clamp((int)Math.ceil(length/6),1,6);
            for (int j=0;j<spans;j++) {
                double start = length*j/spans;
                filament(t -> {
                    double z = start + t*length/spans;
                    return axis.scale(z).add(radial(side,up,a+z/arc).scale(radius));
                },rush?.34:.17, rush?.93:.24+.32*focus, i==0 ? ICE : SEA,10);
            }
            double spin = rush ? age*.39 : .18*clock;
            var tip = radial(side,up,a+spin).scale(radius);
            scale(tip,a,.15,FLASH,.9);
            if (rush) bolt(tip.subtract(axis.scale(4.4)),tip.add(axis),a,.24,.89,FLASH,true);
        }
        light.spot(axis.scale(1.1),1.55,SEA,.58*focus*clear(axis));
    }

    private void fan(Vec3 axis,float age) {
        if (axis.lengthSqr() < .8) return;
        var cue = LossaEel.FAN;
        double r = LossaEel.FAN_REACH;
        float arc = LossaEel.HALF_ARC;
        double wind = Curve.ease(age,0,14);
        double fade = 1-Curve.ease(age,cue.end(),Move.FAN.ticks);
        double peak = Curve.hold(age,16,cue.impact(),cue.end()-1,Move.FAN.ticks);
        for (int i = 0; i < 6; i++) {
            float yaw = -arc+arc*i/3;
            filament(t -> axis.yRot(yaw + (float)t*arc/3).scale(r),.16,wind*fade*.58,ICE,10);
            for (int sign=-1;sign<=1;sign+=2) {
                var notch = axis.yRot(yaw).scale(r).add(0,sign*cue.clearance(),0);
                scale(notch,yaw,.16,SEA,wind*fade*.86);
            }
        }
        float edge = LossaEel.swing(age);
        var ray = axis.yRot(edge);
        var point = ray.scale(r);
        // One rotating front, two slanted tines. The long swept wake is deliberately dimmer.
        for (int s=-1; s<=1; s+=2) {
            double h = s*cue.clearance();
            var a = ray.scale(.95).add(0,h*.19,0);
            var b = point.add(0,h*.87,0);
            bolt(a,b,s,.26,peak,FLASH,true);
            if (age > cue.impact()) {
                filament(t -> axis.yRot(LossaEel.swing(age-(float)t*5)).scale(r*(1-.24*t))
                    .add(0,h*(.87-.65*t),0),.58,peak*.68,SEA,18);
            }
        }
        bolt(ray.scale(1.4),point,1.3,.34,fade*wind,peak>.5 ? FLASH : SEA,true);
        for (int i=0;i<8;i++) {
            var at = ray.scale(1.55+i);
            light.spot(at,.63,ICE,peak*.43*clear(at));
            scale(at.add(0,Math.sin(i*3+age*.52)*1.18,0),i,.13,ICE,peak);
        }
    }

    private void arcField(LossaGuardian boss, LossaEel eel, Vec3 head, float age) {
        boolean broken = eel.interrupted();
        boolean shock = boss.move() == Move.SHOCK;
        var cue = LossaEel.DISCHARGE;
        if (shock && !cue.live(age)) return;
        double fade = broken ? 1 - Curve.ease(age, 0, 10) : shock ? 1 - Curve.ease(age, cue.end() - 2, cue.end()) : 1;
        if (fade <= 0) return;
        double charge = shock || broken ? 1 : Curve.ease(age, 0, Move.CHARGE.ticks);
        double flash = shock ? 1 - .55 * Curve.ease(age, cue.impact(), cue.impact() + 4) : 0;

        // Mark every pickable plate before spending any of the shared budget on the outer shells.
        if (joints[1].lengthSqr() > .2) {
            for (int i = 0; i < eel.links.length; i++) {
                if (eel.activeNode(i)) electrode(i + 1, age, charge, fade, shock, broken);
            }
        }
        if (broken) return;

        // Match the head-to-player sight check. Keep a dim outline visible from cover for re-entry.
        var viewer = Minecraft.getInstance().player;
        boolean covered = viewer != null && !viewer.isSpectator() && !boss.hasLineOfSight(viewer);
        double power = fade * (covered ? .24 : 1);
        var point = boss.bladePoint(3);
        Vec3 spike = point.lengthSqr() > 1 ? point.subtract(head) : null;
        double build = Curve.ease(age, Move.CHARGE.ticks - LossaEel.FORK_WARNING, Move.CHARGE.ticks);
        var branch = eel.fork();
        fork(branch, shock ? 1 : build, power, shock);
        if (spike != null) conductor(spike, age, charge, power, shock);

        // Draw all boundaries first. A discharge must never hide a later node by exhausting the budget.
        for (int pass = 0; pass < (shock && !covered ? 2 : 1); pass++) {
            boolean sparks = pass == 1;
            if (spike != null)
                shell(eel, branch, spike, LossaRift.FIELD, charge, power, flash, sparks, true);
            shell(eel, branch, Vec3.ZERO, LossaEel.HEAD_RADIUS, charge, power, flash, sparks, false);
            if (joints[1].lengthSqr() <= .2) continue;
            for (int i = 0; i < eel.links.length; i++) {
                if (LossaEel.node(i))
                    shell(eel, branch, joints[i + 1], LossaEel.NODE_RADIUS, charge, power, flash, sparks, false);
            }
        }
    }

    // Open rails and a travelling pair of split rings trace the entire locked lane.
    // The rod-to-head fuse stays visually distinct from this damaging branch.
    private void fork(LossaEel.Fork fork, double time, double power, boolean live) {
        if (fork == null) return;
        var span = fork.end().subtract(fork.start());
        var axis = span.normalize();
        var side = across(axis);
        var up = axis.cross(side);
        double radius = fork.radius();
        int tint = live ? FLASH : ICE;
        double gain = power * (.68 + .3 * time);
        for (int i = 0; i < 4; i++) {
            var edge = fork.start().add(radial(side, up, i * Math.PI / 2).scale(radius));
            filament(t -> edge.add(span.scale(t)), live ? .21 : .105, gain, tint, 12);
        }
        for (int i = 0; i < 4; i++) {
            double along = i == 0 ? 0 : i == 1 ? 1 : (i - 2 + time) * .5;
            var center = fork.start().add(span.scale(along));
            for (int half = 0; half < 2; half++) {
                double angle = half * Math.PI + clock * .045;
                filament(t -> center.add(radial(side, up, angle + 2.93 * t).scale(radius)),
                        live ? .23 : .13, gain, tint, 8);
            }
        }
        var tip = fork.start().add(span.scale(time));
        if (live) bolt(fork.start(), tip, 2.3, .32, gain, FLASH, true);
        else light.streak(tip, axis, 1.1, ICE, gain * clear(tip));
    }

    private void rebound(LossaGuardian boss, LossaEel eel, Vec3 head, float age) {
        var cue = LossaEel.REBOUND;
        if (age >= cue.end()) return;
        var spike = boss.bladePoint(3).subtract(head);
        double time = Math.clamp(age / cue.impact(), 0, 1);
        boolean live = cue.live(age);
        var viewer = Minecraft.getInstance().player;
        boolean shelter = viewer != null && !viewer.isSpectator() && !boss.hasLineOfSight(viewer);
        double power = (shelter ? .22 : 1) * (1 - Curve.ease(age, cue.end() - 2, cue.end()));
        fork(eel.fork(), time, power, live);
        if (!live) {
            var core = spike.scale(1 - time);
            bolt(core, spike.scale(Math.min(1, 1.3 - time)), 1.7, .22, power, ICE, true);
            light.spot(core, 1.15, FLASH, power * clear(core));
        }
        int count = stride == 1 ? 24 : 16;
        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI / 4 + clock * .024;
            double latitude = i < 8 ? 0 : i % 2 == 0 ? .87 : -.87;
            var ray = radial(radial(EAST, SOUTH, angle), UP, latitude);
            var tangent = radial(EAST, SOUTH, angle + Math.PI / 2);
            filament(t -> radial(ray, tangent, (t - .5) * .67).scale(cue.clearance()),
                    live ? .23 : .11, power * (.6 + .34 * time), live ? FLASH : SEA, 10);
            var rim = ray.scale(cue.clearance());
            if (live && i % 3 == 0) bolt(ray.scale(1.4), rim, angle, .18, power, ICE, false);
            if (!live) {
                var inset = ray.scale(cue.clearance() * (.43 + .57 * time));
                scale(inset, angle, .16, ICE, power);
            }
        }
    }

    private void electrode(int link, float age, double charge, double fade, boolean shock, boolean broken) {
        var center = joints[link];
        var axis = along(link + 1).subtract(joints[link - 1]).normalize();
        var right = across(axis);
        var up = axis.cross(right);
        // A side-on spiral collapses to a line when looking along a fin.
        // Pin two inward strokes to the live box in the viewer's plane as well.
        if (!shock && !broken) {
            var sight = center.subtract(eye).normalize();
            var side = across(sight);
            var vertical = sight.cross(side);
            double beat = Mth.frac(age / 16.);
            double inset = .5 * LossaEel.thickness(link - 1) + .16 + .72 * (1 - beat);
            double strength = .52 + .43 * Math.sin(Math.PI * beat);
            for (int i = 0; i < 2; i++) {
                int sign = i == 0 ? -1 : 1;
                var tip = center.add(vertical.scale(sign * inset));
                filament(t -> tip.add(side.scale((t - .5) * .88))
                        .add(vertical.scale(sign * Math.abs(t - .5) * .72)), .15, strength, GOLD, 6);
            }
        }
        double spin = .105 * clock + link * .58;
        double radius = .5 * LossaEel.thickness(link - 1) + .65 - .32 * charge;
        for (int fin = 0; fin < 3; fin++) {
            double a = spin + fin * Math.TAU / 3;
            var ray = radial(right, up, a);
            if (broken) {
                var chip = center.add(ray.scale(radius + age * .14)).add(0, -.013 * age * age, 0);
                scale(chip, a, .17 * fade, GOLD, fade);
                light.streak(chip, ray, .3, ICE, fade * clear(chip));
                continue;
            }
            // Only the interruptible charge gets gold facing inwards. Keep the plate itself unobstructed.
            var tip = center.add(ray.scale(radius));
            int tint = shock ? ICE : GOLD;
            filament(t -> center.add(radial(right, up, a - 1.39 * t).scale(radius + .36 * t))
                    .add(axis.scale(.6 * t)), .24, fade * .91, tint, 10);
            if (stride == 1) scale(tip, a, .13, tint, fade);
            light.spot(tip, .58, tint, .44 * fade * clear(tip));
        }
    }

    // Four open rails on the cylinder, crossed by moving half-hoops. Never cap the water with a solid sheet.
    private void conductor(Vec3 spike, float age, double charge, double power, boolean shock) {
        if (spike.lengthSqr() < .01) return;
        var axis = spike.normalize();
        var side = across(axis);
        var up = axis.cross(side);
        double radius = LossaRift.BEAM;
        double gain = power * (.46 + .44 * charge);
        for (int i = 0; i < 4; i++) {
            var offset = radial(side, up, i * Math.PI / 2).scale(radius);
            filament(t -> spike.scale(t).add(offset), shock ? .15 : .095, gain,
                    (i & 1) == 0 ? ICE : SEA, 16);
        }
        int count = Math.clamp((int)Math.ceil(spike.length() / 7), 2, 5);
        double phase = Mth.frac(age * (shock ? .16 : .033));
        for (int i = 0; i < count; i++) {
            double u = (i + phase) / count;
            var center = spike.scale(shock ? u : 1 - u);
            double a = i * Math.PI + clock * .086;
            for (int half = 0; half < 2; half++) {
                double start = a + half * Math.PI;
                filament(t -> center.add(radial(side, up, start + 2.7 * t).scale(radius)),
                        .15, gain, shock ? FLASH : SEA, 12);
            }
        }
        bolt(Vec3.ZERO, spike, 2.7, shock ? .31 : .13, gain, shock ? FLASH : ICE, false);
        light.spot(spike, 1.45, ICE, gain * .66 * clear(spike));
    }

    // Sparse arcs sample the outside of the union. Test slightly beyond the surface to skip internal seams.
    private void shell(LossaEel eel, LossaEel.Fork branch, Vec3 center, double radius, double charge, double power,
                       double flash, boolean sparks, boolean spike) {
        int count = stride == 1 ? 10 : stride == 2 ? 8 : 6;
        if (spike) count += 2;
        for (int i = 0; i < count; i++) {
            double h = (i + .5) * 2 / count - 1;
            double yaw = i * 2.39996 + clock * .021;
            double slope = Math.sqrt(1 - h * h);
            var ray = radial(EAST, SOUTH, yaw).scale(slope).add(0, h, 0);
            if (eel.inDischarge(center.add(ray.scale(radius + .08)), branch)) continue;
            var rim = center.add(ray.scale(radius));
            if (sparks) {
                if (i % (stride == 1 ? 5 : 4) == 0 && stride < 3)
                    bolt(center.add(ray.scale(1.4)), rim, yaw, .19 + .12 * flash, power, FLASH, false);
                light.streak(rim, ray, .48, ICE, power * flash * clear(rim));
                continue;
            }
            // Spike meridians run vertically. The body coronas run across the water.
            var tangent = spike ? radial(EAST, SOUTH, yaw).scale(-h).add(0, slope, 0)
                    : radial(EAST, SOUTH, yaw + Math.PI / 2);
            filament(t -> center.add(radial(ray, tangent, (t - .5) * .61).scale(radius)),
                    .105 + .026 * charge + .055 * flash, power * (.48 + .29 * charge),
                    flash > 0 ? ICE : SEA, 8);
            light.spot(rim, .32 + .23 * flash, ICE, power * (.34 + .45 * flash) * clear(rim));
        }
    }
}

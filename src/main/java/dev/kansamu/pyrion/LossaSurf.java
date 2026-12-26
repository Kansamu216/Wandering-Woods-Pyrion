package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import dev.kansamu.fx.FxMotion;
import dev.kansamu.fx.FxPulse;
import dev.kansamu.fx.FxPoint;
import dev.kansamu.fx.FxFields;
import dev.kansamu.fx.FxFields.Material;
import dev.kansamu.fx.minecraft.FxRadiance;
import dev.kansamu.fx.minecraft.FxSurface;
import dev.kansamu.fx.minecraft.FxSurface.Section;
import dev.kansamu.pyrion.LossaGuardian.Move;
import java.util.function.DoubleFunction;
import java.util.function.DoubleUnaryOperator;
import java.util.function.IntFunction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Continuous water surfaces. The game and the headless review consume the same quads. */
final class LossaSurf {
    private final FxSurface surface;
    private final FxRadiance light;
    private final int stride;
    private final FxMotion motion;
    private final FxFields fields;
    private final boolean pixel;
    private final boolean packed;
    static final double HALF_SWEEP = LossaDuet.ARC + Math.acos(LossaDuet.SWEEP_COS);

    LossaSurf(FxSurface surface, FxRadiance light, int stride, FxMotion motion, FxFields fields) {
        this(surface,light,stride,motion,fields,false);
    }

    LossaSurf(FxSurface surface, FxRadiance light, int stride, FxMotion motion, FxFields fields, boolean packed) {
        this.packed = packed;
        this.fields = fields;
        this.pixel = fields != null && fields.pixel();
        if (pixel) light.gain(motion.gain()*(packed?.58f:.38f));
        this.motion = motion;
        this.surface = surface;
        this.light = light;
        this.stride = stride;
    }

    private enum Flow { FOAM, BLADE, JET, SILK }

    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final int FOAM = 0xedffff;
    private static final int SEA = 0x1bb9d0;
    private static final int GLASS = 0x63e6e9;

    private void strip(Flow flow, double scroll, int detail, int color, int rim,
                       DoubleFunction<Section> path) {
        int row = packed ? 32 : 64;
        int height = packed ? LossaWaterAtlas.HEIGHT : 4*row;
        double period = packed ? LossaWaterAtlas.PERIOD : 1;
        float v0 = (flow.ordinal() * row + .5f) / height;
        float v1 = v0 + (row-1f) / height;
        surface.strip(Math.max(10, detail / stride), scroll*period, period, v0, v1, rim, color, packed?.78:.66, path);
    }

    private static double taper(double t) {
        return Math.sin(t * Math.PI);
    }

    private static FxPoint point(Vec3 p) { return new FxPoint(p.x,p.y,p.z); }

    private record Plane(Vec3 center, Vec3 normal, Vec3 x, Vec3 z) {
        static Plane at(Vec3 origin, Vec3 axis) {
            var right = LossaDuet.across(axis);
            return new Plane(origin, axis, right, right.cross(axis));
        }

        Vec3 radial(double angle) {
            return x.scale(Math.sin(angle)).add(z.scale(Math.cos(angle)));
        }

        Vec3 point(double angle, double radius) {
            return center.add(radial(angle).scale(radius));
        }
    }

    /** A thin edge around the danger area. It reads as a cue instead of a wall. */
    private void arc(Plane plane, double radius, double start, double span, double width,
                     double lift, double opacity, Flow flow, int color, int rim, double time) {
        if (opacity <= .01 || radius <= .01) return;
        int detail = Math.max(16, (int)(Math.abs(span) * radius * (packed ? 3.4 : 4.2)));
        strip(flow, -.017 * time, detail, color, rim, t -> {
            double angle = start + span * t;
            double edge = width * (.78 + .22 * taper(t)) * (packed ? 1.3 : 1);
            var point = plane.point(angle, radius)
                    .add(plane.normal.scale(lift + .035 * Math.sin(angle * 3 - time * .16)));
            return new Section(point,
                    plane.radial(angle).scale(-edge)
                            .add(plane.normal.scale((packed ? -.68 : -.35) * edge)),
                    opacity * (.48 + .52 * taper(t)) * (packed ? 1.35 : 1));
        });
    }


    private static final int AMBER = 0xffad3c, SUN = 0xffedaa, JADE = 0x23ffd4;
    private static final int VIOLET = 0x986aff, ICE = 0x90dfff;

    private void spark(Vec3 at, double scale, int color) {
        if (scale < .01) return;
        double strength = Math.min(1, 5 * scale);
        if (pixel) {
            fields.shard(point(at),.18*scale,.255*scale,scale*3,color,strength*.75);
        }
        light.spot(at, 1.55*scale, color, .48*strength);
        light.sprite(at, 1.1*scale, 1.6*scale, .23, FOAM, strength, true);
    }

    // Each particle retains its own birth angle and age as the front advances.
    private void spray(Plane plane, double r, double angle, double span, double height,
                       float clock, int tint, double strength) {
        if (strength <= .01 || r < .35) return;
        motion.emitter().sample(clock, true, stride, (id, birth, f, seed, opacity, scale) -> {
            double a = angle + span * (id + seed) / motion.emitter().count();
            double h = height * (.24 + .76*seed);
            double drift = .42 + .89 * seed;
            var outward = plane.radial(a);
            var across = plane.radial(a + Math.PI / 2);
            var point = plane.point(a, r + (.28 - f * drift) * Math.min(1, r))
                    .add(plane.normal.scale(h*f*(2.45-1.7*f)));
            var ray = plane.normal.scale(h*(1.4-1.65*f)).add(outward.scale(.65)).add(across.scale(.55));
            double power = strength * opacity;
            if (pixel && id%3 != 1) {
                double w = (.039+.058*seed)*scale;
                fields.shard(point(point),w,w*(1.08+.86*seed),a+f*2.3,id%5==0 ? FOAM : tint,power*.83);
                return;
            }
            light.streak(point, ray.scale(.18*scale), (.03+.056*seed)*scale, id%3==0 ? FOAM : tint, power);
            if (id%5==1 && stride==1)
                light.sprite(point,.19*scale,.31*scale,a,FOAM,power,true);
        });
    }

    // Lead with a narrow incandescent edge. The filament behind it stays well below cue intensity.
    private void crestLight(Plane plane, double radius, double angle, double span, double height,
                            double amount, int color, double age) {
        if (amount < .005 || radius < .08) return;
        int n = Math.max(24,(int)(radius*span*4));
        DoubleFunction<Vec3> path = t -> {
            double a = angle + span*t;
            double lift = height*(.56*Math.sin(3*a-.41*age)+.44*Math.sin(5*a+.31*age));
            return plane.point(a,radius).add(plane.normal.scale(lift));
        };
        if (packed) {
            // A single filament on the lip. The texture carries the broken highlights below it.
            light.stroke(path, Math.max(18,n*2/3), .117, color, amount);
            return;
        }
        light.stroke(path, n, .115, FOAM, .83*amount);
        light.stroke(path, n, .57, color, .5*amount);
        double advance = age*.24;
        for (int i=0;i<(stride==1?3:1);i++) {
            double offset = .09 + i*.16;
            double base = angle + .28*i + .21*Math.cos(i*2+advance);
            light.stroke(t -> {
                double a = base + span*.69*t;
                double d = offset*Math.sin(2*a - advance + offset*7);
                return plane.point(a,radius+d).add(plane.normal.scale(d*1.15+height*.51));
            }, n*2/3, .068, i==0 ? FOAM : color, amount*.74, motion.trail());
        }
    }

    private void scythe(Plane plane, Vec3 palm, DoubleUnaryOperator bearing, double inner, double outer,
                        double sign, double power, double hit, float age, float start) {
        if (power < .005) return;
        double angle = bearing.applyAsDouble(age);
        double length = outer-inner;
        double phase = age*.23;
        DoubleFunction<Vec3> path = u -> {
            double bend = taper(u);
            var p = plane.point(angle-.22*bend, inner+length*u);
            return p.add(plane.normal.scale(sign*bend*(.48+.14*Math.sin(phase))));
        };
        // A receding, scalloped skirt follows the leading edge and narrows at both ends.
        strip(Flow.BLADE, -.046*age, 32, 0xff7025, SUN, u -> {
            double f = taper(u);
            var across = plane.radial(angle-Math.PI/2);
            var point = path.apply(u);
            double w = f*(.94+.64*u+.21*Math.sin(10*u+phase));
            return new Section(point, across.scale(w).add(plane.normal.scale(-sign*.66*f)), power*.77*f);
        });
        if (pixel) {
            fields.ribbon(u -> new FxFields.Slice(point(path.apply(u)),
                    point(plane.normal.scale(sign*.53*taper(u)).add(plane.radial(angle-1.57).scale(.42*taper(u))))),
                    32, AMBER, power, age, 0);
        }
        light.stroke(path, 36, .18, SUN, power);
        if (!packed) light.stroke(path, 36, .72, AMBER, power*.6);
        light.spot(path.apply(.78), 1.12, AMBER, power*(.25+.34*hit));
        double elapsed = age - start;
        light.trail(t -> plane.point(bearing.applyAsDouble(t+start), outer)
                .add(plane.normal.scale(sign*.18*Math.sin((elapsed-t)*.44))),
                elapsed,motion.duration(),packed?32:44,packed?.26:.38,AMBER,power,motion.trail());
        for (int i=0;i<(stride==1 && !packed?3:1);i++) {
            double offset = .18*(i+1);
            light.stroke(u -> path.apply(u).add(plane.radial(angle-1.57).scale(offset*taper(u)))
                            .add(plane.normal.scale(sign*offset*Math.sin(6*u+phase))),
                    30,.071,i==0 ? FOAM : SUN,.87*power,motion.trail());
        }
        connect(palm,path.apply(.6),plane.normal,sign,power,age,AMBER);
        spark(path.apply(1),(.18+.37*hit)*power,SUN);
        motion.emitter().sample(elapsed,true,stride,(id,birth,f,seed,alpha,scale) -> {
            double a = bearing.applyAsDouble(start+birth);
            var ray = plane.radial(a).scale(.21+.74*seed).add(plane.normal.scale((seed-.5)*1.24));
            var point = plane.point(a,outer).add(ray.scale(f)).add(plane.radial(a+1.57).scale(f*.43));
            if (pixel && id%3 != 1) {
                fields.shard(point(point),.061*scale,(.062+.084*seed)*scale,a+f*3,AMBER,alpha*power);
                return;
            }
            light.streak(point,ray.scale(.24*scale),.052*scale,SUN,alpha*power);
        });
    }

    // Each actor supplies one side, from the outside hand to the actual clasp.
    // On release, both halves converge on the same locked bearing and detach together.
    private void duetCrest(Plane plane, int slot, Vec3 palm, Vec3 free, double radius,
                           float after, boolean cut) {
        double power = Curve.hold(after,-14,-5,3,10);
        if (power < .001) return;
        double gather = Curve.ease(after,-13,-1);
        double roll = Curve.ease(after,0,3.4f);
        double side = slot == 0 ? -1 : 1;
        int tint = cut ? (slot==0 ? 0xbc96ff : 0x877cf4) : (slot==0 ? 0x28d8b9 : 0x418eee);
        double bearing = LossaDance.angle((cut ? LossaDance.CUT : LossaDance.SWELL).impact()) + Math.PI/2 + (cut ? 0 : .85);
        DoubleFunction<Vec3> path = u -> {
            double bend = taper(u);
            // Scoop below the elbows. No bow or noise at the joined palms.
            var lifted = free.lerp(palm,u).add(0,-(.56-.28*gather)*bend,0)
                    .add(plane.radial(bearing).scale(.22*bend));
            var rim = plane.point(bearing + side*(1-u)*(.52+.89*roll), radius);
            // The centre peels away first. The ends linger on the wrists.
            double detach = Curve.ease(after,0,(float)(3.4-2.5*u*u));
            return lifted.lerp(LossaDuetClip.crest(rim,plane.normal,u,after,cut),detach);
        };
        DoubleFunction<Vec3> width = u -> {
            var outward=plane.radial(bearing + side*(1-u)*(.52+.89*roll));
            return UP.scale(-.14-.11*gather).lerp(plane.normal.scale(cut?-.26:-.51)
                    .add(outward.scale(-.33)),roll).scale(Math.sin(Math.PI*.5*u));
        };
        strip(Flow.FOAM,-after*.04,32,tint,GLASS,u ->
                new Section(path.apply(u),width.apply(u),power*(.52+.26*roll)*Math.sqrt(u)));
        if (pixel) {
            fields.ribbon(u -> new FxFields.Slice(point(path.apply(u)),point(width.apply(u).scale(.42))),
                    32,tint,power*(.46+.3*roll),after+15,0);
            for(int i=1;i<10;i+=stride) {
                double u=i/10.0;
                double s=taper(u)*roll;
                var drop=path.apply(u).add(plane.normal.scale(.12*s*Math.sin(i*3+after*.52)));
                fields.shard(point(drop),.033*s,.054*s,i+after*.17,tint,power*.56*s);
            }
        }
        light.stroke(path,32,.085,GLASS,power*(.38+.26*roll));
        if (slot==0) spark(path.apply(1),.12*Curve.hold(after,-2,0,.4f,2.5f),GLASS);
    }

    private void dance(Move move, int slot, Vec3 palm, Vec3 free, Vec3 center, Vec3 normal, float age) {
        var cue = LossaDance.beat(move, age);
        if (cue == null || Math.abs(normal.lengthSqr() - 1) > .01) return;
        var plane = Plane.at(center, normal);
        double sign = slot == 0 ? 1 : -1;
        double sample = cue == LossaDance.RETURN ? age + LossaDuet.GATHER : age;
        double angle = LossaDance.angle(sample) + slot * Math.PI;
        if (LossaDance.orbit(cue)) {
            double hit = Curve.hold(age, cue.impact()-2, cue.impact(), cue.impact()+1, cue.impact()+7);
            double power = Curve.hold(age,37,47,76,79);
            double opacity = power*(.52 + .26*hit);
            if (power <= 0) return;
            if (pixel) {
                double length = Math.min(.73, Math.max(0,age-LossaDance.TURN.warning())*.13);
                fields.band(Material.SWEEP,point(center),point(plane.x),point(plane.z),FxPoint.ZERO,
                        LossaDance.OUTER*.63,LossaDance.OUTER,angle-length,length,AMBER,opacity*.23,0,age,0);
            }
            scythe(plane, palm, t -> LossaDance.angle(t)+slot*Math.PI, LossaDance.INNER,
                    LossaDance.OUTER, sign, opacity*.67, hit, age, LossaDance.TURN.warning());
            return;
        }
        boolean inward = cue == LossaDance.RETURN;
        double draw = Curve.ease((float)cue.progress(age), 0, 1);
        double after = age - cue.impact();
        double wind = draw * (1 - Curve.ease((float)after,0,5));
        double radius = LossaDance.radius(cue,age);
        boolean cut = cue == LossaDance.CUT;
        int color = cut ? VIOLET : inward ? 0x5186ff : JADE;
        if (!inward) {
            duetCrest(plane,slot,palm,free,radius,(float)after,cut);
            // Short lead-in strokes mark the direction of the hit plane.
            if (wind>.001) arc(plane,(cut?2.1:1.65)-.54*draw,angle-.65,1.3,.09,-.1,
                    wind*.4,Flow.SILK,color,GLASS,age);
        } else if (wind>.001) {
            arc(plane,LossaDance.reach(cue),angle,Math.PI,.44,.03,.68*wind,Flow.FOAM,color,FOAM,age);
        }
        if (!cue.live(age)) return;
        double power = 1 - Curve.ease(age,cue.end()-1.6f,cue.end()+.25f);
        var front=LossaDance.front(cue,age);
        // Both hands release one print on the shared attack plane, including the hollow centre.
        if (pixel && slot==0) fields.band(Material.FOAM,point(center),point(plane.x),point(plane.z),FxPoint.ZERO,
                front.inner(),front.outer(),0,Math.TAU,color,.89*power,0,age,0);
        // The full hit area still has a thin, shader-independent outline on both sides.
        rim(plane,front,angle,Math.PI,color,.43+.22*power,age);
        double sprayPower = power*Curve.ease((float)radius,1.65f,3.2f);
        if (inward) {
            double take = Curve.hold(age,42,47,49,50);
            if (take>.001) connect(free,palm,normal,sign,.42*take,age,ICE);
            crest(plane,Math.max(.16,radius),angle,Math.PI,-1,.46*power,color,age);
        } else if (cut) {
            arc(plane,radius,angle-.65,1.3,.19,.01,sprayPower*.56,Flow.BLADE,VIOLET,0xe4b6ff,age);
        }
        spray(plane,radius,angle,Math.PI,cut?.19:.38,age,color,sprayPower*.27);
    }

    private void connect(Vec3 from, Vec3 to, Vec3 normal, double sign, double power, float age, int tint) {
        var cross = to.subtract(from).cross(normal).normalize();
        strip(Flow.SILK, -.04*age, 22, tint, FOAM, t -> {
            double f = taper(t);
            var p = from.lerp(to,t).add(cross.scale(.41*f))
                    .add(normal.scale(sign*(.32 + .12*Math.sin(age*.31))*f));
            return new Section(p,cross.scale(-.19*f).add(normal.scale(-sign*.22*f)), power * (.4+.6*f));
        });
    }

    private void crest(Plane plane, double r, double angle, double span, int direction, double power,
                       int tint, float age) {
        int n = Math.max(32, (int)(r*span*(packed?3.25:4)));
        double width = Math.min(span>Math.PI ? LossaJets.LIP : LossaDance.WIDTH, r*.85);
        // Both inner and outer attack edges are emitted separately by rim().
        for (int i = 0; i < (packed ? 1 : stride == 1 ? 3 : 2); ++i) {
            int band = i;
            strip(band==0 ? Flow.FOAM : band==1 ? Flow.BLADE : Flow.SILK,
                    -.043*age + i*.23,n,band==0 ? SEA : tint, band==1 ? tint : FOAM, t -> {
                double a = angle + t*span;
                double f = Math.sin(5*a-.42*age) + .47*Math.cos(11*a+.37*age);
                double h = direction>0 ? .42+.18*f : .18+.09*f;
                var normal = plane.normal;
                var lip = plane.point(a, r + direction*width*(band==0?.58:band==1?.26:-.35))
                        .add(normal.scale(band==2 ? -.11*f : h*width));
                var body = plane.radial(a).scale(-width*direction*(band==0?1.48:band==1?.81:.47))
                        .add(normal.scale(-(band==0 ? h+.34 : band==1 ? h+.14 : .16)*width));
                return new Section(lip, body, power * (packed ? .94 : band==2?.32:band==1?.47:.64)*(.73+.27*Math.cos(6*a-age*.37)));
            });
        }
    }

    private static Vec3 jetPoint(Plane plane, double angle, double radius, double height) {
        return plane.point(angle, radius).add(UP.scale(height));
    }

    // Separate from the optional shader and light budgets.
    private void rim(Plane plane, dev.kansamu.boss.Pattern.Arc area, double start, double span,
                     int color, double power, float age) {
        arc(plane,area.outer(),start,span,.11,.012,power,Flow.FOAM,color,FOAM,age);
        if (area.inner()>.01) arc(plane,area.inner(),start,span,.085,.012,power*.75,Flow.FOAM,color,FOAM,age);
    }

    private void jet(Vec3 center, float t) {
        var pulse = LossaStroke.JET.timing().at(t);
        if (pulse == null) return;

        var plane = Plane.at(center, UP);
        var section=LossaJets.section(t);
        // Keep the full damage height legible even when the field shader is disabled.
        double height=section.height();
        double plume=height*.46;
        double swell = Curve.ease(t, 0, LossaJets.RISE);
        double ring = t >= LossaJets.BURST ? LossaJets.radius(t) : .42 + .58 * swell;
        double fade = Curve.hold(t, 0, 9, LossaJets.END-6, LossaJets.END);
        double edge=section.ring()==null ? fade : .52+.48*fade;
        if (fields != null) {
            if (t<LossaJets.RISE)
                fields.band(Material.DISC,point(center),point(plane.x),point(plane.z),FxPoint.ZERO,
                        0,LossaJets.CORE,0,Math.TAU,JADE,fade*.36,pulse.smooth(),t,0);
            if (section.ring()!=null)
                fields.band(Material.FOAM,point(center),point(plane.x),point(plane.z),FxPoint.ZERO,
                        section.ring().inner(),section.ring().outer(),0,Math.TAU,JADE,
                        edge*.35,pulse.progress(),t,pulse.smooth()*.54);
            if (section.core()) for (int sign : new int[]{1,-1})
                fields.band(Material.COLUMN,point(center),point(plane.x),point(plane.z),FxPoint.Y.scale(height*sign),
                        .17,LossaJets.CORE,0,Math.TAU,pixel ? 0x25c9ee : GLASS,.11*Math.min(height,1),
                        Curve.ease(t,LossaJets.RISE,LossaJets.BURST),t,.64*Curve.ease(t,LossaJets.RISE,LossaJets.BURST));
        }
        if (pixel && section.core()) {
            fields.band(Material.DISC,point(center),point(plane.x),point(plane.z),FxPoint.ZERO,
                    0,LossaJets.CORE,0,Math.TAU,JADE,.31-.19*Curve.ease(t,LossaJets.RISE,LossaJets.RISE+6),1,t,0);
        }
        if (t<LossaJets.BURST || section.core()) arc(plane,LossaJets.CORE,-t*.16,Math.TAU,.095,.05,
                fade*.66,Flow.FOAM,SEA,FOAM,t);
        if (section.ring()!=null) {
            rim(plane,section.ring(),0,Math.TAU,JADE,edge,t);
            crest(plane,ring,-t*.16,Math.PI*2,1,fade*.2,GLASS,t);
            crestLight(plane,ring,-t*.16,Math.PI*2,.07,fade*.22,JADE,t);
        }

        if (height <= .001) {
            if (t<LossaJets.RISE) {
                spark(center,.12*swell,JADE);
                arc(plane,ring,-t*.16,Math.TAU,.14,.03,fade*.28,Flow.SILK,GLASS,FOAM,t);
            }
            return;
        }
        double blast = Curve.hold(t,LossaJets.RISE,20,21,25);
        double strike = LossaStroke.JET.at(t).light();
        // Two thin side contours describe the vertical reach. Dense foam stays low.
        double column = Math.min(1,height) * (packed ? .68+.23*strike : .38+.24*strike);
        for (int i=0;i<2;i++) {
            double a=i*Math.PI-t*.14;
            strip(Flow.SILK,-.017*t,packed?16:24,SEA,packed?FOAM:GLASS,u -> {
                double angle=a+.93*(u-.5);
                var p=jetPoint(plane,angle,LossaJets.CORE,height*(2*u-1));
                return new Section(p,plane.radial(angle+Math.PI/2).scale(packed?.155:.09),column);
            });
            for(int side : new int[]{-1,1})
                arc(plane,LossaJets.CORE,a-.64,1.28,.1,height*side,column,Flow.FOAM,SEA,GLASS,t);
            if (!packed) strip(Flow.JET,-.025*t+i*.31,24,SEA,GLASS,u -> {
                double f=2*u-1;
                double angle=a+f*1.85;
                var p=jetPoint(plane,angle,.21+.33*f*f,f*plume);
                return new Section(p,plane.radial(angle+Math.PI/2).scale(.46*taper(u)),column*taper(u));
            });
        }
        light.streak(center,UP.scale(plume),.11,GLASS,.33*strike);
        motion.emitter().sample(t-LossaJets.RISE,false,stride*2,(id,birth,f,seed,alpha,size) -> {
            var ray = plane.radial(id*2.39996);
            double y = (id%4<2 ? 1 : -1)*(.68+1.06*seed);
            var offset = ray.scale(.14+.64*f).add(UP.scale(y*f*(2-f)));
            if (pixel) fields.shard(point(center.add(offset)),.036*size,.072*size,id+f*2.8,
                    id%3==0 ? GLASS : JADE,.42*alpha*fade);
            else light.streak(center.add(offset),UP.scale(.16*size),size*.055,GLASS,.45*alpha*fade);
        });
        light.spot(center,.83,JADE,.17*blast);
        if (t>=LossaJets.BURST) spray(plane,ring,0,Math.TAU,.32,t,JADE,fade*.27);
    }

    private void volley(int count, IntFunction<Vec3> points, Vec3 here, Vec3 palm, float age, int tint, boolean releasedOnly) {
        for (int i=0; i<count; i++) {
            var cue=LossaDuet.bladeCue(i);
            if (!cue.visible(age)) continue;
            float flight=cue.window().offset(age);
            var path = points.apply(i*2+1);
            var point = points.apply(i*2).subtract(here);
            boolean held = flight < 0;
            if (releasedOnly && held) continue;
            var ray=LossaBlade.ray(held ? point.subtract(palm) : path);
            if (!held && !ray.flying(flight)) continue;
            var axis=ray.axis();
            var side=ray.side();
            var up=ray.up();
            float charge = Curve.ease(flight,-LossaDuet.WARNING,0);
            var blade = LossaBlade.at(flight);
            var front = held ? palm : point.add(axis.scale(ray.distance(flight)));
            if (held) {
                strip(Flow.SILK,-.04*age,18,SEA,GLASS,u -> new Section(palm.lerp(point,u),
                        up.scale(.065*charge*taper(u)),.51*charge*taper(u)));
                double wind = Curve.hold(flight,-10,-4,-2,0);
                strip(Flow.BLADE,-.06*age,36,tint,FOAM,u -> {
                    double a = 4.9*u + flight*.46;
                    var v = side.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                    return new Section(palm.add(v.scale((.06+.59*u)*wind)).subtract(axis.scale(.46*u)),
                            v.scale(-.21*taper(u)),wind*taper(u));
                });
            }
            if (!held) {
                double recoil=1-Curve.ease(flight,0,4);
                spark(point,.59*recoil,ICE);
                light.spot(point,1.16,0x53afff,recoil*.49);
                for (int k=-1;k<=1;k++) {
                    double x=.37*k;
                    DoubleFunction<Vec3> tail = t -> point.add(axis.scale(t*LossaDuet.SPEED))
                            .add(side.scale(x)).add(up.scale(.069*Math.sin(2*t+x*3)));
                    if (packed && k!=0) {
                        double length = Math.min(flight,.88);
                        if (length>0) light.stroke(u -> tail.apply(flight-length*(1-u)),10,.056,
                                0xeaffff,.52,motion.trail());
                    } else light.trail(tail,flight,k==0 ? 1.39 : .88,14,
                            k==0 ? (packed?.24:.34) : .16,ICE,.62,motion.trail());
                }
            }
            DoubleFunction<Vec3> lip = u -> ray.lip(front,blade,2*u-1);
            if (pixel) {
                fields.ribbon(u -> new FxFields.Slice(point(lip.apply(u)),
                        point(up.scale(blade.height(2*u-1)))),22,held ? tint : ICE,charge,age,0);
                if (!held) for (int j=0;j<6;j++) {
                    double t=(flight*.44+j/6.0)%1;
                    double width=.047*(1-t)*blade.spread();
                    var drop=lip.apply(.08+.84*j/5.0).subtract(axis.scale(Math.min(flight*LossaDuet.SPEED,t*1.47)))
                            .add(up.scale(.17*t*Math.sin(3*j+flight)));
                    fields.shard(point(drop),width,width*1.35,flight+j,ICE,.82*(1-t));
                }
            }
            light.stroke(lip,28,.18,FOAM,charge);
            if (!packed) light.stroke(lip,28,.65,0x47afff,charge*.54);
            light.spot(front,held ? .36 : packed ? .54 : .84,held ? tint : ICE,charge*.43);
            // Opaque cutting lip, sloped glass faces and a short translucent undertow.
            for (int layer=0; layer<(stride==1 && !packed?4:3); layer++) {
                int band=layer;
                strip(band==3?Flow.SILK:Flow.BLADE,-.031*age + band*.21,32,band==1?ICE:0x278fff,FOAM,u -> {
                    double x=2*u-1, f=1-x*x, h=blade.height(x), d=blade.depth(x);
                    var p=lip.apply(u);
                    var width=switch (band) {
                        case 0 -> up.scale(2*h);
                        case 1 -> axis.scale(-d).add(up.scale(h));
                        case 2 -> axis.scale(-d).add(up.scale(-h));
                        default -> axis.scale(-Math.min(1.5,Math.max(0,flight)*1.4)*f).add(up.scale(.13*x));
                    };
                    return new Section(band==0?p.subtract(up.scale(h)):p,width,
                            charge*Math.min(1,3.2*f)*(band==3?.29:1));
                });
            }
        }
    }

    // The trailing water falls behind the shoulder, opens on the turn and settles after the cloth.
    void veils(int slot, LossaStroke pose, float facing) {
        if (stride > 2) return;
        double yaw = -facing * Mth.DEG_TO_RAD + pose.body().y() + pose.chest().y();
        var back = new Vec3(-Math.sin(yaw),0,-Math.cos(yaw));
        var right = new Vec3(Math.cos(yaw),0,-Math.sin(yaw));
        int tint = slot==0 ? 0x2ffde0 : 0x62bcff;
        for (int i=0;i<2;i++) {
            double s = i==0 ? -1 : 1;
            strip(Flow.SILK, -.08*pose.phase(), 25, tint,slot==0?0xffedaa:GLASS, t -> {
                double angle=pose.phase()-4*t+s;
                double wave = t*Math.sin(angle);
                double spread = .13+t*(.53+.34*pose.flow())+.14*wave;
                double fall = t*(slot==0?.96:1.38);
                var p=back.scale(.18+t*(.64+.3*pose.flow())+.12*wave)
                        .add(right.scale(s*spread+.22*t*pose.drive()))
                        .add(0,pose.bob()+.29-fall+.24*wave,0);
                return new Section(p,right.scale(-s*.24*taper(t)).add(0,-.18*taper(t),0),
                        .8*Math.sqrt(taper(t)));
            });
        }
    }

    void reflow(LossaGuardian boss, Vec3 here, Vec3 palm, Vec3 free, float age) {
        int tint = boss.duoSlot()==0 ? 0xffdf86 : 0x63faff;
        if (boss.outgoing().blades()>0)
            volley(boss.outgoing().blades(),boss::bladePoint,here,palm,age+boss.cutAge(),tint,true);
        drainWard(tint,palm,free,age);
    }

    void drainWard(int tint, Vec3 palm, Vec3 free, float age) {
        // Split the ward at the wrists. Both arcs drain down and away, leaving
        // the body clear. The two drops detach on the exact end of the opening.
        double settle = Curve.ease(age,7,LossaDuetReflow.OPEN);
        double fall = Curve.ease(age,LossaDuetReflow.RELEASE,LossaDuetReflow.RELEASE+10);
        if (fall >= 1) return;
        double power = (1-fall)*(LossaDuetReflow.open(age) ? .94 : .59);
        var across = palm.subtract(free).normalize();
        var back = across.cross(UP);
        for (int side : new int[]{-1,1}) {
            var wrist = side>0 ? palm : free;
            DoubleFunction<Vec3> drain = u -> {
                double angle = (1-u)*Math.PI*.89;
                var ring = across.scale(side*.96*Math.cos(angle)).add(back.scale(side*.96*Math.sin(angle)));
                var drip = wrist.add(across.scale(side*(.28*taper(u)-.18*u*u)))
                        .add(0,-.96*u-.58*fall,.13*side*taper(u));
                return ring.lerp(drip,.12+.88*settle);
            };
            var width = UP.lerp(across,settle).scale(.13);
            strip(Flow.SILK,-age*.045,22,tint,FOAM,u ->
                    new Section(drain.apply(u),width.scale(taper(u)),power*taper(u)));
            if (pixel) {
                fields.ribbon(u -> new FxFields.Slice(point(drain.apply(u)),point(width.scale(.58*taper(u)))),
                        22,tint,power,age,0);
                for (int i=0;i<8;i+=stride) {
                    double t = (age*.042 + i/8.)%1;
                    var drop = drain.apply(t).add(0,-.18*t*t,0);
                    fields.shard(point(drop),.042,.078,side*t,FOAM,power*taper(t));
                }
            }
            if (LossaDuetReflow.open(age)) light.spot(wrist,.29,tint,.62);
        }
    }

    void draw(Move move, int slot, float age, Vec3 here, Vec3 palm, Vec3 free, IntFunction<Vec3> points,
                    boolean ward, boolean marked, float time) {
        int tint = slot==0 ? 0xffdf86 : 0x63faff;
        if (LossaDance.paired(move))
            dance(move,slot,palm,free,points.apply(0).subtract(here),points.apply(1),age);
        if (move.blades()>0) volley(move.blades(),points,here,palm,age,tint,false);
        if (move==Move.SPIRAL) {
            for (int i=0; i<LossaJets.COUNT; i++) {
                float t=LossaJets.time(age,i);
                jet(points.apply(0).subtract(here).add(LossaJets.offset(points.apply(1),i,t)),t);
            }
        }
        var sweep = move == Move.TAIL_SWEEP ? LossaStroke.SWEEP.timing().at(age) : null;
        if (sweep != null) {
            var axis=points.apply(0);
            if (Math.abs(axis.lengthSqr()-1)<.01) {
                var plane=Plane.at(Vec3.ZERO,UP);
                double bearing=Math.atan2(axis.x,axis.z);
                double cut=Curve.hold(age,LossaDuet.SWING-5,LossaDuet.SWING,LossaDuet.END-1,LossaStroke.SWEEP.timing().end())*(.62+.38*LossaStroke.SWEEP.at(age).light());
                double begin = bearing-HALF_SWEEP;
                double warning = Curve.hold(age,LossaDuet.WIND,LossaDuet.WIND+10,LossaDuet.SWING,LossaDuet.SWING+5);
                arc(plane,LossaDuet.REACH,begin,2*HALF_SWEEP,.21,.03,
                        warning*.79,Flow.FOAM,AMBER,SUN,age);
                if (warning > 0) {
                    for (int side : new int[]{-1,1}) {
                        var ray = plane.radial(bearing+side*HALF_SWEEP);
                        strip(Flow.BLADE,0,12,AMBER,SUN,u -> new Section(ray.scale(u*LossaDuet.REACH),
                                ray.cross(UP).scale(.09),warning*.86*taper(u)));
                    }
                }
                if (fields != null) {
                    if (warning > 0) fields.band(Material.SECTOR, FxPoint.ZERO, point(plane.x), point(plane.z), FxPoint.ZERO,
                            0, LossaDuet.REACH, begin, 2*HALF_SWEEP, AMBER, warning*.82,
                            sweep.phase()==FxPulse.Phase.CHARGE ? sweep.smooth() : 1,age,1-warning);
                    if (age >= LossaDuet.SWING) {
                        double head = bearing+LossaDuet.swing(age);
                        double length = Math.min(head-begin,1.94);
                        double decay = sweep.phase()==FxPulse.Phase.DECAY ? sweep.smooth() : 0;
                        fields.band(Material.SWEEP,FxPoint.ZERO, point(plane.x), point(plane.z), FxPoint.ZERO,
                                LossaDuet.REACH*.59,LossaDuet.REACH,head-length,length,
                                AMBER, .9*cut,sweep.progress(),age,decay);
                    }
                }
                scythe(plane, palm, t -> bearing+LossaDuet.swing((float)t), .14, LossaDuet.REACH, 1, cut,
                        LossaStroke.SWEEP.at(age).light(), age, LossaDuet.SWING);
            }
        }
        if (ward) arc(Plane.at(Vec3.ZERO,UP),.96,time*.09,Math.PI*2,marked?.13:.32,.02,
                marked?.42:.7,Flow.SILK,tint,FOAM,time);
    }
}

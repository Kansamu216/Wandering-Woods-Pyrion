package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import dev.kansamu.boss.RigMotion;
import dev.kansamu.fx.FxGesture;
import dev.kansamu.fx.FxPulse;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Shared water spirit rig. ModelPart rotations apply X, Y, Z in that order. */
record LossaStroke(float bob, float phase, float flow, float drive, int hand, Joint body,
                   Joint chest, Joint head, Arm cast, Arm counter, Leg inside, Leg outside) {
    static final float SIZE = .94f;
    static final float SHOULDER = 3.6f, ELBOW = 4.6f, WRIST = 4.3f, PALM = 1.65f;
    record Joint(float x, float y, float z) {
        Vector3f apply(Vector3f v) { return v.rotateX(x).rotateY(y).rotateZ(z); }
        Vector3f undo(Vector3f v) { return v.rotateZ(-z).rotateY(-y).rotateX(-x); }
        Joint mix(Joint other, float t) {
            if (t<=0) return this;
            if (t>=1) return other;
            var a=RigMotion.blend(new RigMotion.Angles(x,y,z),new RigMotion.Angles(other.x,other.y,other.z),t);
            return new Joint(a.x(),a.y(),a.z());
        }
    }
    record Arm(Joint shoulder, Joint elbow, Joint wrist) {
        Arm mix(Arm to, float t) {
            return new Arm(shoulder.mix(to.shoulder,t),elbow.mix(to.elbow,t),wrist.mix(to.wrist,t));
        }
    }

    record Leg(float thigh, float turnout, float knee, float toe) {
        Leg mix(Leg to, float t) {
            return new Leg(Mth.lerp(t,thigh,to.thigh), Mth.lerp(t,turnout,to.turnout),
                    Mth.lerp(t,knee,to.knee), Mth.lerp(t,toe,to.toe));
        }
        static Leg glide(int side, float step, float phase, float reach) {
            float angle = side*step;
            return new Leg(-.14f+angle,.12f+.12f*reach,.28f+.75f*Math.max(0,-angle),
                    .53f+.27f*Mth.sin(phase-.93f*side)+.16f*angle);
        }
    }

    // Contact is just after the direction reversal. The third cut has a longer follow-through.
    static final FxGesture SWEEP = FxGesture.sweep(new FxPulse(
            LossaDuet.WIND, LossaDuet.SWING, LossaDuet.END, 74));
    static final FxGesture JET = FxGesture.impact(new FxPulse(0, LossaJets.RISE, LossaJets.BURST, LossaJets.END));
    private static final Curve.Track FLICK = new Curve.Track(
            -7, 0, -3, .93f, -1.6f, .79f, 0, -.47f, 1.4f, -1, 3.5f, -.52f, 6, 0);
    // Opposite hands gather low. Both hips rise first, then the clasp, then the fingertips.
    private static final Curve.Track HEAVE = new Curve.Track(
            -15,0, -11,-.18f, -6,-1, -3,-.52f, .75f,1, 3.8f,.78f, 8,-.16f, 13,0);
    private static final Curve.Track CLASP = new Curve.Track(
            -16,.25f,-11,.28f,-6,.06f,-3,.19f,.35f,.51f,2.5f,.46f,5,.29f,9,.24f);
    private static final Curve.Track OPEN = new Curve.Track(
            -11,0,-6,.14f,-2,.04f,1,.32f,5,1,8,.81f,13,0);
    private static final Curve.Track LIFT = new Curve.Track(
            -14, 0, -6, -.68f, -3, -.91f, 0, .52f, 2, .97f, 6, .29f, 10, 0);

    // The partners wind in sequence and arrive together. The answering hand relaxes later.
    private static float answer(float t, boolean first) {
        float drag = first ? 0 : 2.8f * Curve.hold(t, -14, -8, -6, 0)
                + 1.8f * Curve.hold(t, 0, 4, 7, 12);
        return LIFT.at(t - drag);
    }

    static float drive(Move move, float age, int slot) {
        if (move.blades()>0) {
            float total = 0;
            for (int i = 0; i < move.blades(); i++)
                total += FLICK.at(age - LossaDuet.fire(i)) * (.86f + .07f * i);
            return total;
        }
        if (move == Move.TAIL_SWEEP) return SWEEP.at(age).effort();
        if (move == Move.SPIRAL) return JET.at(age).effort();
        float sign = slot == 0 ? 1 : -1;
        if (move == Move.REPRISE) return sign * answer(age - LossaDance.RETURN.impact(), slot == 0);
        if (move != Move.PAS) return 0;
        return sign * (answer(age - LossaDance.SWELL.impact(), slot == 0)
                - answer(age - LossaDance.CUT.impact(), slot == 1)
                + .74f * Curve.hold(age, 38, 47, 72, 79) * Mth.sin((age - 47) * Mth.PI / 8));
    }

    static LossaStroke sample(LossaGuardian boss, float partial) {
        float age = boss.elapsed(partial);
        float bank = ((LossaMarlin)boss.behavior).bank(partial);
        int slot = boss.duoSlot();
        float clock = boss.level().getGameTime() % 1200 + partial;
        var pose = sample(boss.move(),age,slot,clock,bank);
        if (boss.move() == Move.REFLOW && age < 9) {
            var previous = sample(boss.outgoing(),boss.cutAge(),slot,clock,bank);
            previous = gripPose(boss,partial,previous,boss.outgoing(),boss.cutAge(),bank);
            return previous.mix(pose,Curve.ease(age,0,9));
        }
        return gripPose(boss,partial,pose,boss.move(),age,bank);
    }

    LossaStroke mix(LossaStroke to, float t) {
        return new LossaStroke(Mth.lerp(t,bob,to.bob),phase,Mth.lerp(t,flow,to.flow),
                Mth.lerp(t,drive,to.drive),hand,body.mix(to.body,t),chest.mix(to.chest,t),head.mix(to.head,t),
                cast.mix(to.cast,t),counter.mix(to.counter,t),inside.mix(to.inside,t),outside.mix(to.outside,t));
    }

    private static LossaStroke gripPose(LossaGuardian boss, float partial, LossaStroke pose,
                                        Move move, float age, float bank) {
        int slot = boss.duoSlot();
        if (grip(move,age) <= 0 || slot < 0) return pose;
        // Match the rendered positions, including interpolation and local corrections near a diver.
        var id = boss.site.guardianId(1 - slot);
        for (var other : boss.level().getEntitiesOfClass(LossaGuardian.class, boss.getBoundingBox().inflate(2),
                e -> e.getUUID().equals(id) && e.isAlive() && e.move() == boss.move())) {
            return pose.join(move, age, other.getPosition(partial).subtract(boss.getPosition(partial)),
                    Mth.rotLerp(partial,boss.yRotO,boss.getYRot()), Mth.lerp(partial,boss.xRotO,boss.getXRot()), bank);
        }
        return pose;
    }

    static float gather(Move move, float age) {
        return LossaDuetClip.gather(move, age);
    }

    static float grip(Move move, float age) {
        return LossaDuetClip.grip(move, age);
    }

    // Two rigid links in the chest frame. Both palms choose the same point in
    // world space, even when the dancers' banks, elevations and yaw differ.
    LossaStroke join(Move move, float age, Vec3 delta, float facing, float tilt, float bank) {
        float weight = grip(move,age) * (1-Curve.ease((float)delta.length(),1.25f,1.83f));
        if (weight <= 0 || delta.horizontalDistanceSqr()<.01) return this;
        float rise = move == Move.PAS ? CLASP.at(age-(age<70 ? LossaDance.SWELL : LossaDance.CUT).impact())
                : .24f+.15f*Curve.hold(age,42,49,51,57);
        var goal = delta.scale(.5 + hand*LossaChoreography.transfer(move,age))
                .add(LossaDuet.across(delta).scale(.19 * hand))
                .add(0,rise - bob,0);
        float scale = 16 / SIZE;
        var local = goal.toVector3f().rotateY((facing-180)*Mth.DEG_TO_RAD)
                .rotateX(.22f*tilt*Mth.DEG_TO_RAD).rotateZ(-.32f*bank*Mth.DEG_TO_RAD)
                .mul(-scale,-scale,scale);
        chest.undo(body.undo(local)).add(-hand*SHOULDER,5,0);
        var solve=RigMotion.reach(ELBOW,WRIST+PALM,local.length());
        float bend=(float)solve.elbow(), swing=(float)solve.shoulder();
        float pitch=(float)Math.atan2(-Math.hypot(local.x,local.z),local.y);
        float yaw=(float)Math.atan2(-local.x,-local.z);
        var arm=new Arm(cast.shoulder.mix(new Joint(pitch+swing,yaw,0),weight),
                cast.elbow.mix(new Joint(-bend,0,0),weight),cast.wrist.mix(new Joint(0,0,0),weight));
        return new LossaStroke(bob,phase,flow,drive,hand,body,chest,head,arm,counter,inside,outside);
    }

    static LossaStroke sample(Move move, float age, int slot, float clock, float bank) {
        float phase = clock * Mth.TWO_PI / 50 + slot * Mth.PI;
        int hand = slot == 0 ? 1 : -1;
        float join = gather(move,age);
        float turn = LossaDuetClip.turn(move, age);
        float open = switch (move) {
            case WATER_BLADES -> Curve.hold(age, 2, 10, 37, 47);
            case SHORT_VOLLEY -> Curve.hold(age, 2, 10, 26, 36);
            case TAIL_SWEEP -> Curve.hold(age, 38, 52, 65, 78);
            case SPIRAL -> Curve.hold(age, 1, 15, 27, 46);
            default -> join + turn;
        };
        float spin = switch (move) {
            case TAIL_SWEEP -> SWEEP.at(age).turn() * -hand;
            case SPIRAL -> JET.at(age).turn();
            default -> 0;
        };
        float force = drive(move, age, slot);
        float lead = drive(move, age + 1.8f, slot), follow = drive(move, age - 1.65f, slot);
        float cast = LossaDance.paired(move) ? hand * force : force;
        float breath = Mth.sin(phase), sway = Mth.cos(phase);
        float reach = Mth.clamp(open, 0, 1);
        float rise = move == Move.SPIRAL ? reach : 0;
        float wave = move.blades()>0 ? -cast : cast;
        var root = new Joint(.04f * sway - .11f * lead, -.28f * lead,
                .06f * breath - bank * .004f + hand * .18f * turn);
        var torso = new Joint(.09f * breath - .12f * wave, -.35f * lead + .15f * sway,
                -.15f * force + .1f * hand * join);
        var head = new Joint(-.12f * breath + .18f * wave, .44f * lead - .2f * sway, .15f * force);
        // Hands gather in front, sweep through the strike plane and trail the shoulder.
        float spread = .57f + turn * .85f + .24f * sway - .55f * join;
        var main = new Arm(new Joint(-.45f - 1.01f * reach - .52f * wave - .78f * rise,
                        hand * (-spread + .53f * cast), -hand * (.42f + .34f * breath) * (1 - reach)),
                new Joint(-.54f + .42f * reach - .25f * follow, hand * (.38f * join + .24f * follow), -.13f * sway),
                new Joint(.28f * follow, -.34f * hand * follow, .21f * breath));
        var other = new Arm(new Joint(-.16f - .85f * join - .55f * turn - 1.63f * rise + .42f * wave,
                        hand * (.72f + .35f * turn), hand * (.82f + .46f * reach + .23f * sway)),
                new Joint(-.46f - .29f * breath + .23f * follow, .17f * hand, .13f * sway),
                new Joint(-.34f * follow, .14f * breath, -.32f * hand));
        var clip = LossaDuetClip.sample(move, age);
        float hold = clip.clasp();
        boolean leading = (move==Move.PAS && age<70) == (slot==0);
        float followTime = age - (leading ? 0 : 2.6f);
        float pull = Mth.sin(.29f * followTime);
        float bow = leading ? -.07f : .19f;
        root = root.mix(new Joint(-.08f + bow, .12f*hand*pull, -.16f*hand),hold);
        torso = torso.mix(new Joint(.05f, -.18f*hand, .08f*hand),hold);
        head = head.mix(new Joint(.06f - bow,.16f*hand,-.09f*hand),hold);
        float accent = .52f*pull;
        other = new Arm(other.shoulder.mix(new Joint(.18f, hand*.58f,
                hand*((leading ? 1.39f : 1.82f)+accent)),hold),
                other.elbow.mix(new Joint(-.44f+accent,0,0),hold),other.wrist);
        float bob = Mth.lerp(hold,.074f*breath+.13f*wave,.044f*pull);
        float step = Mth.lerp(hold,.43f*Mth.sin(phase-.6f)+.45f*lead+.5f*turn,
                hand*((leading ? .25f : .74f)+.17f*pull));
        if (move == Move.PAS) {
            float t = age - (age < 69 ? LossaDance.SWELL : LossaDance.CUT).impact();
            float mix = RigMotion.weight(t,-15,-9)*(1-RigMotion.weight(t,4,12));
            if (mix>0) {
                float cue = t - (leading ? 0 : 1.6f*(1-RigMotion.weight(t,-6,0)));
                float hips = HEAVE.at(cue+1.35f);
                float lift = HEAVE.at(cue);
                // Let the fabric and hair finish the wave after the hands have let go.
                force=Mth.lerp(mix,force,hand*RigMotion.follow(HEAVE,cue,2.4f,.24f));
                float wrist = RigMotion.follow(HEAVE,cue,1.05f,.24f);
                float push = OPEN.at(cue);
                float tilt = age<69 ? 1 : hand;
                bob = Mth.lerp(mix,bob,.15f*hips+.039f*pull+.044f*tilt*push);
                root = root.mix(new Joint(-.155f*hips+.08f*push,hand*(.08f*lift-.31f*push),
                        hand*(-.12f-.19f*push)+.09f*tilt*hips),mix);
                torso = torso.mix(new Joint(-.1f*lift,hand*(-.08f+.15f*lift),hand*(.1f-.14f*lift)),mix);
                head = head.mix(new Joint(.17f*lift-.09f,.13f*hand-.36f*hand*push,.08f*hand*lift),mix);
                main = main.mix(new Arm(new Joint(-1.43f-.65f*tilt*lift,hand*(.15f-1.31f*push),-.12f*hand*push),
                        new Joint(-.33f+.21f*push,.12f*hand*wrist,0),
                        new Joint(.27f*wrist,-.32f*hand*push,.14f*hand)),mix);
                other = other.mix(new Arm(new Joint(-1.24f-.82f*lift-.28f*tilt*push,
                        hand*(2.28f+.24f*push+.21f*lift),hand*(.11f+.18f*push)),
                        new Joint(-.29f-.12f*lift,.21f*hand*wrist,0),
                        new Joint(.32f*wrist,.21f*hand*push,-.2f*hand)),mix);
                step=Mth.lerp(mix,step,hand*((leading?.41f:.61f)+.34f*wrist-.22f*push));
            }
        }
        root=new Joint(root.x,root.y+hand*Mth.TWO_PI*spin,root.z);
        var base = new LossaStroke(bob,phase,reach,force,hand,root,torso,head,main,other,
                Leg.glide(hand,step,phase,reach), Leg.glide(-hand,step,phase,reach));
        return LossaChoreography.dance(base,move,age);
    }

    Vec3 palm(float facing, float tilt, float bank) {
        return socket(cast,hand,facing,tilt,bank);
    }

    Vec3 freePalm(float facing,float tilt,float bank) {
        return socket(counter,-hand,facing,tilt,bank);
    }

    private Vec3 socket(Arm arm,int side,float facing,float tilt,float bank) {
        var v = arm.wrist.apply(new Vector3f(0, PALM, 0));
        arm.elbow.apply(v.add(0, WRIST, 0));
        arm.shoulder.apply(v.add(0, ELBOW, 0));
        chest.apply(v.add(side * SHOULDER, -5, 0));
        float s = SIZE / 16;
        body.apply(v).mul(-s, -s, s).rotateZ(bank * .32f * Mth.DEG_TO_RAD)
                .rotateX(-tilt * .22f * Mth.DEG_TO_RAD).rotateY((180 - facing) * Mth.DEG_TO_RAD);
        return new Vec3(v).add(0, bob, 0);
    }

    static Vec3 release(LossaGuardian boss) {
        float bank = ((LossaMarlin)boss.behavior).bank(1);
        return sample(boss.move(), boss.elapsed(0), boss.duoSlot(), boss.level().getGameTime() % 1200, bank)
                .palm(boss.getYRot(), boss.getXRot(), bank).add(0, boss.getBbHeight() * .5, 0);
    }

    static Vec3 tip(LossaGuardian boss, float partial) {
        float facing = Mth.rotLerp(partial, boss.yRotO, boss.getYRot());
        float tilt = Mth.lerp(partial, boss.xRotO, boss.getXRot());
        return sample(boss, partial).palm(facing, tilt, ((LossaMarlin)boss.behavior).bank(partial))
                .add(0, boss.getBbHeight() * .5, 0);
    }
}

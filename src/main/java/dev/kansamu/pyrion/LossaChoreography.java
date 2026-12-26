package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import dev.kansamu.pyrion.LossaGuardian.Move;
import dev.kansamu.pyrion.LossaStroke.Arm;
import dev.kansamu.pyrion.LossaStroke.Joint;
import dev.kansamu.pyrion.LossaStroke.Leg;
import net.minecraft.util.Mth;

/** Partner work in the dancer's local frame. The shared hand is solved last by LossaStroke.join. */
final class LossaChoreography {
    private LossaChoreography() {}

    private enum Figure { OFFER, DIP, EXTEND, RISE, FOLD }
    private static final Leg POINT = new Leg(.09f,.08f,.09f,.99f);
    private static final Leg RETIRE = new Leg(-1.17f,.53f,1.74f,.82f);
    private static final Leg LUNGE = new Leg(-1.12f,.19f,1.27f,.38f);
    private static final Leg TRAIL = new Leg(.74f,.23f,.16f,1.02f);

    // Shift the clasp towards the dancer leaning away. Both partners sample the
    // same transfer regardless of local bank, actor tick order or camera side.
    static double transfer(Move move, float t) {
        if (move==Move.REPRISE) return .085*Curve.hold(t,37,45,51,59);
        if (move==Move.PAS) return .085*(Curve.hold(t,3,11,14,20)-Curve.hold(t,76,85,87,93));
        return 0;
    }

    static LossaStroke dance(LossaStroke pose, Move move, float t) {
        boolean first = pose.hand()>0;
        if (move == Move.REFLOW) return unload(pose,t);
        if (move == Move.PAS) {
            // The follower answers the invitation late. Both arrive on the same heave.
            pose = shape(pose,first ? Figure.OFFER : Figure.DIP,
                    Curve.hold(t,first?0:3,first?7:11,14,20));
            pose = shape(pose,first ? Figure.RISE : Figure.EXTEND,Curve.hold(t,27,36,41,50));
            // Two changes of support. The higher partner makes room for the lower line.
            pose = shape(pose,first ? Figure.EXTEND : Figure.FOLD,Curve.hold(t,42,51,56,64));
            pose = shape(pose,first ? Figure.FOLD : Figure.EXTEND,Curve.hold(t,58,66,71,80));
            pose = shape(pose,first ? Figure.DIP : Figure.OFFER,
                    Curve.hold(t,first?76:73,first?85:82,87,93));
            return shape(pose,first ? Figure.EXTEND : Figure.RISE,Curve.hold(t,98,104,106,112));
        }
        if (move==Move.REPRISE) {
            pose = shape(pose,first ? Figure.FOLD : Figure.RISE,Curve.hold(t,0,10,15,26));
            pose = shape(pose,first ? Figure.EXTEND : Figure.FOLD,Curve.hold(t,17,27,32,40));
            return shape(pose,first ? Figure.OFFER : Figure.DIP,Curve.hold(t,37,45,51,61));
        }
        // Give the free limbs a phrase in the recovery. Never move a blade's release socket.
        if (move==Move.TAIL_SWEEP) return shape(pose,Figure.FOLD,Curve.hold(t,1,16,23,38));
        if (move==Move.SPIRAL) return shape(pose,Figure.EXTEND,Curve.hold(t,29,41,48,62));
        if (move==Move.SHORT_VOLLEY) return shape(pose,Figure.FOLD,Curve.hold(t,32,41,49,66));
        if (move==Move.WATER_BLADES) return shape(pose,Figure.RISE,Curve.hold(t,43,51,55,64));
        return pose;
    }

    // Curl into the current, let the shoulders fall open together, then draw the
    // wrists back under the chest before the next invitation. Keep breathing in the hold.
    private static LossaStroke unload(LossaStroke pose, float age) {
        int h = pose.hand();
        float gather = Curve.hold(age,0,12,23,LossaDuetReflow.OPEN);
        pose = shape(pose,Figure.FOLD,gather);
        float weight = Curve.hold(age,24,LossaDuetReflow.OPEN,LossaDuetReflow.RELEASE,111);
        float breath = Mth.sin(age*.22f);
        float spread = 1.36f + .09f*breath + .28f*Curve.hold(age,34,46,48,58);
        var open = new LossaStroke(pose.bob()-.12f*weight,pose.phase(),Mth.lerp(weight,pose.flow(),.88f),
                -.32f*gather+.31f*weight*breath,h,
                pose.body().mix(new Joint(-.27f+.06f*breath,.09f*h,.08f*h),weight),
                pose.chest().mix(new Joint(-.13f,-.09f*h,-.06f*h),weight),
                pose.head().mix(new Joint(.55f-.05f*breath,.08f*h,0),weight),
                pose.cast().mix(reach(h,.14f,spread,-.18f),weight),
                pose.counter().mix(reach(-h,.22f,spread,-.23f),weight),
                pose.inside().mix(new Leg(-.48f,.23f,.96f,.65f),weight),
                pose.outside().mix(TRAIL,weight));
        return shape(open,h>0 ? Figure.OFFER : Figure.DIP,Curve.hold(age,100,115,118,Move.REFLOW.ticks));
    }

    private static LossaStroke shape(LossaStroke p, Figure figure, float weight) {
        if (weight<=0) return p;
        int h = p.hand();
        // The knees lead and the fingers arrive last. Separate easing keeps the
        // shoulders moving through the accents without sliding the planted palm.
        float hips = weight*(1.38f-.38f*weight), arm = weight*(.52f+.48f*weight);
        float up;
        Joint pelvis, chest, head;
        Arm near, free;
        Leg in, out;
        switch (figure) {
            case OFFER -> {
                up=.055f;
                pelvis=new Joint(.29f,-.16f*h,-.09f*h);
                chest=new Joint(.14f,.24f*h,.14f*h);
                head=new Joint(-.48f,-.14f*h,.05f*h);
                near=reach(h,-1.42f,.05f,-.34f);
                free=reach(-h,.5f,1.04f,-.27f);
                in=LUNGE; out=TRAIL;
            }
            case DIP -> {
                up=-.095f;
                pelvis=new Joint(-.52f,.06f*h,-.22f*h);
                chest=new Joint(.19f,-.12f*h,.03f*h);
                head=new Joint(-.28f,.15f*h,-.24f*h);
                near=reach(h,-1.9f,.05f,-.23f);
                free=reach(-h,.76f,2.45f,-.49f);
                in=new Leg(-.47f,.17f,.18f,.97f);
                out=new Leg(.46f,.29f,1.17f,.87f);
            }
            case EXTEND -> {
                up=.13f;
                pelvis=new Joint(.58f,-.23f*h,-.17f*h);
                chest=new Joint(.17f,.36f*h,.12f*h);
                head=new Joint(-.69f,-.21f*h,.05f*h);
                near=reach(h,-2.16f,.21f,-.13f);
                free=reach(-h,.83f,1.05f,-.26f);
                in=new Leg(-.72f,.07f,.21f,.91f);
                out=new Leg(.93f,.19f,.1f,1.05f);
            }
            case RISE -> {
                up=.31f;
                pelvis=new Joint(-.14f,.23f*h,.18f*h);
                chest=new Joint(-.21f,-.42f*h,-.26f*h);
                head=new Joint(.14f,.27f*h,.19f*h);
                near=reach(h,-1.19f,.52f,-.48f);
                free=reach(-h,-.69f,2.78f,-.38f);
                in=RETIRE; out=POINT;
            }
            case FOLD -> {
                up=-.29f;
                pelvis=new Joint(.29f,-.36f*h,-.28f*h);
                chest=new Joint(.39f,.19f*h,-.13f*h);
                head=new Joint(-.38f,.18f*h,.29f*h);
                near=reach(h,-.85f,.04f,-1.4f);
                free=reach(-h,-.19f,1.82f,-.42f);
                in=LUNGE; out=new Leg(.17f,.36f,1.14f,.92f);
            }
            default -> throw new AssertionError(figure);
        }
        return new LossaStroke(Mth.lerp(hips,p.bob(),up),p.phase(),p.flow(),p.drive(),h,
                p.body().mix(pelvis,hips),p.chest().mix(chest,weight),p.head().mix(head,arm),
                p.cast().mix(near,weight),p.counter().mix(free,arm),
                p.inside().mix(in,hips),p.outside().mix(out,weight));
    }

    private static Arm reach(int side, float pitch, float arc, float elbow) {
        return new Arm(new Joint(pitch,-.08f*side,-side*arc),new Joint(elbow,0,side*.11f),
                new Joint(.21f,.17f*side,-.28f*side));
    }
}

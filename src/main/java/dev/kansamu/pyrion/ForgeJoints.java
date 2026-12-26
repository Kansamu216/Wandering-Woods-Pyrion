package dev.kansamu.pyrion;

import dev.kansamu.boss.BodyMotion;
import dev.kansamu.boss.Curve;
import dev.kansamu.boss.RigMotion;

/** Leg geometry in model units. The ankle target is in the unrotated pelvis frame. */
final class ForgeJoints {
    static final float THIGH = 11;
    static final float SHIN = 10;
    private static final float MAX_TRAVEL = 2.6f;
    private static final Curve.Track BOUNCE=new Curve.Track(0,0, .38f,0, 1.8f,1, 3.45f,.035f, 4.6f,.23f, 6.8f,0);

    static float rebound(float offset) { return BOUNCE.at(offset); }

    // Support points of the guard, stepped edge and raised point in grip space.
    // X runs along the blade. Roll projects its thickness onto the floor normal.
    static float bladeFloor(float height, float upY, float upZ) {
        float limit=limit(height,9,-7*Math.abs(upY)-3*Math.abs(upZ));
        for (int i=0;i<7;i++) {
            float centre=i<4 ? 0 : (i-3)*(i-3)*.55f;
            float half=i<5 ? 4 : 4-(i-4)*1.2f;
            float y=upY>=0 ? centre-half-1.65f : centre+half+.3f;
            limit=Math.max(limit,limit(height,15+6*i,y*upY-1.65f*Math.abs(upZ)));
        }
        float tip=(upY>=0 ? 4 : 7)*upY-Math.abs(upZ);
        return Math.max(limit,limit(height,54,tip));
    }

    // Solve x*sin(pitch)+y*cos(pitch) = -height on the downward arc.
    static float limit(float height, float x, float y) {
        if (height>=Math.hypot(x,y)) return -(float)Math.PI/2;
        return (float)(-Math.asin(height/Math.hypot(x,y))-Math.atan2(y,x));
    }

    record Leg(float x, float y, float z, float spread, float hip, float knee, float extension) {}
    record Ankle(float height, float forward) {}

    // Transform the ankle around the lowest sole edge in local boot space.
    // The heel touches down first, the toe stays put as the heel lifts.
    static Ankle roll(float pitch) {
        double edge=pitch>0 ? 9.1 : -5.2;
        double sin=Math.sin(pitch), cos=Math.cos(pitch);
        return new Ankle((float)(4.1*cos+edge*sin),(float)(4.1*sin+edge*(1-cos)));
    }

    record Step(float x, float z, float lift, float pitch) {
        static final Step REST=new Step(0,0,0,0);
    }
    private static Step stride(WardenMove move, float time, float reach, int side, int lead, int start, int end) {
        if (time<=start || time>=end) return Step.REST;
        // Each foot owns half of the travel interval. Blend out the remaining
        // displacement in pelvis space while the supporting foot stays down.
        float half=(start+end)*.5f;
        float u=side==lead ? Curve.ease(time,start,half) : Curve.ease(time,half,end);
        float dx=move.lateral(end)-move.lateral(start);
        float dz=move.advance(end,reach)-move.advance(start,reach);
        float x=move.lateral(start)+u*dx-move.lateral(time);
        float z=move.advance(start,reach)+u*dz-move.advance(time,reach);
        float strength=Math.min(1,(float)Math.hypot(dx,dz)*2.5f);
        float swing=4*u*(1-u)*strength;
        return new Step(16*x,16*z,3.55f*swing,.32f*swing*(1-2*u));
    }

    static Step step(WardenMove move, float t, float reach, int side) {
        if (t<=8 && (move.rising() || move==WardenMove.QUICK || move==WardenMove.CROSS
                || move==WardenMove.CROSS_LOW || move==WardenMove.CROSS_THRUST || move==WardenMove.FLURRY))
            return stride(move,t,reach,side,1,1,8);
        return switch (move) {
            case CHASE -> stride(move,t,reach,side,1,3,11);
            case DELAY -> stride(move,t,reach,side,-1,14,21);
            case CROSS -> stride(move,t,reach,side,1,20,30);
            case CROSS_LOW -> stride(move,t,reach,side,-1,20,26);
            case CROSS_THRUST -> stride(move,t,reach,side,1,23,31);
            case RUSH, RUSH_THRUST -> {
                if (t<30) yield stride(move,t,reach,side,-1,23,28);
                yield move==WardenMove.RUSH ? stride(move,t,reach,side,1,39,49) : stride(move,t,reach,side,1,40,48);
            }
            case TEMPER -> t<30 ? stride(move,t,reach,side,-1,17,25) : stride(move,t,reach,side,1,34,43);
            case FLURRY -> t<30 ? stride(move,t,reach,side,-1,16,23) : stride(move,t,reach,side,1,34,50);
            case SKIM_RETURN -> stride(move,t,reach,side,-1,28,39);
            default -> Step.REST;
        };
    }

    // Lower the frame before a supporting leg hits the telescopic stop.
    static float minimumSink(int side,float yaw,float bank,BodyMotion.Foot foot,float x,float z) {
        var ankle=roll(foot.pitch());
        double socket=6*side*Math.cos(bank)+5*Math.sin(bank);
        double dx=foot.x()-x+ankle.forward()*Math.sin(foot.yaw())-socket*Math.cos(yaw);
        double dz=foot.z()-z+ankle.forward()*Math.cos(foot.yaw())+socket*Math.sin(yaw);
        double length=THIGH+SHIN+MAX_TRAVEL-.2;
        double dy=Math.sqrt(Math.max(0,length*length-dx*dx-dz*dz));
        double hip=30+6*side*Math.sin(bank)-5*Math.cos(bank);
        return (float)Math.clamp(hip-ankle.height()-foot.lift()-dy,0,9)*foot.load();
    }

    static Leg solve(int side, float yaw, float bank, float footX, float footY, float footZ) {
        // Rotate the socket with the belt, not the planted foot.
        double socket = 6*side*Math.cos(bank) + 5*Math.sin(bank);
        double x = socket*Math.cos(yaw);
        double y = 6*side*Math.sin(bank) - 5*Math.cos(bank);
        double z = -socket*Math.sin(yaw);
        double lateral = footX-x;
        double height = Math.max(2,y-footY);
        double forward = footZ-z;
        double radius = Math.sqrt(Math.max(0,Math.pow(THIGH+SHIN+MAX_TRAVEL-.14,2)-height*height));
        double reach = Math.hypot(lateral,forward);
        if (reach>radius) {
            lateral *= radius/reach;
            forward *= radius/reach;
        }
        double vertical = Math.hypot(height,lateral);
        double distance = Math.hypot(vertical,forward);
        // An eased slide takes the load before the knee would lock straight.
        double excess = distance-(THIGH+SHIN-.45);
        double slide = Math.clamp(.5*(excess+Math.sqrt(excess*excess+.09)),0,MAX_TRAVEL);
        double lower = SHIN+slide;
        var leg = RigMotion.reach(THIGH,lower,distance);
        double knee = leg.elbow();
        double hip = -Math.atan2(forward,vertical)-leg.shoulder();
        return new Leg((float)x,(float)y,(float)z,(float)Math.atan2(lateral,height),(float)hip,(float)knee,(float)slide);
    }
}

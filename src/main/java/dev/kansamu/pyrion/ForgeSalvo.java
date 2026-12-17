package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import java.util.ArrayList;
import java.util.List;

/** The forge floor is the reference frame, even when the golem is against a wall. */
final class ForgeSalvo {
    static final int FLIGHT = 32;
    static final int FUSE = 4;
    static final int PERIOD = 21;
    static final int FIRST_LAUNCH = 18;
    static final int FIRST_BLAST = FIRST_LAUNCH + FLIGHT + FUSE;
    static final float RADIUS = 2.95f;
    static final int PRIME = 10;
    static final int BURN = 13;
    static final int LIFE = 34;
    static final float TURN = .053f;
    record Landing(float x, float z) {}

    private static final List<List<Landing>> WAVES = List.of(
            rings(0, 1, 0, 6, 6, 12, 13),
            rings(.34, 4, 3.7, 10, 9.4, 16, 17),
            rings(.79, 1, 0, 7, 6.3, 13, 13.4));

    private static List<Landing> rings(double rotation, double... bands) {
        var sites = new ArrayList<Landing>();
        for (int band = 0; band < bands.length; band += 2) {
            int count = (int)bands[band];
            double radius = bands[band + 1];
            for (int n = 0; n < count; n++) {
                double angle = rotation + .17 * band + 2 * Math.PI * n / count;
                sites.add(new Landing((float)(radius * Math.sin(angle)), (float)(radius * Math.cos(angle))));
            }
        }
        return List.copyOf(sites);
    }

    static List<Landing> wave(int pulse) { return WAVES.get(pulse); }

    static boolean hits(int pulse, double x, double y, double z) {
        return hits(wave(pulse),x,y,z);
    }

    static boolean hits(List<Landing> sites,double x,double y,double z) {
        if (Math.abs(y) > 2.6) return false;
        for (var site : sites) {
            double dx = x - site.x(), dz = z - site.z();
            if (dx * dx + dz * dz <= RADIUS * RADIUS) return true;
        }
        return false;
    }

    static List<Landing> aimedWave(int pulse,float x,float z) {
        var sites=wave(pulse);
        if (hits(sites,x,0,z)) return sites;
        var aimed=new ArrayList<>(sites);
        aimed.add(new Landing(x,z));
        return List.copyOf(aimed);
    }

    static boolean canPrime(WardenMove move,int age,double range) {
        if (range<4.5 || range>20 || age<2 || age+PRIME>=move.duration()) return false;
        if (!(move.rushing() || move==WardenMove.REACH || move==WardenMove.ECLIPSE
                || move==WardenMove.TEMPER || move==WardenMove.FLURRY)) return false;
        int arrival=age+PRIME+(int)Math.round(range/.72);
        for (var beat:move.combo.beats()) {
            if (Math.abs(beat.cue().impact()-arrival)<10) return false;
        }
        return true;
    }

    // Opposite ports fire in pairs. Recover the stagger during the coast so
    // every tip still touches its own floor coordinate on the same server tick.
    static float flightTime(float age, int index) {
        float delay = (index / 2) * .34f;
        return age - delay * (1-Curve.ease(age,delay+2,23));
    }

    // Contact is an intermediate key. The nose carries speed into the floor,
    // rebounds a short distance, then seats itself during the fuse interval.
    private static final Curve.Track DROP = new Curve.Track(0,3.04f, 2,3.88f, 5,5.14f, 9,5.84f,
            16,4.72f, 20,4.38f, 24,4.53f, 26,4.42f, 28,3.87f, 30,2.53f, 31,1.43f,
            FLIGHT,0, FLIGHT+.52f,-.36f, FLIGHT+1.55f,-.2f, FLIGHT+FUSE,-.31f);
    private static final Curve.Track TURN_DOWN = new Curve.Track(0,-1.54f, 3,-.64f, 8,-.07f,
            12,.23f, 15,.63f, 18,1.36f, 20,1.66f, 23,1.55f, 26,(float)Math.PI/2);
    static float progress(float flight) { return Curve.ease(flight,0,18); }
    static float height(float flight) { return DROP.at(flight); }
    static float pitch(float time, double distance) {
        // Short arcs leave the rack more steeply. Blend out the tangent
        // before the horizontal speed reaches zero at the top of the dive.
        double rise = height(time+.3f)-height(time-.3f);
        double run = Math.max(2,distance)*(progress(time+.3f)-progress(time-.3f));
        float tangent = (float)-Math.atan2(rise,run);
        float bank = Curve.hold(time,0,3,10,16);
        float tilt = TURN_DOWN.at(time);
        return tilt + (tangent-tilt)*bank;
    }

    /** Once the fuse locks, even a retreat cannot restart steering. */
    record Guidance(float yaw, boolean locked) {
        Guidance steer(int flight, double dx, double dz) {
            double error = Math.IEEEremainder(Math.atan2(dx,dz) - yaw, 2*Math.PI);
            if (locked || flight>=BURN || dx*dx+dz*dz<=16 || Math.abs(error)>Math.PI/2)
                return new Guidance(yaw, true);
            return new Guidance(yaw + (float)Math.clamp(error, -TURN, TURN), false);
        }
    }
}

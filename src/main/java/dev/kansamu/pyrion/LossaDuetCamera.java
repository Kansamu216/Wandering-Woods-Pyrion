package dev.kansamu.pyrion;

import dev.kansamu.boss.Curve;
import dev.kansamu.pyrion.LossaGuardian.Move;
import net.minecraft.util.Mth;

/** Small, beat-locked camera accents for the shared marlin choreography. */
final class LossaDuetCamera {
    private static final LossaDuetCamera STILL = new LossaDuetCamera();
    private float pitch, roll;
    private LossaDuetCamera() {}

    float pitch() { return pitch; }
    float roll() { return roll; }

    static LossaDuetCamera sample(Move move, int slot, float age, float distance, float radius, float scale) {
        // A paired cue is shared. After separation each lane owns its own accents, even after a swap.
        if (scale <= 0 || (LossaDance.paired(move) && slot != 0)) return STILL;
        float proximity = 1 - Curve.ease(distance, 5, radius + 7);
        if (proximity <= .01f) return STILL;
        var motion = new LossaDuetCamera();
        var clip = LossaDuetClip.sample(move, age);
        motion.beat(move, age, proximity * scale * (.84f + .16f * clip.emphasis()));
        // Settle during contact so the handhold remains stable at close range.
        motion.roll *= 1 - .42f*clip.clasp();
        motion.roll += .035f * clip.release() * proximity * scale;
        return motion;
    }

    private void beat(Move move, float age, float strength) {
        switch (move) {
            case PAS -> {
                // Take a breath before the lift. Keep the camera steady during the fast turns.
                pitch -= strength * .12f * Curve.hold(age, 8, 20, 21, 25);
                pulse(age, LossaDance.SWELL.impact(), 10, .61f * strength, .16f);
                pulse(age, LossaDance.TURN.impact(), 8, .18f * strength, -.48f);
                pulse(age, LossaDance.TURN_AGAIN.impact(), 8, .18f * strength, .48f);
                roll -= .16f * strength * Curve.hold(age, 80, 92, 94, 100);
                pulse(age, LossaDance.CUT.impact(), 11, .69f * strength, .69f);
            }
            case REPRISE -> {
                pitch -= .13f * strength * Curve.hold(age, 9, 27, 29, 33);
                pulse(age, LossaDance.RETURN.impact(), 12, .41f * strength, -.31f);
            }
            case SPIRAL -> {
                for (int i = 0; i < LossaJets.COUNT; i++)
                    pulse(age, LossaJets.RISE + i * 4, 7, .075f * strength, .2f);
                pulse(age, LossaJets.BURST, 10, .23f * strength, -.22f);
            }
            case WATER_BLADES, SHORT_VOLLEY -> {
                for (int i = 0; i < move.blades(); i++)
                    pulse(age, LossaDuet.fire(i), 7, (.10f + .035f * i) * strength, -.32f);
            }
            case TAIL_SWEEP -> pulse(age, LossaDuet.SWING, 10, .46f * strength, .62f);
            default -> { }
        }
    }

    // A single push and a softer settle. Zero slope at both ends, independent of framerate.
    private void pulse(float age, int impact, float duration, float strength, float bank) {
        float t = (age - impact) / duration;
        if (t <= 0 || t >= 1) return;
        float push = Curve.hold(t, 0, .16f, .16f, .54f);
        float settle = Curve.hold(t, .36f, .62f, .62f, 1);
        pitch += strength * (push - .23f * settle);
        roll += strength * bank * (Curve.hold(t, 0, .25f, .25f, .78f) - .12f * settle);
    }
}

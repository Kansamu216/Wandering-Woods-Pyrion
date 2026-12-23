package dev.kansamu.pyrion;

import net.minecraft.world.phys.Vec3;

/** Equal-distance samples of the head's actual world path, including clipped movement.
 *  A stopped head adds no samples. A surge may pass several samples in one tick. */
final class LossaEelWake {
    private static final double STEP = LossaEel.PITCH / 4;
    private final Vec3[] history = new Vec3[4 * LossaEel.LINKS + 6];
    private int front;
    private double rest;
    private Vec3 last;

    void advance(Vec3 head, Vec3 backwards, boolean reset) {
        if (reset || last == null) {
            front = 0;
            rest = 0;
            for (int i = 0; i < history.length; i++) history[i] = head.add(backwards.scale(i * STEP));
        } else {
            var delta = head.subtract(last);
            double travel = delta.length();
            for (double distance = STEP - rest; distance <= travel; distance += STEP) {
                front = Math.floorMod(front - 1, history.length);
                history[front] = last.add(delta.scale(distance / travel));
            }
            rest = (rest + travel) % STEP;
        }
        last = head;
    }

    private Vec3 at(int offset) {
        return history[(front + offset) % history.length];
    }

    // Cubic B-spline rounds the corners between the fixed-distance samples.
    Vec3 behind(int joint) {
        int i = 4 * (joint + 1) - 1;
        double a = rest / STEP, b = 1 - a;
        return at(i - 1).scale(a * a * a / 6)
                .add(at(i).scale((4 - 6 * b * b + 3 * b * b * b) / 6))
                .add(at(i + 1).scale((4 - 6 * a * a + 3 * a * a * a) / 6))
                .add(at(i + 2).scale(b * b * b / 6));
    }
}

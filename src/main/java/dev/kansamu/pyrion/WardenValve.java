package dev.kansamu.pyrion;

import dev.kansamu.boss.Encounter;

import static dev.kansamu.pyrion.WardenMove.*;

/** The plate belongs to one operator for consecutive server ticks of one infusion. */
final class WardenValve {
    private int operator = -1;
    private int held;
    private long lastTick = Long.MIN_VALUE;

    boolean operating(int player) { return operator == player; }
    int held() { return held; }

    void reset() {
        operator = -1;
        held = 0;
        lastTick = Long.MIN_VALUE;
    }

    boolean sample(Encounter<WardenMove> fight, long tick, int player) {
        var cast = fight.frame();
        long age = tick - cast.start();
        if (cast.move() != INFUSE || age < 0 || age >= IGNITION || tick <= lastTick) return false;
        boolean continued = operator == player && tick == lastTick + 1 && age > 0;
        lastTick = tick;
        operator = player;
        held = player == -1 ? 0 : continued ? held + 1 : 1;
        return held == ForgeCourt.HOLD_TICKS && fight.interrupt(cast, tick, VALVE_BREAK);
    }

    boolean canFinish(int age) {
        return held + IGNITION - age - 1 >= ForgeCourt.HOLD_TICKS;
    }
}

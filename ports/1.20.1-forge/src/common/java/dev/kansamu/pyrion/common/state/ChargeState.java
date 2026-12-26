package dev.kansamu.pyrion.common.state;

/** Loader-neutral state for a chargeable item. */
public record ChargeState(int amount, int capacity, boolean reinforced, long lastPulse) {
    public static final long NO_PULSE = -1L;

    public ChargeState {
        capacity = Math.max(0, capacity);
        amount = Math.max(0, Math.min(amount, capacity));
    }

    public boolean hasCharge(int cost) {
        return cost > 0 && amount >= cost;
    }

    public int freeCapacity() {
        return capacity - amount;
    }
}

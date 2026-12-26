package dev.kansamu.pyrion.common.state;

/** Pure charge transitions shared by item interaction, machines and HUD code. */
public final class ChargeRules {
    private ChargeRules() {
    }

    public static ChargeState refill(ChargeState current, int amount) {
        if (amount <= 0) {
            return current;
        }
        return new ChargeState(
                current.amount() + Math.min(amount, current.freeCapacity()),
                current.capacity(),
                current.reinforced(),
                current.lastPulse());
    }

    public static ChargeState spend(ChargeState current, int cost, long tick) {
        if (!current.hasCharge(cost)) {
            return current;
        }
        return new ChargeState(
                current.amount() - cost,
                current.capacity(),
                current.reinforced(),
                tick);
    }

    public static ChargeState reinforce(ChargeState current, int reinforcedCapacity) {
        int capacity = Math.max(current.capacity(), reinforcedCapacity);
        return new ChargeState(current.amount(), capacity, true, current.lastPulse());
    }
}

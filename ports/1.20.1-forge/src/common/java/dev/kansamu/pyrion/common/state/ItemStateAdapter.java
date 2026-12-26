package dev.kansamu.pyrion.common.state;

/**
 * Platform boundary for state stored on an item.
 *
 * <p>The shared layer sees a value object. Forge and NeoForge can choose NBT or
 * data components without leaking those APIs into the rules.</p>
 */
public interface ItemStateAdapter<S> {
    ChargeState read(S stack, int baseCapacity);

    void write(S stack, ChargeState state);
}

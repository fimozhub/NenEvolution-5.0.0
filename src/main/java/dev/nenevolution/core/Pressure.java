package dev.nenevolution.core;

/** How hard an angry aura user presses on someone nearby. */
public final class Pressure {
    private Pressure() {}

    public static final double RANGE = 12;

    /** 0 none, 1 uneasy, 2 suppressed, 3 crushed. */
    public static int tier(int otherPower, int ownPower, Nen.Mode ownMode, double distance) {
        if (distance > RANGE) return 0;
        int defence = ownMode == Nen.Mode.REN ? 35 : ownMode == Nen.Mode.TEN ? 20 : 0;
        double difference = otherPower * (1 - 0.4 * distance / RANGE) - ownPower - defence;
        return difference >= 55 ? 3 : difference >= 30 ? 2 : difference > 0 ? 1 : 0;
    }
}

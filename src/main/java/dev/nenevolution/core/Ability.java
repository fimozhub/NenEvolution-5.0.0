package dev.nenevolution.core;

/** Hatsu techniques: one basic per category, then signature ones learned in a duel. Times are in ticks. */
public enum Ability {
    FIST(NenType.ENHANCEMENT, 20, 16, 28, 60),
    BOLT(NenType.TRANSMUTATION, 25, 10, 22, 80),
    ORB(NenType.EMISSION, 15, 12, 30, 40),
    CHAIN(NenType.CONJURATION, 30, 10, 70, 140),
    THREADS(NenType.MANIPULATION, 25, 10, 60, 140),
    DRAIN(NenType.SPECIALIZATION, 30, 14, 40, 160),
    JAJANKEN(NenType.ENHANCEMENT, 45, 34, 30, 140),
    NARUKAMI(NenType.TRANSMUTATION, 40, 16, 30, 160),
    GUM(NenType.TRANSMUTATION, 25, 10, 40, 100);

    public final NenType type;
    public final int cost, windup, duration, cooldown;

    Ability(NenType type, int cost, int windup, int duration, int cooldown) {
        this.type = type;
        this.cost = cost;
        this.windup = windup;
        this.duration = duration;
        this.cooldown = cooldown;
    }

    /** Signature techniques must be won from their owner first. */
    public boolean signature() {
        return ordinal() >= JAJANKEN.ordinal();
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Position of each category (in enum order) on the affinity hexagon. */
    private static final int[] RING = {0, 1, 5, 2, 4, 3};

    /** 1.0, 0.8, 0.6 or 0.4 by distance on the hexagon; Specialization is closed to everyone else. */
    public static double affinity(NenType own, NenType wanted) {
        if (wanted == NenType.SPECIALIZATION && own != NenType.SPECIALIZATION) return 0;
        int d = Math.abs(RING[own.ordinal()] - RING[wanted.ordinal()]);
        return 1 - 0.2 * Math.min(d, 6 - d);
    }
}

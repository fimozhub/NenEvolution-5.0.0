package dev.nenevolution.core;

/** Martial arts. One is practised at a time; each grows with use. */
public enum Art {
    BRAWL(2.0, 60, 0), BOXING(2.0, 80, 0), KARATE(3.0, 100, 0), ASSASSIN(2.5, 160, 10), SHINGEN(2.5, 120, 0);

    /** Extra bare-handed damage and the pause between special moves in ticks. */
    public final double bonus;
    public final int cooldown;
    /** Character level needed to start. */
    public final int level;

    Art(double bonus, int cooldown, int level) {
        this.bonus = bonus;
        this.cooldown = cooldown;
        this.level = level;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}

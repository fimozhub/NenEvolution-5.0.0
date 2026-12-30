package dev.nenevolution.core;

/** Level, attribute points and masteries. Pure Java. */
public final class Progress {
    public static final int MAX_LEVEL = 100, CAP = 100, POINTS_PER_LEVEL = 5;
    public static final int STRENGTH = 0, SPEED = 1, VITALITY = 2, VOLUME = 3, MASTERY = 4, STATS = MASTERY + 6;

    public int level = 1, xp, points;
    /** Strength, speed, vitality, aura volume, then mastery of the six categories. */
    public final int[] stats = new int[STATS];
    /** Practice collected towards the next point of each mastery. */
    public final int[] practice = new int[6];
    public final int[] art = new int[Art.values().length];
    public final int[] artPractice = new int[Art.values().length];

    public int xpNeeded() {
        return 20 + level * 8;
    }

    /** Returns how many levels were gained. */
    public int addXp(int amount) {
        if (level >= MAX_LEVEL || amount <= 0) return 0;
        xp += amount;
        int gained = 0;
        while (level < MAX_LEVEL && xp >= xpNeeded()) {
            xp -= xpNeeded();
            level++;
            points += POINTS_PER_LEVEL;
            gained++;
        }
        if (level >= MAX_LEVEL) xp = 0;
        return gained;
    }

    public boolean spend(int stat, int amount) {
        if (stat < 0 || stat >= STATS) return false;
        int n = Math.min(Math.min(amount, points), CAP - stats[stat]);
        if (n <= 0) return false;
        stats[stat] += n;
        points -= n;
        return true;
    }

    /** Mastery also grows by using a category. */
    public void train(int type, int amount) {
        if (type < 0 || type >= 6) return;
        practice[type] += amount;
        while (stats[MASTERY + type] < CAP && practice[type] >= 10 + stats[MASTERY + type]) {
            practice[type] -= 10 + stats[MASTERY + type];
            stats[MASTERY + type]++;
        }
    }

    public void trainArt(Art a, int amount) {
        int i = a.ordinal();
        artPractice[i] += amount;
        while (art[i] < CAP && artPractice[i] >= 5 + art[i] / 2) {
            artPractice[i] -= 5 + art[i] / 2;
            art[i]++;
        }
    }

    public int mastery(int type) {
        return type < 0 || type >= 6 ? 0 : stats[MASTERY + type];
    }

    public double maxAura() {
        return 100 + 9 * stats[VOLUME];
    }

    public double meleeMultiplier() {
        return 1 + 0.01 * stats[STRENGTH];
    }

    public double speedBonus() {
        return 0.004 * stats[SPEED];
    }

    public double healthBonus() {
        return 2 * (stats[VITALITY] / 5);
    }

    /** Size of the aura in percent: grows with own-category mastery, volume and level. */
    public int auraSize(int type) {
        return (int) Math.round(100 + 0.8 * mastery(type) + 0.3 * stats[VOLUME] + 0.2 * (level - 1));
    }
}

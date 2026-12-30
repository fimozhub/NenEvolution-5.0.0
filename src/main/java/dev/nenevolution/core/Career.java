package dev.nenevolution.core;

/** Hunter Exam, license, money and the Heavens Arena. Pure Java. */
public final class Career {
    public static final int NOT_STARTED = 0, RUN = 1, HUNT = 2, DUEL = 3, LICENSED = 4;
    public static final int RUN_BLOCKS = 500, HUNT_KILLS = 5, TOP_FLOOR = 200;

    public int exam, kills, floor = 1;
    public double run;
    public long jenny;

    public void startExam() {
        if (exam == NOT_STARTED) exam = RUN;
    }

    /** Returns true when this step finished the running phase. */
    public boolean sprinted(double blocks) {
        // Ignore teleports.
        if (exam != RUN || blocks > 2) return false;
        run += blocks;
        if (run < RUN_BLOCKS) return false;
        exam = HUNT;
        return true;
    }

    /** Returns true when this kill finished the hunting phase. */
    public boolean killedMonster() {
        if (exam != HUNT || ++kills < HUNT_KILLS) return false;
        exam = DUEL;
        return true;
    }

    public boolean passDuel() {
        if (exam != DUEL) return false;
        exam = LICENSED;
        jenny += 50_000;
        return true;
    }

    /** A win in the arena. Returns the prize. */
    public long winArena() {
        long prize = floor >= TOP_FLOOR ? 100_000 : 100L * floor;
        floor = Math.min(TOP_FLOOR, floor < 20 ? 20 : floor + 20);
        jenny += prize;
        return prize;
    }
}

package dev.nenevolution;

import java.util.HashMap;
import java.util.Map;

/** What the server last told this client. Holds no client-only classes. */
public final class ClientState {
    private ClientState() {}

    /** Entity id to Mode ordinal, for drawing other players' aura. */
    public static final Map<Integer, Integer> MODES = new HashMap<>();
    /** Entity id to the flags of the State packet. */
    public static final Map<Integer, Integer> FLAGS = new HashMap<>();
    /** Caster entity id to the technique it is performing. */
    public static final Map<Integer, Casting> CASTS = new HashMap<>();
    /** Caster entity id to the martial special move it is performing. */
    public static final Map<Integer, Casting> SPECIALS = new HashMap<>();
    /** Player entity id to its latest En; targetId holds the radius. */
    public static final Map<Integer, Casting> ENS = new HashMap<>();
    /** Positions in the character sheet. STATS takes Progress.STATS places, ARTS one per art. */
    public static final int LEVEL = 0, XP = 1, XP_NEEDED = 2, POINTS = 3, STATS = 4, ARTS = 14, ART = 19,
            UNLOCKED = 20, MAX_AURA = 21, AURA = 22, TYPE = 23, SHEET_SIZE = 24;
    public static final int[] SHEET = new int[SHEET_SIZE];
    public static int stage, mode, progress, aura = 100, selected, pressure;
    public static boolean lesson, combat, meditating;

    public record Casting(int ability, int targetId, long start) {}

    static void accept(Net.State s, boolean self) {
        MODES.put(s.entityId(), s.mode());
        FLAGS.put(s.entityId(), s.flags());
        if (self) {
            stage = s.stage();
            mode = s.mode();
            progress = s.progress();
            aura = s.aura();
            lesson = (s.flags() & 1) != 0;
            combat = (s.flags() & 2) != 0;
            meditating = (s.flags() & 4) != 0;
            selected = (s.flags() >> 6) & 15;
            pressure = (s.flags() >> 10) & 3;
        }
    }

    static void accept(Net.Cast c, long time) {
        if (c.ability() == Net.CAST_EN) {
            ENS.put(c.casterId(), new Casting(0, c.targetId(), time));
        } else if (c.ability() >= Net.CAST_ART && c.ability() < Net.CAST_EN) {
            SPECIALS.put(c.casterId(), new Casting(c.ability() - Net.CAST_ART, c.targetId(), time));
        } else {
            CASTS.put(c.casterId(), new Casting(c.ability(), c.targetId(), time));
        }
    }

    static void accept(Net.Sheet s) {
        for (int i = 0; i < SHEET_SIZE && i < s.values().size(); i++) SHEET[i] = s.values().get(i);
    }

    /** How large the aura is drawn: 1 is the starting size. */
    public static float auraSize(int entityId) {
        int extra = (FLAGS.getOrDefault(entityId, 0) >> 12) & 255;
        return 1 + Math.min(1.3f, extra / 100f);
    }

    /** Ordinal of the player's martial art. */
    public static int art(int entityId) {
        return (FLAGS.getOrDefault(entityId, 0) >> 20) & 7;
    }

    public static int type(int entityId) {
        return ((FLAGS.getOrDefault(entityId, 0) >> 3) & 7) - 1;
    }

    public static boolean combat(int entityId) {
        return (FLAGS.getOrDefault(entityId, 0) & 2) != 0;
    }

    public static boolean meditating(int entityId) {
        return (FLAGS.getOrDefault(entityId, 0) & 4) != 0;
    }

    public static void clear() {
        MODES.clear();
        FLAGS.clear();
        CASTS.clear();
        SPECIALS.clear();
        ENS.clear();
        java.util.Arrays.fill(SHEET, 0);
        stage = mode = progress = selected = pressure = 0;
        aura = 100;
        lesson = combat = meditating = false;
    }
}

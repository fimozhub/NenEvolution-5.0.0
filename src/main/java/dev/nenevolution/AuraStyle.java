package dev.nenevolution;

import dev.nenevolution.core.NenType;

/** How one kind of aura looks: flame color, highlight color and an extra effect. */
public record AuraStyle(int color, int light, Effect effect) {
    public enum Effect { NONE, SPARKS, LIGHTNING, ORBS, CHAINS, THREADS, DARK }

    public static final AuraStyle PLAIN = new AuraStyle(0xEBF0FF, 0xFFFFFF, Effect.NONE);

    public static AuraStyle of(NenType type) {
        return switch (type) {
            case ENHANCEMENT -> new AuraStyle(0xFFCD3C, 0xFFF3B0, Effect.SPARKS);
            case TRANSMUTATION -> new AuraStyle(0x6EBEFF, 0xE8F6FF, Effect.LIGHTNING);
            case EMISSION -> new AuraStyle(0xFF9030, 0xFFE0B0, Effect.ORBS);
            case CONJURATION -> new AuraStyle(0x50DC96, 0xD8FFE8, Effect.CHAINS);
            case MANIPULATION -> new AuraStyle(0x40D0D8, 0xD0FFFF, Effect.THREADS);
            case SPECIALIZATION -> new AuraStyle(0xA03CDC, 0xF0C8FF, Effect.DARK);
        };
    }

    public static AuraStyle of(Persona persona) {
        return switch (persona) {
            case WING, EXAMINER, RECEPTIONIST, FIGHTER -> PLAIN;
            case GON -> of(NenType.ENHANCEMENT);
            case KILLUA -> of(NenType.TRANSMUTATION);
            case KURAPIKA -> new AuraStyle(0xD81E30, 0xFFB4B4, Effect.CHAINS);
            case LEORIO -> of(NenType.EMISSION);
            case HISOKA -> new AuraStyle(0xFF50AA, 0xFFD0E8, Effect.THREADS);
            case BISCUIT -> new AuraStyle(0xFF9CC8, 0xFFFFFF, Effect.SPARKS);
            case CHROLLO -> new AuraStyle(0x5A2C9C, 0xC8A8FF, Effect.DARK);
            case FEITAN -> new AuraStyle(0xC8281E, 0xFF9050, Effect.SPARKS);
            case PHINKS -> new AuraStyle(0xF0A020, 0xFFE090, Effect.SPARKS);
            case MACHI -> new AuraStyle(0xD878D0, 0xFFE0FA, Effect.THREADS);
            case SHIZUKU -> new AuraStyle(0x3CB4B4, 0xC0FFFF, Effect.NONE);
            case FRANKLIN -> new AuraStyle(0xE88428, 0xFFD890, Effect.ORBS);
            case KORTOPI -> new AuraStyle(0x8CA08C, 0xE0F0E0, Effect.NONE);
            case MERUEM -> new AuraStyle(0x602882, 0xE8C860, Effect.DARK);
            case NEFERPITOU -> new AuraStyle(0x341446, 0x9050C0, Effect.DARK);
        };
    }
}

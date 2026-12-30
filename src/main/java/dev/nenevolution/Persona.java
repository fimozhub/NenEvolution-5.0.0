package dev.nenevolution;

import dev.nenevolution.core.Ability;
import dev.nenevolution.core.Art;

/** Every named NPC. The id is used for the entity type, the skin file and the translation keys. */
public enum Persona {
    WING(0x6B4A32, 0xB0B0B0), GON(0x2F7D32, 0x111111), KILLUA(0xE8E8F0, 0x2A3A6A), KURAPIKA(0xE3C34A, 0x23408E),
    LEORIO(0x1E2A4A, 0xCCCCCC), HISOKA(0xC2185B, 0xF5F5F5), BISCUIT(0xF2D16B, 0xD9546E), CHROLLO(0x14141C, 0x6A5ACD),
    FEITAN(0x222230, 0x8B0000), PHINKS(0x2E7D6B, 0xD4A017), MACHI(0x7B3F8C, 0x2F4F4F), SHIZUKU(0x222222, 0x5A7A9A),
    FRANKLIN(0x555555, 0xC9B28F), KORTOPI(0x8A8A99, 0x333344), MERUEM(0x3C6E47, 0x6E4B8B), NEFERPITOU(0xEDEDED, 0x1F4E9A),
    // Original characters of this mod.
    EXAMINER(0x2B2F3A, 0xC0392B), RECEPTIONIST(0x7A1F3D, 0xF2E2C4), FIGHTER(0x8A5A2B, 0x3A6EA5);

    public final int eggBack, eggSpots;

    Persona(int eggBack, int eggSpots) {
        this.eggBack = eggBack;
        this.eggSpots = eggSpots;
    }

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Strength of this character's aura, for pressure. */
    public int power() {
        return switch (this) {
            case MERUEM -> 100;
            case NEFERPITOU -> 80;
            case CHROLLO -> 65;
            case HISOKA -> 60;
            case BISCUIT -> 55;
            case FEITAN, PHINKS, FRANKLIN -> 50;
            case WING, MACHI, SHIZUKU, KORTOPI, EXAMINER -> 40;
            case KURAPIKA -> 35;
            case GON, KILLUA -> 30;
            case LEORIO, RECEPTIONIST, FIGHTER -> 20;
        };
    }

    /** The technique used when angry. Gon, Killua and Hisoka have signature ones; the rest use basic ones. */
    public Ability ability() {
        return switch (this) {
            case GON -> Ability.JAJANKEN;
            case KILLUA -> Ability.NARUKAMI;
            case LEORIO, FRANKLIN -> Ability.ORB;
            case KURAPIKA, SHIZUKU, KORTOPI -> Ability.CHAIN;
            case HISOKA -> Ability.GUM;
            case MACHI -> Ability.THREADS;
            case CHROLLO, NEFERPITOU -> Ability.DRAIN;
            default -> Ability.FIST;
        };
    }

    public Art art() {
        return switch (this) {
            case KILLUA -> Art.ASSASSIN;
            case WING, BISCUIT -> Art.SHINGEN;
            case FEITAN, MACHI, KURAPIKA -> Art.KARATE;
            case PHINKS, FRANKLIN, FIGHTER -> Art.BOXING;
            default -> Art.BRAWL;
        };
    }

    public boolean slimArms() {
        return this == BISCUIT;
    }
}

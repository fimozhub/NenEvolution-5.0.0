package dev.nenevolution.core;

/** Rules of learning and using Nen. Pure Java, no game classes. */
public final class Nen {
    public enum Stage { NONE, TEN, ZETSU, REN }
    public enum Mode { NONE, TEN, ZETSU, REN }

    /** Practice needed before the next lesson, in ticks (20 per second). */
    public static final int MEDITATE_TICKS = 600, TEN_TICKS = 1200, ZETSU_TICKS = 600;

    public Stage stage = Stage.NONE;
    public Mode mode = Mode.NONE;
    /** Ten, Zetsu and Ren only work while the combat stance is on. */
    public boolean combat;
    public boolean meditating;
    /** Ordinal of NenType, or -1 before water divination. */
    public int type = -1;
    /** Ordinal of the chosen Ability, ticks until it can be used again, and current pressure tier. */
    public int selected, cooldown, pressure;
    public boolean lesson;
    public int progress;
    public double aura = 100;
    /** Level, attributes and masteries; the chosen martial art and its pause; learned signatures. */
    public final Progress grow = new Progress();
    public Art art = Art.BRAWL;
    public int artCooldown, enCooldown, unlocked;

    public double maxAura() {
        return grow.maxAura();
    }

    public boolean has(Ability ability) {
        return !ability.signature() || (unlocked & (1 << ability.ordinal())) != 0;
    }

    public boolean learn(Ability ability) {
        if (has(ability)) return false;
        unlocked |= 1 << ability.ordinal();
        return true;
    }

    public boolean chooseArt(Art wanted) {
        if (grow.level < wanted.level || (wanted == Art.SHINGEN && stage == Stage.NONE)) return false;
        art = wanted;
        return true;
    }

    /** Pays for En. Returns its radius, or 0 if it cannot be used now. */
    public double useEn() {
        if (!combat || stage != Stage.REN || mode == Mode.ZETSU || enCooldown > 0 || aura < 20) return 0;
        aura -= 20;
        enCooldown = 120;
        meditating = false;
        return 12 + grow.mastery(type) / 5.0 + grow.stats[Progress.VOLUME] / 10.0;
    }

    public int required() {
        return switch (stage) {
            case NONE -> MEDITATE_TICKS;
            case TEN -> TEN_TICKS;
            case ZETSU -> ZETSU_TICKS;
            case REN -> 0;
        };
    }

    public boolean knows(Mode m) {
        return m == Mode.NONE || stage.ordinal() >= m.ordinal();
    }

    /** Pressing the key of the active mode turns it off. */
    public boolean toggle(Mode m) {
        if (!combat || !knows(m)) return false;
        Mode next = mode == m ? Mode.NONE : m;
        if (next == Mode.REN && aura < 5) return false;
        // Ren cannot be released while meditating.
        if (next == Mode.REN) meditating = false;
        mode = next;
        return true;
    }

    public void toggleCombat() {
        combat = !combat;
        meditating = false;
        if (!combat) mode = Mode.NONE;
    }

    public void toggleMeditation() {
        meditating = !meditating;
        if (meditating && mode == Mode.REN) mode = Mode.NONE;
    }

    public double affinity(Ability ability) {
        return type < 0 ? 0 : Ability.affinity(NenType.values()[type], ability.type);
    }

    /** Picks the next technique this category can use at all. */
    public void nextAbility() {
        Ability[] all = Ability.values();
        for (int i = 1; i <= all.length; i++) {
            Ability next = all[(selected + i) % all.length];
            if (affinity(next) > 0 && has(next)) {
                selected = next.ordinal();
                return;
            }
        }
    }

    /** Pays for the chosen technique. Returns its strength, or 0 if it cannot be used now. */
    public double use() {
        Ability ability = Ability.values()[selected];
        double affinity = affinity(ability);
        if (!combat || stage != Stage.REN || mode == Mode.ZETSU || cooldown > 0 || affinity <= 0 || !has(ability)) return 0;
        double cost = ability.cost / affinity;
        if (aura < cost) return 0;
        aura -= cost;
        cooldown = ability.cooldown;
        meditating = false;
        grow.train(ability.type.ordinal(), 5);
        return affinity * (1 + 0.01 * grow.mastery(ability.type.ordinal()));
    }

    /** Rough strength for resisting aura pressure. */
    public int power() {
        return stage.ordinal() * 10 + (type >= 0 ? 10 : 0) + grow.level / 2;
    }

    /** What the mentor does when spoken to. Returns the dialogue key suffix. */
    public String talk(int randomType) {
        if (stage == Stage.NONE) {
            if (lesson) return "meditate";
            lesson = true;
            return "intro";
        }
        if (stage == Stage.REN) {
            if (type >= 0) return "done";
            type = Math.floorMod(randomType, NenType.values().length);
            selected = type == 0 ? 0 : typeAbility();
            return "water_" + NenType.values()[type].id();
        }
        if (progress < required()) return stage == Stage.TEN ? "practice_ten" : "practice_zetsu";
        stage = Stage.values()[stage.ordinal() + 1];
        progress = 0;
        return stage == Stage.ZETSU ? "learn_zetsu" : "learn_ren";
    }

    /** The technique of one's own category. */
    public int typeAbility() {
        for (Ability a : Ability.values()) if (a.type.ordinal() == type) return a.ordinal();
        return 0;
    }

    /** One server tick. still = the player has not moved. Returns true when Ten has just awakened. */
    public boolean tick(boolean still) {
        if (meditating && !still) meditating = false;
        if (cooldown > 0) cooldown--;
        if (artCooldown > 0) artCooldown--;
        if (enCooldown > 0) enCooldown--;
        // Recovery is a share of the whole pool; Ren costs a fixed amount, so a bigger pool lasts longer.
        double max = maxAura();
        double perSecond = switch (mode) {
            case NONE -> max * (meditating ? 0.15 : 0.01);
            case TEN -> max * (meditating ? 0.15 : 0.005);
            case ZETSU -> max * (meditating ? 0.2 : 0.06);
            case REN -> -3;
        };
        aura = Math.max(0, Math.min(max, aura + perSecond / 20));
        if (mode == Mode.REN && aura <= 0) mode = Mode.NONE;

        if (stage == Stage.NONE) {
            if (lesson && meditating && ++progress >= MEDITATE_TICKS) {
                stage = Stage.TEN;
                meditating = false;
                combat = true;
                mode = Mode.TEN;
                aura = maxAura();
                progress = 0;
                return true;
            }
        } else if ((stage == Stage.TEN && mode == Mode.TEN) || (stage == Stage.ZETSU && mode == Mode.ZETSU)) {
            if (progress < required()) progress++;
        }
        return false;
    }

    /** Multiplier for damage taken. */
    public double defence() {
        return switch (mode) {
            case NONE -> 1;
            case TEN -> 0.85;
            case ZETSU -> 1.3;
            case REN -> 0.75;
        };
    }

    /** Multiplier for melee damage dealt. */
    public double attack() {
        return mode == Mode.REN ? 1.5 : 1;
    }
}

package dev.nenevolution;

import dev.nenevolution.core.Art;
import dev.nenevolution.core.Career;
import dev.nenevolution.core.Nen;
import dev.nenevolution.core.Progress;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** Saved Nen state of a player. */
public final class NenData implements INBTSerializable<CompoundTag> {
    public final Nen nen = new Nen();
    public boolean metMentor;
    public final Career career = new Career();
    /** Not saved: where the player stood on the last tick. */
    public double lastX, lastZ;

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag t = new CompoundTag();
        t.putInt("stage", nen.stage.ordinal());
        t.putBoolean("lesson", nen.lesson);
        t.putInt("progress", nen.progress);
        t.putDouble("aura", nen.aura);
        t.putInt("type", nen.type);
        t.putInt("selected", nen.selected);
        t.putBoolean("metMentor", metMentor);
        t.putInt("exam", career.exam);
        t.putInt("kills", career.kills);
        t.putDouble("run", career.run);
        t.putInt("floor", career.floor);
        t.putLong("jenny", career.jenny);
        t.putInt("level", nen.grow.level);
        t.putInt("xp", nen.grow.xp);
        t.putInt("points", nen.grow.points);
        t.putIntArray("stats", nen.grow.stats);
        t.putIntArray("practice", nen.grow.practice);
        t.putIntArray("arts", nen.grow.art);
        t.putIntArray("artPractice", nen.grow.artPractice);
        t.putInt("art", nen.art.ordinal());
        t.putInt("unlocked", nen.unlocked);
        return t;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag t) {
        nen.stage = Nen.Stage.values()[Math.floorMod(t.getInt("stage"), Nen.Stage.values().length)];
        nen.lesson = t.getBoolean("lesson");
        nen.progress = t.getInt("progress");
        nen.grow.level = Math.max(1, Math.min(Progress.MAX_LEVEL, t.getInt("level")));
        nen.grow.xp = t.getInt("xp");
        nen.grow.points = t.getInt("points");
        copy(t.getIntArray("stats"), nen.grow.stats);
        copy(t.getIntArray("practice"), nen.grow.practice);
        copy(t.getIntArray("arts"), nen.grow.art);
        copy(t.getIntArray("artPractice"), nen.grow.artPractice);
        nen.art = Art.values()[Math.floorMod(t.getInt("art"), Art.values().length)];
        nen.unlocked = t.getInt("unlocked");
        nen.aura = t.contains("aura") ? t.getDouble("aura") : nen.maxAura();
        nen.type = t.contains("type") ? t.getInt("type") : -1;
        nen.selected = Math.floorMod(t.getInt("selected"), dev.nenevolution.core.Ability.values().length);
        metMentor = t.getBoolean("metMentor");
        career.exam = t.getInt("exam");
        career.kills = t.getInt("kills");
        career.run = t.getDouble("run");
        career.floor = Math.max(1, t.getInt("floor"));
        career.jenny = t.getLong("jenny");
    }

    private static void copy(int[] from, int[] to) {
        System.arraycopy(from, 0, to, 0, Math.min(from.length, to.length));
    }
}

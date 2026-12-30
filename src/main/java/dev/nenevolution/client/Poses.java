package dev.nenevolution.client;

import dev.nenevolution.ClientState;
import dev.nenevolution.core.Ability;
import dev.nenevolution.core.Nen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Hand-written body poses shared by players and characters. */
public final class Poses {
    private Poses() {}

    /** Called from the mixin after the normal player animation. */
    public static void player(PlayerModel<?> m, AbstractClientPlayer p, float limbSwingAmount, float age) {
        // The first-person hand is posed with all values zero; leave it alone.
        if (age == 0) return;
        Rig.clear(p);
        int id = p.getId();
        float still = 1 - Math.min(1, limbSwingAmount * 3);
        if (ClientState.meditating(id)) {
            meditate(m, age);
        } else if (ClientState.combat(id)) {
            float[] attack = AttackTracker.frame(p, age - (int) age);
            if (ClientState.MODES.getOrDefault(id, 0) == Nen.Mode.REN.ordinal() && still > 0.5f) {
                charge(m, age, still);
            }
            if (attack != null) Rig.apply(m, p, attack, p.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM);
            else cast(m, p, age);
        }
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }

    /** The stance of releasing Ren: fists low and apart, trembling. */
    static void charge(HumanoidModel<?> m, float age, float still) {
        float tremble = (float) Math.sin(age * 2.2f) * 0.03f;
        m.rightArm.xRot = -0.25f + tremble;
        m.rightArm.yRot = 0;
        m.rightArm.zRot = 0.55f;
        m.leftArm.xRot = -0.25f - tremble;
        m.leftArm.yRot = 0;
        m.leftArm.zRot = -0.55f;
        m.rightLeg.zRot = 0.18f * still;
        m.leftLeg.zRot = -0.18f * still;
    }

    /**
     * Butterfly sitting: knees out, soles together. The straight legs are hidden and drawn in two
     * parts by {@link MeditationLegs}; the body is lowered by the renderer.
     */
    static void meditate(PlayerModel<?> m, float age) {
        float breath = (float) Math.sin(age * 0.08f) * 0.04f;
        m.rightLeg.visible = false;
        m.leftLeg.visible = false;
        m.rightPants.visible = false;
        m.leftPants.visible = false;
        // Hands resting on the feet.
        m.rightArm.xRot = -0.55f + breath;
        m.rightArm.yRot = 0;
        m.rightArm.zRot = -0.28f;
        m.leftArm.xRot = -0.55f + breath;
        m.leftArm.yRot = 0;
        m.leftArm.zRot = 0.28f;
        m.head.xRot = 0.12f + breath;
        m.head.yRot = 0;
        m.head.zRot = 0;
    }

    /** Wind-up and release of a technique, if this entity is performing one. */
    static void cast(HumanoidModel<?> m, LivingEntity e, float age) {
        ClientState.Casting c = ClientState.CASTS.get(e.getId());
        if (c == null) return;
        Ability ability = Ability.values()[c.ability()];
        float time = e.level().getGameTime() - c.start() + (age - (int) age);
        if (time > ability.windup + 12) return;
        float wind = Math.min(1, time / ability.windup);
        // 0 while winding up, quickly 1 after the release.
        float go = Math.max(0, Math.min(1, (time - ability.windup) / 3));
        float shake = (float) Math.sin(age * 2.5f) * 0.04f * (1 - go);
        ModelPart[] parts = {m.rightArm, m.leftArm, m.body, m.head};
        float[] before = new float[parts.length * 3];
        for (int i = 0; i < parts.length; i++) {
            before[i * 3] = parts[i].xRot;
            before[i * 3 + 1] = parts[i].yRot;
            before[i * 3 + 2] = parts[i].zRot;
        }
        switch (ability) {
            case JAJANKEN -> {
                // Drawn back at the hip while the word is spoken, then driven forward.
                arm(m, false, mix(mix(0, 0.9f, wind), -1.6f, go) + shake, mix(-0.4f, 0.2f, go), 0.3f * (1 - go));
                arm(m, true, -0.8f, 0.7f, -0.2f);
                m.body.yRot = mix(0.8f * wind, -0.55f, go);
                m.head.xRot += 0.2f * wind * (1 - go);
                m.rightLeg.zRot = 0.3f;
                m.leftLeg.zRot = -0.3f;
            }
            case NARUKAMI -> {
                arm(m, false, mix(-3.0f * wind, -0.9f, go) + shake, -0.1f, 0);
                arm(m, true, mix(-3.0f * wind, -0.9f, go) - shake, 0.1f, 0);
            }
            case GUM -> {
                arm(m, false, mix(-1.0f * wind, -1.55f, go), mix(0.4f * wind, -0.1f, go), 0);
                arm(m, true, -0.2f, 0, -0.4f);
                m.body.yRot = mix(0.3f * wind, -0.3f, go);
            }
            case FIST -> {
                arm(m, false, mix(mix(0, 0.7f, wind), -1.65f, go) + shake, mix(-0.3f, 0.2f, go), 0.25f * (1 - go));
                arm(m, true, -0.9f, 0.6f, -0.2f);
                m.body.yRot = mix(-0.6f * wind, 0.55f, go);
                m.rightLeg.zRot = 0.2f;
                m.leftLeg.zRot = -0.2f;
            }
            case BOLT -> {
                arm(m, false, mix(-1.1f * wind, -1.55f, go) + shake, mix(-0.75f, -0.15f, go), 0);
                arm(m, true, mix(-1.1f * wind, -1.55f, go) - shake, mix(0.75f, 0.15f, go), 0);
            }
            case ORB -> {
                arm(m, false, mix(-2.9f * wind, -1.2f, go) + shake, 0, 0.15f * (1 - go));
                m.body.yRot = mix(-0.35f * wind, 0.35f, go);
            }
            case CHAIN -> {
                arm(m, false, mix(-2.2f * wind, -1.55f, go), 0, 0);
                arm(m, true, 0.4f, 0, -0.35f);
                m.body.yRot = mix(-0.3f * wind, 0.25f, go);
            }
            case THREADS -> {
                float wiggle = (float) Math.sin(age * 0.9f) * 0.12f;
                arm(m, false, -1.5f * wind + wiggle * go, 0.3f, 0);
                arm(m, true, -1.5f * wind - wiggle * go, -0.3f, 0);
            }
            case DRAIN -> {
                arm(m, false, mix(-0.3f * wind, -1.55f, go), 0, mix(1.5f * wind, 0, go));
                arm(m, true, -0.3f * wind, 0, -1.5f * wind);
                m.head.xRot -= 0.25f * wind * (1 - go);
            }
        }
        // Lower the arms smoothly at the end instead of snapping.
        float keep = Math.max(0, Math.min(1, (ability.windup + 12 - time) / 6));
        for (int i = 0; i < parts.length; i++) {
            parts[i].xRot = mix(before[i * 3], parts[i].xRot, keep);
            parts[i].yRot = mix(before[i * 3 + 1], parts[i].yRot, keep);
            parts[i].zRot = mix(before[i * 3 + 2], parts[i].zRot, keep);
        }
    }

    private static void arm(HumanoidModel<?> m, boolean left, float x, float y, float z) {
        var arm = left ? m.leftArm : m.rightArm;
        arm.xRot = x;
        arm.yRot = y;
        arm.zRot = z;
    }

    private static float mix(float a, float b, float k) {
        return a + (b - a) * k;
    }
}

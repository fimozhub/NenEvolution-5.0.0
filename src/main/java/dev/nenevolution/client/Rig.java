package dev.nenevolution.client;

import dev.nenevolution.core.Limb;
import dev.nenevolution.core.Moves;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Bends elbows and knees during attacks. The straight arms and legs are hidden and
 * {@link JointLayer} draws each one in two halves between the joints computed here.
 */
final class Rig {
    private Rig() {}

    /** Per limb (right arm, left arm, right leg, left leg): root, joint and end. */
    static final Map<LivingEntity, float[][][]> JOINTS = new WeakHashMap<>();

    static void clear(LivingEntity e) {
        JOINTS.remove(e);
    }

    static void apply(PlayerModel<?> m, LivingEntity e, float[] f, boolean slim) {
        float w = f[0];
        if (w <= 0.01f) {
            clear(e);
            return;
        }
        float drop = f[Moves.DROP] * w;
        m.body.yRot += (f[Moves.TWIST] - m.body.yRot) * w;
        m.body.xRot *= 1 - w;
        m.body.y += drop;
        m.head.y += drop;
        float cos = (float) Math.cos(m.body.yRot), sin = (float) Math.sin(m.body.yRot);
        float[][][] joints = new float[4][][];
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? -1 : 1;
            ModelPart arm = i == 0 ? m.rightArm : m.leftArm;
            float offset = side * (slim ? 0.5f : 1);
            float[] shoulder = {side * (slim ? 5.5f : 6) * cos, (slim ? 2.5f : 2) + drop, -side * (slim ? 5.5f : 6) * sin};
            // Where the straight arm of the normal animation would put the hand.
            float[] usual = turn(0, 10, 0, arm.xRot, arm.yRot, arm.zRot);
            int h = i == 0 ? Moves.RIGHT_HAND : Moves.LEFT_HAND;
            float[] target = new float[3];
            for (int k = 0; k < 3; k++) target[k] = shoulder[k] + mix(usual[k], f[h + k], w);
            float[] s = Limb.solve(shoulder, target, 4, 6, new float[] {side, 0.6f, 0.8f});
            float[] elbow = {s[0], s[1], s[2]}, hand = {s[3], s[4], s[5]};
            joints[i] = new float[][] {shoulder, elbow, hand};
            // Keep the hidden arm on the forearm, so that a held item stays in the hand.
            float[] r = Limb.aim(elbow[0], elbow[1], elbow[2], hand[0], hand[1], hand[2]);
            float[] tip = turn(offset, 10, 0, r[0], r[1], r[2]);
            arm.xRot = r[0];
            arm.yRot = r[1];
            arm.zRot = r[2];
            arm.x = hand[0] - tip[0];
            arm.y = hand[1] - tip[1];
            arm.z = hand[2] - tip[2];
            arm.visible = false;
        }
        for (int i = 0; i < 2; i++) {
            int side = i == 0 ? -1 : 1;
            ModelPart leg = i == 0 ? m.rightLeg : m.leftLeg;
            float[] hip = {side * 1.9f, 12 + drop, 0};
            float[] usual = turn(0, 12, 0, leg.xRot, leg.yRot, leg.zRot);
            int ft = i == 0 ? Moves.RIGHT_FOOT : Moves.LEFT_FOOT;
            float[] move = {f[ft], f[ft + 1] - f[Moves.DROP], f[ft + 2]};
            float[] target = new float[3];
            for (int k = 0; k < 3; k++) target[k] = hip[k] + mix(usual[k], move[k], w);
            float[] s = Limb.solve(hip, target, 6, 6, new float[] {side * 0.2f, 0, -1});
            float[] knee = {s[0], s[1], s[2]};
            joints[i + 2] = new float[][] {hip, knee, {s[3], s[4], s[5]}};
            float[] r = Limb.aim(hip[0], hip[1], hip[2], knee[0], knee[1], knee[2]);
            leg.xRot = r[0];
            leg.yRot = r[1];
            leg.zRot = r[2];
            leg.y = hip[1];
            leg.z = hip[2];
            leg.visible = false;
        }
        m.rightSleeve.visible = false;
        m.leftSleeve.visible = false;
        m.rightPants.visible = false;
        m.leftPants.visible = false;
        JOINTS.put(e, joints);
    }

    /** A point turned the way the game turns a model part. */
    private static float[] turn(float x, float y, float z, float xRot, float yRot, float zRot) {
        double cx = Math.cos(xRot), sx = Math.sin(xRot), cy = Math.cos(yRot), sy = Math.sin(yRot),
                cz = Math.cos(zRot), sz = Math.sin(zRot);
        double y1 = y * cx - z * sx, z1 = y * sx + z * cx;
        double x2 = x * cy + z1 * sy, z2 = -x * sy + z1 * cy;
        return new float[] {(float) (x2 * cz - y1 * sz), (float) (x2 * sz + y1 * cz), (float) z2};
    }

    private static float mix(float a, float b, float k) {
        return a + (b - a) * k;
    }
}

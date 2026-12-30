package dev.nenevolution.client;

import dev.nenevolution.core.Nen;
import dev.nenevolution.entity.NenCharacter;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

/** The player model (so skins with outer layers work) plus hand-written poses. */
public class CharacterModel extends PlayerModel<NenCharacter> {
    private final boolean slim;

    public CharacterModel(ModelPart root, boolean slim) {
        super(root, slim);
        this.slim = slim;
    }

    @Override
    public void setupAnim(NenCharacter e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
        // Parts keep their offsets between frames, so reset what the poses change.
        Rig.clear(e);
        for (ModelPart part : new ModelPart[] {rightArm, leftArm, rightLeg, leftLeg, rightSleeve, leftSleeve,
                rightPants, leftPants}) {
            part.visible = true;
        }
        body.yRot = 0;
        rightLeg.zRot = 0;
        leftLeg.zRot = 0;
        super.setupAnim(e, limbSwing, limbSwingAmount, age, headYaw, headPitch);

        float still = 1 - Math.min(1, limbSwingAmount * 3);
        if (e.aura() == Nen.Mode.REN && still > 0.5f) {
            Poses.charge(this, age, still);
        }

        float[] attack = AttackTracker.frame(e, age - (int) age);
        float time = age - e.actionStart;
        int action = e.action();
        if (attack != null) {
            Rig.apply(this, e, attack, slim);
        } else if (action == NenCharacter.FLINCH && time < 8) {
            float k = (float) Math.sin(Math.PI * time / 8);
            head.xRot -= 0.5f * k;
            rightArm.zRot += 0.5f * k;
            leftArm.zRot -= 0.5f * k;
        } else if (action == NenCharacter.TALK && time < 40) {
            float k = (float) Math.sin(Math.PI * time / 40);
            rightArm.xRot += (-0.9f + (float) Math.sin(age * 0.5f) * 0.15f) * k;
            rightArm.yRot -= 0.2f * k;
            head.xRot += (float) Math.sin(age * 0.4f) * 0.08f * k;
        }

        if (attack == null) Poses.cast(this, e, age);

        hat.copyFrom(head);
        jacket.copyFrom(body);
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
        rightPants.copyFrom(rightLeg);
        leftPants.copyFrom(leftLeg);
    }
}

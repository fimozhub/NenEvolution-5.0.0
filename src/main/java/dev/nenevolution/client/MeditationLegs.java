package dev.nenevolution.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nenevolution.ClientState;
import dev.nenevolution.NenMod;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Legs bent at the knee, made from the two halves of the skin's leg, for butterfly sitting. */
public class MeditationLegs extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(NenMod.id("meditation"), "legs");

    private final ModelPart root;

    public MeditationLegs(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, ModelPart root) {
        super(parent);
        this.root = root;
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition parts = mesh.getRoot();
        add(parts, "right_thigh", 0, 16, 0, 32);
        add(parts, "right_shin", 0, 22, 0, 38);
        add(parts, "left_thigh", 16, 48, 0, 48);
        add(parts, "left_shin", 16, 54, 0, 54);
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void add(PartDefinition parts, String name, int u, int v, int outerU, int outerV) {
        parts.addOrReplaceChild(name, CubeListBuilder.create()
                .texOffs(u, v).addBox(-2, 0, -2, 4, 6, 4)
                .texOffs(outerU, outerV).addBox(-2, 0, -2, 4, 6, 4, new CubeDeformation(0.25f)), PartPose.ZERO);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        if (player.isInvisible() || !ClientState.meditating(player.getId())) return;
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(player.getSkin().texture()));
        for (int side = -1; side <= 1; side += 2) {
            String name = side < 0 ? "right" : "left";
            // Model units: y points down, -z is forward. Hip, knee out to the side, foot in the middle.
            float hipX = side * 1.9f, hipY = 12, hipZ = 0;
            float kneeX = side * 6.6f, kneeY = 12.3f, kneeZ = -3.7f;
            float footX = side * 1.6f, footY = 12.8f, footZ = -5.8f;
            limb(pose, out, light, root.getChild(name + "_thigh"), hipX, hipY, hipZ, kneeX, kneeY, kneeZ);
            limb(pose, out, light, root.getChild(name + "_shin"), kneeX, kneeY, kneeZ, footX, footY, footZ);
        }
    }

    /** Places a part at one point, aimed at another. */
    private static void limb(PoseStack pose, VertexConsumer out, int light, ModelPart part,
                             float x0, float y0, float z0, float x1, float y1, float z1) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        part.x = x0;
        part.y = y0;
        part.z = z0;
        part.xRot = (float) Math.acos(dy / length);
        part.yRot = (float) Math.atan2(dx, dz);
        part.render(pose, out, light, OverlayTexture.NO_OVERLAY);
    }
}

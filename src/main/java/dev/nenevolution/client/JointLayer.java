package dev.nenevolution.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nenevolution.AuraStyle;
import dev.nenevolution.ClientState;
import dev.nenevolution.NenMod;
import dev.nenevolution.core.Limb;
import dev.nenevolution.core.Nen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.function.Function;
import java.util.function.ToIntFunction;

/** Draws arms and legs in two halves, made from the two halves of the skin's limbs. */
public class JointLayer<T extends LivingEntity, M extends PlayerModel<T>> extends RenderLayer<T, M> {
    public static final ModelLayerLocation WIDE = new ModelLayerLocation(NenMod.id("joints"), "wide");
    public static final ModelLayerLocation SLIM = new ModelLayerLocation(NenMod.id("joints"), "slim");

    private static final ResourceLocation AURA = NenMod.id("textures/entity/aura.png");
    private static final String[] NAMES = {"right_arm", "left_arm", "right_leg", "left_leg"};

    private final ModelPart root;
    private final ToIntFunction<T> mode;
    private final Function<T, AuraStyle> style;

    public JointLayer(RenderLayerParent<T, M> parent, ModelPart root, ToIntFunction<T> mode,
                      Function<T, AuraStyle> style) {
        super(parent);
        this.root = root;
        this.mode = mode;
        this.style = style;
    }

    public static LayerDefinition create(boolean slim) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition parts = mesh.getRoot();
        int width = slim ? 3 : 4;
        float x = slim ? -1.5f : -2;
        // Texture corners of the skin layer and the outer layer: right arm, left arm, right leg, left leg.
        int[][] uv = {{40, 16, 40, 32}, {32, 48, 48, 48}, {0, 16, 0, 32}, {16, 48, 0, 48}};
        for (int i = 0; i < 4; i++) {
            boolean arm = i < 2;
            int w = arm ? width : 4;
            float left = arm ? x : -2;
            // The upper arm reaches two units above the shoulder joint.
            float top = arm ? -2 : 0;
            add(parts, NAMES[i] + "_upper", uv[i][0], uv[i][1], uv[i][2], uv[i][3], left, top, w);
            add(parts, NAMES[i] + "_lower", uv[i][0], uv[i][1] + 6, uv[i][2], uv[i][3] + 6, left, 0, w);
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void add(PartDefinition parts, String name, int u, int v, int outerU, int outerV,
                            float x, float y, int width) {
        parts.addOrReplaceChild(name, CubeListBuilder.create()
                .texOffs(u, v).addBox(x, y, -2, width, 6, 4)
                .texOffs(outerU, outerV).addBox(x, y, -2, width, 6, 4, new CubeDeformation(0.25f)), PartPose.ZERO);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        float[][][] joints = Rig.JOINTS.get(entity);
        if (joints == null || entity.isInvisible()) return;
        VertexConsumer skin = buffers.getBuffer(RenderType.entityTranslucent(getTextureLocation(entity)));
        draw(pose, skin, light, joints, LivingEntityRenderer.getOverlayCoords(entity, 0), -1);

        int m = mode.applyAsInt(entity);
        boolean ren = m == Nen.Mode.REN.ordinal();
        if (ClientState.stage == 0 || (!ren && m != Nen.Mode.TEN.ordinal())) return;
        int rgb = style.apply(entity).color();
        float k = ren ? 0.55f : 0.3f;
        int color = 0xFF000000 | ((int) (((rgb >> 16) & 255) * k) << 16) | ((int) (((rgb >> 8) & 255) * k) << 8)
                | (int) ((rgb & 255) * k);
        float time = age * 0.01f;
        pose.pushPose();
        draw(pose, buffers.getBuffer(RenderType.energySwirl(AURA, time % 1, (-time * 3) % 1)), light, joints,
                OverlayTexture.NO_OVERLAY, color);
        pose.popPose();
    }

    private void draw(PoseStack pose, VertexConsumer out, int light, float[][][] joints, int overlay, int color) {
        for (int i = 0; i < 4; i++) {
            half(pose, out, light, root.getChild(NAMES[i] + "_upper"), joints[i][0], joints[i][1], overlay, color);
            half(pose, out, light, root.getChild(NAMES[i] + "_lower"), joints[i][1], joints[i][2], overlay, color);
        }
    }

    private static void half(PoseStack pose, VertexConsumer out, int light, ModelPart part, float[] from, float[] to,
                             int overlay, int color) {
        float[] r = Limb.aim(from[0], from[1], from[2], to[0], to[1], to[2]);
        part.x = from[0];
        part.y = from[1];
        part.z = from[2];
        part.xRot = r[0];
        part.yRot = r[1];
        part.zRot = r[2];
        part.render(pose, out, light, overlay, color);
    }
}

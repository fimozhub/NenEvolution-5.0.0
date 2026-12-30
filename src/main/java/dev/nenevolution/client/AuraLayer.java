package dev.nenevolution.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.nenevolution.AuraStyle;
import dev.nenevolution.ClientState;
import dev.nenevolution.NenMod;
import dev.nenevolution.core.Nen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Glowing shells that follow every pose. The flames around them are drawn by {@link AuraEffects}.
 * The colors are added to the picture, so darker means fainter.
 */
public class AuraLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final ResourceLocation TEXTURE = NenMod.id("textures/entity/aura.png");

    private final List<HumanoidModel<T>> shells;
    private final ToIntFunction<T> mode;
    private final Function<T, AuraStyle> style;

    public AuraLayer(RenderLayerParent<T, M> parent, List<HumanoidModel<T>> shells, ToIntFunction<T> mode,
                     Function<T, AuraStyle> style) {
        super(parent);
        this.shells = shells;
        this.mode = mode;
        this.style = style;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        int m = mode.applyAsInt(entity);
        boolean ren = m == Nen.Mode.REN.ordinal();
        if (ClientState.stage == 0 || entity.isInvisible() || (!ren && m != Nen.Mode.TEN.ordinal())) return;

        int color = style.apply(entity).color();
        float time = age * 0.01f;
        float flicker = 0.85f + 0.15f * (float) Math.sin(age * 1.7f);
        shell(entity, pose, buffers, light, 0, scale(color, ren ? 0.55f * flicker : 0.3f), time, -time * 3);
        if (ren) shell(entity, pose, buffers, light, 1, scale(color, 0.3f * flicker), -time, -time * 5);
    }

    private void shell(T entity, PoseStack pose, MultiBufferSource buffers, int light, int index, int color, float u, float v) {
        HumanoidModel<T> model = shells.get(index);
        M parent = getParentModel();
        parent.copyPropertiesTo(model);
        // Bent limbs get their glow from JointLayer.
        boolean whole = !Rig.JOINTS.containsKey(entity);
        model.rightArm.visible = whole;
        model.leftArm.visible = whole;
        model.rightLeg.visible = whole;
        model.leftLeg.visible = whole;
        VertexConsumer out = buffers.getBuffer(RenderType.energySwirl(TEXTURE, u % 1, v % 1));
        model.renderToBuffer(pose, out, light, OverlayTexture.NO_OVERLAY, color);
    }

    private static int scale(int rgb, float k) {
        int r = (int) (((rgb >> 16) & 255) * k), g = (int) (((rgb >> 8) & 255) * k), b = (int) ((rgb & 255) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}

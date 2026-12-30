package dev.nenevolution.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.nenevolution.AuraStyle;
import dev.nenevolution.ClientState;
import dev.nenevolution.NenMod;
import dev.nenevolution.Persona;
import dev.nenevolution.entity.NenCharacter;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

@EventBusSubscriber(modid = NenMod.ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    public static final KeyMapping TEN = key("ten", GLFW.GLFW_KEY_G);
    public static final KeyMapping ZETSU = key("zetsu", GLFW.GLFW_KEY_V);
    public static final KeyMapping REN = key("ren", GLFW.GLFW_KEY_B);

    public static final KeyMapping COMBAT = key("combat", GLFW.GLFW_KEY_R);
    public static final KeyMapping MEDITATE = key("meditate", GLFW.GLFW_KEY_M);

    public static final KeyMapping CAST = key("cast", GLFW.GLFW_KEY_Z);
    public static final KeyMapping NEXT = key("next", GLFW.GLFW_KEY_H);

    public static final KeyMapping SHEET = key("sheet", GLFW.GLFW_KEY_K);
    public static final KeyMapping SPECIAL = key("special", GLFW.GLFW_KEY_X);
    public static final KeyMapping EN = key("en", GLFW.GLFW_KEY_N);

    private static final float[] INFLATE = {0.3f, 0.8f};

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.nenevolution." + name, InputConstants.Type.KEYSYM, code, "key.categories.nenevolution");
    }

    private static ModelLayerLocation shellLayer(int i) {
        return new ModelLayerLocation(NenMod.id("aura"), "shell" + i);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        e.register(TEN);
        e.register(ZETSU);
        e.register(REN);
        e.register(COMBAT);
        e.register(MEDITATE);
        e.register(CAST);
        e.register(NEXT);
        e.register(SHEET);
        e.register(SPECIAL);
        e.register(EN);
    }

    @SubscribeEvent
    public static void hud(RegisterGuiLayersEvent e) {
        e.registerAboveAll(NenMod.id("hud"), ClientEvents::renderHud);
    }

    @SubscribeEvent
    public static void layerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(MeditationLegs.LAYER, MeditationLegs::create);
        e.registerLayerDefinition(JointLayer.WIDE, () -> JointLayer.create(false));
        e.registerLayerDefinition(JointLayer.SLIM, () -> JointLayer.create(true));
        for (int i = 0; i < INFLATE.length; i++) {
            float inflate = INFLATE[i];
            e.registerLayerDefinition(shellLayer(i), () -> LayerDefinition.create(
                    HumanoidModel.createMesh(new CubeDeformation(inflate), 0.0F), 64, 64));
        }
    }

    private static <T extends LivingEntity> List<HumanoidModel<T>> shells(
            Function<ModelLayerLocation, net.minecraft.client.model.geom.ModelPart> bake) {
        List<HumanoidModel<T>> list = new ArrayList<>();
        for (int i = 0; i < INFLATE.length; i++) list.add(new HumanoidModel<>(bake.apply(shellLayer(i))));
        return list;
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        for (Persona persona : Persona.values()) {
            e.registerEntityRenderer(NenMod.CHARACTERS.get(persona).get(), ctx -> new CharacterRenderer(ctx, persona));
        }
    }

    @SubscribeEvent
    public static void playerAura(EntityRenderersEvent.AddLayers e) {
        for (PlayerSkin.Model skin : e.getSkins()) {
            PlayerRenderer renderer = e.getSkin(skin);
            if (renderer == null) continue;
            renderer.addLayer(new MeditationLegs(renderer, e.getEntityModels().bakeLayer(MeditationLegs.LAYER)));
            renderer.addLayer(new JointLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>(renderer,
                    e.getEntityModels().bakeLayer(skin == PlayerSkin.Model.SLIM ? JointLayer.SLIM : JointLayer.WIDE),
                    player -> ClientState.MODES.getOrDefault(player.getId(), 0),
                    player -> AuraEffects.playerStyle(player.getId())));
            List<HumanoidModel<AbstractClientPlayer>> shells = shells(e.getEntityModels()::bakeLayer);
            renderer.addLayer(new AuraLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>(
                    renderer, shells, player -> ClientState.MODES.getOrDefault(player.getId(), 0),
                    player -> AuraEffects.playerStyle(player.getId())));
        }
    }

    private static final class CharacterRenderer extends HumanoidMobRenderer<NenCharacter, CharacterModel> {
        private final ResourceLocation skin;

        CharacterRenderer(EntityRendererProvider.Context ctx, Persona persona) {
            super(ctx, new CharacterModel(ctx.bakeLayer(
                    persona.slimArms() ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), persona.slimArms()), 0.5f);
            skin = NenMod.id("textures/entity/" + persona.id() + ".png");
            addLayer(new JointLayer<NenCharacter, CharacterModel>(this,
                    ctx.bakeLayer(persona.slimArms() ? JointLayer.SLIM : JointLayer.WIDE), c -> c.aura().ordinal(),
                    c -> AuraStyle.of(c.persona)));
            List<HumanoidModel<NenCharacter>> shells = shells(ctx::bakeLayer);
            addLayer(new AuraLayer<NenCharacter, CharacterModel>(this, shells, c -> c.aura().ordinal(),
                    c -> AuraStyle.of(c.persona)));
        }

        @Override
        public ResourceLocation getTextureLocation(NenCharacter entity) {
            return skin;
        }
    }
}

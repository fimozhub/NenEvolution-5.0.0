package dev.nenevolution.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.nenevolution.AuraStyle;
import dev.nenevolution.ClientState;
import dev.nenevolution.NenMod;
import dev.nenevolution.core.Nen;
import dev.nenevolution.core.NenType;
import dev.nenevolution.entity.NenCharacter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** The flame outline around an aura user and the effect that tells the kinds of Nen apart. */
@EventBusSubscriber(modid = NenMod.ID, value = Dist.CLIENT)
public final class AuraEffects {
    private AuraEffects() {}

    private static final ResourceLocation FLAME = NenMod.id("textures/entity/flame.png");
    private static final ResourceLocation WHITE = NenMod.id("textures/entity/white.png");
    private static final ResourceLocation LINK = NenMod.id("textures/entity/link.png");
    private static final int FRAMES = 16;

    static AuraStyle playerStyle(int entityId) {
        int type = ClientState.type(entityId);
        return type < 0 || type >= NenType.values().length ? AuraStyle.PLAIN : AuraStyle.of(NenType.values()[type]);
    }

    @SubscribeEvent
    public static void onRender(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity entity = event.getEntity();
        Minecraft mc = Minecraft.getInstance();
        if (entity.isInvisible() || (mc.screen != null && entity == mc.player)) return;

        int mode;
        AuraStyle style;
        if (entity instanceof NenCharacter c) {
            mode = c.aura().ordinal();
            style = AuraStyle.of(c.persona);
        } else if (entity instanceof Player) {
            mode = ClientState.MODES.getOrDefault(entity.getId(), 0);
            style = playerStyle(entity.getId());
        } else {
            return;
        }
        if (ClientState.stage == 0) return; // no Nen, nothing to see
        boolean ren = mode == Nen.Mode.REN.ordinal();
        if (!ren && mode != Nen.Mode.TEN.ordinal()) return;

        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        float age = entity.tickCount + event.getPartialTick();

        pose.pushPose();
        // Turn to face the camera around the vertical axis: +z then points away from the viewer.
        pose.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().getYRot()));
        // A player's aura grows with mastery and volume, a character's with its strength.
        float size = entity instanceof NenCharacter c ? 1 + c.persona.power() / 200f : ClientState.auraSize(entity.getId());
        pose.scale(size, size, size);
        float pulse = 1 + 0.04f * (float) Math.sin(age * 0.9f);
        flame(pose, buffers, age, style.color(), ren ? 230 : 110, (ren ? 2.1f : 1.3f) * pulse,
                (ren ? 3.2f : 2.35f) * pulse, 0.35f, 0);
        if (ren) {
            flame(pose, buffers, age * 1.4f, style.light(), 140, 1.55f, 2.55f, 0.3f, 7);
        }
        effect(pose, buffers, style, entity, age, ren);
        pose.popPose();
    }

    private static void flame(PoseStack pose, MultiBufferSource buffers, float age, int rgb, int alpha,
                              float width, float height, float behind, int offset) {
        int frame = ((int) (age * 0.8f) + offset) % FRAMES;
        float u0 = (float) frame / FRAMES, u1 = (float) (frame + 1) / FRAMES;
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(FLAME));
        int color = (alpha << 24) | rgb;
        float w = width / 2, bottom = -0.2f, top = bottom + height;
        vertex(out, pose, -w, bottom, behind, u0, 1, color);
        vertex(out, pose, w, bottom, behind, u1, 1, color);
        vertex(out, pose, w, top, behind, u1, 0, color);
        vertex(out, pose, -w, top, behind, u0, 0, color);
    }

    private static void effect(PoseStack pose, MultiBufferSource buffers, AuraStyle style, LivingEntity entity,
                               float age, boolean ren) {
        int bright = 0xFF000000 | style.light(), main = 0xD0000000 | style.color();
        int amount = ren ? 2 : 1;
        // Changes every other tick, so lightning jumps instead of sliding.
        RandomSource random = RandomSource.create(entity.getId() * 31L + (long) (age / 2));
        VertexConsumer out;
        switch (style.effect()) {
            case LIGHTNING -> {
                out = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
                for (int i = 0; i < 3 * amount; i++) {
                    float x = spread(random, 0.6f), y = 0.2f + random.nextFloat() * 1.7f, z = spread(random, 0.45f);
                    for (int step = 0; step < 4; step++) {
                        float nx = x + spread(random, 0.28f), ny = y + spread(random, 0.3f), nz = z + spread(random, 0.1f);
                        bolt(out, pose, x, y, z, nx, ny, nz, 0.045f, main);
                        bolt(out, pose, x, y, z - 0.01f, nx, ny, nz - 0.01f, 0.016f, bright);
                        x = nx;
                        y = ny;
                        z = nz;
                    }
                }
            }
            case SPARKS -> {
                out = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
                for (int i = 0; i < 9 * amount; i++) {
                    float y = (age * 0.07f + i * 0.37f) % 2.3f;
                    float x = (float) Math.sin(i * 2.4f) * 0.55f, z = (float) Math.cos(i * 2.4f) * 0.4f;
                    bolt(out, pose, x, y, z, x, y + 0.18f, z, 0.025f, bright);
                }
            }
            case ORBS -> {
                out = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
                for (int i = 0; i < 3 * amount; i++) {
                    float a = age * 0.12f + i * 6.283f / (3 * amount);
                    float x = (float) Math.cos(a) * 0.75f, z = (float) Math.sin(a) * 0.55f;
                    float y = 1 + (float) Math.sin(a * 2) * 0.4f;
                    diamond(out, pose, x, y, z, 0.11f, main);
                    diamond(out, pose, x, y, z - 0.01f, 0.055f, bright);
                }
            }
            case CHAINS -> {
                out = buffers.getBuffer(RenderType.entityTranslucentEmissive(LINK));
                for (int i = 0; i < 14 * amount; i++) {
                    float a = age * 0.08f + i * 0.45f;
                    float x = (float) Math.cos(a) * 0.62f, z = (float) Math.sin(a) * 0.45f;
                    float y = 0.15f + i * (1.7f / (14 * amount));
                    float w = i % 2 == 0 ? 0.09f : 0.04f;
                    quad(out, pose, x - w, y - 0.08f, x + w, y + 0.08f, z, bright);
                }
            }
            case THREADS -> {
                out = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
                for (int i = 0; i < 3 * amount; i++) {
                    float base = i * 2.1f, px = 0, py = 0, pz = 0;
                    for (int step = 0; step <= 10; step++) {
                        float h = step / 10f;
                        float a = base + h * 3.5f + age * 0.1f;
                        float r = 0.45f + 0.2f * (float) Math.sin(h * 9 + age * 0.25f + i);
                        float x = (float) Math.cos(a) * r, y = 0.1f + h * 1.9f, z = (float) Math.sin(a) * r;
                        if (step > 0) bolt(out, pose, px, py, pz, x, y, z, 0.02f, main);
                        px = x;
                        py = y;
                        pz = z;
                    }
                }
            }
            case DARK -> {
                out = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
                for (int i = 0; i < 12 * amount; i++) {
                    float y = (age * 0.025f + i * 0.29f) % 2.6f;
                    float x = (float) Math.sin(i * 1.9f + age * 0.05f) * 0.75f, z = (float) Math.cos(i * 1.9f) * 0.5f;
                    int fade = (int) (170 * (1 - y / 2.6f));
                    diamond(out, pose, x, y, z, 0.13f, (fade << 24) | 0x12041C);
                    diamond(out, pose, x, y + 0.04f, z - 0.01f, 0.035f, (fade << 24) | style.color());
                }
            }
            case NONE -> { }
        }
    }

    private static float spread(RandomSource random, float range) {
        return (random.nextFloat() - 0.5f) * 2 * range;
    }

    /** A thin strip between two points, widened sideways on screen. */
    private static void bolt(VertexConsumer out, PoseStack pose, float x0, float y0, float z0,
                             float x1, float y1, float z1, float width, int color) {
        float dx = x1 - x0, dy = y1 - y0;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        float sx = length < 1.0E-4f ? width : -dy / length * width, sy = length < 1.0E-4f ? 0 : dx / length * width;
        vertex(out, pose, x0 - sx, y0 - sy, z0, 0, 1, color);
        vertex(out, pose, x0 + sx, y0 + sy, z0, 1, 1, color);
        vertex(out, pose, x1 + sx, y1 + sy, z1, 1, 0, color);
        vertex(out, pose, x1 - sx, y1 - sy, z1, 0, 0, color);
    }

    private static void quad(VertexConsumer out, PoseStack pose, float x0, float y0, float x1, float y1,
                             float z, int color) {
        vertex(out, pose, x0, y0, z, 0, 1, color);
        vertex(out, pose, x1, y0, z, 1, 1, color);
        vertex(out, pose, x1, y1, z, 1, 0, color);
        vertex(out, pose, x0, y1, z, 0, 0, color);
    }

    private static void diamond(VertexConsumer out, PoseStack pose, float x, float y, float z, float r, int color) {
        vertex(out, pose, x - r, y, z, 0, 0.5f, color);
        vertex(out, pose, x, y - r, z, 0.5f, 1, color);
        vertex(out, pose, x + r, y, z, 1, 0.5f, color);
        vertex(out, pose, x, y + r, z, 0.5f, 0, color);
    }

    private static void vertex(VertexConsumer out, PoseStack pose, float x, float y, float z,
                               float u, float v, int color) {
        PoseStack.Pose last = pose.last();
        out.addVertex(last, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(last, 0, 1, 0);
    }
}

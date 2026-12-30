package dev.nenevolution.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.nenevolution.AuraStyle;
import dev.nenevolution.ClientState;
import dev.nenevolution.NenMod;
import dev.nenevolution.core.Ability;
import dev.nenevolution.core.Moves;
import dev.nenevolution.entity.NenCharacter;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.bus.api.EventPriority;

import java.util.Iterator;
import java.util.Map;

/** Draws the techniques in the world, so they are seen in first person too. */
@EventBusSubscriber(modid = NenMod.ID, value = Dist.CLIENT)
public final class AbilityEffects {
    private AbilityEffects() {}

    private static final ResourceLocation GLOW = NenMod.id("textures/entity/glow.png");
    private static final ResourceLocation WHITE = NenMod.id("textures/entity/white.png");
    private static final ResourceLocation LINK = NenMod.id("textures/entity/link.png");

    // Whole-body movement: sitting down, and the lean, lunge and spin of attacks.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeBody(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity e = event.getEntity();
        if (!(e instanceof Player) && !(e instanceof NenCharacter)) return;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        if (ClientState.meditating(e.getId())) pose.translate(0, -0.57, 0);
        float[] attack = AttackTracker.frame(e, event.getPartialTick());
        if (attack != null) {
            float w = attack[0], yaw = Mth.rotLerp(event.getPartialTick(), e.yBodyRotO, e.yBodyRot);
            // Turn so that +z is where the body faces, then move and tilt.
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            pose.translate(0, 0, attack[Moves.LUNGE] * w);
            pose.mulPose(Axis.YP.rotation(-attack[Moves.SPIN]));
            pose.translate(0, 0.9, 0);
            pose.mulPose(Axis.XP.rotation(attack[Moves.LEAN] * w));
            pose.translate(0, -0.9, 0);
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
        }
    }

    @SubscribeEvent
    public static void afterBody(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity e = event.getEntity();
        if (e instanceof Player || e instanceof NenCharacter) event.getPoseStack().popPose();
    }

    /** Everything needed to draw one frame. */
    private record Brush(PoseStack.Pose pose, MultiBufferSource.BufferSource buffers, Vec3 eye, Vec3 left, Vec3 up) {
        VertexConsumer buffer(ResourceLocation texture) {
            return buffers.getBuffer(RenderType.entityTranslucentEmissive(texture));
        }

        void vertex(VertexConsumer out, Vec3 p, float u, float v, int color) {
            out.addVertex(pose, (float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z))
                    .setColor(color)
                    .setUv(u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT)
                    .setNormal(pose, 0, 1, 0);
        }

        /** A strip from a to b that always shows its flat side to the camera. */
        void beam(ResourceLocation texture, Vec3 a, Vec3 b, double width, int color) {
            Vec3 side = b.subtract(a).cross(eye.subtract(a));
            if (side.lengthSqr() < 1.0E-8) return;
            side = side.normalize().scale(width);
            VertexConsumer out = buffer(texture);
            vertex(out, a.subtract(side), 0, 1, color);
            vertex(out, a.add(side), 1, 1, color);
            vertex(out, b.add(side), 1, 0, color);
            vertex(out, b.subtract(side), 0, 0, color);
        }

        /** A square facing the camera. */
        void sprite(ResourceLocation texture, Vec3 p, double radius, int color) {
            Vec3 l = left.scale(radius), u = up.scale(radius);
            VertexConsumer out = buffer(texture);
            vertex(out, p.add(l).subtract(u), 0, 1, color);
            vertex(out, p.subtract(l).subtract(u), 1, 1, color);
            vertex(out, p.subtract(l).add(u), 1, 0, color);
            vertex(out, p.add(l).add(u), 0, 0, color);
        }

        /** A glowing ball: a soft halo with a bright core. */
        void orb(Vec3 p, double radius, AuraStyle style, int alpha) {
            sprite(GLOW, p, radius * 2, argb(alpha, style.color()));
            sprite(GLOW, p, radius, argb(alpha, style.light()));
        }

        /** A ring around a point, flat on the plane of the two axes. */
        void ring(ResourceLocation texture, Vec3 center, Vec3 x, Vec3 y, double radius, double width, int color) {
            Vec3 last = center.add(x.scale(radius));
            for (int i = 1; i <= 24; i++) {
                double a = Math.PI * 2 * i / 24;
                Vec3 next = center.add(x.scale(Math.cos(a) * radius)).add(y.scale(Math.sin(a) * radius));
                beam(texture, last, next, width, color);
                last = next;
            }
        }
    }

    private static int argb(int alpha, int rgb) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    @SubscribeEvent
    public static void onLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES
                || (ClientState.CASTS.isEmpty() && ClientState.ENS.isEmpty())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Camera camera = event.getCamera();
        Brush brush = new Brush(event.getPoseStack().last(), mc.renderBuffers().bufferSource(), camera.getPosition(),
                new Vec3(camera.getLeftVector()), new Vec3(camera.getUpVector()));

        for (Iterator<Map.Entry<Integer, ClientState.Casting>> it = ClientState.CASTS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, ClientState.Casting> entry = it.next();
            ClientState.Casting c = entry.getValue();
            Ability ability = Ability.values()[c.ability()];
            float time = mc.level.getGameTime() - c.start() + partial;
            Entity caster = mc.level.getEntity(entry.getKey());
            if (!(caster instanceof LivingEntity living) || time > ability.duration + 14 || time < -1) {
                it.remove();
                continue;
            }
            // Without Nen only conjured things can be seen.
            if (ClientState.stage == 0 && ability != Ability.CHAIN) continue;
            AuraStyle style = caster instanceof NenCharacter n ? AuraStyle.of(n.persona)
                    : AuraEffects.playerStyle(caster.getId());
            draw(brush, living, mc.level.getEntity(c.targetId()), ability, style, time, partial);
        }
        for (Iterator<Map.Entry<Integer, ClientState.Casting>> it = ClientState.ENS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, ClientState.Casting> entry = it.next();
            float time = mc.level.getGameTime() - entry.getValue().start() + partial;
            Entity caster = mc.level.getEntity(entry.getKey());
            if (caster == null || time > 30 || time < -1) {
                it.remove();
                continue;
            }
            if (ClientState.stage == 0) continue;
            // En spreads out from its user as a widening circle.
            double radius = entry.getValue().targetId() * Math.min(1, time / 14);
            int color = argb((int) (220 * Math.min(1, (30 - time) / 12)), AuraEffects.playerStyle(caster.getId()).color());
            Vec3 base = caster.getPosition(partial);
            brush.ring(WHITE, base.add(0, 0.1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), radius, 0.09, color);
            brush.ring(WHITE, base.add(0, 1.4, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), radius * 0.93, 0.04, color);
        }
        for (ResourceLocation texture : new ResourceLocation[]{GLOW, WHITE, LINK}) {
            brush.buffers().endBatch(RenderType.entityTranslucentEmissive(texture));
        }
    }

    private static void draw(Brush b, LivingEntity caster, Entity target, Ability ability, AuraStyle style,
                             float time, float partial) {
        Vec3 look = caster.getViewVector(partial);
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        Vec3 right = new Vec3(-flat.z, 0, flat.x);
        Vec3 base = caster.getPosition(partial);
        Vec3 hand = base.add(0, 1.15, 0).add(flat.scale(0.65)).add(right.scale(0.3));
        Vec3 chest = base.add(0, 1.2, 0).add(flat.scale(0.6));
        Vec3 end = target != null ? target.getPosition(partial).add(0, target.getBbHeight() * 0.55, 0)
                : caster.getEyePosition(partial).add(look.scale(8));
        float wind = Math.max(0, Math.min(1, time / ability.windup));
        float after = time - ability.windup;
        RandomSource random = RandomSource.create(caster.getId() * 31L + (long) time);
        Vec3 x = new Vec3(1, 0, 0), y = new Vec3(0, 1, 0), z = new Vec3(0, 0, 1);

        // Gathering: aura streams into the hand.
        if (after < 0) {
            Vec3 focus = ability == Ability.BOLT || ability == Ability.THREADS ? chest
                    : ability == Ability.ORB ? base.add(0, 2.3, 0).add(right.scale(0.35))
                    : ability == Ability.NARUKAMI ? base.add(0, 2.4, 0)
                    : ability == Ability.FIST || ability == Ability.JAJANKEN ? base.add(0, 0.95, 0).add(right.scale(0.45)).subtract(flat.scale(0.3)) : hand;
            b.orb(focus, 0.08 + 0.2 * wind, style, 230);
            for (int i = 0; i < 9; i++) {
                Vec3 from = new Vec3(spread(random), spread(random), spread(random)).normalize();
                double r = 0.9 - 0.6 * wind;
                b.beam(WHITE, focus.add(from.scale(r + 0.35)), focus.add(from.scale(r)), 0.015, argb(200, style.light()));
            }
            b.ring(WHITE, base.add(0, 0.05 + wind * 0.2, 0), x, z, 0.5 + wind * 0.7, 0.04, argb((int) (180 * wind), style.color()));
            return;
        }

        float fade = Math.max(0, 1 - after / Math.max(1, ability.duration - ability.windup));
        switch (ability) {
            case JAJANKEN -> {
                // A heavy burst right at the fist, with the ground breaking outwards.
                Vec3 impact = base.add(0, 1.1, 0).add(flat.scale(1.6));
                b.orb(impact, 0.7 + after * 0.14, style, (int) (255 * fade));
                for (int i = 0; i < 3; i++) {
                    b.ring(WHITE, impact, right, y, 0.4 + after * (0.22 + i * 0.13), 0.11 * fade,
                            argb((int) (255 * fade), style.light()));
                    b.ring(WHITE, base.add(0, 0.08 + i * 0.05, 0).add(flat.scale(1.6)), x, z, after * (0.25 + i * 0.18),
                            0.16 * fade, argb((int) (230 * fade), style.color()));
                }
                for (int i = 0; i < 22; i++) {
                    Vec3 dir = new Vec3(spread(random), spread(random), spread(random)).normalize();
                    b.beam(GLOW, impact.add(dir.scale(0.3)), impact.add(dir.scale(0.8 + after * 0.22)), 0.12,
                            argb((int) (230 * fade), style.color()));
                }
            }
            case NARUKAMI -> {
                // Lightning falls on the target from above.
                for (int strand = 0; strand < 4; strand++) {
                    Vec3 last = end.add(spread(random) * 0.6, 6, spread(random) * 0.6);
                    for (int i = 1; i <= 10; i++) {
                        Vec3 next = end.add(spread(random) * 0.7, 6 - i * 0.6, spread(random) * 0.7);
                        if (i == 10) next = end.add(0, -0.6, 0);
                        b.beam(GLOW, last, next, 0.2, argb((int) (230 * fade), style.color()));
                        b.beam(WHITE, last, next, 0.03, argb((int) (255 * fade), style.light()));
                        last = next;
                    }
                }
                b.orb(end, 0.6, style, (int) (255 * fade));
                b.ring(WHITE, end.add(0, -0.7, 0), x, z, after * 0.25, 0.1 * fade, argb((int) (230 * fade), style.light()));
            }
            case GUM -> {
                // Elastic aura stuck to the target, wobbling while it shrinks.
                double reach = Math.min(1, after / 4);
                for (int strand = 0; strand < 2; strand++) {
                    Vec3 last = hand;
                    for (int i = 1; i <= 14; i++) {
                        double k = i / 14.0 * reach;
                        double wave = Math.sin(k * 8 + time * 0.9 + strand * 3) * 0.14 * Math.sin(Math.PI * i / 14.0) * fade;
                        Vec3 next = hand.lerp(end, k).add(right.scale(wave)).add(0, wave, 0);
                        double width = 0.05 + 0.07 * Math.abs(i - 7) / 7.0;
                        b.beam(GLOW, last, next, width * 2, argb(230, 0xFF4FA8));
                        b.beam(WHITE, last, next, width * 0.35, argb(230, 0xFFC0E0));
                        last = next;
                    }
                }
                b.orb(hand.lerp(end, reach), 0.22, style, 230);
            }
            case FIST -> {
                Vec3 impact = base.add(0, 1.1, 0).add(flat.scale(1.8));
                b.orb(impact, 0.3 + after * 0.09, style, (int) (255 * fade));
                b.ring(WHITE, impact, right, y, 0.3 + after * 0.3, 0.09 * fade, argb((int) (255 * fade), style.light()));
                b.ring(WHITE, base.add(0, 0.08, 0).add(flat.scale(1.8)), x, z, after * 0.35, 0.13 * fade,
                        argb((int) (220 * fade), style.color()));
                for (int i = 0; i < 14; i++) {
                    Vec3 dir = new Vec3(spread(random), spread(random), spread(random)).normalize();
                    b.beam(WHITE, impact.add(dir.scale(after * 0.15)), impact.add(dir.scale(after * 0.15 + 0.5)),
                            0.02, argb((int) (255 * fade), style.light()));
                }
            }
            case BOLT -> {
                for (int strand = 0; strand < 3; strand++) {
                    Vec3 last = hand;
                    for (int i = 1; i <= 9; i++) {
                        Vec3 next = hand.lerp(end, i / 9.0);
                        if (i < 9) next = next.add(spread(random) * 0.7, spread(random) * 0.7, spread(random) * 0.7);
                        b.beam(GLOW, last, next, 0.13, argb((int) (230 * fade), style.color()));
                        b.beam(WHITE, last, next, 0.018, argb((int) (255 * fade), style.light()));
                        last = next;
                    }
                }
                b.orb(end, 0.35, style, (int) (255 * fade));
            }
            case ORB -> {
                float travel = target == null ? 8 : (float) (hand.distanceTo(end) / 1.2);
                float k = after / Math.max(1, travel);
                if (k < 1) {
                    for (int i = 6; i >= 0; i--) {
                        double at = Math.max(0, k - i * 0.05);
                        b.orb(hand.lerp(end, at), 0.3 - i * 0.033, style, 255 - i * 32);
                    }
                } else {
                    float burst = after - travel, out = Math.max(0, 1 - burst / 10);
                    b.orb(end, 0.35 + burst * 0.1, style, (int) (255 * out));
                    b.ring(WHITE, end, x, z, burst * 0.28, 0.07 * out, argb((int) (230 * out), style.light()));
                }
            }
            case CHAIN -> {
                double reach = Math.min(1, after / 5);
                int links = (int) Math.max(4, hand.distanceTo(end) / 0.17);
                Vec3 last = hand;
                for (int i = 1; i <= links * reach; i++) {
                    double k = (double) i / links;
                    Vec3 p = hand.lerp(end, k).add(0, -0.35 * Math.sin(Math.PI * k) * (1 - fade), 0);
                    b.sprite(LINK, p, i % 2 == 0 ? 0.11 : 0.085, argb(255, style.light()));
                    b.beam(WHITE, last, p, 0.012, argb(200, style.color()));
                    last = p;
                }
                if (reach >= 1 && target != null && fade > 0.05) {
                    for (int ring = 0; ring < 3; ring++) {
                        for (int i = 0; i < 14; i++) {
                            double a = i * Math.PI / 7 + time * 0.07 * (ring % 2 == 0 ? 1 : -1);
                            b.sprite(LINK, end.add(Math.cos(a) * 0.55, (ring - 1) * 0.45, Math.sin(a) * 0.55),
                                    0.09, argb(255, style.light()));
                        }
                    }
                }
            }
            case THREADS -> {
                for (int strand = 0; strand < 5; strand++) {
                    Vec3 last = chest.add(right.scale((strand - 2) * 0.17));
                    for (int i = 1; i <= 14; i++) {
                        double k = i / 14.0, wave = Math.sin(k * 9 - time * 0.6 + strand * 1.7) * 0.22 * Math.sin(Math.PI * k);
                        Vec3 p = chest.add(right.scale((strand - 2) * 0.17)).lerp(end, k).add(right.scale(wave)).add(0, wave * 0.6, 0);
                        b.beam(WHITE, last, p, 0.016, argb((int) (110 + 140 * fade), strand % 2 == 0 ? style.light() : style.color()));
                        last = p;
                    }
                }
                if (target != null) {
                    for (int i = 0; i < 3; i++) {
                        b.ring(WHITE, end.add(0, (i - 1) * 0.4 + Math.sin(time * 0.2 + i) * 0.08, 0), x, z, 0.55, 0.022,
                                argb((int) (90 + 160 * fade), style.color()));
                    }
                }
            }
            case DRAIN -> {
                for (int strand = 0; strand < 3; strand++) {
                    Vec3 last = end;
                    for (int i = 1; i <= 12; i++) {
                        double k = i / 12.0, a = k * 7 + time * 0.35 + strand * 2.1, r = 0.4 * Math.sin(Math.PI * k);
                        Vec3 p = end.lerp(chest, k).add(right.scale(Math.cos(a) * r)).add(0, Math.sin(a) * r, 0);
                        b.beam(GLOW, last, p, 0.19, argb((int) (210 * fade), 0x16041F));
                        b.beam(WHITE, last, p, 0.02, argb((int) (255 * fade), style.color()));
                        last = p;
                    }
                }
                for (int i = 0; i < 6; i++) {
                    b.orb(end.lerp(chest, (time * 0.07 + i / 6.0) % 1), 0.09, style, (int) (255 * fade));
                }
                b.orb(chest, 0.25, style, (int) (200 * fade));
            }
        }
    }

    private static double spread(RandomSource random) {
        return random.nextDouble() - 0.5;
    }
}

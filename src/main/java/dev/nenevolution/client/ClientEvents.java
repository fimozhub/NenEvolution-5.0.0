package dev.nenevolution.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.nenevolution.ClientState;
import dev.nenevolution.Net;
import dev.nenevolution.NenMod;
import dev.nenevolution.core.Ability;
import dev.nenevolution.core.NenType;
import dev.nenevolution.core.Nen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NenMod.ID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().player == null) return;
        while (ClientSetup.TEN.consumeClick()) PacketDistributor.sendToServer(new Net.Toggle(Nen.Mode.TEN.ordinal()));
        while (ClientSetup.ZETSU.consumeClick()) PacketDistributor.sendToServer(new Net.Toggle(Nen.Mode.ZETSU.ordinal()));
        while (ClientSetup.REN.consumeClick()) PacketDistributor.sendToServer(new Net.Toggle(Nen.Mode.REN.ordinal()));
        while (ClientSetup.COMBAT.consumeClick()) PacketDistributor.sendToServer(new Net.Toggle(Net.COMBAT));
        while (ClientSetup.MEDITATE.consumeClick()) PacketDistributor.sendToServer(new Net.Toggle(Net.MEDITATE));
        while (ClientSetup.CAST.consumeClick()) PacketDistributor.sendToServer(new Net.Toggle(Net.CAST));
        while (ClientSetup.NEXT.consumeClick()) PacketDistributor.sendToServer(new Net.Toggle(Net.NEXT));
        while (ClientSetup.SPECIAL.consumeClick()) PacketDistributor.sendToServer(new Net.Toggle(Net.SPECIAL));
        while (ClientSetup.EN.consumeClick()) PacketDistributor.sendToServer(new Net.Toggle(Net.EN));
        while (ClientSetup.SHEET.consumeClick()) Minecraft.getInstance().setScreen(new NenScreen());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.clear();
    }

    /** The camera trembles under heavy aura. */
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (ClientState.pressure < 2) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        double time = mc.player.tickCount + event.getPartialTick();
        float strength = (ClientState.pressure - 1) * 0.8f;
        event.setRoll(event.getRoll() + (float) Math.sin(time * 0.35) * strength);
        event.setPitch(event.getPitch() + (float) Math.sin(time * 1.9) * strength * 0.3f);
    }

    private static final ResourceLocation FRAME = NenMod.id("textures/gui/nen_frame.png");
    private static final ResourceLocation FILL = NenMod.id("textures/gui/nen_fill.png");
    private static final ResourceLocation EDGE = NenMod.id("textures/gui/edge.png");

    static void renderHud(GuiGraphics gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        int x = 6, y = 6; // top left, clear of the chat
        if (ClientState.pressure > 0) darkness(gui);

        if (ClientState.combat) {
            edges(gui, mc);
            RenderSystem.enableBlend();
            gui.blit(FRAME, x, y, 182, 26, 0, 0, 364, 52, 364, 52);
            int width = 140 * ClientState.aura / 100;
            if (width > 0) {
                gui.blit(FILL, x + 31, y + 9, width, 8, 0, 0, 281 * ClientState.aura / 100, 15, 281, 15);
            }
            RenderSystem.disableBlend();
            int max = ClientState.SHEET[ClientState.MAX_AURA];
            gui.drawString(mc.font, Component.translatable("hud.nenevolution.mode." + ClientState.mode)
                            .append("  " + max * ClientState.aura / 100 + "/" + max), x + 34, y + 28, 0xE0D0FF);
            int type = ClientState.type(mc.player.getId());
            if (type >= 0) {
                Ability ability = Ability.values()[ClientState.selected];
                int percent = (int) Math.round(Ability.affinity(NenType.values()[type], ability.type) * 100);
                gui.drawString(mc.font, Component.translatable("hud.nenevolution.ability",
                        Component.translatable("ability.nenevolution." + ability.id()), percent), x + 34, y + 39, 0xBFE6FF);
            }
        }

        // The lesson hint shows with the bar, or while meditating.
        if (ClientState.combat || ClientState.meditating || ClientState.stage == 0) {
            Nen nen = new Nen();
            nen.stage = Nen.Stage.values()[ClientState.stage];
            if (nen.required() > 0 && (ClientState.stage > 0 || ClientState.lesson)) {
                int percent = Math.min(100, ClientState.progress * 100 / nen.required());
                Component task = percent >= 100
                        ? Component.translatable("hud.nenevolution.ready")
                        : Component.translatable("hud.nenevolution.task." + ClientState.stage, percent);
                gui.drawString(mc.font, task, x, ClientState.combat ? y + 52 : y, 0xFFE08A);
            }
        }
        if (ClientState.meditating) {
            gui.drawCenteredString(mc.font, Component.translatable("hud.nenevolution.meditating"),
                    gui.guiWidth() / 2, gui.guiHeight() / 2 + 20, 0xBFE6FF);
        }
    }

    /** Dark edges closing in: felt even by those who cannot see aura. */
    private static void darkness(GuiGraphics gui) {
        RenderSystem.enableBlend();
        gui.setColor(0.05f, 0, 0.08f, Math.min(1, 0.45f * ClientState.pressure));
        for (int i = 0; i < ClientState.pressure; i++) {
            gui.blit(EDGE, 0, 0, gui.guiWidth(), gui.guiHeight(), 0, 0, 256, 144, 256, 144);
        }
        gui.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    /** In first person the body is not visible, so the aura shows at the edges of the screen. */
    private static void edges(GuiGraphics gui, Minecraft mc) {
        boolean ren = ClientState.mode == Nen.Mode.REN.ordinal();
        if (!mc.options.getCameraType().isFirstPerson() || (!ren && ClientState.mode != Nen.Mode.TEN.ordinal())) return;
        int rgb = AuraEffects.playerStyle(mc.player.getId()).color();
        float pulse = 0.85f + 0.15f * (float) Math.sin(mc.player.tickCount * 0.5f);
        RenderSystem.enableBlend();
        gui.setColor(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f,
                (ren ? 0.9f : 0.3f) * pulse);
        gui.blit(EDGE, 0, 0, gui.guiWidth(), gui.guiHeight(), 0, 0, 256, 144, 256, 144);
        gui.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }
}

package dev.nenevolution.client;

import dev.nenevolution.ClientState;
import dev.nenevolution.Net;
import dev.nenevolution.core.Art;
import dev.nenevolution.core.Progress;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** The character window: level, attributes, masteries and martial arts. */
public class NenScreen extends Screen {
    private static final int WIDTH = 320, HEIGHT = 226, ROW = 15;
    private static final String[] NAMES = {"strength", "speed", "vitality", "volume", "enhancement", "transmutation",
            "emission", "conjuration", "manipulation", "specialization"};
    private static final int[] COLORS = {0xE06060, 0x60C0E0, 0x70D070, 0xB090FF, 0xFFCD3C, 0x6EBEFF, 0xFF9030,
            0x50DC96, 0x40D0D8, 0xC060F0};

    private final List<Button> plus = new ArrayList<>();
    private final Button[] arts = new Button[Art.values().length];
    private int left, top;

    public NenScreen() {
        super(Component.translatable("screen.nenevolution.title"));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = Math.max(2, (height - HEIGHT) / 2);
        plus.clear();
        for (int i = 0; i < Progress.STATS; i++) {
            int stat = i;
            // Shift adds ten points at once.
            plus.add(addRenderableWidget(Button.builder(Component.literal("+"), b -> send(
                            (hasShiftDown() ? Net.SPEND_TEN : Net.SPEND) + stat))
                    .bounds(left + 180, rowY(i) - 3, 14, 13).build()));
        }
        for (Art art : Art.values()) {
            arts[art.ordinal()] = addRenderableWidget(Button.builder(
                            Component.translatable("art.nenevolution." + art.id()), b -> send(Net.ART + art.ordinal()))
                    .bounds(left + 208, top + 48 + art.ordinal() * 30, 104, 16).build());
        }
    }

    private int rowY(int i) {
        // A gap separates the body from the masteries.
        return top + 50 + i * ROW + (i >= Progress.MASTERY ? 14 : 0);
    }

    private static void send(int request) {
        PacketDistributor.sendToServer(new Net.Toggle(request));
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (ClientSetup.SHEET.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partial) {
        int[] s = ClientState.SHEET;
        for (int i = 0; i < plus.size(); i++) {
            plus.get(i).active = s[ClientState.POINTS] > 0 && s[ClientState.STATS + i] < Progress.CAP;
        }
        for (Art art : Art.values()) arts[art.ordinal()].active = s[ClientState.ART] != art.ordinal();
        // Draws the background and the buttons; everything below goes on top.
        super.render(gui, mouseX, mouseY, partial);

        gui.drawCenteredString(font, title, left + WIDTH / 2, top + 4, 0xFFFFFF);
        gui.drawString(font, Component.translatable("screen.nenevolution.level", s[ClientState.LEVEL],
                s[ClientState.POINTS]), left + 8, top + 18, 0xFFE08A);
        int needed = Math.max(1, s[ClientState.XP_NEEDED]);
        gui.fill(left + 8, top + 30, left + 194, top + 35, 0xFF302840);
        gui.fill(left + 8, top + 30, left + 8 + 186 * s[ClientState.XP] / needed, top + 35, 0xFF9060E0);
        gui.drawString(font, Component.translatable("screen.nenevolution.aura", s[ClientState.AURA],
                s[ClientState.MAX_AURA]), left + 208, top + 18, 0xD0C0FF);

        int type = s[ClientState.TYPE] - 1;
        gui.drawString(font, Component.translatable("screen.nenevolution.mastery"), left + 8,
                rowY(Progress.MASTERY) - 13, 0xA0A0C0);
        for (int i = 0; i < Progress.STATS; i++) {
            int y = rowY(i), value = s[ClientState.STATS + i];
            boolean own = i == Progress.MASTERY + type;
            Component name = Component.translatable("stat.nenevolution." + NAMES[i]);
            gui.drawString(font, own ? Component.literal("★ ").append(name) : name, left + 8, y, own ? 0xFFFFFF : 0xC0C0C0);
            gui.fill(left + 100, y + 1, left + 150, y + 7, 0xFF302840);
            gui.fill(left + 100, y + 1, left + 100 + value / 2, y + 7, 0xFF000000 | COLORS[i]);
            gui.drawString(font, String.valueOf(value), left + 155, y, 0xFFFFFF);
        }

        gui.drawString(font, Component.translatable("screen.nenevolution.arts"), left + 208, top + 36, 0xA0A0C0);
        for (Art art : Art.values()) {
            int y = top + 66 + art.ordinal() * 30;
            boolean chosen = s[ClientState.ART] == art.ordinal();
            Component text = Component.translatable("screen.nenevolution.art_level", s[ClientState.ARTS + art.ordinal()]);
            if (art.level > s[ClientState.LEVEL]) {
                text = Component.translatable("screen.nenevolution.art_locked", art.level);
            }
            gui.drawString(font, text, left + 210, y, chosen ? 0x80FF80 : 0x909090);
        }
        gui.drawString(font, Component.translatable("screen.nenevolution.hint"), left + 8, top + HEIGHT - 10, 0x808080);
    }
}

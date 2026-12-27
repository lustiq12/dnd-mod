package net.luderspieler.dnd.tutorial;

import net.luderspieler.dnd.generalConfigs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.List;

/** Small box on the right edge. It never pauses the game and waits while a screen is open. */
@EventBusSubscriber(modid = "dnd", value = Dist.CLIENT)
public class TutorialOverlay {

    private static final int WIDTH = 170;
    private static final int DURATION = 240;

    private static Tutorial current;
    private static int ticksLeft;

    public static void show(Tutorial tutorial) {
        current = tutorial;
        ticksLeft = DURATION;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (current == null || Minecraft.getInstance().screen != null) return;
        if (--ticksLeft <= 0) current = null;
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (current == null || mc.screen != null) return;

        GuiGraphics g = event.getGuiGraphics();
        List<FormattedCharSequence> lines = mc.font.split(current.text(), WIDTH - 10);
        int x = g.guiWidth() - WIDTH - 5;
        int y = 30;
        int height = 20 + lines.size() * 10;

        g.fill(x, y, x + WIDTH, y + height, generalConfigs.COLOR_PANEL_BG);
        generalConfigs.renderGreenEdge(g, x, y, WIDTH, height);
        g.drawString(mc.font, current.title, x + 5, y + 5, generalConfigs.COLOR_ACCENT_GOLD, false);

        int lineY = y + 17;
        for (FormattedCharSequence line : lines) {
            g.drawString(mc.font, line, x + 5, lineY, generalConfigs.TEXT_WHITE, false);
            lineY += 10;
        }
    }
}
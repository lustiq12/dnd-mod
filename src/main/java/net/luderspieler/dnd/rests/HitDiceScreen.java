package net.luderspieler.dnd.rests;

import net.luderspieler.dnd.generalConfigs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class HitDiceScreen extends Screen {

    private final int dice;
    private final int healPerDie;
    private int count = 0;

    public HitDiceScreen(int dice, int healPerDie) {
        super(Component.literal("Hit Dice"));
        this.dice = dice;
        this.healPerDie = healPerDie;
    }

    @Override
    protected void init() {
        super.init();
        int cx = this.width / 2;
        int cy = this.height / 2;

        this.addRenderableWidget(Button.builder(Component.literal("-"),
                b -> count = Math.max(0, count - 1)).bounds(cx - 60, cy, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("+"),
                b -> count = Math.min(dice, count + 1)).bounds(cx + 40, cy, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Heal"), b -> {
            if (count > 0) SpendHitDicePacket.send(count);
            this.onClose();
        }).bounds(cx - 65, cy + 30, 60, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Skip"),
                b -> this.onClose()).bounds(cx + 5, cy + 30, 60, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fillGradient(0, 0, this.width, this.height,
                generalConfigs.COLOR_DEATH_OVERLAY_TOP,
                generalConfigs.COLOR_DEATH_OVERLAY_BOTTOM);

        super.render(g, mouseX, mouseY, partial);

        int cx = this.width / 2;
        int cy = this.height / 2;
        g.drawCenteredString(this.font, "Spend Hit Dice", cx, cy - 50, generalConfigs.COLOR_ACCENT_GOLD);
        g.drawCenteredString(this.font, "Hit Dice left: " + dice, cx, cy - 34, generalConfigs.TEXT_GRAY);
        g.drawCenteredString(this.font, "Heals " + (count * healPerDie / 2) + " hearts", cx, cy - 14, generalConfigs.TEXT_WHITE);
        g.drawCenteredString(this.font, String.valueOf(count), cx, cy + 6, generalConfigs.TEXT_WHITE);
    }
}
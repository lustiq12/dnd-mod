package net.luderspieler.dnd.quickwheel;

import net.luderspieler.dnd.generalConfigs;
import net.luderspieler.dnd.network.DndModVariables;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Slot picker opened by Shift+click in the spell and ability wheels. Shift+click on a slot clears it. */
public class QuickSlotPopup extends Screen {

    private static final int ROWS = 5;
    private static final int BTN_W = 104;
    private static final int BTN_H = 20;
    private static final int GAP = 4;

    private final Screen parent;
    private final String ring;
    private final String id;
    private final int grade;
    private final String extra;

    private int bx, by, bw, bh;

    public QuickSlotPopup(Screen parent, String ring, String id, int grade, String extra) {
        super(Component.literal("Assign Quick Slot"));
        this.parent = parent;
        this.ring = ring;
        this.id = id;
        this.grade = grade;
        this.extra = extra;
    }

    private String displayName() {
        return QuickWheelData.pretty(extra.isEmpty() ? id : extra);
    }

    @Override
    protected void init() {
        super.init();
        bw = 2 * BTN_W + GAP + 24;
        bh = 40 + ROWS * (BTN_H + GAP) + 34;
        bx = (this.width - bw) / 2;
        by = (this.height - bh) / 2;

        var player = Minecraft.getInstance().player;
        QuickWheelData.Slot[] slots = new QuickWheelData.Slot[QuickWheelData.SLOT_COUNT];
        java.util.Arrays.fill(slots, QuickWheelData.EMPTY);
        if (player != null) {
            var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
            slots = QuickWheelData.parse(QuickWheelData.RING_SPELL.equals(ring) ? vars.QuickSpells : vars.QuickAbilities);
        }

        for (int i = 0; i < QuickWheelData.SLOT_COUNT; i++) {
            final int slotIndex = i;
            QuickWheelData.Slot s = slots[i];
            String content = s.isEmpty() ? "-" : this.font.plainSubstrByWidth(
                    QuickWheelData.pretty(s.extra().isEmpty() ? s.id() : s.extra()), BTN_W - 30);
            int col = i / ROWS;
            int row = i % ROWS;
            this.addRenderableWidget(Button.builder(Component.literal((i + 1) + ": " + content), b -> assign(slotIndex))
                    .bounds(bx + 12 + col * (BTN_W + GAP), by + 24 + row * (BTN_H + GAP), BTN_W, BTN_H).build());
        }

        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> this.minecraft.setScreen(parent))
                .bounds(bx + bw / 2 - 40, by + bh - 28, 80, 20).build());
    }

    private void assign(int slotIndex) {
        if (hasShiftDown()) {
            QuickSlotAssignPacket.send(ring, slotIndex, "", 0, "");
        } else {
            QuickSlotAssignPacket.send(ring, slotIndex, id, grade, extra);
        }
        this.minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        parent.render(g, -1, -1, partial);
        g.fill(0, 0, this.width, this.height, generalConfigs.COLOR_SCREEN_OVERLAY);

        g.fill(bx, by, bx + bw, by + bh, generalConfigs.COLOR_PANEL_BG);
        generalConfigs.renderGreenEdge(g, bx, by, bw, bh);

        g.drawCenteredString(this.font, "Assign: " + displayName(), bx + bw / 2, by + 8, generalConfigs.COLOR_ACCENT_GOLD);
        g.drawCenteredString(this.font, "Shift+click a slot to clear it", bx + bw / 2, by + bh - 40, generalConfigs.TEXT_GRAY);

        super.render(g, mouseX, mouseY, partial);
    }
}
package net.luderspieler.dnd.npc.screens;

import net.luderspieler.dnd.generalConfigs;
import net.luderspieler.dnd.npc.NpcConfiguration;
import net.luderspieler.dnd.npc.NpcDataAccess;
import net.luderspieler.dnd.npc.NpcDialogNode;
import net.luderspieler.dnd.npc.NpcDialogOption;
import net.luderspieler.dnd.npc.NpcJson;
import net.luderspieler.dnd.npc.network.ChooseNpcDialogOptionPacket;
import net.luderspieler.dnd.npc.network.CloseNpcDialogPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;

/**
 * The NPC's whole dialog tree is read straight off the entity via NpcDataAccess (it is already
 * synced like any other MCreator entity data field) - the server only needs to say which node
 * id is currently active.
 */
public class NpcDialogScreen extends Screen {

    private static final int BUBBLE_W = 220;
    private static final int BUBBLE_H = 200;
    private static final int BUST_SIZE = 100;
    private static final int BUST_SCALE = 30;
    private static final int OPTION_ROW_H = 14;
    private static final int OPTION_TEXT_X = 22;
    private static final int LINE_H = 9;
    private static final int TEXT_TOP = 16;

    private final int entityId;
    private String currentNodeId;
    private NpcConfiguration config;
    private int npcScroll = 0;

    public NpcDialogScreen(int entityId, String nodeId) {
        super(Component.literal("Dialog"));
        this.entityId = entityId;
        this.currentNodeId = nodeId;
    }

    public int getEntityId() {
        return entityId;
    }

    /** Both bubbles share one width that shrinks on narrow screens. */
    private int bubbleW() {
        return Math.max(100, Math.min(BUBBLE_W, this.width - BUST_SIZE - 40));
    }

    private List<FormattedCharSequence> optionLines(NpcDialogOption option) {
        return this.font.split(Component.literal(option.text()), bubbleW() - OPTION_TEXT_X - 6);
    }

    private int optionRowH(NpcDialogOption option) {
        return Math.max(OPTION_ROW_H, optionLines(option).size() * LINE_H + 5);
    }

    private int playerBubbleH(NpcDialogNode node) {
        int needed = 16;
        if (node != null) {
            for (NpcDialogOption option : node.options()) needed += optionRowH(option);
        }
        int base = Math.min(BUBBLE_H, Math.max(60, (this.height - 100) / 2));
        return Math.max(needed, base);
    }

    private int npcTextH(NpcDialogNode node) {
        if (node == null) return 0;
        return TEXT_TOP + this.font.split(Component.literal(node.text()), bubbleW() - 12).size() * LINE_H + 6;
    }

    /** Grows with the text but never overlaps the player bubble below. */
    private int npcBubbleH(NpcDialogNode node) {
        int playerTop = this.height - playerBubbleH(node) - 40;
        int available = Math.max(40, playerTop - 30);
        return Math.min(available, Math.max(BUBBLE_H, npcTextH(node)));
    }

    private int maxNpcScroll(NpcDialogNode node) {
        return Math.max(0, npcTextH(node) - npcBubbleH(node));
    }

    @Override
    protected void init() {
        super.init();
        loadConfig();
        rebuildOptionButtons();
    }

    public void updateNode(String nodeId) {
        this.currentNodeId = nodeId;
        this.npcScroll = 0;
        loadConfig();
        this.clearWidgets();
        rebuildOptionButtons();
    }

    private void loadConfig() {
        Entity entity = this.minecraft.level == null ? null : this.minecraft.level.getEntity(entityId);
        this.config = entity == null ? null : NpcJson.configFromJson(NpcDataAccess.getConfiguration(entity));
    }

    private NpcDialogNode currentNode() {
        return config == null ? null : config.nodes().get(currentNodeId);
    }

    private void rebuildOptionButtons() {
        NpcDialogNode node = currentNode();
        if (node == null) return;

        int bubbleX = this.width - BUST_SIZE - 20 - bubbleW() - 10;
        int rowY = this.height - playerBubbleH(node) - 40 + 10;

        List<NpcDialogOption> options = node.options();
        for (int i = 0; i < options.size(); i++) {
            final int optionIndex = i;
            this.addRenderableWidget(Button.builder(Component.literal(">"), b -> chooseOption(optionIndex))
                    .bounds(bubbleX + 6, rowY, 12, 12).build());
            rowY += optionRowH(options.get(i));
        }
    }

    private void chooseOption(int optionIndex) {
        ClientPacketDistributor.sendToServer(new ChooseNpcDialogOptionPacket(entityId, optionIndex));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        // If the entity data was still in flight on the very first click, the config loads here once it arrives
        if (this.config == null) {
            loadConfig();
            if (this.config != null) {
                this.clearWidgets();
                rebuildOptionButtons();
            }
        }

        g.fill(0, 0, this.width, this.height, generalConfigs.COLOR_SCREEN_OVERLAY);

        NpcDialogNode node = currentNode();
        Entity npcEntity = this.minecraft.level == null ? null : this.minecraft.level.getEntity(entityId);

        renderNpcBubble(g, npcEntity, node);
        renderPlayerBubble(g, node);

        super.render(g, mouseX, mouseY, partial);
    }

    private void renderNpcBubble(GuiGraphics g, Entity npcEntity, NpcDialogNode node) {
        int busX = 20;
        int busY = 20;

        g.fill(busX, busY, busX + BUST_SIZE, busY + BUST_SIZE, generalConfigs.COLOR_PANEL_BG);
        generalConfigs.renderGreenEdge(g, busX, busY, BUST_SIZE, BUST_SIZE);
        if (npcEntity instanceof LivingEntity living) {
            renderBust(g, busX, busY, living);
        }

        int bubbleX = busX + BUST_SIZE + 10;
        int bubbleY = busY;
        int bubbleW = bubbleW();
        int bubbleH = npcBubbleH(node);
        g.fill(bubbleX, bubbleY, bubbleX + bubbleW, bubbleY + bubbleH, generalConfigs.COLOR_PANEL_BG);
        generalConfigs.renderGreenEdge(g, bubbleX, bubbleY, bubbleW, bubbleH);

        String name = config != null ? config.displayName() : "";
        g.drawString(this.font, this.font.plainSubstrByWidth(name, bubbleW - 12), bubbleX + 6, bubbleY + 4,
                generalConfigs.COLOR_ACCENT_GOLD, false);
        if (node == null) return;

        g.enableScissor(bubbleX + 1, bubbleY + TEXT_TOP - 1, bubbleX + bubbleW - 1, bubbleY + bubbleH - 2);
        int y = bubbleY + TEXT_TOP - npcScroll;
        for (FormattedCharSequence line : this.font.split(Component.literal(node.text()), bubbleW - 12)) {
            g.drawString(this.font, line, bubbleX + 6, y, generalConfigs.TEXT_WHITE, false);
            y += LINE_H;
        }
        g.disableScissor();

        if (maxNpcScroll(node) > 0) {
            g.drawString(this.font, "↕", bubbleX + bubbleW - 9, bubbleY + 4, generalConfigs.TEXT_GRAY, false);
        }
    }

    private void renderPlayerBubble(GuiGraphics g, NpcDialogNode node) {
        int busX = this.width - BUST_SIZE - 20;
        int busY = this.height - BUST_SIZE - 40;

        int bubbleW = bubbleW();
        int bubbleX = busX - bubbleW - 10;
        int bubbleH = playerBubbleH(node);
        int bubbleY = this.height - bubbleH - 40;

        g.fill(bubbleX, bubbleY, bubbleX + bubbleW, bubbleY + bubbleH, generalConfigs.COLOR_PANEL_BG);
        generalConfigs.renderGreenEdge(g, bubbleX, bubbleY, bubbleW, bubbleH);

        if (node != null) {
            int rowY = bubbleY + 10;
            for (NpcDialogOption option : node.options()) {
                int y = rowY + 2;
                for (FormattedCharSequence line : optionLines(option)) {
                    g.drawString(this.font, line, bubbleX + OPTION_TEXT_X, y, generalConfigs.TEXT_WHITE, false);
                    y += LINE_H;
                }
                rowY += optionRowH(option);
            }
        }

        if (this.minecraft.player != null) {
            g.fill(busX, busY, busX + BUST_SIZE, busY + BUST_SIZE, generalConfigs.COLOR_PANEL_BG);
            generalConfigs.renderGreenEdge(g, busX, busY, BUST_SIZE, BUST_SIZE);
            renderBust(g, busX, busY, this.minecraft.player);
        }
    }

    private static void renderBust(GuiGraphics g, int busX, int busY, LivingEntity living) {
        InventoryScreen.renderEntityInInventoryFollowsAngle(
                g,
                busX, busY, busX + BUST_SIZE, busY + (int)(BUST_SIZE*1.5),
                BUST_SCALE,
                -living.getBbHeight() / (2.0f * living.getScale()),
                -1f, -1f,
                living
        );
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int max = maxNpcScroll(currentNode());
        npcScroll = Math.max(0, Math.min(max, npcScroll - (int) (sy * LINE_H)));
        return true;
    }

    @Override
    public void onClose() {
        ClientPacketDistributor.sendToServer(new CloseNpcDialogPacket());
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
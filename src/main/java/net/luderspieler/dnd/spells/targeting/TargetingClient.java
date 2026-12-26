package net.luderspieler.dnd.spells.targeting;

import net.luderspieler.dnd.generalConfigs;
import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.quickwheel.QuickWheelData;
import net.luderspieler.dnd.spells.SpellRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.ArrayList;
import java.util.List;

/** Click handling and on-screen hints while a spell is being aimed. */
@EventBusSubscriber(modid = "dnd", value = Dist.CLIENT)
public class TargetingClient {

    // A held button only counts once until it is released
    private static boolean attackLatched;
    private static boolean useLatched;

    public static boolean latchAttack() {
        if (attackLatched) return false;
        attackLatched = true;
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        boolean attack = event.isAttack();
        if (!attack && !event.isUseItem()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        boolean latched = attack ? attackLatched : useLatched;
        if (!latched && !mc.player.getData(DndModVariables.PLAYER_VARIABLES).TargetingMode) return;

        event.setCanceled(true);
        event.setSwingHand(false);
        if (latched) return;

        if (attack) attackLatched = true;
        else useLatched = true;
        TargetingInputPacket.send(attack);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.options.keyAttack.isDown()) attackLatched = false;
        if (!mc.options.keyUse.isDown()) useLatched = false;
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        var vars = mc.player.getData(DndModVariables.PLAYER_VARIABLES);
        if (!vars.TargetingMode) return;

        int max = Math.max(1, (int) vars.TargetingAmount);
        int selected = TargetingEvents.selectedIds(vars).size();
        boolean entity = "ENTITY".equals(vars.TargetingModeType);

        List<String> hints = new ArrayList<>();
        if (entity) {
            hints.add("Right click: choose target");
            if (max > 1 && selected > 0) hints.add("Right click again or past targets: cast now");
            if (SpellRegistry.allowsSelf(vars.TargetingSpell)) hints.add("Sneak + Right click: yourself");
        } else {
            hints.add("BLOCK".equals(vars.TargetingModeType) ? "Right click: place" : "Right click: cast");
        }
        hints.add("Left click: cancel");

        GuiGraphics g = event.getGuiGraphics();
        int cx = g.guiWidth() / 2;
        int y = g.guiHeight() / 2 + 14;

        String title = QuickWheelData.pretty(vars.TargetingSpell);
        if (entity && max > 1) title += "  " + selected + "/" + max;
        g.drawCenteredString(mc.font, title, cx, y, generalConfigs.COLOR_ACCENT_GOLD);
        for (String hint : hints) {
            y += 10;
            g.drawCenteredString(mc.font, hint, cx, y, generalConfigs.TEXT_GRAY);
        }
    }
}
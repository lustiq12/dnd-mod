package net.luderspieler.dnd.knockout;

import net.luderspieler.dnd.Utils.AbilityDataUtils;
import net.luderspieler.dnd.generalConfigs;
import net.luderspieler.dnd.init.DndModKeyMappings;
import net.luderspieler.dnd.network.DndModVariables;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = "dnd", value = Dist.CLIENT)
public class KnockoutOverlay {

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) return;

        long deadline = KnockoutManager.getDeadline(player);
        if (deadline < 0) return;

        GuiGraphics g = event.getGuiGraphics();
        int cx = g.guiWidth() / 2;
        int cy = g.guiHeight() / 2;

        g.fill(0, 0, g.guiWidth(), g.guiHeight(), generalConfigs.COLOR_ROW_DANGER);

        long seconds = Math.max(0, deadline - mc.level.getGameTime()) / 20;
        String time = String.format("%d:%02d", seconds / 60, seconds % 60);

        g.drawCenteredString(mc.font, "You are unconscious", cx, cy - 30, generalConfigs.COLOR_DANGER_RED);
        g.drawCenteredString(mc.font, "Bleeding out in " + time, cx, cy - 18, generalConfigs.TEXT_WHITE);

        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        if (AbilityDataUtils.getInt(vars, "SELF_REVIVE_uses", 0) > 0) {
            g.drawCenteredString(mc.font, Component.literal("Self Revive: open the Abilities wheel (")
                    .append(DndModKeyMappings.ABILITIES.getTranslatedKeyMessage()).append(")"),
                    cx, cy - 4, generalConfigs.COLOR_ACCENT_GOLD);
        } else {
            g.drawCenteredString(mc.font, "Wait for someone to revive you", cx, cy - 4, generalConfigs.TEXT_GRAY);
        }
    }
}
package net.luderspieler.dnd.tutorial;

import net.luderspieler.dnd.network.DndModVariables;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Seen tutorials are stored comma separated in TutorialsSeen; the entry OFF disables all popups. */
@EventBusSubscriber
public class TutorialManager {

    public static final String OFF = "OFF";
    private static final int CHECK_INTERVAL = 40;
    private static final int PAUSE_TICKS = 300;

    private static final Map<UUID, Long> NEXT_POPUP = new HashMap<>();

    public static Set<String> seen(ServerPlayer player) {
        String raw = player.getData(DndModVariables.PLAYER_VARIABLES).TutorialsSeen;
        Set<String> set = new LinkedHashSet<>();
        for (String s : raw.replace("\"", "").split(",")) {
            if (!s.isBlank()) set.add(s.trim());
        }
        return set;
    }

    public static void save(ServerPlayer player, Set<String> seen) {
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        vars.TutorialsSeen = String.join(",", seen);
        vars.markSyncDirty();
    }

    /** Shows the popup once. Can also be called directly for one-off events. */
    public static boolean trigger(ServerPlayer player, Tutorial tutorial) {
        Set<String> seen = seen(player);
        if (seen.contains(OFF) || !seen.add(tutorial.name())) return false;
        save(player, seen);
        PacketDistributor.sendToPlayer(player, new ShowTutorialPacket(tutorial.name()));
        return true;
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.tickCount % CHECK_INTERVAL != 0 || !player.isAlive()) return;
        if (!player.getData(DndModVariables.PLAYER_VARIABLES).FinishedCharacterCreation) return;

        Set<String> seen = seen(player);
        if (seen.contains(OFF)) return;

        long now = player.level().getGameTime();
        boolean waiting = now < NEXT_POPUP.getOrDefault(player.getUUID(), 0L);

        for (Tutorial tutorial : Tutorial.values()) {
            if (waiting && !tutorial.urgent) continue;
            if (seen.contains(tutorial.name()) || !tutorial.applies(player)) continue;
            if (trigger(player, tutorial)) NEXT_POPUP.put(player.getUUID(), now + PAUSE_TICKS);
            return;
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        NEXT_POPUP.remove(event.getEntity().getUUID());
    }
}
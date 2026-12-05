package net.luderspieler.dnd.combat;

import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-side combat flag per player. Every hit dealt or taken refreshes the timer. */
public final class CombatState {

    public static final int COMBAT_TICKS = 600;

    private static final Map<UUID, Long> COMBAT_END = new HashMap<>();

    private CombatState() {
    }

    public static boolean isInCombat(ServerPlayer player) {
        Long end = COMBAT_END.get(player.getUUID());
        return end != null && player.level().getGameTime() < end;
    }

    public static long remainingTicks(ServerPlayer player) {
        Long end = COMBAT_END.get(player.getUUID());
        return end == null ? 0 : Math.max(0, end - player.level().getGameTime());
    }

    /** Returns true if this call started a new combat. */
    public static boolean enter(ServerPlayer player) {
        boolean started = !isInCombat(player);
        COMBAT_END.put(player.getUUID(), player.level().getGameTime() + COMBAT_TICKS);
        return started;
    }

    public static void clear(UUID player) {
        COMBAT_END.remove(player);
    }

    static void tick(ServerPlayer player) {
        Long end = COMBAT_END.get(player.getUUID());
        if (end != null && player.level().getGameTime() >= end) {
            COMBAT_END.remove(player.getUUID());
        }
    }
}
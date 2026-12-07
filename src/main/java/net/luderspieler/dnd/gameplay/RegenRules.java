package net.luderspieler.dnd.gameplay;

import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** D&D has no passive healing: hunger-based regeneration stays off, rests and healing do the work. */
@EventBusSubscriber
public class RegenRules {

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        var server = event.getServer();
        server.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, server);
    }
}
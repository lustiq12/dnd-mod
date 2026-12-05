package net.luderspieler.dnd.combat;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.luderspieler.dnd.character.AbilitysAndFeats.AbilityMethods_SelfTriggered;

@EventBusSubscriber
public class CombatEvents {

    // Only damage that really landed and has an entity source starts combat (no fall, fire or void damage)
    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0) return;

        LivingEntity victim = event.getEntity();
        Entity source = event.getSource().getEntity();
        if (source == null || source == victim) return;

        if (victim instanceof ServerPlayer player) enterCombat(player);
        if (source instanceof ServerPlayer player) enterCombat(player);
    }

    private static void enterCombat(ServerPlayer player) {
        if (CombatState.enter(player)) AbilityMethods_SelfTriggered.onInitiative(player);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) CombatState.tick(player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        CombatState.clear(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        CombatState.clear(event.getEntity().getUUID());
    }
}
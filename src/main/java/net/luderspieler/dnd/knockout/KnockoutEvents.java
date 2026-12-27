package net.luderspieler.dnd.knockout;

import net.luderspieler.dnd.network.DndModVariables;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber
public class KnockoutEvents {

    // Mobs must not pick an unconscious player as target
    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof Player player && KnockoutManager.isKnocked(player)) {
            event.setNewAboutToBeSetTarget(null);
        }
    }

    // LOW so death-preventing abilities (Relentless Rage/Endurance) get the first chance
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.getData(DndModVariables.PLAYER_VARIABLES).FinishedCharacterCreation) return;

        if (KnockoutManager.isKnocked(player)) {
            KnockoutManager.clearState(player);
            return;
        }
        if (KnockoutManager.isMassiveHit(player)) return;
        // Void and /kill skip the knockout
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        event.setCanceled(true);
        KnockoutManager.knock(player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof Player attacker && KnockoutManager.isKnocked(attacker)) {
            event.setCanceled(true);
            return;
        }
        if (event.getEntity() instanceof ServerPlayer victim && KnockoutManager.isKnocked(victim)
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            KnockoutManager.hitWhileKnocked(victim, event.getAmount());
            event.setCanceled(true);
        }
    }

    // Final damage after armor is only known here, the death event no longer has it
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamageApplied(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || KnockoutManager.isKnocked(player)) return;
        float overflow = event.getNewDamage() - player.getAbsorptionAmount() - player.getHealth();
        if (overflow >= player.getMaxHealth()) KnockoutManager.markMassiveHit(player);
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Player actor = event.getEntity();
        if (KnockoutManager.isKnocked(actor)) {
            event.setCanceled(true);
            return;
        }
        if (event.getLevel().isClientSide() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(actor instanceof ServerPlayer player) || !(event.getTarget() instanceof ServerPlayer target)
                || !KnockoutManager.isKnocked(target)) return;

        event.setCanceled(true);
        if (player.isShiftKeyDown()) LootMenu.open(player, target);
        else KnockoutManager.startRevive(player, target);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        long now = player.level().getGameTime();
        KnockoutManager.tickKnocked(player, now);
        KnockoutManager.tickReviver(player, now);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        KnockoutManager.clearSession(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        blockIfKnocked(event.getEntity(), event);
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        blockIfKnocked(event.getEntity(), event);
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        blockIfKnocked(event.getEntity(), event);
    }

    private static void blockIfKnocked(Player player, ICancellableEvent event) {
        if (KnockoutManager.isKnocked(player)) event.setCanceled(true);
    }
}
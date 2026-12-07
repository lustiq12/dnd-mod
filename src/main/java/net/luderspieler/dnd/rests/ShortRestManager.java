package net.luderspieler.dnd.rests;

import net.luderspieler.dnd.Utils.AbilityDataUtils;
import net.luderspieler.dnd.Utils.AbilityUtils;
import net.luderspieler.dnd.character.AbilitysAndFeats.management.Ability;
import net.luderspieler.dnd.character.AbilitysAndFeats.management.AbilityResetRegistry;
import net.luderspieler.dnd.combat.CombatState;
import net.luderspieler.dnd.init.DndModMobEffects;
import net.luderspieler.dnd.knockout.KnockoutManager;
import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.resources.ResourceManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

/** Server-side short rest: the player is stunned for REST_TICKS; damage or sneaking cancels it. */
public final class ShortRestManager {

    public static final int REST_TICKS = 600;

    private static final Map<UUID, Long> REST_END = new HashMap<>();

    private static final Set<UUID> HIT_DICE_PENDING = new HashSet<>();

    private ShortRestManager() {
    }

    public static boolean isResting(ServerPlayer player) {
        return REST_END.containsKey(player.getUUID());
    }

    public static void start(ServerPlayer player) {
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        if (!vars.FinishedCharacterCreation || KnockoutManager.isKnocked(player) || isResting(player)) return;

        if (CombatState.isInCombat(player)) {
            player.displayClientMessage(Component.literal("§cYou can't rest while in combat."), true);
            return;
        }

        HIT_DICE_PENDING.remove(player.getUUID());
        REST_END.put(player.getUUID(), player.level().getGameTime() + REST_TICKS);
        player.addEffect(new MobEffectInstance(DndModMobEffects.STUNNED, REST_TICKS + 20, 0, false, false));
        player.displayClientMessage(Component.literal("§eResting... sneak to cancel."), true);
    }

    public static void tick(ServerPlayer player) {
        Long end = REST_END.get(player.getUUID());
        if (end == null) return;

        if (KnockoutManager.isKnocked(player) || !player.isAlive()) {
            REST_END.remove(player.getUUID());
            return;
        }
        if (player.isShiftKeyDown()) {
            cancel(player, "§cRest cancelled.");
            return;
        }

        long now = player.level().getGameTime();
        if (now >= end) {
            REST_END.remove(player.getUUID());
            finish(player);
            return;
        }
        if (now % 20 == 0) {
            player.displayClientMessage(Component.literal("§eResting: " + (end - now) / 20 + "s left"), true);
            if (player.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1, player.getZ(),
                        3, 0.3, 0.4, 0.3, 0.0);
            }
        }
    }

    public static void interrupt(ServerPlayer player) {
        if (isResting(player)) cancel(player, "§cYour rest was interrupted.");
    }

    public static void clear(UUID player) {
        REST_END.remove(player);
        HIT_DICE_PENDING.remove(player);
    }

    private static void cancel(ServerPlayer player, String message) {
        REST_END.remove(player.getUUID());
        player.removeEffect(DndModMobEffects.STUNNED);
        player.displayClientMessage(Component.literal(message), true);
    }

    private static void finish(ServerPlayer player) {
        player.removeEffect(DndModMobEffects.STUNNED);
        AbilityResetRegistry.resetOnShortRest(player);
        applySorcerousRestoration(player);
        player.displayClientMessage(Component.literal("§aYour short rest is complete!"), false);

        if (HitDice.current(player) > 0) {
            HIT_DICE_PENDING.add(player.getUUID());
            PacketDistributor.sendToPlayer(player,
                    new OpenHitDicePacket(HitDice.current(player), HitDice.healPerDie(player)));
        }
    }

    /** True once per finished short rest, so the spend packet cannot be replayed. */
    public static boolean consumeHitDicePending(ServerPlayer player) {
        return HIT_DICE_PENDING.remove(player.getUUID());
    }

    /** SORCEROUS_RESTORATION (Sorcerer 5) — regain up to half the level in Sorcery Points, once per long rest. */
    private static void applySorcerousRestoration(ServerPlayer player) {
        if (!AbilityUtils.hasAbility(player, Ability.SORCEROUS_RESTORATION)) return;
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        if (AbilityDataUtils.getInt(vars, "SORCEROUS_RESTORATION_uses", 1) <= 0) return;

        var pool = ResourceManager.ResourcePool.SORCERY_POINTS;
        int gain = Math.min((int) vars.PlayerLevel / 2,
                ResourceManager.getMax(player, pool) - ResourceManager.getCurrent(player, pool));
        if (gain <= 0) return;

        ResourceManager.restore(player, pool, gain);
        AbilityDataUtils.set(vars, "SORCEROUS_RESTORATION_uses", 0);
        vars.markSyncDirty();
        player.displayClientMessage(Component.literal("§5Sorcerous Restoration: +" + gain + " Sorcery Points"), false);
    }
}
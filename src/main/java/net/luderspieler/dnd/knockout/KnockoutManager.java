package net.luderspieler.dnd.knockout;

import net.luderspieler.dnd.Utils.AbilityDataUtils;
import net.luderspieler.dnd.character.AbilitysAndFeats.management.Ability;
import net.luderspieler.dnd.character.AttributeHandler;
import net.luderspieler.dnd.init.DndModMobEffects;
import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.spells.targeting.SpellCasterHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Knockout state lives in AbilityData under KNOCKED as the absolute game tick of death,
 * so it is synced to the client and the start tick is deadline - DEATH_TICKS.
 */
public final class KnockoutManager {

    public static final String DATA_KEY = "KNOCKED";
    public static final int DEATH_TICKS = 24000;
    public static final int GRACE_TICKS = 20;
    public static final float KNOCK_HEALTH = 1.0f;

    private static final int MIN_REVIVE_WISDOM = 5;
    private static final int HALF_HEAL_WISDOM = 16;
    private static final int FULL_HEAL_WISDOM = 20;
    private static final double REVIVE_RANGE_SQR = 12.25;
    public static final int TICKS_PER_DAMAGE = 200;
    private static final int IMMUNE_AFTER_KNOCK = 20;
    private static final int IMMUNE_AFTER_HIT = 10;

    private static final Map<UUID, Long> IMMUNE_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> MASSIVE_HIT = new HashMap<>();

    private record Session(UUID target, long startTick, int requiredTicks, int wisdom) {}

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    public static boolean canUseWhileKnocked(Ability ability) {
        return USABLE_WHILE_KNOCKED.contains(ability);
    }

    // Abilities that stay usable while unconscious
    private static final Set<Ability> USABLE_WHILE_KNOCKED = Set.of(
            Ability.UNDYING_SENTINEL, Ability.SEARING_VENGEANCE);

    public static boolean hasKnockedAbility(Player player) {
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        if (vars.Abilities == null || vars.Abilities.isBlank()) return false;
        for (String name : vars.Abilities.split(",")) {
            try {
                Ability ability = Ability.valueOf(name.trim());
                if (canUseWhileKnocked(ability)
                        && AbilityDataUtils.getInt(vars, ability.name() + "_uses", 1) > 0) return true;
            } catch (IllegalArgumentException ignored) {
            }
        }
        return false;
    }

    private KnockoutManager() {
    }

    public static long getDeadline(Player player) {
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        String raw = AbilityDataUtils.get(vars, DATA_KEY, "");
        if (raw.isEmpty()) return -1;
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static boolean isKnocked(Player player) {
        return getDeadline(player) >= 0;
    }

    public static boolean inGrace(Player player) {
        long deadline = getDeadline(player);
        return deadline >= 0 && player.level().getGameTime() < deadline - DEATH_TICKS + GRACE_TICKS;
    }

    public static void knock(ServerPlayer player) {
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        AbilityDataUtils.set(vars, DATA_KEY, String.valueOf(player.level().getGameTime() + DEATH_TICKS));
        vars.markSyncDirty();

        IMMUNE_UNTIL.put(player.getUUID(), player.level().getGameTime() + IMMUNE_AFTER_KNOCK);

        player.setHealth(KNOCK_HEALTH);
        player.clearFire();
        player.stopUsingItem();
        player.setSprinting(false);
        SpellCasterHelper.resetTargeting(player);
        player.displayClientMessage(Component.literal("§cYou are unconscious!"), false);
    }

    public static void revive(ServerPlayer player, float health) {
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        AbilityDataUtils.remove(vars, DATA_KEY);
        vars.markSyncDirty();

        player.removeEffect(DndModMobEffects.STUNNED);
        player.setHealth(Math.max(KNOCK_HEALTH, Math.min(health, player.getMaxHealth())));
    }

    /** Called when a knocked player really dies, so the flag does not survive the respawn clone. */
    public static void clearState(ServerPlayer player) {
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        AbilityDataUtils.remove(vars, DATA_KEY);
        vars.markSyncDirty();
        SESSIONS.remove(player.getUUID());
    }

    public static void clearSession(UUID reviver) {
        SESSIONS.remove(reviver);
    }

    public static void tickKnocked(ServerPlayer player, long now) {
        long deadline = getDeadline(player);
        if (deadline < 0) return;

        if (now >= deadline) {
            player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
            return;
        }

        // A big jump in health means a heal; slow regeneration is reset instead
        float health = player.getHealth();
        if (health - KNOCK_HEALTH > 1.5f) {
            revive(player, health);
            return;
        }
        if (health != KNOCK_HEALTH) player.setHealth(KNOCK_HEALTH);

        if (player.tickCount % 10 == 0) {
            player.addEffect(new MobEffectInstance(DndModMobEffects.STUNNED, 30, 0, false, false));
        }
        if (player.tickCount % 2 == 0) {
            dropMobTargets(player);
        }
    }

    private static void dropMobTargets(ServerPlayer player) {
        var mobs = player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32),
                m -> m.getTarget() == player || m.getLastHurtByMob() == player);
        for (Mob mob : mobs) {
            if (mob.getTarget() == player) mob.setTarget(null);
            if (mob.getLastHurtByMob() == player) mob.setLastHurtByMob(null);
        }
    }

    public static void startRevive(ServerPlayer reviver, ServerPlayer target) {
        if (reviver == target || isKnocked(reviver) || !isKnocked(target)) return;
        if (SESSIONS.containsKey(reviver.getUUID())) return;

        int wisdom = AttributeHandler.getAttribute(reviver, "wisdom");
        if (wisdom < MIN_REVIVE_WISDOM) {
            reviver.displayClientMessage(Component.literal("§cYou lack the wisdom to revive someone."), true);
            return;
        }

        int ticks = Math.max(0, 80 - 4 * wisdom) * 20;
        if (ticks == 0) {
            complete(reviver, target, wisdom);
            return;
        }
        SESSIONS.put(reviver.getUUID(), new Session(target.getUUID(), reviver.level().getGameTime(), ticks, wisdom));
    }

    public static void tickReviver(ServerPlayer reviver, long now) {
        Session session = SESSIONS.get(reviver.getUUID());
        if (session == null) return;

        ServerPlayer target = reviver.getServer() == null ? null
                : reviver.getServer().getPlayerList().getPlayer(session.target());

        if (target == null || !reviver.isAlive() || isKnocked(reviver) || !isKnocked(target)
                || reviver.distanceToSqr(target) > REVIVE_RANGE_SQR) {
            SESSIONS.remove(reviver.getUUID());
            reviver.displayClientMessage(Component.literal("§cRevive interrupted."), true);
            return;
        }

        long elapsed = now - session.startTick();
        if (elapsed >= session.requiredTicks()) {
            SESSIONS.remove(reviver.getUUID());
            complete(reviver, target, session.wisdom());
            return;
        }
        if (elapsed % 10 == 0) {
            int percent = (int) (elapsed * 100 / session.requiredTicks());
            reviver.displayClientMessage(Component.literal(
                    "§eReviving " + target.getName().getString() + ": " + percent + "%"), true);
        }
    }

    private static void complete(ServerPlayer reviver, ServerPlayer target, int wisdom) {
        float health;
        if (wisdom >= FULL_HEAL_WISDOM) health = target.getMaxHealth();
        else if (wisdom >= HALF_HEAL_WISDOM) health = target.getMaxHealth() / 2f;
        else health = KNOCK_HEALTH;

        revive(target, health);
        reviver.displayClientMessage(Component.literal("§aYou revived " + target.getName().getString() + "."), true);
        target.displayClientMessage(Component.literal("§aYou were revived by " + reviver.getName().getString() + "."), false);
    }

    /** Remembers that the current hit kills outright. */
    public static void markMassiveHit(ServerPlayer player) {
        MASSIVE_HIT.put(player.getUUID(), player.level().getGameTime());
    }

    public static boolean isMassiveHit(ServerPlayer player) {
        Long tick = MASSIVE_HIT.get(player.getUUID());
        return tick != null && tick == player.level().getGameTime();
    }

    /** Damage does not lower health while unconscious, it shortens the time left. */
    public static void hitWhileKnocked(ServerPlayer player, float damage) {
        long now = player.level().getGameTime();
        // Lava and fire try to hit every tick
        if (damage <= 0 || now < IMMUNE_UNTIL.getOrDefault(player.getUUID(), 0L)) return;
        IMMUNE_UNTIL.put(player.getUUID(), now + IMMUNE_AFTER_HIT);

        long deadline = damage >= player.getMaxHealth()
                ? now
                : getDeadline(player) - (long) Math.ceil(damage * TICKS_PER_DAMAGE);

        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        AbilityDataUtils.set(vars, DATA_KEY, String.valueOf(Math.max(now, deadline)));
        vars.markSyncDirty();
    }
}
package net.luderspieler.dnd.spells;

import net.luderspieler.dnd.Utils.AbilityDataUtils;
import net.luderspieler.dnd.Utils.AbilityUtils;
import net.luderspieler.dnd.character.AbilitysAndFeats.management.Ability;
import net.luderspieler.dnd.init.DndModDamageTypes;
import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.resources.ResourceManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Wild Magic Sorcerer: surge table, Tides of Chaos, Controlled Chaos and Tamed Surge. */
public final class WildMagic {

    private static final int SURGE_CHANCE = 20;

    // Ordered worst to best so Controlled Chaos can compare by ordinal
    public enum Rating { BAD, NEUTRAL, GOOD }

    public enum Effect {
        FIRE_BURST("Fire Burst", "Flames burn nearby creatures", Rating.GOOD),
        HEALING_SURGE("Healing Surge", "You heal 2 hearts", Rating.GOOD),
        WEIGHTLESS("Weightless", "You drift upwards, then fall gently", Rating.NEUTRAL),
        VANISH("Vanish", "Invisible for 30 seconds", Rating.GOOD),
        HASTE("Haste", "Faster for 20 seconds", Rating.GOOD),
        THUNDER_BURST("Thunder Burst", "A shockwave pushes creatures away", Rating.NEUTRAL),
        SORCERY_SURGE("Sorcery Surge", "You regain 2 Sorcery Points", Rating.GOOD),
        BACKLASH("Backlash", "Raw magic hurts you", Rating.BAD),
        FLASH_BLIND("Flash Blind", "Blinded for 5 seconds", Rating.BAD),
        FLOWER_RAIN("Flower Rain", "Harmless flowers rain down", Rating.NEUTRAL);

        private final String displayName;
        private final String description;
        private final Rating rating;

        Effect(String displayName, String description, Rating rating) {
            this.displayName = displayName;
            this.description = description;
            this.rating = rating;
        }

        public String displayName() { return displayName; }
        public String description() { return description; }
        public Rating rating() { return rating; }

        public static Effect fromKey(String key) {
            for (Effect e : values()) if (e.name().equals(key)) return e;
            return null;
        }
    }

    private WildMagic() {
    }

    /** Called before a slot spell executes. Returns true if Tides of Chaos forces a surge for this cast. */
    public static boolean consumeTides(ServerPlayer player, int spellLevel) {
        if (spellLevel <= 0) return false;
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);
        if (!AbilityDataUtils.getBool(vars, "TIDES_OF_CHAOS_active")) return false;

        AbilityDataUtils.set(vars, "TIDES_OF_CHAOS_active", false);
        // Tides comes back once the spell is cast; the boost lasts until the cast ends
        AbilityDataUtils.set(vars, "TIDES_OF_CHAOS_uses", 1);
        AbilityDataUtils.set(vars, "TIDES_OF_CHAOS_boost", true);
        vars.markSyncDirty();
        return true;
    }

    /** Called right after a spell executes. Rolls for a surge or applies a forced or tamed one. */
    public static void onSpellCast(ServerPlayer player, int spellLevel, boolean forced) {
        if (spellLevel <= 0 || !AbilityUtils.hasAbility(player, Ability.WILD_MAGIC_SURGE)) return;
        var vars = player.getData(DndModVariables.PLAYER_VARIABLES);

        String tamed = AbilityDataUtils.get(vars, "TAMED_SURGE_choice", "");
        if (!tamed.isEmpty()) {
            AbilityDataUtils.remove(vars, "TAMED_SURGE_choice");
            vars.markSyncDirty();
            Effect chosen = Effect.fromKey(tamed);
            if (chosen != null) {
                trigger(player, chosen);
                return;
            }
        }

        if (!forced && player.getRandom().nextInt(SURGE_CHANCE) != 0) return;
        trigger(player, roll(player));
    }

    private static Effect roll(ServerPlayer player) {
        Effect[] all = Effect.values();
        Effect first = all[player.getRandom().nextInt(all.length)];
        if (!AbilityUtils.hasAbility(player, Ability.CONTROLLED_CHAOS)) return first;
        Effect second = all[player.getRandom().nextInt(all.length)];
        return second.rating().ordinal() > first.rating().ordinal() ? second : first;
    }

    private static void trigger(ServerPlayer player, Effect effect) {
        player.displayClientMessage(Component.literal("§5Wild Magic Surge: §d" + effect.displayName()), true);
        apply(player, effect);
    }

    private static List<LivingEntity> nearby(ServerPlayer player, double radius) {
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                e -> e != player && !(e instanceof Player) && e.isAlive());
    }

    private static void apply(ServerPlayer player, Effect effect) {
        ServerLevel level = player.level();
        switch (effect) {
            case FIRE_BURST -> {
                for (LivingEntity target : nearby(player, 6.0)) {
                    target.hurt(player.damageSources().source(DndModDamageTypes.FIRE, player), 12.0F);
                }
                level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 1, player.getZ(),
                        60, 1.5, 0.5, 1.5, 0.05);
            }
            case HEALING_SURGE -> {
                player.heal(4.0F);
                level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1, player.getZ(),
                        6, 0.4, 0.4, 0.4, 0.1);
            }
            case WEIGHTLESS -> {
                player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 60, 0));
                player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0));
            }
            case VANISH -> player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 600, 0));
            case HASTE -> player.addEffect(new MobEffectInstance(MobEffects.SPEED, 400, 1));
            case THUNDER_BURST -> {
                for (LivingEntity target : nearby(player, 6.0)) {
                    Vec3 away = target.position().subtract(player.position());
                    if (away.lengthSqr() < 1.0E-4) continue;
                    Vec3 push = away.normalize().scale(1.2);
                    target.push(push.x, 0.4, push.z);
                    target.hurtMarked = true;
                }
                level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.5, player.getZ(),
                        30, 1.5, 0.3, 1.5, 0.05);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.0F, 1.5F);
            }
            case SORCERY_SURGE -> ResourceManager.restore(player, ResourceManager.ResourcePool.SORCERY_POINTS, 2);
            case BACKLASH -> {
                // Never lethal: leaves at least half a heart
                float amount = Math.min(4.0F, player.getHealth() - 1.0F);
                if (amount > 0) player.hurt(player.damageSources().source(DndModDamageTypes.FORCE), amount);
            }
            case FLASH_BLIND -> player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
            case FLOWER_RAIN -> level.sendParticles(ParticleTypes.CHERRY_LEAVES,
                    player.getX(), player.getY() + 2, player.getZ(), 60, 1.5, 1.0, 1.5, 0.05);
        }
    }
}
package net.luderspieler.dnd.spells;

import net.luderspieler.dnd.spells.targeting.SpellCasterHelper;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/** Single target damage spell. Transmuted Spell and all damage bonuses are applied here. */
public final class SimpleDamage implements Consumer<SpellContext> {

    private final Function<ServerPlayer, String> type;
    private final ToDoubleFunction<ServerPlayer> amount;
    // The particle matches the final damage type
    private BiConsumer<SpellContext, ParticleOptions> fx = (ctx, p) -> { };
    private SoundEvent sound;
    private float volume;
    private float pitch;
    private int burnTicks;
    private Consumer<LivingEntity> onHit = t -> { };

    private SimpleDamage(Function<ServerPlayer, String> type, ToDoubleFunction<ServerPlayer> amount) {
        this.type = type;
        this.amount = amount;
    }

    public static SimpleDamage flat(String type, float amount) {
        return new SimpleDamage(p -> type, p -> amount);
    }

    public static SimpleDamage chosen(Function<ServerPlayer, String> type, float amount) {
        return new SimpleDamage(type, p -> amount);
    }

    /** Scales with character level: dice x sides x 2, times the save factor. */
    public static SimpleDamage cantrip(String type, int sides, float factor) {
        return new SimpleDamage(p -> type, p -> SpellCasters.cantripDice(p) * sides * 2.0F * factor);
    }

    public SimpleDamage fx(BiConsumer<SpellContext, ParticleOptions> fx) {
        this.fx = fx;
        return this;
    }

    public SimpleDamage sound(SoundEvent sound, float volume, float pitch) {
        this.sound = sound;
        this.volume = volume;
        this.pitch = pitch;
        return this;
    }

    /** Sets the target on fire, but only for fire damage. */
    public SimpleDamage burns(int ticks) {
        this.burnTicks = ticks;
        return this;
    }

    public SimpleDamage onHit(Consumer<LivingEntity> onHit) {
        this.onHit = onHit;
        return this;
    }

    @Override
    public void accept(SpellContext ctx) {
        ServerPlayer caster = ctx.caster();
        String kind = SpellCasterHelper.applyTransmutedSpell(caster, type.apply(caster));
        if (kind.isEmpty()) return;

        LivingEntity target = ctx.target();
        fx.accept(ctx, SpellCasters.particleFor(kind));
        if (sound != null) {
            Vec3 at = target != null ? target.position() : ctx.hitPos();
            ctx.level().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
        }
        if (target == null) return;

        float damage = SpellCasterHelper.applyDamageBonuses(caster, (float) amount.applyAsDouble(caster), kind);
        target.hurt(caster.damageSources().source(SpellCasters.damageKey(kind), caster), damage);
        if (kind.equals("FIRE") && burnTicks > 0) target.setRemainingFireTicks(burnTicks);
        onHit.accept(target);
    }
}
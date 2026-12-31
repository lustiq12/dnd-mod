package net.luderspieler.dnd.spells;

import net.luderspieler.dnd.spells.targeting.SpellCasterHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static net.luderspieler.dnd.spells.Spells.Cantrip.*;
import static net.luderspieler.dnd.spells.Spells.Grade1.*;
import static net.luderspieler.dnd.spells.Spells.Grade2.*;
import static net.luderspieler.dnd.spells.Spells.Grade3.*;
import static net.luderspieler.dnd.spells.Spells.Grade4.*;
import static net.luderspieler.dnd.spells.Spells.Grade5.*;
import static net.luderspieler.dnd.spells.Spells.Grade6.*;
import static net.luderspieler.dnd.spells.Spells.Grade7.*;
import static net.luderspieler.dnd.spells.Spells.Grade9.*;

/** One entry per implemented spell. Spells without an entry show up as unfinished. */
public final class SpellRegistry {

    private enum Targeting { SELF, ENTITY, AIM, BLOCK, DIRECTION }

    // group is set for spells that need all targets at once
    private record Entry(Targeting targeting, double range, int targets, Consumer<SpellContext> cast,
                         BiConsumer<ServerPlayer, List<LivingEntity>> group) {}

    private static final Map<String, Entry> SPELLS = new HashMap<>();

    private static final Set<String> SELF_ALLOWED = Set.of(
            "CURE_WOUNDS", "HEALING_WORD", "HEAL", "AID", "FEATHER_FALL", "INVISIBILITY", "GREATER_INVISIBILITY",
            "LESSER_RESTORATION", "LEVITATE", "FLY", "HASTE", "WATER_BREATHING", "RESTORE_BALANCE", "BASTION_OF_LAW");

    static {
        // Cantrips
        entity(CHILL_TOUCH, 2, SimpleDamage.flat("NECROTIC", 10.0F)
                .fx((c, p) -> SpellFx.skeletalHand(c.level(), c.caster(), center(c))));
        aim(FIRE_BOLT, 36, SimpleDamage.cantrip("FIRE", 10, 1.0F).burns(100)
                .fx((c, p) -> {
                    SpellFx.line(c.level(), p, c.hand(), c.hitPos(), 0.3);
                    SpellFx.burst(c.level(), p, c.hitPos(), 30, 0.2);
                })
                .sound(SoundEvents.FIRECHARGE_USE, 1.0F, 1.4F));
        aim(RAY_OF_FROST, 18, SimpleDamage.cantrip("COLD", 8, 1.0F)
                .fx((c, p) -> {
                    SpellFx.helix(c.level(), p, c.hand(), c.hitPos(), 0.25, c.hand().distanceTo(c.hitPos()) / 3, 2);
                    SpellFx.burst(c.level(), ParticleTypes.SNOWFLAKE, c.hitPos(), 30, 0.15);
                })
                .onHit(t -> t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 0)))
                .sound(SoundEvents.GLASS_BREAK, 0.8F, 1.6F));
        entity(SHOCKING_GRASP, 2, SimpleDamage.cantrip("LIGHTNING", 8, 1.0F)
                .fx((c, p) -> SpellFx.lightning(c.level(), p, c.hand(), center(c)))
                .sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 0.6F, 1.5F));
        entity(POISON_SPRAY, 10, SimpleDamage.cantrip("POISON", 12, 2.0F / 3.0F)
                .fx((c, p) -> poisonCloud(c, p))
                .sound(SoundEvents.FIRE_EXTINGUISH, 0.8F, 1.3F));
        aim(SORCEROUS_BURST, 36, c -> SpellCasters.castSorcerousBurst(c.caster(), c.range()));
        entity(THORN_WHIP, 9, SpellCasters::castThornWhip);
        block(LIGHT, 2, c -> SpellCasters.castLight(c.caster(), c.clicked(), c.adjacent()));
        self(MENDING, SpellCasters::castMending);

        // Grade 1
        entity(CHROMATIC_ORB, 30, SimpleDamage.chosen(SpellChoices::getActive, 48.0F)
                .fx((c, p) -> {
                    SpellFx.helix(c.level(), p, c.hand(), center(c), 0.3, 3, 3);
                    SpellFx.sphere(c.level(), p, center(c), 1.2, 60);
                })
                .sound(SoundEvents.GLASS_BREAK, 1.0F, 1.4F));
        group(MAGIC_MISSILE, 36, 3, SpellCasters::castMagicMissile);
        entity(INFLICT_WOUNDS, 2, SimpleDamage.flat("NECROTIC", 18.5F)
                .fx((c, p) -> {
                    SpellFx.helix(c.level(), SpellFx.dust(0x1A0A24, 1.4F), c.hand(), center(c), 0.3, 3, 3);
                    SpellFx.sphere(c.level(), SpellFx.dust(0x8A2BE2, 1.2F), center(c), 1.0, 50);
                })
                .sound(SoundEvents.ELDER_GUARDIAN_CURSE, 0.6F, 1.6F));
        entity(CURE_WOUNDS, 2, SpellCasters::castCureWounds);
        entity(HEALING_WORD, 18, SpellCasters::castHealingWord);
        entity(FEATHER_FALL, 18, 5, SpellCasters::castFeatherFall);
        direction(BURNING_HANDS, SpellCasters::castBurningHands);
        self(FALSE_LIFE, SpellCasters::castFalseLife);
        self(MAGE_ARMOR, SpellCasters::castMageArmor);
        self(SHIELD, SpellCasters::castShield);
        self(THUNDERWAVE, SpellCasters::castThunderwave);

        // Grade 2
        entity(SCORCHING_RAY, 36, SimpleDamage.flat("FIRE", 72.0F).burns(60)
                .fx((c, p) -> {
                    for (int i = 0; i < 3; i++) {
                        Vec3 end = center(c).add(0, (i - 1) * 0.35, 0);
                        SpellFx.later(i * 4, () -> SpellFx.helix(c.level(), p, c.hand(), end, 0.12, 4, 2));
                    }
                })
                .sound(SoundEvents.FIRECHARGE_USE, 1.0F, 1.3F));
        entity(MIND_SPIKE, 36, SimpleDamage.flat("PSYCHIC", 16.0F)
                .fx((c, p) -> mindSpike(c))
                .sound(SoundEvents.EVOKER_CAST_SPELL, 1.0F, 1.6F));
        entity(AID, 9, 3, SpellCasters::castAid);
        entity(HOLD_PERSON, 18, SpellCasters::castHoldPerson);
        entity(INVISIBILITY, 2, SpellCasters::castInvisibility);
        entity(LESSER_RESTORATION, 2, SpellCasters::castRestoration);
        entity(LEVITATE, 18, SpellCasters::castLevitate);
        self(MIRROR_IMAGE, SpellCasters::castMirrorImage);
        direction(MISTY_STEP, SpellCasters::castMistyStep);

        // Grade 3
        aim(FIREBALL, 45, SpellCasters::castFireball);
        aim(LIGHTNING_BOLT, 18, c -> SpellCasters.castLightningBolt(c.caster()));
        entity(BESTOW_CURSE, 2, SpellCasters::castBestowCurse);
        entity(FLY, 2, SpellCasters::castFly);
        entity(HASTE, 10, SpellCasters::castHaste);
        entity(SLOW, 36, 6, SpellCasters::castSlow);
        entity(WATER_BREATHING, 9, 10, SpellCasters::castWaterBreathing);

        // Grade 4
        entity(BLIGHT, 9, SimpleDamage.flat("NECROTIC", 38.0F)
                .fx((c, p) -> blight(c))
                .sound(SoundEvents.ELDER_GUARDIAN_CURSE, 0.8F, 0.7F));
        entity(GREATER_INVISIBILITY, 2, SpellCasters::castGreaterInvisibility);
        direction(DIMENSION_DOOR, SpellCasters::castDimensionDoor);
        block(ICE_STORM, 90, c -> SpellCasters.castIceStorm(c.caster(), c.adjacent()));
        block(WALL_OF_FIRE, 36, c -> SpellCasters.castWallOfFire(c.caster(), c.adjacent()));

        // Grade 5
        direction(CONE_OF_COLD, SpellCasters::castConeOfCold);
        entity(TELEKINESIS, 20, SpellCasters::castTelekinesis);

        // Grade 6
        entity(CHAIN_LIGHTNING, 45, SpellCasters::castChainLightning);
        entity(HEAL, 18, SpellCasters::castHeal);
        entity(DISINTEGRATE, 20, SimpleDamage.flat("FORCE", (10 * 6 + 40) * 2.0F * (2.0F / 3.0F))
                .fx((c, p) -> {
                    SpellFx.helix(c.level(), SpellFx.dust(0x4CFF7A, 1.5F), c.hand(), center(c), 0.25, 5, 3);
                    SpellFx.line(c.level(), ParticleTypes.END_ROD, c.hand(), center(c), 0.2);
                })
                .sound(SoundEvents.WARDEN_SONIC_BOOM, 0.8F, 1.6F));
        entity(HARM, 18, SimpleDamage.flat("NECROTIC", 168.0F)
                .fx((c, p) -> {
                    SpellFx.spiral(c.level(), SpellFx.dust(0x5A4A32, 1.6F), c.target().position(), 1.0, 2.2, 3, 14);
                    SpellFx.burst(c.level(), ParticleTypes.SOUL, center(c), 35, 0.2);
                })
                .sound(SoundEvents.ELDER_GUARDIAN_CURSE, 0.9F, 0.7F));
        // Grade 7
        entity(FINGER_OF_DEATH, 18, SimpleDamage.flat("NECROTIC", 172.0F)
                .fx((c, p) -> {
                    SpellFx.helix(c.level(), SpellFx.dust(0x2B0A3D, 1.5F), c.hand(), center(c), 0.2, 4, 2);
                    SpellFx.burst(c.level(), ParticleTypes.SOUL, center(c), 45, 0.25);
                })
                .sound(SoundEvents.WARDEN_SONIC_BOOM, 0.8F, 1.2F));

        // Grade 8
        // Grade 9
        block(METEOR_SWARM, 100, c -> SpellCasters.castMeteorSwarm(c.caster(), c.adjacent()));
        entity(POWER_WORD_KILL, 20, SpellCasters::castPowerWordKill);
    }

    private SpellRegistry() {
    }

    // ── Registration ──

    private static void register(Enum<?> spell, Targeting targeting, double range, int targets,
                                 Consumer<SpellContext> cast) {
        SPELLS.put(spell.name(), new Entry(targeting, range, targets, cast, null));
    }

    private static void self(Enum<?> spell, Consumer<ServerPlayer> cast) {
        register(spell, Targeting.SELF, 0, 0, c -> cast.accept(c.caster()));
    }

    private static void direction(Enum<?> spell, Consumer<ServerPlayer> cast) {
        register(spell, Targeting.DIRECTION, 0, 0, c -> cast.accept(c.caster()));
    }

    private static void entity(Enum<?> spell, double range, int targets, BiConsumer<ServerPlayer, LivingEntity> cast) {
        register(spell, Targeting.ENTITY, range, targets, c -> cast.accept(c.caster(), c.target()));
    }

    private static void entity(Enum<?> spell, double range, BiConsumer<ServerPlayer, LivingEntity> cast) {
        entity(spell, range, 1, cast);
    }

    private static void entity(Enum<?> spell, double range, SimpleDamage damage) {
        register(spell, Targeting.ENTITY, range, 1, damage);
    }

    private static void group(Enum<?> spell, double range, int targets,
                              BiConsumer<ServerPlayer, List<LivingEntity>> cast) {
        SPELLS.put(spell.name(), new Entry(Targeting.ENTITY, range, targets, null, cast));
    }

    private static void aim(Enum<?> spell, double range, Consumer<SpellContext> cast) {
        register(spell, Targeting.AIM, range, 1, cast);
    }

    private static void block(Enum<?> spell, double range, Consumer<SpellContext> cast) {
        register(spell, Targeting.BLOCK, range, 1, cast);
    }

    // ── Execution ──

    public static boolean isImplemented(String spellId) {
        return SPELLS.containsKey(spellId);
    }

    public static boolean allowsSelf(String id) {
        return SELF_ALLOWED.contains(id);
    }

    /** quick = cast from the quick wheel: aimed and directional spells fire at once. */
    public static void start(ServerPlayer player, String spellId, boolean quick) {
        Entry entry = SPELLS.get(spellId);
        if (entry == null) {
            player.sendSystemMessage(Component.literal("[DnD] This spell isn't implemented yet."));
            return;
        }
        switch (entry.targeting()) {
            case SELF -> SpellCost.run(player, () -> entry.cast().accept(selfContext(player)));
            case DIRECTION -> {
                if (quick) SpellCost.run(player, () -> entry.cast().accept(selfContext(player)));
                else SpellCasterHelper.startTargetingDirection(player, spellId);
            }
            case AIM -> {
                if (quick) {
                    double range = SpellCasterHelper.applyDistantSpell(player, entry.range());
                    SpellCost.run(player, () -> entry.cast().accept(SpellContext.aimed(player, range)));
                } else {
                    SpellCasterHelper.loadSpellForTargeting(player, spellId, entry.range());
                }
            }
            case ENTITY -> SpellCasterHelper.startTargeting(player, entry.range(), entry.targets(), spellId);
            case BLOCK -> SpellCasterHelper.startTargetingBlock(player, entry.range(), spellId);
        }
    }

    public static void castAtTargets(ServerPlayer player, String spellId, List<LivingEntity> targets, double range) {
        Entry entry = SPELLS.get(spellId);
        if (entry == null) return;
        if (entry.targeting() == Targeting.AIM) {
            entry.cast().accept(SpellContext.aimed(player, range));
        } else if (entry.targeting() == Targeting.DIRECTION) {
            entry.cast().accept(selfContext(player));
        } else if (entry.group() != null) {
            entry.group().accept(player, targets);
        } else {
            for (LivingEntity target : targets) {
                entry.cast().accept(new SpellContext(player, target, null, null, range, null));
            }
        }
    }

    public static void castAtBlock(ServerPlayer player, String spellId, BlockPos clicked, BlockPos adjacent) {
        Entry entry = SPELLS.get(spellId);
        if (entry == null) return;
        entry.cast().accept(new SpellContext(player, null, clicked, adjacent, entry.range(), null));
    }

    private static SpellContext selfContext(ServerPlayer player) {
        return new SpellContext(player, null, null, null, 0, null);
    }

    // ── Larger effects of simple damage spells ──

    private static Vec3 center(SpellContext c) {
        return c.target().getBoundingBox().getCenter();
    }

    private static void poisonCloud(SpellContext c, ParticleOptions p) {
        ServerLevel level = c.level();
        Vec3 center = center(c);
        for (int i = 0; i < 6; i++) {
            Vec3 spread = center.add((level.random.nextDouble() - 0.5) * 1.5,
                    level.random.nextDouble() - 0.5, (level.random.nextDouble() - 0.5) * 1.5);
            SpellFx.travel(c.hand(), spread, 8, pos ->
                    level.sendParticles(p, pos.x, pos.y, pos.z, 4, 0.15, 0.15, 0.15, 0));
        }
    }

    private static void mindSpike(SpellContext c) {
        ServerLevel level = c.level();
        Vec3 head = c.target().getEyePosition();
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6;
            Vec3 from = head.add(Math.cos(a) * 2, 0.8, Math.sin(a) * 2);
            SpellFx.travel(from, head, 7, pos -> SpellFx.point(level, SpellFx.dust(0x8A2BE2, 1.3F), pos));
        }
        SpellFx.later(7, () -> SpellFx.burst(level, ParticleTypes.WITCH, head, 30, 0.3));
    }

    private static void blight(SpellContext c) {
        ServerLevel level = c.level();
        LivingEntity target = c.target();
        Vec3 center = center(c);
        ParticleOptions wither = SpellFx.dust(0x5A4A32, 1.6F);
        SpellFx.rune(level, wither, target.position().add(0, 0.1, 0), target.getBbWidth() + 1.0);
        SpellFx.spiral(level, wither, target.position(), target.getBbWidth() + 0.3, target.getBbHeight() + 0.5, 4, 18);
        // Life flows out of the target back towards the caster
        SpellFx.later(10, () -> SpellFx.travel(center, c.hand(), 12,
                pos -> level.sendParticles(ParticleTypes.SOUL, pos.x, pos.y, pos.z, 3, 0.15, 0.15, 0.15, 0.01)));
    }
}
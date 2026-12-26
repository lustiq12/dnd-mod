package net.luderspieler.dnd.spells;

import net.luderspieler.dnd.DndMod;
import net.luderspieler.dnd.Utils.AbilityDataUtils;
import net.luderspieler.dnd.character.AttributeHandler;
import net.luderspieler.dnd.init.DndModDamageTypes;
import net.luderspieler.dnd.init.DndModMobEffects;
import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.spells.targeting.SpellCasterHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** One method per complex spell: logic, visuals and sound. */
public class SpellCasters {

    private static final int GOLD = 0xFFD24A;
    private static final int GREEN = 0x4CFF7A;
    private static final int PURPLE = 0x8A2BE2;
    private static final int BLACK = 0x1A0A24;
    private static final int ARCANE = 0x6FB7FF;
    private static final int WHITE = 0xF4F8FF;
    private static final int ICE = 0xA8E4FF;
    private static final int WITHER = 0x5A4A32;

    // ── Shared helpers ──

    public static ResourceKey<DamageType> damageKey(String type) {
        return switch (type) {
            case "ACID"        -> DndModDamageTypes.ACID;
            case "COLD"        -> DndModDamageTypes.COLD;
            case "FIRE"        -> DndModDamageTypes.FIRE;
            case "LIGHTNING"   -> DndModDamageTypes.LIGHTNING;
            case "POISON"      -> DndModDamageTypes.POISON;
            case "PSYCHIC"     -> DndModDamageTypes.PSYCHIC;
            case "THUNDER"     -> DndModDamageTypes.THUNDER;
            case "NECROTIC"    -> DndModDamageTypes.NECROTIC;
            case "RADIANT"     -> DndModDamageTypes.RADIANT;
            case "BLUDGEONING" -> DndModDamageTypes.BLUDGEONING;
            default            -> DndModDamageTypes.FORCE;
        };
    }

    public static ParticleOptions particleFor(String type) {
        ParticleOptions particle = burstParticle(type);
        return particle != null ? particle : ParticleTypes.CRIT;
    }

    private static ParticleOptions burstParticle(String type) {
        return switch (type) {
            case "ACID"      -> ParticleTypes.ITEM_SLIME;
            case "COLD"      -> ParticleTypes.SNOWFLAKE;
            case "FIRE"      -> ParticleTypes.FLAME;
            case "LIGHTNING" -> ParticleTypes.ELECTRIC_SPARK;
            case "POISON"    -> new DustParticleOptions(0x3B7A1E, 1.4F);
            case "PSYCHIC"   -> ParticleTypes.WITCH;
            case "THUNDER"   -> ParticleTypes.CLOUD;
            default          -> null;
        };
    }

    /** Cantrip damage dice by character level: 1, 2 at level 5, 3 at 11, 4 at 17. */
    public static int cantripDice(ServerPlayer p) {
        int level = (int) p.getData(DndModVariables.PLAYER_VARIABLES).PlayerLevel;
        return level >= 17 ? 4 : level >= 11 ? 3 : level >= 5 ? 2 : 1;
    }

    private static void hurtTyped(ServerPlayer caster, LivingEntity target, String type, float base) {
        target.hurt(caster.damageSources().source(damageKey(type), caster),
                SpellCasterHelper.applyDamageBonuses(caster, base, type));
    }

    private static Vec3 hand(ServerPlayer p) {
        return p.getEyePosition().add(p.getViewVector(1.0F).scale(0.8)).subtract(0, 0.25, 0);
    }

    private static Vec3 center(LivingEntity e) {
        return e.getBoundingBox().getCenter();
    }

    /** Temporary armor (AC) modifier; transient, so it never survives a relog. */
    private static void applyTimedArmor(LivingEntity entity, String id, double amount, int ticks) {
        var inst = entity.getAttribute(Attributes.ARMOR);
        if (inst == null) return;
        ResourceLocation loc = ResourceLocation.parse(id);
        inst.removeModifier(loc);
        inst.addTransientModifier(new AttributeModifier(loc, amount, AttributeModifier.Operation.ADD_VALUE));
        entity.getPersistentData().putLong(id + "_end", entity.level().getGameTime() + ticks);
        DndMod.queueServerWork(ticks, () -> {
            // A recast extends the end time, so an older timer must not remove the new modifier
            if (entity.level().getGameTime() < entity.getPersistentData().getLong(id + "_end").orElse(0L)) return;
            var current = entity.getAttribute(Attributes.ARMOR);
            if (current != null) current.removeModifier(loc);
        });
    }

    // ── Cantrips ──

    public static void castLight(ServerPlayer p, BlockPos clicked, BlockPos adjacent) {
        ServerLevel level = p.level();
        if (!level.mayInteract(p, adjacent) || !level.getBlockState(adjacent).canBeReplaced()) return;

        level.setBlockAndUpdate(adjacent, Blocks.LIGHT.defaultBlockState());
        BlockUpdater.registerBlockForUpdate(level, adjacent, 12000, "DESPAWN");

        Vec3 pos = Vec3.atCenterOf(adjacent);
        SpellFx.sphere(level, SpellFx.dust(GOLD, 0.8F), pos, 0.8, 40);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 10, 0.2, 0.2, 0.2, 0.05);
        SpellFx.sound(level, pos, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.8F);
    }

    public static void castMending(ServerPlayer p) {
        ItemStack item = p.getMainHandItem();
        if (item.isDamaged()) item.setDamageValue(0);

        ServerLevel level = p.level();
        Vec3 at = hand(p);
        SpellFx.ring(level, ParticleTypes.WAX_ON, at, 0.4, 14);
        SpellFx.burst(level, ParticleTypes.CRIT, at, 15, 0.2);
        SpellFx.sound(level, at, SoundEvents.ANVIL_USE, 0.4F, 1.8F);
    }

    public static void castSorcerousBurst(ServerPlayer caster, double range) {
        ServerLevel level = caster.level();

        String type = SpellCasterHelper.applyTransmutedSpell(caster, SpellChoices.getActive(caster));
        ParticleOptions particle = burstParticle(type);
        if (particle == null) return;

        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getViewVector(1.0F);
        HitResult blockHit = caster.pick(range, 0.0f, false);
        double maxDist = blockHit.getType() == HitResult.Type.BLOCK ? eye.distanceTo(blockHit.getLocation()) : range;
        Vec3 reach = eye.add(look.scale(range));
        AABB box = caster.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(caster, eye, reach, box,
                e -> e instanceof LivingEntity && e.isAlive(), maxDist * maxDist);

        Vec3 end = hit != null ? hit.getLocation() : eye.add(look.scale(maxDist));
        SpellFx.helix(level, particle, eye.add(look).subtract(0, 0.15, 0), end, 0.25, eye.distanceTo(end) / 4, 3);
        SpellFx.sound(level, caster.position(), SoundEvents.ILLUSIONER_CAST_SPELL, 1.0F, 1.2F);

        if (hit == null || !(hit.getEntity() instanceof LivingEntity target)) return;

        // Max rolls: every d8 is an 8, so the explosion adds the full spellcasting modifier in extra d8s
        int extraDice = Math.max(0, AttributeHandler.getSpellCastingModifier(caster));
        hurtTyped(caster, target, type, (cantripDice(caster) + extraDice) * 8 * 2.0F);
        level.sendParticles(particle, target.getX(), target.getY(0.5), target.getZ(), 15, 0.3, 0.3, 0.3, 0.05);
    }

    public static void castThornWhip(ServerPlayer caster, LivingEntity target) {
        hurtTyped(caster, target, "PIERCING", 6.0F);

        Vec3 pullVec = new Vec3(
                caster.getX() - target.getX(),
                (caster.getY() + 1) - target.getY(),
                caster.getZ() - target.getZ()
        ).normalize();

        if (!"NO_PULL".equals(SpellChoices.getActive(caster))) {
            target.push(pullVec.x, pullVec.y, pullVec.z);
            target.hurtMarked = true;
        }
        spawnThornWhipParticles(caster, target, pullVec);
    }

    private static void spawnThornWhipParticles(ServerPlayer caster, LivingEntity target, Vec3 velocity) {
        ServerLevel level = caster.level();
        Vec3 start = caster.position().add(0, caster.getEyeHeight() * 0.6, 0);
        Vec3 line = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(start);
        Vec3 vel = velocity.add(0, 0.40, 0);

        BlockParticleOption leaf = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.defaultBlockState());
        ItemParticleOption dirt = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.DIRT));

        double distance = line.length();
        Vec3 direction = line.normalize();
        int lineSteps = (int) (distance * 12);

        for (int i = 0; i < lineSteps; i++) {
            double progress = (double) i / lineSteps;
            double sag = Math.sin(progress * Math.PI) * 0.3;
            Vec3 point = start.add(direction.scale(progress * distance)).subtract(0, sag, 0);
            for (int b = 0; b < 2; b++) {
                level.sendParticles(leaf, point.x + jitter(level, 0.15), point.y + jitter(level, 0.15),
                        point.z + jitter(level, 0.15), 0, vel.x, vel.y, vel.z, 1.5);
            }
            level.sendParticles(dirt, point.x, point.y, point.z, 0, vel.x, vel.y, vel.z, 0.33);
        }

        double radius = target.getBbWidth() * 0.75;
        for (int i = 0; i <= 90; i++) {
            double progress = i / 90.0;
            double angle = progress * 6.0 * Math.PI;
            Vec3 point = new Vec3(target.getX() + Math.cos(angle) * radius,
                    target.getY() + progress * target.getBbHeight(),
                    target.getZ() + Math.sin(angle) * radius);
            for (int p = 0; p < 3; p++) {
                double x = point.x + jitter(level, 0.12);
                double y = point.y + jitter(level, 0.12);
                double z = point.z + jitter(level, 0.12);
                level.sendParticles(leaf, x, y, z, 0, vel.x, vel.y, vel.z, 1.5);
                level.sendParticles(dirt, x, y, z, 0, vel.x, vel.y, vel.z, 0.33);
            }
        }
    }

    private static double jitter(ServerLevel level, double size) {
        return (level.random.nextDouble() - 0.5) * size;
    }

    // ── Grade 1 ──

    public static void castMagicMissile(ServerPlayer caster, List<LivingEntity> targets) {
        if (targets.isEmpty()) return;
        ServerLevel level = caster.level();
        Vec3 from = hand(caster);
        Vec3 side = caster.getViewVector(1.0F).cross(new Vec3(0, 1, 0)).normalize();
        int dart = 0;

        for (int i = 0; i < targets.size(); i++) {
            LivingEntity target = targets.get(i);
            // Three darts spread evenly; earlier targets get the remainder
            int darts = 3 / targets.size() + (i < 3 % targets.size() ? 1 : 0);
            if (darts == 0) continue;
            hurtTyped(caster, target, "FORCE", darts * 5 * 2.0F);

            Vec3 to = center(target);
            for (int d = 0; d < darts; d++) {
                Vec3 bend = side.scale((dart - 1) * 2.5).add(0, dart == 1 ? 2.0 : 0.6, 0);
                int delay = dart * 3;
                SpellFx.later(delay, () -> {
                    SpellFx.arc(level, SpellFx.dust(ARCANE, 1.4F), from, to, bend, 10);
                    SpellFx.sound(level, from, SoundEvents.ILLUSIONER_CAST_SPELL, 0.8F, 1.8F);
                });
                SpellFx.later(delay + 10, () -> SpellFx.burst(level, ParticleTypes.END_ROD, to, 10, 0.15));
                dart++;
            }
        }
    }

    public static void castBurningHands(ServerPlayer p) {
        // Dexterity save: damage x 2/3
        castCone(p, "FIRE", 5.0, 3 * 6 * 2.0F * (2.0F / 3.0F));
    }

    public static void castCureWounds(ServerPlayer caster, LivingEntity target) {
        target.heal(SpellCasterHelper.applyEmpoweredSpell(caster, 10.0F));

        ServerLevel level = caster.level();
        Vec3 at = center(target);
        SpellFx.helix(level, SpellFx.dust(GREEN, 0.8F), hand(caster), at, 0.2, 2, 2);
        SpellFx.spiral(level, SpellFx.dust(GREEN, 1.2F), target.position(), target.getBbWidth(), target.getBbHeight(), 3, 14);
        SpellFx.later(12, () -> SpellFx.burst(level, ParticleTypes.HAPPY_VILLAGER, at, 20, 0.2));
        SpellFx.sound(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 1.2F);
    }

    public static void castHealingWord(ServerPlayer caster, LivingEntity target) {
        target.heal(SpellCasterHelper.applyEmpoweredSpell(caster, 4.5F));

        ServerLevel level = caster.level();
        Vec3 feet = target.position();
        SpellFx.travel(hand(caster), target.getEyePosition().add(0, 0.5, 0), 8, pos -> {
            SpellFx.ring(level, SpellFx.dust(GOLD, 0.8F), pos, 0.25, 10);
            SpellFx.point(level, ParticleTypes.NOTE, pos);
        });
        SpellFx.later(8, () -> {
            SpellFx.wave(level, SpellFx.dust(GOLD, 1.0F), feet.add(0, 0.2, 0), 1.6, 6);
            level.sendParticles(ParticleTypes.HEART, feet.x, feet.y + 1, feet.z, 5, 0.3, 0.3, 0.3, 0.1);
        });
        SpellFx.sound(level, feet, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 1.6F);
    }

    public static void castFeatherFall(ServerPlayer p, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SpellCasterHelper.applyExtendedSpell(p, 1200), 2));
        Vec3 at = center(target);
        p.level().sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1.5, at.z, 30, 0.7, 0.5, 0.7, 0.01);
    }

    public static void castFalseLife(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, SpellCasterHelper.applyExtendedSpell(p, 24000), 2));

        ServerLevel level = p.level();
        Vec3 at = center(p);
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * 2 * i / 10;
            Vec3 from = at.add(Math.cos(a) * 3, level.random.nextDouble() - 0.5, Math.sin(a) * 3);
            SpellFx.travel(from, at, 12, pos -> SpellFx.point(level, ParticleTypes.SOUL, pos));
        }
        SpellFx.sound(level, at, SoundEvents.EVOKER_CAST_SPELL, 1.0F, 0.7F);
    }

    public static void castMageArmor(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 24000, 0));

        ServerLevel level = p.level();
        SpellFx.rune(level, SpellFx.dust(ARCANE, 1.0F), p.position().add(0, 0.1, 0), 1.5);
        SpellFx.spiral(level, ParticleTypes.ENCHANT, p.position(), 0.7, 2.0, 4, 16);
        SpellFx.sound(level, p.position(), SoundEvents.ENCHANTMENT_TABLE_USE, 1.0F, 1.0F);
    }

    public static void castShield(ServerPlayer p) {
        applyTimedArmor(p, "dnd:spell_shield", 5.0, 200);

        ServerLevel level = p.level();
        level.sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1, p.getZ(), 30, 0.5, 0.7, 0.5, 0.1);
        for (int i = 0; i < 3; i++) {
            SpellFx.later(i * 4, () -> SpellFx.sphere(level, SpellFx.dust(ARCANE, 0.9F), center(p), 1.4, 90));
        }
        SpellFx.sound(level, p.position(), SoundEvents.BEACON_ACTIVATE, 1.0F, 2.0F);
    }

    public static void castThunderwave(ServerPlayer p) {
        ServerLevel level = p.level();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(5.0))) {
            if (target == p) continue;
            hurtTyped(p, target, "FORCE", 5.5F);
            level.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY() + 0.5, target.getZ(), 5, 0.2, 0.2, 0.2, 0.01);
        }
        Vec3 feet = p.position();
        SpellFx.wave(level, ParticleTypes.CLOUD, feet.add(0, 0.3, 0), 5.0, 6);
        SpellFx.wave(level, SpellFx.dust(ARCANE, 2.0F), feet.add(0, 1.0, 0), 5.0, 6);
        level.sendParticles(ParticleTypes.SONIC_BOOM, feet.x, feet.y + 1, feet.z, 1, 0, 0, 0, 0);
        SpellFx.sound(level, feet, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.0F, 1.5F);
    }

    // ── Grade 2 ──

    public static void castAid(ServerPlayer caster, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, 24000, 1, false, true));
        target.heal(SpellCasterHelper.applyEmpoweredSpell(caster, 8.0F));

        ServerLevel level = caster.level();
        Vec3 crown = target.position().add(0, target.getBbHeight() + 0.3, 0);
        SpellFx.ring(level, SpellFx.dust(GOLD, 1.0F), crown, 0.45, 24);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            Vec3 base = crown.add(Math.cos(a) * 0.45, 0, Math.sin(a) * 0.45);
            SpellFx.line(level, SpellFx.dust(GOLD, 0.8F), base, base.add(0, i % 2 == 0 ? 0.35 : 0.15, 0), 0.08);
        }
        SpellFx.spiral(level, SpellFx.dust(WHITE, 1.0F), target.position(), target.getBbWidth(), target.getBbHeight(), 2, 12);
        SpellFx.sound(level, crown, SoundEvents.BEACON_POWER_SELECT, 1.0F, 1.5F);
    }

    public static void castHoldPerson(ServerPlayer caster, LivingEntity target) {
        int ticks = SpellCasterHelper.applyExtendedSpell(caster, 200);
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 10, false, false));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 10, false, false));

        ServerLevel level = caster.level();
        Vec3 feet = target.position();
        for (int i = 0; i < 4; i++) {
            double y = target.getBbHeight() * (i + 0.5) / 4;
            SpellFx.later(i * 3, () -> SpellFx.ring(level, SpellFx.dust(GOLD, 0.9F), feet.add(0, y, 0), target.getBbWidth() * 0.9, 28));
        }
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 2 * i + Math.PI / 4;
            SpellFx.line(level, SpellFx.dust(GOLD, 0.7F), feet.add(Math.cos(a) * 1.8, 0.05, Math.sin(a) * 1.8), center(target), 0.15);
        }
        SpellFx.sound(level, feet, SoundEvents.CHAIN_PLACE, 2.0F, 0.7F);
    }

    public static void castInvisibility(ServerPlayer caster, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, SpellCasterHelper.applyExtendedSpell(caster, 12000), 0));
        vanish(caster.level(), target);
    }

    public static void castRestoration(ServerPlayer caster, LivingEntity target) {
        target.removeEffect(MobEffects.BLINDNESS);
        target.removeEffect(MobEffects.SLOWNESS);
        target.removeEffect(MobEffects.POISON);
        target.removeEffect(MobEffects.WITHER);

        ServerLevel level = caster.level();
        Vec3 feet = target.position();
        for (int i = 0; i < 8; i++) {
            double y = target.getBbHeight() - i * target.getBbHeight() / 8;
            SpellFx.later(i * 2, () -> SpellFx.ring(level, SpellFx.dust(WHITE, 1.0F), feet.add(0, y, 0), target.getBbWidth() + 0.2, 20));
        }
        SpellFx.later(16, () -> SpellFx.burst(level, ParticleTypes.WAX_OFF, center(target), 25, 1.0));
        SpellFx.sound(level, feet, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 0.8F);
    }

    public static void castLevitate(ServerPlayer p, LivingEntity target) {
        target.addEffect(new MobEffectInstance(DndModMobEffects.HOVERING, SpellCasterHelper.applyExtendedSpell(p, 6000), 0));

        ServerLevel level = p.level();
        Vec3 feet = target.position();
        for (int i = 0; i < 4; i++) {
            SpellFx.later(i * 5, () -> SpellFx.spiral(level, SpellFx.dust(ARCANE, 1.0F), feet, target.getBbWidth() + 0.3, target.getBbHeight(), 2, 8));
        }
        SpellFx.wave(level, ParticleTypes.CLOUD, feet.add(0, 0.1, 0), 1.5, 6);
    }

    public static void castMirrorImage(ServerPlayer p) {
        var vars = p.getData(DndModVariables.PLAYER_VARIABLES);
        AbilityDataUtils.set(vars, "MIRROR_IMAGE_charges", 3);
        AbilityDataUtils.set(vars, "MIRROR_IMAGE_end", (int) p.level().getGameTime() + SpellCasterHelper.applyExtendedSpell(p, 1200));
        vars.markSyncDirty();
        p.displayClientMessage(Component.literal("§bThree mirror images appear!"), true);

        ServerLevel level = p.level();
        Vec3 feet = p.position();
        ParticleOptions image = SpellFx.dust(ARCANE, 0.6F);
        for (int i = 0; i < 3; i++) {
            double a = Math.PI * 2 * i / 3;
            SpellFx.travel(feet, feet.add(Math.cos(a) * 1.8, 0, Math.sin(a) * 1.8), 8, pos -> {
                SpellFx.line(level, image, pos.add(0, 0.1, 0), pos.add(0, 1.4, 0), 0.2);
                SpellFx.ring(level, image, pos.add(0, 1.7, 0), 0.22, 8);
            });
        }
        SpellFx.sound(level, feet, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0F, 1.0F);
    }

    public static void castMistyStep(ServerPlayer p) {
        ServerLevel level = p.level();
        Vec3 origin = p.position();
        if (!teleportToLook(p, 10.0)) return;

        mist(level, origin);
        mist(level, p.position());
        SpellFx.helix(level, SpellFx.dust(ICE, 1.0F), origin.add(0, 1, 0), center(p), 0.3, 3, 2);
    }

    // ── Grade 3 ──

    public static void castFireball(SpellContext ctx) {
        ServerPlayer caster = ctx.caster();
        ServerLevel level = ctx.level();
        Vec3 pos = ctx.hitPos();
        String type = SpellCasterHelper.applyTransmutedSpell(caster, "FIRE");
        ParticleOptions particle = particleFor(type);

        SpellFx.line(level, particle, ctx.hand(), pos, 0.3);
        for (int i = 1; i <= 6; i++) {
            double radius = i;
            SpellFx.later(i - 1, () -> SpellFx.sphere(level, particle, pos, radius, (int) (radius * 35)));
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        SpellFx.sound(level, pos, SoundEvents.GENERIC_EXPLODE.value(), 4.0F, 0.7F);

        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(6.0))) {
            hurtTyped(caster, target, type, 48.0F);
            if (type.equals("FIRE")) target.setRemainingFireTicks(100);
        }
    }

    public static void castLightningBolt(ServerPlayer p) {
        ServerLevel level = p.level();
        Vec3 start = p.getEyePosition();
        Vec3 direction = p.getLookAngle();
        String type = SpellCasterHelper.applyTransmutedSpell(p, "LIGHTNING");

        Vec3 from = hand(p);
        Vec3 end = from.add(direction.scale(30));
        SpellFx.lightning(level, particleFor(type), from, end);
        SpellFx.lightning(level, SpellFx.dust(ARCANE, 1.2F), from, end);
        SpellFx.ring(level, ParticleTypes.ELECTRIC_SPARK, p.position().add(0, 0.1, 0), 1.2, 30);
        SpellFx.sound(level, from, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.0F, 1.0F);
        SpellFx.sound(level, from, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0F, 1.2F);

        Set<LivingEntity> hit = new HashSet<>();
        for (double d = 0; d < 30.0; d += 0.5) {
            Vec3 point = start.add(direction.scale(d));
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                    new AABB(point, point).inflate(1.0), e -> e != p && e.isAlive())) {
                if (target.getBoundingBox().distanceToSqr(point) <= 1.0 && hit.add(target)) {
                    hurtTyped(p, target, type, 48.0F);
                }
            }
        }
    }

    public static void castBestowCurse(ServerPlayer caster, LivingEntity target) {
        int ticks = SpellCasterHelper.applyExtendedSpell(caster, 1200);
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0));
        target.addEffect(new MobEffectInstance(MobEffects.UNLUCK, ticks, 2));

        ServerLevel level = caster.level();
        Vec3 feet = target.position();
        SpellFx.rune(level, SpellFx.dust(PURPLE, 1.2F), feet.add(0, 0.1, 0), 1.6);
        SpellFx.later(6, () -> SpellFx.rune(level, SpellFx.dust(BLACK, 1.0F), feet.add(0, target.getBbHeight() + 0.5, 0), 0.7));
        SpellFx.spiral(level, ParticleTypes.WITCH, feet, target.getBbWidth() + 0.2, target.getBbHeight(), 2, 20);
        SpellFx.sound(level, feet, SoundEvents.ELDER_GUARDIAN_CURSE, 0.7F, 1.2F);
    }

    public static void castFly(ServerPlayer caster, LivingEntity target) {
        if (!(target instanceof ServerPlayer flyer)) {
            caster.displayClientMessage(Component.literal("§cOnly players can be given flight."), true);
            return;
        }
        var vars = flyer.getData(DndModVariables.PLAYER_VARIABLES);
        long end = flyer.level().getGameTime() + SpellCasterHelper.applyExtendedSpell(caster, 6000);
        AbilityDataUtils.set(vars, "SPELL_FLY_end", String.valueOf(end));
        vars.markSyncDirty();
        flyer.getAbilities().mayfly = true;
        flyer.onUpdateAbilities();
        wings(caster.level(), flyer);
    }

    public static void castHaste(ServerPlayer caster, LivingEntity target) {
        int ticks = SpellCasterHelper.applyExtendedSpell(caster, 1200);
        target.addEffect(new MobEffectInstance(MobEffects.SPEED, ticks, 4));
        target.addEffect(new MobEffectInstance(MobEffects.HASTE, ticks, 1));
        applyTimedArmor(target, "dnd:spell_haste", 2.0, ticks);

        ServerLevel level = caster.level();
        Vec3 feet = target.position();
        SpellFx.spiral(level, SpellFx.dust(GOLD, 1.0F), feet, target.getBbWidth() + 0.2, target.getBbHeight(), 3, 10);
        SpellFx.wave(level, ParticleTypes.ELECTRIC_SPARK, feet.add(0, 0.1, 0), 2.0, 5);
        SpellFx.sound(level, feet, SoundEvents.BEACON_POWER_SELECT, 1.0F, 2.0F);
    }

    public static void castSlow(ServerPlayer caster, LivingEntity target) {
        int ticks = SpellCasterHelper.applyExtendedSpell(caster, 1200);
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 2));
        applyTimedArmor(target, "dnd:spell_slow", -2.0, ticks);

        ServerLevel level = caster.level();
        Vec3 feet = target.position();
        for (int i = 0; i < 10; i++) {
            double y = target.getBbHeight() - i * target.getBbHeight() / 10;
            SpellFx.later(i * 3, () -> SpellFx.ring(level, SpellFx.dust(WITHER, 1.2F), feet.add(0, y, 0), target.getBbWidth() + 0.4, 18));
        }
        SpellFx.sound(level, feet, SoundEvents.BEACON_DEACTIVATE, 1.0F, 0.6F);
    }

    public static void castWaterBreathing(ServerPlayer p, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, SpellCasterHelper.applyExtendedSpell(p, 48000), 0, false, false));

        ServerLevel level = p.level();
        SpellFx.spiral(level, SpellFx.dust(0x2E8BFF, 1.0F), target.position(), target.getBbWidth(), target.getBbHeight(), 3, 14);
        SpellFx.sphere(level, ParticleTypes.BUBBLE_POP, target.getEyePosition(), 0.6, 30);
    }

    // ── Grade 4 ──

    public static void castGreaterInvisibility(ServerPlayer p, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 1200, 0));
        vanish(p.level(), target);
    }

    public static void castDimensionDoor(ServerPlayer p) {
        ServerLevel level = p.level();
        Vec3 origin = p.position();
        if (!teleportToLook(p, 150.0)) return;

        door(level, origin, p.getYRot());
        door(level, p.position(), p.getYRot());
    }

    public static void castIceStorm(ServerPlayer caster, BlockPos center) {
        ServerLevel level = caster.level();
        Vec3 c = Vec3.atCenterOf(center);
        Vec3 ground = Vec3.atBottomCenterOf(center);
        double radius = 6.5;
        // Dexterity save: damage x 2/3; 2d10 bludgeoning and 4d6 cold at max
        float blunt = 2 * 10 * 2.0F * (2.0F / 3.0F);
        float cold = 4 * 6 * 2.0F * (2.0F / 3.0F);
        String coldType = SpellCasterHelper.applyTransmutedSpell(caster, "COLD");

        AABB area = new AABB(c, c).inflate(radius, 4, radius);
        var targets = level.getEntitiesOfClass(LivingEntity.class, area,
                e -> e != caster && e.isAlive() && Math.hypot(e.getX() - c.x, e.getZ() - c.z) <= radius);
        for (LivingEntity t : targets) {
            hurtTyped(caster, t, "BLUDGEONING", blunt);
            // Both hits land in the same tick, so the damage immunity must be reset in between
            t.invulnerableTime = 0;
            hurtTyped(caster, t, coldType, cold);
            t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1));
        }

        SpellFx.rune(level, SpellFx.dust(ICE, 1.6F), ground.add(0, 0.1, 0), radius);
        for (int t = 0; t < 30; t++) {
            SpellFx.later(t, () -> {
                for (int i = 0; i < 14; i++) {
                    double a = level.random.nextDouble() * Math.PI * 2;
                    double r = Math.sqrt(level.random.nextDouble()) * radius;
                    Vec3 top = ground.add(Math.cos(a) * r, 5 + level.random.nextDouble() * 3, Math.sin(a) * r);
                    SpellFx.fling(level, ParticleTypes.SNOWFLAKE, top, new Vec3(0, -1, 0), 0.7);
                    if (i % 4 == 0) SpellFx.line(level, SpellFx.dust(ICE, 1.5F), top, top.add(0, -1.2, 0), 0.2);
                }
            });
        }
        SpellFx.wave(level, ParticleTypes.ITEM_SNOWBALL, ground.add(0, 0.3, 0), radius, 10);
        SpellFx.sound(level, c, SoundEvents.GLASS_BREAK, 2.0F, 0.5F);
        SpellFx.sound(level, c, SoundEvents.PLAYER_HURT_FREEZE, 2.0F, 0.7F);
    }

    public static void castWallOfFire(ServerPlayer caster, BlockPos base) {
        Vec3 look = caster.getViewVector(1.0F);
        Vec3 side = new Vec3(-look.z, 0, look.x);
        side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 mid = Vec3.atBottomCenterOf(base);
        String type = SpellCasterHelper.applyTransmutedSpell(caster, "FIRE");
        // 5d8 fire at max, Dexterity save: damage x 2/3; 1 minute
        float damage = 5 * 8 * 2.0F * (2.0F / 3.0F);

        SpellFx.wave(caster.level(), ParticleTypes.FLAME, mid.add(0, 0.2, 0), 10.0, 10);
        SpellFx.sound(caster.level(), mid, SoundEvents.FIRECHARGE_USE, 2.0F, 0.6F);
        tickWall(caster.level(), caster, mid.add(side.scale(-10)), mid.add(side.scale(10)), type, damage, 1200, new HashMap<>());
    }

    private static void tickWall(ServerLevel level, ServerPlayer caster, Vec3 a, Vec3 b, String type,
                                 float damage, int ticksLeft, Map<UUID, Long> lastHit) {
        long now = level.getGameTime();
        Vec3 line = b.subtract(a);
        int columns = Math.max(1, (int) line.length());
        for (int i = 0; i <= columns; i++) {
            Vec3 p = a.add(line.scale((double) i / columns));
            for (int h = 0; h < 4; h++) {
                level.sendParticles(ParticleTypes.FLAME, p.x, p.y + h * 1.5, p.z, 2, 0.2, 0.3, 0.2, 0.01);
            }
            if (level.random.nextInt(5) == 0) level.sendParticles(ParticleTypes.LAVA, p.x, p.y, p.z, 1, 0.2, 0.1, 0.2, 0);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 5, p.z, 1, 0.2, 0.3, 0.2, 0.01);
        }

        AABB box = new AABB(a.x, a.y - 1, a.z, b.x, a.y + 6, b.z).inflate(1.5, 0, 1.5);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, x -> x != caster && x.isAlive())) {
            if (e.getY() > a.y + 6 || e.getY() < a.y - 1) continue;
            if (distanceToSegment2D(e.getX(), e.getZ(), a, b) > 1.3) continue;
            Long last = lastHit.get(e.getUUID());
            if (last != null && now - last < 100) continue;
            lastHit.put(e.getUUID(), now);
            hurtTyped(caster, e, type, damage);
            if (type.equals("FIRE")) e.setRemainingFireTicks(60);
        }

        if (ticksLeft > 10) {
            DndMod.queueServerWork(10, () -> tickWall(level, caster, a, b, type, damage, ticksLeft - 10, lastHit));
        }
    }

    private static double distanceToSegment2D(double px, double pz, Vec3 a, Vec3 b) {
        double dx = b.x - a.x;
        double dz = b.z - a.z;
        double lenSq = dx * dx + dz * dz;
        double t = lenSq == 0 ? 0 : Math.max(0, Math.min(1, ((px - a.x) * dx + (pz - a.z) * dz) / lenSq));
        return Math.hypot(px - (a.x + t * dx), pz - (a.z + t * dz));
    }

    // ── Grade 5 ──

    public static void castConeOfCold(ServerPlayer p) {
        // Constitution save: damage x 2/3
        castCone(p, "COLD", 20.0, 8 * 8 * 2.0F * (2.0F / 3.0F));
    }

    private static void castCone(ServerPlayer p, String baseType, double length, float baseDamage) {
        ServerLevel level = p.level();
        String type = SpellCasterHelper.applyTransmutedSpell(p, baseType);
        for (LivingEntity t : AreaTargeting.entitiesInCone(p, length, 53.0)) hurtTyped(p, t, type, baseDamage);

        Vec3 look = p.getViewVector(1.0F);
        Vec3 mouth = p.getEyePosition().add(look.scale(0.5)).subtract(0, 0.15, 0);
        ParticleOptions particle = particleFor(type);
        // Dust and item particles ignore the velocity passed to sendParticles
        if (type.equals("ACID") || type.equals("POISON")) {
            AreaTargeting.spawnConeParticlesStepped(level, mouth, look, length, 53.0, particle, 40, 8);
        } else {
            AreaTargeting.spawnConeParticles(level, mouth, look, 53.0, particle, 150, length * 0.05, length * 0.12);
        }
        SpellFx.sound(level, p.position(), SoundEvents.BLAZE_SHOOT, 1.0F, 1.0F);
    }

    public static void castTelekinesis(ServerPlayer caster, LivingEntity target) {
        Vec3 push = caster.getViewVector(1.0F).scale(1.6).add(0, 0.5, 0);
        target.push(push.x, push.y, push.z);
        target.hurtMarked = true;

        ServerLevel level = caster.level();
        Vec3 at = center(target);
        SpellFx.helix(level, SpellFx.dust(PURPLE, 0.8F), hand(caster), at, 0.4, 3, 2);
        SpellFx.ring(level, SpellFx.dust(PURPLE, 1.2F), at, target.getBbWidth() + 0.3, 24);
        SpellFx.sphere(level, ParticleTypes.WITCH, at, target.getBbWidth() + 0.5, 30);
        SpellFx.sound(level, at, SoundEvents.EVOKER_CAST_SPELL, 1.0F, 0.8F);
    }

    // ── Grade 6 ──

    public static void castChainLightning(ServerPlayer caster, LivingEntity target) {
        ServerLevel level = caster.level();
        String type = SpellCasterHelper.applyTransmutedSpell(caster, "LIGHTNING");
        // 10d8 at max, Dexterity save: damage x 2/3
        float damage = 10 * 8 * 2.0F * (2.0F / 3.0F);
        ParticleOptions particle = particleFor(type);
        Vec3 first = center(target);

        hurtTyped(caster, target, type, damage);
        SpellFx.lightning(level, particle, hand(caster), first);

        var others = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class,
                target.getBoundingBox().inflate(10.0), e -> e != caster && e != target && e.isAlive()));
        others.sort(Comparator.comparingDouble(e -> e.distanceToSqr(target)));
        for (int i = 0; i < Math.min(3, others.size()); i++) {
            LivingEntity next = others.get(i);
            hurtTyped(caster, next, type, damage);
            SpellFx.lightning(level, particle, first, center(next));
        }
    }

    public static void castHeal(ServerPlayer p, LivingEntity target) {
        target.removeEffect(MobEffects.BLINDNESS);
        target.removeEffect(MobEffects.POISON);
        target.heal(SpellCasterHelper.applyEmpoweredSpell(p, 140));

        ServerLevel level = p.level();
        Vec3 feet = target.position();
        for (int i = 0; i < 12; i++) {
            double y = 6.0 - i * 0.5;
            SpellFx.later(i, () -> SpellFx.ring(level, SpellFx.dust(GOLD, 1.5F), feet.add(0, y, 0), target.getBbWidth() + 0.3, 24));
        }
        SpellFx.line(level, ParticleTypes.END_ROD, feet, feet.add(0, 7, 0), 0.25);
        SpellFx.later(12, () -> SpellFx.burst(level, ParticleTypes.END_ROD, center(target), 60, 0.25));
        SpellFx.sound(level, feet, SoundEvents.BEACON_ACTIVATE, 2.0F, 1.4F);
    }

    // ── Grade 9 ──

    public static void castMeteorSwarm(ServerPlayer caster, BlockPos center) {
        ServerLevel level = caster.level();
        String fireType = SpellCasterHelper.applyTransmutedSpell(caster, "FIRE");
        // 20d6 fire and 20d6 bludgeoning at max, Dexterity save: damage x 2/3
        float damage = 20 * 6 * 2.0F * (2.0F / 3.0F);
        Set<LivingEntity> hit = new HashSet<>();
        Vec3 middle = Vec3.atCenterOf(center);
        SpellFx.rune(level, SpellFx.dust(0xFF4A1A, 2.5F), Vec3.atBottomCenterOf(center).add(0, 0.2, 0), 8.0);

        for (int i = 0; i < 4; i++) {
            Vec3 point = i == 0 ? middle : middle.add(
                    (level.random.nextDouble() - 0.5) * 16, 0, (level.random.nextDouble() - 0.5) * 16);
            DndMod.queueServerWork(i * 8, () -> SpellFx.meteor(level, point));
            DndMod.queueServerWork(i * 8 + SpellFx.METEOR_FALL_TICKS,
                    () -> meteorImpact(level, caster, point, fireType, damage, hit));
        }
    }

    private static void meteorImpact(ServerLevel level, ServerPlayer caster, Vec3 point, String fireType,
                                     float damage, Set<LivingEntity> hit) {
        var targets = level.getEntitiesOfClass(LivingEntity.class, new AABB(point, point).inflate(13.0),
                e -> e != caster && e.isAlive() && e.position().distanceTo(point) <= 13.0);
        for (LivingEntity e : targets) {
            // Each creature is only hit once, even when several meteors cover it
            if (!hit.add(e)) continue;
            hurtTyped(caster, e, fireType, damage);
            e.invulnerableTime = 0;
            hurtTyped(caster, e, "BLUDGEONING", damage);
            e.setRemainingFireTicks(100);
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, point.x, point.y, point.z, 3, 2.0, 1.0, 2.0, 0);
        level.sendParticles(ParticleTypes.FLAME, point.x, point.y, point.z, 200, 4.0, 1.0, 4.0, 0.1);
        SpellFx.sound(level, point, SoundEvents.GENERIC_EXPLODE.value(), 4.0F, 0.6F);
    }

    public static void castPowerWordKill(ServerPlayer caster, LivingEntity target) {
        // 100 hit points in D&D equal 200 Minecraft HP
        if (target.getHealth() > 200.0F) {
            caster.displayClientMessage(Component.literal("§cThe target has too many hit points."), true);
            return;
        }
        ServerLevel level = caster.level();
        Vec3 feet = target.position();
        Vec3 at = center(target);
        SpellFx.rune(level, SpellFx.dust(BLACK, 2.0F), feet.add(0, 0.1, 0), 2.5);
        SpellFx.wave(level, ParticleTypes.SOUL_FIRE_FLAME, feet.add(0, 0.2, 0), 3.0, 8);
        SpellFx.spiral(level, ParticleTypes.SOUL, feet, target.getBbWidth(), target.getBbHeight() + 3, 3, 20);
        level.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        SpellFx.sound(level, at, SoundEvents.WARDEN_SONIC_BOOM, 2.0F, 0.6F);

        target.hurt(caster.damageSources().genericKill(), Float.MAX_VALUE);
    }

    // ── Teleport and shared visuals ──

    public static boolean teleportToLook(ServerPlayer p, double range) {
        ServerLevel level = p.level();
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getViewVector(1.0F);
        HitResult hit = p.pick(range, 0.0f, false);
        double dist = hit.getType() == HitResult.Type.BLOCK ? eye.distanceTo(hit.getLocation()) - 0.7 : range;

        for (double d = dist; d >= 1.0; d -= 0.5) {
            Vec3 spot = eye.add(look.scale(d)).subtract(0, p.getEyeHeight(), 0);
            if (!level.hasChunkAt(BlockPos.containing(spot))) continue;
            AABB box = p.getBoundingBox().move(spot.x - p.getX(), spot.y - p.getY(), spot.z - p.getZ());
            if (!level.noCollision(p, box)) continue;

            level.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 30, 0.3, 0.5, 0.3, 0.2);
            p.connection.teleport(spot.x, spot.y, spot.z, p.getYRot(), p.getXRot());
            level.sendParticles(ParticleTypes.PORTAL, spot.x, spot.y + 1, spot.z, 30, 0.3, 0.5, 0.3, 0.2);
            SpellFx.sound(level, spot, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.0F);
            return true;
        }
        p.displayClientMessage(Component.literal("§cNo space to teleport to."), true);
        return false;
    }

    private static void vanish(ServerLevel level, LivingEntity target) {
        Vec3 at = center(target);
        SpellFx.sphere(level, SpellFx.dust(WHITE, 0.7F), at, target.getBbHeight() * 0.7, 60);
        SpellFx.later(5, () -> SpellFx.sphere(level, SpellFx.dust(WHITE, 0.5F), at, target.getBbHeight() * 0.4, 30));
        SpellFx.later(10, () -> level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 20, 0.2, 0.5, 0.2, 0.02));
        SpellFx.sound(level, at, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0F, 1.2F);
    }

    private static void wings(ServerLevel level, ServerPlayer player) {
        Vec3 look = player.getViewVector(1.0F);
        Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
        Vec3 right = flat.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 root = player.position().add(0, 1.2, 0).subtract(flat.scale(0.4));

        for (int side = -1; side <= 1; side += 2) {
            for (int feather = 0; feather < 6; feather++) {
                Vec3 tip = root.add(right.scale(side * (0.6 + feather * 0.3))).add(0, 1.1 - feather * 0.3, 0);
                SpellFx.line(level, SpellFx.dust(WHITE, 1.0F), root, tip, 0.12);
            }
        }
        SpellFx.sound(level, root, SoundEvents.ENDER_DRAGON_FLAP, 0.6F, 1.4F);
    }

    private static void mist(ServerLevel level, Vec3 feet) {
        level.sendParticles(ParticleTypes.CLOUD, feet.x, feet.y + 0.9, feet.z, 50, 0.3, 0.7, 0.3, 0.02);
        SpellFx.wave(level, SpellFx.dust(ICE, 1.5F), feet.add(0, 0.1, 0), 1.8, 6);
    }

    private static void door(ServerLevel level, Vec3 feet, float yaw) {
        double rad = Math.toRadians(yaw);
        Vec3 right = new Vec3(Math.cos(rad), 0, Math.sin(rad)).scale(0.7);
        for (int i = 0; i < 4; i++) {
            SpellFx.later(i * 5, () -> {
                Vec3 left = feet.subtract(right);
                Vec3 other = feet.add(right);
                Vec3 topLeft = left.add(0, 2.4, 0);
                Vec3 topRight = other.add(0, 2.4, 0);
                SpellFx.line(level, ParticleTypes.END_ROD, left, topLeft, 0.25);
                SpellFx.line(level, ParticleTypes.END_ROD, topLeft, topRight, 0.25);
                SpellFx.line(level, ParticleTypes.END_ROD, topRight, other, 0.25);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, feet.x, feet.y + 1.2, feet.z, 60, 0.3, 0.8, 0.3, 0.05);
            });
        }
        SpellFx.sound(level, feet, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.7F);
    }
}
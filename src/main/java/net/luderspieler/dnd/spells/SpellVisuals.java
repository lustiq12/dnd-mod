package net.luderspieler.dnd.spells;

import net.luderspieler.dnd.Utils.AbilityDataUtils;
import net.luderspieler.dnd.network.DndModVariables;
import net.luderspieler.dnd.spells.SpellChoices;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Purely cosmetic effects per spell; no gameplay logic belongs here. */
public final class SpellVisuals {

    private static final int GOLD = 0xFFD24A;
    private static final int GREEN = 0x4CFF7A;
    private static final int TOXIC = 0x3B7A1E;
    private static final int PURPLE = 0x8A2BE2;
    private static final int BLACK = 0x1A0A24;
    private static final int ARCANE = 0x6FB7FF;
    private static final int WHITE = 0xF4F8FF;
    private static final int ICE = 0xA8E4FF;
    private static final int WITHER = 0x5A4A32;

    private SpellVisuals() {
    }

    // Targeted spells

    public static void onCast(ServerPlayer caster, String spell, LivingEntity target) {
        ServerLevel level = caster.level();
        Vec3 hand = caster.getEyePosition().add(caster.getViewVector(1.0F).scale(0.8)).subtract(0, 0.25, 0);

        if ("LIGHTNING_BOLT".equals(spell)) {
            Vec3 end = hand.add(caster.getViewVector(1.0F).scale(30));
            ParticleOptions spark = element(caster, "LIGHTNING");
            SpellFx.lightning(level, spark, hand, end);
            SpellFx.lightning(level, SpellFx.dust(ARCANE, 1.2F), hand, end);
            SpellFx.ring(level, ParticleTypes.ELECTRIC_SPARK, caster.position().add(0, 0.1, 0), 1.2, 30);
            return;
        }
        if (target == null) return;

        Vec3 feet = target.position();
        Vec3 center = target.getBoundingBox().getCenter();
        Vec3 head = target.getEyePosition();
        double width = target.getBbWidth();
        double height = target.getBbHeight();

        switch (spell) {
            case "CURE_WOUNDS" -> {
                SpellFx.helix(level, SpellFx.dust(GREEN, 0.8F), hand, center, 0.2, 2, 2);
                SpellFx.spiral(level, SpellFx.dust(GREEN, 1.2F), feet, width, height, 3, 14);
                SpellFx.later(12, () -> SpellFx.burst(level, ParticleTypes.HAPPY_VILLAGER, center, 20, 0.2));
                sound(level, center, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 1.2F);
            }
            case "HEALING_WORD" -> {
                SpellFx.travel(hand, head.add(0, 0.5, 0), 8, pos -> {
                    SpellFx.ring(level, SpellFx.dust(GOLD, 0.8F), pos, 0.25, 10);
                    SpellFx.point(level, ParticleTypes.NOTE, pos);
                });
                SpellFx.later(8, () -> SpellFx.wave(level, SpellFx.dust(GOLD, 1.0F), feet.add(0, 0.2, 0), 1.6, 6));
                sound(level, center, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 1.6F);
            }
            case "HEAL" -> {
                for (int i = 0; i < 12; i++) {
                    double y = 6.0 - i * 0.5;
                    SpellFx.later(i, () -> SpellFx.ring(level, SpellFx.dust(GOLD, 1.5F), feet.add(0, y, 0), width + 0.3, 24));
                }
                SpellFx.line(level, ParticleTypes.END_ROD, feet, feet.add(0, 7, 0), 0.25);
                SpellFx.later(12, () -> SpellFx.burst(level, ParticleTypes.END_ROD, center, 60, 0.25));
                sound(level, center, SoundEvents.BEACON_ACTIVATE, 2.0F, 1.4F);
            }
            case "AID" -> {
                SpellFx.ring(level, SpellFx.dust(GOLD, 1.0F), feet.add(0, height + 0.3, 0), 0.45, 24);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * 2 * i / 8;
                    Vec3 base = feet.add(Math.cos(a) * 0.45, height + 0.3, Math.sin(a) * 0.45);
                    SpellFx.line(level, SpellFx.dust(GOLD, 0.8F), base, base.add(0, i % 2 == 0 ? 0.35 : 0.15, 0), 0.08);
                }
                SpellFx.spiral(level, SpellFx.dust(WHITE, 1.0F), feet, width, height, 2, 12);
                sound(level, center, SoundEvents.BEACON_POWER_SELECT, 1.0F, 1.5F);
            }
            case "LESSER_RESTORATION" -> {
                for (int i = 0; i < 8; i++) {
                    double y = height - i * height / 8;
                    SpellFx.later(i * 2, () -> SpellFx.ring(level, SpellFx.dust(WHITE, 1.0F), feet.add(0, y, 0), width + 0.2, 20));
                }
                SpellFx.later(16, () -> SpellFx.burst(level, ParticleTypes.WAX_OFF, center, 25, 1.0));
                sound(level, center, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 0.8F);
            }
            case "INFLICT_WOUNDS" -> {
                SpellFx.helix(level, SpellFx.dust(BLACK, 1.4F), hand, center, 0.3, 3, 3);
                SpellFx.sphere(level, SpellFx.dust(PURPLE, 1.2F), center, 1.0, 50);
                SpellFx.later(5, () -> SpellFx.burst(level, ParticleTypes.LARGE_SMOKE, center, 30, 0.15));
                sound(level, center, SoundEvents.ELDER_GUARDIAN_CURSE, 0.6F, 1.6F);
            }
            case "BLIGHT" -> {
                SpellFx.rune(level, SpellFx.dust(WITHER, 1.3F), feet.add(0, 0.1, 0), width + 1.0);
                SpellFx.spiral(level, SpellFx.dust(WITHER, 1.6F), feet, width + 0.3, height + 0.5, 4, 18);
                // Life flows out of the target back towards the caster
                SpellFx.later(10, () -> SpellFx.travel(center, hand, 12,
                        pos -> level.sendParticles(ParticleTypes.SOUL, pos.x, pos.y, pos.z, 3, 0.15, 0.15, 0.15, 0.01)));
                sound(level, center, SoundEvents.ELDER_GUARDIAN_CURSE, 0.8F, 0.7F);
            }
            case "CHILL_TOUCH" -> skeletalHand(level, caster, center);
            case "HOLD_PERSON" -> {
                for (int i = 0; i < 4; i++) {
                    double y = height * (i + 0.5) / 4;
                    SpellFx.later(i * 3, () -> SpellFx.ring(level, SpellFx.dust(GOLD, 0.9F), feet.add(0, y, 0), width * 0.9, 28));
                }
                for (int i = 0; i < 4; i++) {
                    double a = Math.PI / 2 * i + Math.PI / 4;
                    Vec3 anchor = feet.add(Math.cos(a) * 1.8, 0.05, Math.sin(a) * 1.8);
                    SpellFx.line(level, SpellFx.dust(GOLD, 0.7F), anchor, center, 0.15);
                }
                sound(level, center, SoundEvents.CHAIN_PLACE, 2.0F, 0.7F);
            }
            case "BESTOW_CURSE" -> {
                SpellFx.rune(level, SpellFx.dust(PURPLE, 1.2F), feet.add(0, 0.1, 0), 1.6);
                SpellFx.later(6, () -> SpellFx.rune(level, SpellFx.dust(BLACK, 1.0F), feet.add(0, height + 0.5, 0), 0.7));
                SpellFx.spiral(level, ParticleTypes.WITCH, feet, width + 0.2, height, 2, 20);
                sound(level, center, SoundEvents.ELDER_GUARDIAN_CURSE, 0.7F, 1.2F);
            }
            case "MIND_SPIKE" -> {
                for (int i = 0; i < 6; i++) {
                    double a = Math.PI * 2 * i / 6;
                    Vec3 from = head.add(Math.cos(a) * 2, 0.8, Math.sin(a) * 2);
                    SpellFx.travel(from, head, 7, pos -> SpellFx.point(level, SpellFx.dust(PURPLE, 1.3F), pos));
                }
                SpellFx.later(7, () -> SpellFx.burst(level, ParticleTypes.WITCH, head, 30, 0.3));
                sound(level, head, SoundEvents.EVOKER_CAST_SPELL, 1.0F, 1.6F);
            }
            case "SHOCKING_GRASP" -> {
                ParticleOptions spark = element(caster, "LIGHTNING");
                SpellFx.lightning(level, spark, hand, center);
                for (int i = 0; i < 4; i++) {
                    Vec3 end = center.add((level.random.nextDouble() - 0.5) * 2.5,
                            (level.random.nextDouble() - 0.5) * 2.0, (level.random.nextDouble() - 0.5) * 2.5);
                    SpellFx.lightning(level, spark, center, end);
                }
            }
            case "POISON_SPRAY" -> {
                ParticleOptions cloud = element(caster, "POISON");
                for (int i = 0; i < 6; i++) {
                    Vec3 spread = center.add((level.random.nextDouble() - 0.5) * 1.5,
                            (level.random.nextDouble() - 0.5), (level.random.nextDouble() - 0.5) * 1.5);
                    SpellFx.travel(hand, spread, 8, pos ->
                            level.sendParticles(cloud, pos.x, pos.y, pos.z, 4, 0.15, 0.15, 0.15, 0));
                }
                SpellFx.later(8, () -> level.sendParticles(SpellFx.dust(TOXIC, 2.5F),
                        center.x, center.y, center.z, 60, 0.6, 0.5, 0.6, 0));
                sound(level, center, SoundEvents.FIRE_EXTINGUISH, 0.8F, 1.3F);
            }
            case "MAGIC_MISSILE" -> {
                Vec3 side = caster.getViewVector(1.0F).cross(new Vec3(0, 1, 0)).normalize();
                for (int i = -1; i <= 1; i++) {
                    Vec3 bend = side.scale(i * 2.5).add(0, i == 0 ? 2.0 : 0.6, 0);
                    int delay = (i + 1) * 3;
                    SpellFx.later(delay, () -> {
                        arc(level, SpellFx.dust(ARCANE, 1.4F), hand, center, bend, 10);
                        sound(level, hand, SoundEvents.ILLUSIONER_CAST_SPELL, 0.8F, 1.8F);
                    });
                    SpellFx.later(delay + 10, () -> SpellFx.burst(level, ParticleTypes.END_ROD, center, 10, 0.15));
                }
            }
            case "CHROMATIC_ORB" -> {
                ParticleOptions orb = element(caster, SpellChoices.getActive(caster));
                SpellFx.travel(hand, center, 8, pos -> {
                    SpellFx.sphere(level, orb, pos, 0.35, 18);
                    SpellFx.point(level, ParticleTypes.END_ROD, pos);
                });
                SpellFx.later(8, () -> {
                    SpellFx.sphere(level, orb, center, 1.2, 60);
                    SpellFx.burst(level, orb, center, 30, 0.4);
                    sound(level, center, SoundEvents.GLASS_BREAK, 1.0F, 1.4F);
                });
            }
            case "SCORCHING_RAY" -> {
                ParticleOptions fire = element(caster, "FIRE");
                for (int i = 0; i < 3; i++) {
                    double offset = (i - 1) * 0.35;
                    SpellFx.later(i * 4, () -> {
                        SpellFx.helix(level, fire, hand, center.add(0, offset, 0), 0.12, 4, 2);
                        SpellFx.burst(level, ParticleTypes.LAVA, center.add(0, offset, 0), 6, 0.1);
                        sound(level, hand, SoundEvents.FIRECHARGE_USE, 1.0F, 1.3F);
                    });
                }
            }
            case "DISINTEGRATE" -> {
                SpellFx.helix(level, SpellFx.dust(GREEN, 1.5F), hand, center, 0.25, 5, 3);
                SpellFx.line(level, ParticleTypes.END_ROD, hand, center, 0.2);
                for (int i = 0; i < 10; i++) {
                    double y = i * height / 10;
                    SpellFx.later(i, () -> level.sendParticles(SpellFx.dust(0x555555, 1.8F),
                            feet.x, feet.y + y, feet.z, 20, width / 2, 0.1, width / 2, 0));
                }
                sound(level, center, SoundEvents.WARDEN_SONIC_BOOM, 0.8F, 1.6F);
            }
            case "POWER_WORD_KILL" -> {
                if (target.getHealth() > 200.0F) return;
                SpellFx.rune(level, SpellFx.dust(BLACK, 2.0F), feet.add(0, 0.1, 0), 2.5);
                SpellFx.wave(level, ParticleTypes.SOUL_FIRE_FLAME, feet.add(0, 0.2, 0), 3.0, 8);
                SpellFx.spiral(level, ParticleTypes.SOUL, feet, width, height + 3, 3, 20);
                level.sendParticles(ParticleTypes.SONIC_BOOM, center.x, center.y, center.z, 1, 0, 0, 0, 0);
                sound(level, center, SoundEvents.WARDEN_SONIC_BOOM, 2.0F, 0.6F);
            }
            case "HASTE" -> {
                SpellFx.spiral(level, SpellFx.dust(GOLD, 1.0F), feet, width + 0.2, height, 3, 10);
                SpellFx.wave(level, ParticleTypes.ELECTRIC_SPARK, feet.add(0, 0.1, 0), 2.0, 5);
                sound(level, center, SoundEvents.BEACON_POWER_SELECT, 1.0F, 2.0F);
            }
            case "SLOW" -> {
                for (int i = 0; i < 10; i++) {
                    double y = height - i * height / 10;
                    SpellFx.later(i * 3, () -> SpellFx.ring(level, SpellFx.dust(WITHER, 1.2F), feet.add(0, y, 0), width + 0.4, 18));
                }
                sound(level, center, SoundEvents.BEACON_DEACTIVATE, 1.0F, 0.6F);
            }
            case "FEATHER_FALL" -> level.sendParticles(ParticleTypes.CLOUD,
                    center.x, center.y + 1.5, center.z, 30, 0.7, 0.5, 0.7, 0.01);
            case "LEVITATE" -> {
                for (int i = 0; i < 4; i++) {
                    SpellFx.later(i * 5, () -> SpellFx.spiral(level, SpellFx.dust(ARCANE, 1.0F), feet, width + 0.3, height, 2, 8));
                }
                SpellFx.wave(level, ParticleTypes.CLOUD, feet.add(0, 0.1, 0), 1.5, 6);
            }
            case "WATER_BREATHING" -> {
                SpellFx.spiral(level, SpellFx.dust(0x2E8BFF, 1.0F), feet, width, height, 3, 14);
                SpellFx.sphere(level, ParticleTypes.BUBBLE_POP, head, 0.6, 30);
            }
            case "INVISIBILITY", "GREATER_INVISIBILITY" -> {
                SpellFx.sphere(level, SpellFx.dust(WHITE, 0.7F), center, height * 0.7, 60);
                SpellFx.later(5, () -> SpellFx.sphere(level, SpellFx.dust(WHITE, 0.5F), center, height * 0.4, 30));
                SpellFx.later(10, () -> level.sendParticles(ParticleTypes.POOF,
                        center.x, center.y, center.z, 20, 0.2, 0.5, 0.2, 0.02));
                sound(level, center, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0F, 1.2F);
            }
            case "FLY" -> {
                if (target instanceof ServerPlayer flyer) wings(level, flyer);
            }
            case "TELEKINESIS" -> {
                SpellFx.helix(level, SpellFx.dust(PURPLE, 0.8F), hand, center, 0.4, 3, 2);
                SpellFx.ring(level, SpellFx.dust(PURPLE, 1.2F), center, width + 0.3, 24);
                SpellFx.sphere(level, ParticleTypes.WITCH, center, width + 0.5, 30);
                sound(level, center, SoundEvents.EVOKER_CAST_SPELL, 1.0F, 0.8F);
            }
            default -> { }
        }
    }

    // Self spells, called after the spell ran

    public static void onSelfCast(ServerPlayer caster, String spell, Vec3 origin) {
        ServerLevel level = caster.level();
        Vec3 feet = caster.position();
        Vec3 center = caster.getBoundingBox().getCenter();

        switch (spell) {
            case "THUNDERWAVE" -> {
                SpellFx.wave(level, ParticleTypes.CLOUD, feet.add(0, 0.3, 0), 5.0, 6);
                SpellFx.wave(level, SpellFx.dust(ARCANE, 2.0F), feet.add(0, 1.0, 0), 5.0, 6);
                level.sendParticles(ParticleTypes.SONIC_BOOM, center.x, center.y, center.z, 1, 0, 0, 0, 0);
            }
            case "SHIELD" -> {
                for (int i = 0; i < 3; i++) {
                    SpellFx.later(i * 4, () -> SpellFx.sphere(level, SpellFx.dust(ARCANE, 0.9F),
                            caster.getBoundingBox().getCenter(), 1.4, 90));
                }
                sound(level, center, SoundEvents.BEACON_ACTIVATE, 1.0F, 2.0F);
            }
            case "MAGE_ARMOR" -> {
                SpellFx.rune(level, SpellFx.dust(ARCANE, 1.0F), feet.add(0, 0.1, 0), 1.5);
                SpellFx.spiral(level, ParticleTypes.ENCHANT, feet, 0.7, 2.0, 4, 16);
                sound(level, center, SoundEvents.ENCHANTMENT_TABLE_USE, 1.0F, 1.0F);
            }
            case "FALSE_LIFE" -> {
                for (int i = 0; i < 10; i++) {
                    double a = Math.PI * 2 * i / 10;
                    Vec3 from = center.add(Math.cos(a) * 3, level.random.nextDouble() - 0.5, Math.sin(a) * 3);
                    SpellFx.travel(from, center, 12, pos -> SpellFx.point(level, ParticleTypes.SOUL, pos));
                }
                sound(level, center, SoundEvents.EVOKER_CAST_SPELL, 1.0F, 0.7F);
            }
            case "MENDING" -> {
                Vec3 hand = caster.getEyePosition().add(caster.getViewVector(1.0F).scale(0.8)).subtract(0, 0.4, 0);
                SpellFx.ring(level, ParticleTypes.WAX_ON, hand, 0.4, 14);
                SpellFx.burst(level, ParticleTypes.CRIT, hand, 15, 0.2);
                sound(level, hand, SoundEvents.ANVIL_USE, 0.4F, 1.8F);
            }
            case "MIRROR_IMAGE" -> {
                for (int i = 0; i < 3; i++) {
                    double a = Math.PI * 2 * i / 3;
                    SpellFx.travel(feet, feet.add(Math.cos(a) * 1.8, 0, Math.sin(a) * 1.8), 8,
                            pos -> silhouette(level, pos));
                }
                sound(level, center, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0F, 1.0F);
            }
            case "MISTY_STEP" -> {
                if (origin.distanceToSqr(feet) < 0.1) return;
                mist(level, origin);
                mist(level, feet);
                SpellFx.helix(level, SpellFx.dust(ICE, 1.0F), origin.add(0, 1, 0), center, 0.3, 3, 2);
            }
            case "DIMENSION_DOOR" -> {
                if (origin.distanceToSqr(feet) < 0.1) return;
                door(level, origin, caster.getYRot());
                door(level, feet, caster.getYRot());
            }
            default -> { }
        }
    }

    // Spells aimed at a block

    public static void onBlockCast(ServerPlayer caster, String spell, BlockPos pos) {
        ServerLevel level = caster.level();
        Vec3 center = Vec3.atBottomCenterOf(pos);

        switch (spell) {
            case "LIGHT" -> {
                SpellFx.sphere(level, SpellFx.dust(GOLD, 0.8F), center.add(0, 0.5, 0), 0.8, 40);
                sound(level, center, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.8F);
            }
            case "ICE_STORM" -> {
                SpellFx.rune(level, SpellFx.dust(ICE, 1.6F), center.add(0, 0.1, 0), 6.5);
                for (int t = 0; t < 30; t++) {
                    SpellFx.later(t, () -> {
                        for (int i = 0; i < 14; i++) {
                            double a = level.random.nextDouble() * Math.PI * 2;
                            double r = Math.sqrt(level.random.nextDouble()) * 6.5;
                            Vec3 top = center.add(Math.cos(a) * r, 5 + level.random.nextDouble() * 3, Math.sin(a) * r);
                            SpellFx.fling(level, ParticleTypes.SNOWFLAKE, top, new Vec3(0, -1, 0), 0.7);
                            if (i % 4 == 0) SpellFx.line(level, SpellFx.dust(ICE, 1.5F), top, top.add(0, -1.2, 0), 0.2);
                        }
                    });
                }
                SpellFx.wave(level, ParticleTypes.ITEM_SNOWBALL, center.add(0, 0.3, 0), 6.5, 10);
                sound(level, center, SoundEvents.GLASS_BREAK, 2.0F, 0.5F);
            }
            case "WALL_OF_FIRE" -> {
                SpellFx.wave(level, ParticleTypes.FLAME, center.add(0, 0.2, 0), 10.0, 10);
                sound(level, center, SoundEvents.FIRECHARGE_USE, 2.0F, 0.6F);
            }
            case "METEOR_SWARM" -> SpellFx.rune(level, SpellFx.dust(0xFF4A1A, 2.5F), center.add(0, 0.2, 0), 8.0);
            default -> { }
        }
    }

    // Projectiles

    public static void projectileTrail(Entity projectile, String spell) {
        if (!(projectile.level() instanceof ServerLevel level)) return;
        Vec3 now = projectile.position();
        Vec3 before = now.subtract(projectile.getDeltaMovement());

        switch (spell) {
            case "FIREBALL" -> {
                SpellFx.helix(level, ParticleTypes.FLAME, before, now, 0.6, 1.5, 3);
                SpellFx.line(level, ParticleTypes.LARGE_SMOKE, before, now, 0.8);
                level.sendParticles(ParticleTypes.LAVA, now.x, now.y, now.z, 3, 0.2, 0.2, 0.2, 0);
            }
            case "FIRE_BOLT" -> {
                SpellFx.line(level, ParticleTypes.FLAME, before, now, 0.25);
                SpellFx.line(level, SpellFx.dust(0xFF8C1A, 1.0F), before, now, 0.5);
            }
            case "RAY_OF_FROST" -> {
                SpellFx.helix(level, SpellFx.dust(ICE, 0.8F), before, now, 0.25, 1.5, 2);
                SpellFx.line(level, ParticleTypes.SNOWFLAKE, before, now, 0.4);
            }
            default -> { }
        }
    }

    public static void impact(Level world, String spell, Vec3 pos) {
        if (!(world instanceof ServerLevel level)) return;
        switch (spell) {
            case "FIREBALL" -> {
                for (int i = 1; i <= 6; i++) {
                    double radius = i;
                    SpellFx.later(i - 1, () -> SpellFx.sphere(level, ParticleTypes.FLAME, pos, radius, (int) (radius * 35)));
                }
                SpellFx.burst(level, ParticleTypes.LAVA, pos, 40, 0.5);
                SpellFx.later(6, () -> level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, 150, 3, 2, 3, 0.02));
            }
            case "FIRE_BOLT" -> {
                SpellFx.burst(level, ParticleTypes.FLAME, pos, 30, 0.2);
                SpellFx.burst(level, ParticleTypes.LAVA, pos, 6, 0.1);
                sound(level, pos, SoundEvents.FIRECHARGE_USE, 0.8F, 1.6F);
            }
            case "RAY_OF_FROST" -> {
                for (int i = 0; i < 8; i++) {
                    Vec3 tip = pos.add((level.random.nextDouble() - 0.5) * 2,
                            level.random.nextDouble() * 1.5, (level.random.nextDouble() - 0.5) * 2);
                    SpellFx.line(level, SpellFx.dust(ICE, 1.0F), pos, tip, 0.15);
                }
                SpellFx.burst(level, ParticleTypes.SNOWFLAKE, pos, 30, 0.15);
                sound(level, pos, SoundEvents.GLASS_BREAK, 0.8F, 1.6F);
            }
            default -> { }
        }
    }

    // Shapes

    private static ParticleOptions element(ServerPlayer caster, String base) {
        var vars = caster.getData(DndModVariables.PLAYER_VARIABLES);
        String type = base;
        if (AbilityDataUtils.getBool(vars, "TRANSMUTED_SPELL_active")) {
            type = AbilityDataUtils.get(vars, "TRANSMUTED_TYPE", base);
        }
        return switch (type) {
            case "ACID" -> ParticleTypes.ITEM_SLIME;
            case "COLD" -> ParticleTypes.SNOWFLAKE;
            case "FIRE" -> ParticleTypes.FLAME;
            case "LIGHTNING" -> ParticleTypes.ELECTRIC_SPARK;
            case "POISON" -> SpellFx.dust(TOXIC, 1.4F);
            case "THUNDER" -> ParticleTypes.CLOUD;
            default -> ParticleTypes.CRIT;
        };
    }

    private static void arc(ServerLevel level, ParticleOptions p, Vec3 from, Vec3 to, Vec3 bend, int ticks) {
        Vec3 control = from.add(to).scale(0.5).add(bend);
        for (int t = 0; t < ticks; t++) {
            int step = t;
            SpellFx.later(t, () -> {
                Vec3 a = bezier(from, control, to, (double) step / ticks);
                Vec3 b = bezier(from, control, to, (double) (step + 1) / ticks);
                SpellFx.line(level, p, a, b, 0.15);
                SpellFx.point(level, ParticleTypes.END_ROD, b);
            });
        }
    }

    private static Vec3 bezier(Vec3 a, Vec3 control, Vec3 b, double t) {
        return a.scale((1 - t) * (1 - t)).add(control.scale(2 * (1 - t) * t)).add(b.scale(t * t));
    }

    /** Ghostly hand that reaches out of the caster and closes on the target. */
    private static void skeletalHand(ServerLevel level, ServerPlayer caster, Vec3 target) {
        Vec3 dir = caster.getViewVector(1.0F).normalize();
        Vec3 right = dir.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(dir).normalize();
        ParticleOptions bone = SpellFx.dust(0xB8FFF0, 0.8F);

        for (int step = 0; step < 3; step++) {
            double curl = step * 0.3;
            SpellFx.later(step * 4, () -> {
                Vec3 palm = target.subtract(dir.scale(1.0 - curl));
                SpellFx.line(level, bone, palm.subtract(up.scale(0.9)).subtract(dir.scale(0.5)), palm, 0.1);
                for (int f = -2; f <= 2; f++) {
                    boolean thumb = f == -2;
                    Vec3 knuckle = palm.add(right.scale(f * 0.22)).add(up.scale(thumb ? 0.0 : 0.3));
                    Vec3 tip = knuckle.add(right.scale(thumb ? -0.3 : f * 0.08))
                            .add(up.scale(thumb ? 0.25 : 0.55 - curl * 0.5))
                            .add(dir.scale(0.15 + curl));
                    SpellFx.line(level, bone, palm, knuckle, 0.1);
                    SpellFx.line(level, bone, knuckle, tip, 0.08);
                    SpellFx.point(level, ParticleTypes.SOUL_FIRE_FLAME, tip);
                }
            });
        }
        sound(level, target, SoundEvents.SKELETON_AMBIENT, 1.0F, 0.6F);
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
        sound(level, root, SoundEvents.ENDER_DRAGON_FLAP, 0.6F, 1.4F);
    }

    private static void silhouette(ServerLevel level, Vec3 feet) {
        ParticleOptions p = SpellFx.dust(ARCANE, 0.6F);
        SpellFx.line(level, p, feet.add(0, 0.1, 0), feet.add(0, 1.4, 0), 0.2);
        SpellFx.ring(level, p, feet.add(0, 1.7, 0), 0.22, 8);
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
        sound(level, feet, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.7F);
    }

    private static void sound(ServerLevel level, Vec3 pos, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }
}
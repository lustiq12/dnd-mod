package net.luderspieler.dnd.spells;

import net.luderspieler.dnd.DndMod;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/** Particle shapes used by the spell visuals. */
public final class SpellFx {

    public static final int METEOR_FALL_TICKS = 16;

    private SpellFx() {
    }

    public static ParticleOptions dust(int color, float size) {
        return new DustParticleOptions(color, size);
    }

    public static void later(int ticks, Runnable action) {
        if (ticks <= 0) action.run();
        else DndMod.queueServerWork(ticks, action);
    }

    public static void point(ServerLevel level, ParticleOptions p, Vec3 pos) {
        level.sendParticles(p, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
    }

    public static void fling(ServerLevel level, ParticleOptions p, Vec3 pos, Vec3 dir, double speed) {
        level.sendParticles(p, pos.x, pos.y, pos.z, 0, dir.x, dir.y, dir.z, speed);
    }

    public static void burst(ServerLevel level, ParticleOptions p, Vec3 pos, int count, double speed) {
        for (int i = 0; i < count; i++) {
            Vec3 dir = new Vec3(level.random.nextGaussian(), level.random.nextGaussian(), level.random.nextGaussian());
            if (dir.lengthSqr() < 1.0E-4) continue;
            fling(level, p, pos, dir.normalize(), speed * (0.5 + level.random.nextDouble()));
        }
    }

    public static void line(ServerLevel level, ParticleOptions p, Vec3 from, Vec3 to, double step) {
        Vec3 line = to.subtract(from);
        double length = line.length();
        if (length < 0.01) return;
        for (double d = 0; d <= length; d += step) {
            point(level, p, from.add(line.scale(d / length)));
        }
    }

    public static void ring(ServerLevel level, ParticleOptions p, Vec3 center, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            point(level, p, center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius));
        }
    }

    public static void sphere(ServerLevel level, ParticleOptions p, Vec3 center, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double y = 1 - 2 * (i + 0.5) / points;
            double r = Math.sqrt(1 - y * y);
            double a = i * 2.399963;
            point(level, p, center.add(Math.cos(a) * r * radius, y * radius, Math.sin(a) * r * radius));
        }
    }

    /** Strands twisting around the line from one point to another. */
    public static void helix(ServerLevel level, ParticleOptions p, Vec3 from, Vec3 to,
                             double radius, double turns, int strands) {
        Vec3 line = to.subtract(from);
        double length = line.length();
        if (length < 0.1) return;
        Vec3 dir = line.scale(1.0 / length);
        Vec3 up = Math.abs(dir.y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = dir.cross(up).normalize();
        Vec3 realUp = right.cross(dir).normalize();
        int steps = (int) (length * 6);
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            for (int s = 0; s < strands; s++) {
                double a = t * turns * Math.PI * 2 + s * Math.PI * 2 / strands;
                point(level, p, from.add(line.scale(t))
                        .add(right.scale(Math.cos(a) * radius))
                        .add(realUp.scale(Math.sin(a) * radius)));
            }
        }
    }

    /** Upright spiral that climbs over a few ticks. */
    public static void spiral(ServerLevel level, ParticleOptions p, Vec3 base, double radius, double height,
                              int strands, int ticks) {
        for (int t = 0; t < ticks; t++) {
            final int step = t;
            later(t, () -> {
                for (int k = 0; k < 4; k++) {
                    double progress = (step + k / 4.0) / ticks;
                    for (int s = 0; s < strands; s++) {
                        double a = progress * Math.PI * 4 + s * Math.PI * 2 / strands;
                        point(level, p, base.add(Math.cos(a) * radius, progress * height, Math.sin(a) * radius));
                    }
                }
            });
        }
    }

    public static void wave(ServerLevel level, ParticleOptions p, Vec3 center, double maxRadius, int ticks) {
        for (int t = 1; t <= ticks; t++) {
            double radius = maxRadius * t / ticks;
            later(t - 1, () -> ring(level, p, center, radius, (int) (12 + radius * 8)));
        }
    }

    /** Jagged bolt that flickers three times. */
    public static void lightning(ServerLevel level, ParticleOptions p, Vec3 from, Vec3 to) {
        for (int flash = 0; flash < 3; flash++) {
            later(flash * 3, () -> {
                int segments = Math.max(3, (int) from.distanceTo(to));
                Vec3 last = from;
                for (int i = 1; i <= segments; i++) {
                    Vec3 next = from.add(to.subtract(from).scale((double) i / segments));
                    if (i < segments) {
                        next = next.add((level.random.nextDouble() - 0.5) * 0.9,
                                (level.random.nextDouble() - 0.5) * 0.9, (level.random.nextDouble() - 0.5) * 0.9);
                    }
                    line(level, p, last, next, 0.2);
                    last = next;
                }
            });
        }
    }

    /** Moves a point from start to end over time and draws something at every step. */
    public static void travel(Vec3 from, Vec3 to, int ticks, Consumer<Vec3> draw) {
        for (int t = 1; t <= ticks; t++) {
            Vec3 pos = from.add(to.subtract(from).scale((double) t / ticks));
            later(t - 1, () -> draw.accept(pos));
        }
    }

    /** Circle with a five pointed star, flat on the ground. */
    public static void rune(ServerLevel level, ParticleOptions p, Vec3 center, double radius) {
        ring(level, p, center, radius, (int) (radius * 24));
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * 2 * i / 5;
            double b = Math.PI * 2 * (i + 2) / 5;
            line(level, p, center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius),
                    center.add(Math.cos(b) * radius, 0, Math.sin(b) * radius), 0.25);
        }
    }

    public static void meteor(ServerLevel level, Vec3 target) {
        Vec3 start = target.add(10, 24, 6);
        travel(start, target, METEOR_FALL_TICKS, pos -> {
            level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 40, 0.6, 0.6, 0.6, 0.02);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y, pos.z, 12, 0.5, 0.5, 0.5, 0.01);
            level.sendParticles(ParticleTypes.LAVA, pos.x, pos.y, pos.z, 4, 0.3, 0.3, 0.3, 0);
        });
        level.playSound(null, target.x, target.y, target.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 3.0F, 0.5F);
    }

    static void arc(ServerLevel level, ParticleOptions p, Vec3 from, Vec3 to, Vec3 bend, int ticks) {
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
    static void skeletalHand(ServerLevel level, ServerPlayer caster, Vec3 target) {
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

    public static void sound(ServerLevel level, Vec3 pos, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }
}
package net.luderspieler.dnd.spells;

import net.luderspieler.dnd.DndMod;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
}
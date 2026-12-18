package dev.powerroulette.util;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustColorTransitionParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/** Particle + sound building blocks for the power animations (all server side, seen by the client). */
public final class Fx {

    private static final Random RANDOM = Random.create();
    private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));

    private Fx() {
    }

    public static Random random() {
        return RANDOM;
    }

    public static double rand(double min, double max) {
        return min + RANDOM.nextDouble() * (max - min);
    }

    // ---------------------------------------------------------------- particle types

    public static DustParticleEffect dust(int rgb, float size) {
        return new DustParticleEffect(rgb, MathHelper.clamp(size, 0.01f, 4.0f));
    }

    public static DustColorTransitionParticleEffect fade(int from, int to, float size) {
        return new DustColorTransitionParticleEffect(from, to, MathHelper.clamp(size, 0.01f, 4.0f));
    }

    public static BlockStateParticleEffect block(BlockState state) {
        return new BlockStateParticleEffect(ParticleTypes.BLOCK, state);
    }

    // ---------------------------------------------------------------- raw spawning

    /**
     * Particles right in front of someone's eyes turn into huge blobs that block the view,
     * so effects skip particles that would spawn almost inside a player's head.
     */
    private static boolean nearEyes(ServerWorld w, Vec3d at, double margin) {
        double m2 = margin * margin;
        for (net.minecraft.server.network.ServerPlayerEntity pl : w.getPlayers()) {
            if (pl.getEyePos().squaredDistanceTo(at) < m2) return true;
        }
        return false;
    }

    private static final double EYE_CLEAR = 0.9;

    /**
     * Spawns a cloud. When a player's head is inside or near the cloud, the particles are placed
     * one by one so the ones that would land right in front of the camera (huge blobs) are skipped.
     */
    /** Fewer particles when the Particles setting is lowered. Returns the new count (0 = skip). */
    private static int density(int count) {
        double d = dev.powerroulette.Config.get().particleDensity;
        if (d >= 0.999) return count;
        double scaled = count * d;
        int n = (int) scaled;
        if (RANDOM.nextDouble() < scaled - n) n++;
        return n;
    }

    private static void cloud(ServerWorld w, ParticleEffect e, Vec3d at, int count, double dx, double dy, double dz, double speed) {
        count = density(count);
        if (count <= 0) return;
        double reach = Math.max(dx, Math.max(dy, dz)) * 2.2 + EYE_CLEAR;
        if (!nearEyes(w, at, reach)) {
            w.spawnParticles(e, true, false, at.x, at.y, at.z, count, dx, dy, dz, speed);
            return;
        }
        net.minecraft.util.math.random.Random r = w.getRandom();
        int n = Math.min(count, 60);
        for (int i = 0; i < n; i++) {
            Vec3d q = at.add(r.nextGaussian() * dx, r.nextGaussian() * dy, r.nextGaussian() * dz);
            if (nearEyes(w, q, EYE_CLEAR)) continue;
            w.spawnParticles(e, true, false, q.x, q.y, q.z, 1, 0, 0, 0, speed);
        }
    }

    /** Random cloud of {@code count} particles around {@code at}. */
    public static void p(ServerWorld w, ParticleEffect e, Vec3d at, int count, double spread, double speed) {
        cloud(w, e, at, count, spread, spread, spread, speed);
    }

    public static void p(ServerWorld w, ParticleEffect e, Vec3d at, int count, double dx, double dy, double dz, double speed) {
        cloud(w, e, at, count, dx, dy, dz, speed);
    }

    /** One particle with an exact velocity (direction * speed). */
    public static void vel(ServerWorld w, ParticleEffect e, Vec3d at, Vec3d dir, double speed) {
        if (density(1) == 0 || nearEyes(w, at, EYE_CLEAR)) return;
        w.spawnParticles(e, true, false, at.x, at.y, at.z, 0, dir.x, dir.y, dir.z, speed);
    }

    // ---------------------------------------------------------------- shapes

    /** Flat horizontal ring. */
    public static void ring(ServerWorld w, ParticleEffect e, Vec3d c, double r, int points, double phase) {
        for (int i = 0; i < points; i++) {
            double a = phase + i * Math.PI * 2 / points;
            p(w, e, new Vec3d(c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r), 1, 0, 0);
        }
    }

    /** Horizontal ring whose particles fly outward. */
    public static void ringOut(ServerWorld w, ParticleEffect e, Vec3d c, double r, int points, double speed) {
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            Vec3d dir = new Vec3d(Math.cos(a), 0, Math.sin(a));
            vel(w, e, c.add(dir.multiply(r)), dir, speed);
        }
    }

    /** Evenly spread sphere surface. */
    public static void sphere(ServerWorld w, ParticleEffect e, Vec3d c, double r, int points) {
        for (int i = 0; i < points; i++) {
            double y = 1 - (i / (double) (points - 1)) * 2;
            double rad = Math.sqrt(1 - y * y);
            double t = GOLDEN_ANGLE * i;
            p(w, e, c.add(Math.cos(t) * rad * r, y * r, Math.sin(t) * rad * r), 1, 0, 0);
        }
    }

    /** Sphere surface whose particles move toward (negative speed) or away from the center. */
    public static void sphereVel(ServerWorld w, ParticleEffect e, Vec3d c, double r, int points, double speed) {
        for (int i = 0; i < points; i++) {
            double y = 1 - (i / (double) (points - 1)) * 2;
            double rad = Math.sqrt(1 - y * y);
            double t = GOLDEN_ANGLE * i + RANDOM.nextDouble();
            Vec3d dir = new Vec3d(Math.cos(t) * rad, y, Math.sin(t) * rad);
            vel(w, e, c.add(dir.multiply(r)), speed < 0 ? dir.multiply(-1) : dir, Math.abs(speed));
        }
    }

    public static void line(ServerWorld w, ParticleEffect e, Vec3d a, Vec3d b, double step, int countPer, double spread) {
        Vec3d d = b.subtract(a);
        double len = d.length();
        if (len < 1e-4) return;
        Vec3d n = d.multiply(1 / len);
        for (double t = 0; t <= len; t += step) {
            p(w, e, a.add(n.multiply(t)), countPer, spread, 0);
        }
    }

    /** Jagged lightning-style line. */
    public static void zigzag(ServerWorld w, ParticleEffect e, Vec3d a, Vec3d b, int segments, double jitter) {
        Vec3d prev = a;
        for (int i = 1; i <= segments; i++) {
            Vec3d next = a.lerp(b, i / (double) segments);
            if (i < segments) next = next.add(rand(-jitter, jitter), rand(-jitter, jitter), rand(-jitter, jitter));
            line(w, e, prev, next, 0.2, 1, 0.02);
            prev = next;
        }
    }

    /** Helix wrapped around the line a->b. */
    public static void helix(ServerWorld w, ParticleEffect e, Vec3d a, Vec3d b, double radius, double turnsPerBlock, double phase, double step) {
        Vec3d axis = b.subtract(a);
        double len = axis.length();
        if (len < 1e-4) return;
        Vec3d n = axis.multiply(1 / len);
        Vec3d u = n.crossProduct(Math.abs(n.y) > 0.95 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize();
        Vec3d v = n.crossProduct(u).normalize();
        for (double t = 0; t <= len; t += step) {
            double ang = phase + t * turnsPerBlock * Math.PI * 2;
            Vec3d off = u.multiply(Math.cos(ang) * radius).add(v.multiply(Math.sin(ang) * radius));
            p(w, e, a.add(n.multiply(t)).add(off), 1, 0, 0);
        }
    }

    /** Rising spiral around a vertical axis. */
    public static void spiral(ServerWorld w, ParticleEffect e, Vec3d base, double radius, double height, double turns, int points, double phase) {
        for (int i = 0; i < points; i++) {
            double f = i / (double) points;
            double a = phase + f * turns * Math.PI * 2;
            p(w, e, base.add(Math.cos(a) * radius, f * height, Math.sin(a) * radius), 1, 0, 0);
        }
    }

    /** Solid looking vertical column. */
    public static void column(ServerWorld w, ParticleEffect e, Vec3d base, double height, double radius, int count) {
        for (int i = 0; i < count; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2;
            double r = Math.sqrt(RANDOM.nextDouble()) * radius;
            p(w, e, base.add(Math.cos(a) * r, RANDOM.nextDouble() * height, Math.sin(a) * r), 1, 0, 0);
        }
    }

    /** Expanding ring over several ticks. */
    public static void shockwave(Entity owner, ServerWorld w, ParticleEffect e, Vec3d c, double maxR, int ticks, int points) {
        Scheduler.repeat(owner, ticks, age -> {
            double r = maxR * (age + 1) / ticks;
            ring(w, e, c, r, Math.max(8, (int) (points * (r / maxR))), age * 0.2);
        });
    }

    /** Pair of particle wings behind an entity, following its yaw. */
    public static void wings(ServerWorld w, ParticleEffect e, Entity ent, double span, double flap) {
        double yaw = Math.toRadians(ent.getYaw());
        Vec3d back = new Vec3d(Math.sin(yaw), 0, -Math.cos(yaw)).multiply(0.35);
        Vec3d right = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3d root = ent.getEntityPos().add(0, ent.getHeight() * 0.72, 0).add(back);
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 14; i++) {
                double f = i / 13.0;
                double outward = f * span;
                double lift = Math.sin(f * Math.PI) * 0.6 * span * 0.5 + flap * f;
                for (int k = 0; k < 3; k++) {
                    double drop = k * 0.25 * (1 - f * 0.5);
                    Vec3d pt = root.add(right.multiply(side * outward)).add(back.multiply(f * 1.5)).add(0, lift - drop, 0);
                    p(w, e, pt, 1, 0, 0);
                }
            }
        }
    }

    // ---------------------------------------------------------------- sounds

    public static void sound(ServerWorld w, Vec3d at, SoundEvent s, float volume, float pitch) {
        w.playSound((Entity) null, at.x, at.y, at.z, s, SoundCategory.PLAYERS, volume, pitch);
    }

    public static void sound(ServerWorld w, Vec3d at, RegistryEntry<SoundEvent> s, float volume, float pitch) {
        w.playSound((Entity) null, at.x, at.y, at.z, s, SoundCategory.PLAYERS, volume, pitch);
    }

    /** Shake the camera of players near {@code at}. */
    public static void shake(ServerWorld w, Vec3d at, float strength, double radius) {
        dev.powerroulette.net.Net.shake(w, at, strength, radius);
    }

    /** Vertical ring (like a hoop) facing {@code normal}. */
    public static void hoop(ServerWorld w, ParticleEffect e, Vec3d c, Vec3d normal, double r, int points, double phase) {
        Vec3d n = normal.normalize();
        Vec3d u = n.crossProduct(Math.abs(n.y) > 0.95 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize();
        Vec3d v = n.crossProduct(u).normalize();
        for (int i = 0; i < points; i++) {
            double a = phase + i * Math.PI * 2 / points;
            p(w, e, c.add(u.multiply(Math.cos(a) * r)).add(v.multiply(Math.sin(a) * r)), 1, 0, 0);
        }
    }
}

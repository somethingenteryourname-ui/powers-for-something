package dev.powerroulette.effect;

import dev.powerroulette.fx.Vfx;
import dev.powerroulette.util.Fx;
import dev.powerroulette.util.Scheduler;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The big animations: the countdown, the swap, and the reveal of a new power or curse. */
public final class Anim {

    private static final int[] REEL_COLORS = {0xFF4D4D, 0xFFD24D, 0x4DFF88, 0x4DD2FF, 0xB84DFF, 0xFF4DD2};

    private Anim() {
    }

    // ------------------------------------------------------------------ small building blocks

    /** A glowing billboard sprite that grows, holds, then shrinks away. */
    public static DisplayEntity flash(Ctx c, Vec3d at, Vfx.Sprite sprite, int color, float scale, int grow, int hold, int shrink) {
        DisplayEntity d = Vfx.glow(c.w(), at, sprite, color, 0.05f, grow + hold + shrink + 4);
        Vfx.pulse(c.p(), d, scale, grow, hold, shrink);
        return d;
    }

    /** A flat ring on the ground that spreads out to {@code size} blocks wide. */
    public static DisplayEntity groundRing(Ctx c, Vec3d ground, int color, float size, int grow, int hold, int shrink) {
        DisplayEntity d = Vfx.sprite(c.w(), ground.add(0, 0.08, 0), Vfx.Sprite.RING, color, DisplayEntity.BillboardMode.FIXED,
                0.3f, grow + hold + shrink + 4);
        Vfx.pulse(c.p(), d, size, grow, hold, shrink);
        return d;
    }

    /** A beam of light standing on {@code ground}. */
    public static DisplayEntity pillar(Ctx c, Vec3d ground, int color, float width, float height, int grow, int hold, int shrink) {
        DisplayEntity d = Vfx.sprite(c.w(), ground, Vfx.Sprite.PILLAR, color, DisplayEntity.BillboardMode.VERTICAL, 0.01f,
                grow + hold + shrink + 4);
        Vector3f up = new Vector3f(0, height / 2f, 0);
        Vfx.next(c.p(), () -> Vfx.set(d, up, new Quaternionf(), new Vector3f(width, height, width), grow));
        Scheduler.later(c.p(), 1 + grow + hold, () -> Vfx.set(d, up, new Quaternionf(), new Vector3f(0.01f, height, 0.01f), shrink));
        return d;
    }

    public static void lightning(ServerWorld w, Vec3d at, boolean cosmetic) {
        LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(w, SpawnReason.TRIGGERED);
        if (bolt == null) return;
        bolt.refreshPositionAfterTeleport(at);
        bolt.setCosmetic(cosmetic);
        w.spawnEntity(bolt);
    }

    // ------------------------------------------------------------------ countdown (last seconds before a swap)

    /** Called every tick for the 3 seconds before the reel spins. {@code f} goes 0 -> 1. */
    public static void charge(Ctx c, Effect current, float f, int age) {
        ServerWorld w = c.w();
        Vec3d mid = c.mid();
        int col = current == null ? 0xFFFFFF : current.color;
        double r = 3.2 - f * 2.4;
        // two rings closing in on you, spinning opposite ways
        Fx.ring(w, Fx.dust(col, 1.1f), mid.add(0, 0.6, 0), r, 18, age * 0.25);
        Fx.ring(w, Fx.dust(0xFFFFFF, 0.9f), mid.add(0, -0.6, 0), r, 18, -age * 0.25);
        if (age % 2 == 0) Fx.spiral(w, ParticleTypes.END_ROD, c.pos(), r * 0.8, 2.4, 1.0, 10, age * 0.3);
        if (age % 10 == 0) {
            Fx.sound(w, c.pos(), SoundEvents.BLOCK_NOTE_BLOCK_HAT, 0.9f, 0.7f + f * 1.2f);
            Fx.sound(w, c.pos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 0.5f + f * 1.5f);
        }
        // your current power/curse starts to crack
        if (current != null && age % 4 == 0) Fx.p(w, Fx.dust(col, 1.4f), mid, (int) (4 + f * 10), 0.4, 0.05);
    }

    // ------------------------------------------------------------------ the swap

    /** The old power or curse breaks apart and flies off you. */
    public static void shatter(Ctx c, Effect old) {
        ServerWorld w = c.w();
        Vec3d mid = c.mid();
        int col = old.color;
        Fx.sphereVel(w, Fx.dust(col, 1.6f), mid, 0.4, 70, 0.6);
        Fx.sphereVel(w, ParticleTypes.END_ROD, mid, 0.3, 30, 0.35);
        Fx.p(w, ParticleTypes.CLOUD, mid, 20, 0.5, 0.08);
        flash(c, mid, Vfx.Sprite.SHELL, col, 3.5f, 2, 1, 5);
        flash(c, mid, Vfx.Sprite.FLARE, 0xFFFFFF, 2.5f, 2, 0, 4);
        Fx.sound(w, mid, SoundEvents.BLOCK_GLASS_BREAK, 1.2f, 0.7f);
        Fx.sound(w, mid, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, 1.2f, 0.6f);
        Fx.sound(w, mid, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1f, 1.4f);
    }

    /** Start of the reel: a spinning roulette wheel of color under your feet. */
    public static void spinStart(Ctx c, int ticks) {
        Vec3d ground = c.pos();
        groundRing(c, ground, 0xFFFFFF, 5.5f, 6, ticks - 10, 8);
        flash(c, c.eye().add(0, 1.2, 0), Vfx.Sprite.STAR, 0xFFFFFF, 1.4f, 6, ticks - 10, 6);
        Fx.sound(c.w(), ground, SoundEvents.BLOCK_BEACON_POWER_SELECT, 1f, 0.8f);
        Fx.sound(c.w(), ground, SoundEvents.ENTITY_ILLUSIONER_PREPARE_MIRROR, 1f, 1.2f);
    }

    /** Every tick while the reel spins: colored lights race around you and slow down. */
    public static void spinTick(Ctx c, int age, int total) {
        ServerWorld w = c.w();
        Vec3d mid = c.mid();
        double t = age / (double) total;
        // angle slows down like a real wheel (ease-out)
        double angle = (1 - Math.pow(1 - t, 3)) * Math.PI * 2 * 6;
        for (int i = 0; i < REEL_COLORS.length; i++) {
            double a = angle + i * Math.PI * 2 / REEL_COLORS.length;
            Vec3d at = mid.add(Math.cos(a) * 1.6, Math.sin(a * 0.5) * 0.3, Math.sin(a) * 1.6);
            Fx.p(w, Fx.dust(REEL_COLORS[i], 1.5f), at, 2, 0.03, 0);
        }
        Fx.ring(w, Fx.dust(0xFFFFFF, 0.8f), c.pos().add(0, 0.1, 0), 2.6, 24, angle);
    }

    // ------------------------------------------------------------------ the reveal

    /** The new power or curse arrives. Stronger tiers get bigger animations. */
    public static void reveal(Ctx c, Effect e) {
        if (e.good()) revealGood(c, e);
        else revealBad(c, e);
    }

    private static void revealGood(Ctx c, Effect e) {
        ServerWorld w = c.w();
        Vec3d pos = c.pos();
        Vec3d mid = c.mid();
        int col = e.color;
        int rank = e.tier.rank;

        // every power: a burst of its color and a rising spiral
        Fx.sphereVel(w, Fx.dust(col, 1.5f), mid, 0.3, 50 + rank * 25, 0.4 + rank * 0.1);
        Fx.ringOut(w, ParticleTypes.HAPPY_VILLAGER, pos.add(0, 0.2, 0), 0.5, 24, 0.25);
        Scheduler.repeat(c.p(), 30, age -> {
            Vec3d at = c.pos();
            Fx.spiral(w, Fx.dust(col, 1.2f), at, 0.9, 2.4 * (age / 30.0), 2, 10, age * 0.4);
            Fx.spiral(w, ParticleTypes.END_ROD, at, 0.9, 2.4 * (age / 30.0), 2, 3, age * 0.4 + Math.PI);
        });
        Fx.sound(w, pos, SoundEvents.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
        Fx.sound(w, pos, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, 1.2f, 1.4f);
        flash(c, mid, Vfx.Sprite.FLARE, col, 2.5f + rank, 3, 4, 8);

        if (rank >= 2) {
            groundRing(c, pos, col, 6f + rank * 2f, 8, 6, 10);
            Fx.sound(w, pos, SoundEvents.BLOCK_BEACON_ACTIVATE, 1f, 1.3f);
        }
        if (rank >= 3) {
            pillar(c, pos, col, 2.2f, 26f, 4, 18, 12);
            pillar(c, pos, 0xFFFFFF, 0.9f, 26f, 4, 18, 12);
            Fx.p(w, ParticleTypes.TOTEM_OF_UNDYING, mid, 80, 0.6, 0.6);
            Fx.sound(w, pos, SoundEvents.BLOCK_END_PORTAL_SPAWN, 0.6f, 1.6f);
            Fx.shake(w, pos, 1.2f, 16);
        }
        if (rank >= 4) {
            // OVERPOWERED: the sky answers
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + 0.6;
                lightning(w, pos.add(Math.cos(a) * 6, 0, Math.sin(a) * 6), true);
            }
            for (int k = 0; k < 3; k++) {
                int delay = k * 6;
                Scheduler.later(c.p(), delay, () -> groundRing(c, c.pos(), k2(delay) ? 0xFFFFFF : col, 18f, 10, 2, 10));
            }
            flash(c, mid.add(0, 3, 0), Vfx.Sprite.STAR, 0xFFD700, 7f, 5, 20, 12);
            Scheduler.repeat(c.p(), 40, age -> Fx.wings(w, Fx.dust(0xFFD700, 1.4f), c.p(), 2.4, Math.sin(age * 0.35) * 0.5));
            Fx.sound(w, pos, SoundEvents.ITEM_TOTEM_USE, 1f, 1f);
            Fx.sound(w, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            Fx.sound(w, pos, SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 2f, 0.8f);
            Fx.shake(w, pos, 2.5f, 24);
        }
    }

    private static boolean k2(int delay) {
        return delay % 12 == 0;
    }

    private static void revealBad(Ctx c, Effect e) {
        ServerWorld w = c.w();
        Vec3d pos = c.pos();
        Vec3d mid = c.mid();
        int col = e.color;
        int rank = e.tier.rank;

        // every curse: smoke and its color sucked into you
        Fx.sphereVel(w, Fx.dust(col, 1.5f), mid, 3.0, 40 + rank * 25, -0.25);
        Fx.p(w, ParticleTypes.LARGE_SMOKE, mid, 20 + rank * 10, 0.5, 0.04);
        Fx.sound(w, pos, SoundEvents.BLOCK_NOTE_BLOCK_BASS, 1.2f, 0.5f);
        Fx.sound(w, pos, SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE, 1f, 0.7f);
        flash(c, mid, Vfx.Sprite.SHELL, col, 2f + rank, 2, 4, 8);
        Scheduler.repeat(c.p(), 30, age -> {
            Vec3d at = c.pos();
            double r = 2.2 - age * 0.06;
            Fx.ring(w, Fx.dust(col, 1.1f), at.add(0, 0.15, 0), Math.max(0.3, r), 16, -age * 0.3);
            if (age % 3 == 0) Fx.p(w, ParticleTypes.SMOKE, at.add(0, 1, 0), 3, 0.3, 0.02);
        });

        if (rank >= 2) {
            Fx.ringOut(w, ParticleTypes.SOUL, pos.add(0, 0.2, 0), 0.5, 30, 0.2);
            Fx.p(w, ParticleTypes.WITCH, mid, 30, 0.6, 0.1);
            Fx.sound(w, pos, SoundEvents.ENTITY_WITHER_AMBIENT, 0.8f, 0.6f);
            groundRing(c, pos, col, 7f, 4, 10, 10);
        }
        if (rank >= 3) {
            pillar(c, pos, col, 2.5f, 20f, 2, 10, 14);
            pillar(c, pos, 0x000000, 1.2f, 20f, 2, 10, 14);
            Fx.p(w, ParticleTypes.SCULK_SOUL, mid, 30, 0.7, 0.1);
            Fx.sound(w, pos, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, 1f, 0.8f);
            Fx.shake(w, pos, 1.6f, 16);
        }
        if (rank >= 4) {
            // NEARLY IMPOSSIBLE: the world turns against you
            Fx.sphereVel(w, Fx.dust(0x000000, 2.5f), mid, 6, 160, -0.5);
            for (int i = 0; i < 3; i++) {
                double a = i * Math.PI * 2 / 3;
                lightning(w, pos.add(Math.cos(a) * 5, 0, Math.sin(a) * 5), true);
            }
            flash(c, mid, Vfx.Sprite.SPIKE, 0xB00000, 6f, 3, 16, 10);
            Scheduler.repeat(c.p(), 40, age -> {
                Vec3d at = c.pos();
                Fx.ring(w, Fx.dust(0x550000, 1.6f), at.add(0, 2.5, 0), 0.6, 12, age * 0.5);
                if (age % 2 == 0) Fx.column(w, ParticleTypes.SOUL_FIRE_FLAME, at, 4, 0.3, 3);
            });
            Fx.sound(w, pos, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1.2f, 0.6f);
            Fx.sound(w, pos, SoundEvents.ENTITY_WITHER_SPAWN, 0.8f, 0.7f);
            Fx.shake(w, pos, 3f, 24);
        }
    }

    // ------------------------------------------------------------------ start / stop of the whole roulette

    public static void awaken(Ctx c) {
        ServerWorld w = c.w();
        Vec3d pos = c.pos();
        groundRing(c, pos, 0xFFD700, 10f, 10, 40, 10);
        groundRing(c, pos, 0xFF3030, 6f, 10, 40, 10);
        Fx.sound(w, pos, SoundEvents.BLOCK_END_PORTAL_SPAWN, 0.7f, 1.2f);
        Fx.sound(w, pos, SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON, 1f, 0.8f);
    }

    public static void sleep(Ctx c) {
        ServerWorld w = c.w();
        Vec3d mid = c.mid();
        Fx.sphereVel(w, Fx.dust(0xFFFFFF, 1.2f), mid, 2.5, 60, -0.2);
        Fx.p(w, ParticleTypes.POOF, mid, 20, 0.4, 0.05);
        Fx.sound(w, mid, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1f, 0.8f);
    }
}

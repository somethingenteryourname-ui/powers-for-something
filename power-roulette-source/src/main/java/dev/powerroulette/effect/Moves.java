package dev.powerroulette.effect;

import dev.powerroulette.fx.Vfx;
import dev.powerroulette.util.Fx;
import dev.powerroulette.util.Scheduler;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Tameable;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Quaternionf;

import java.util.List;

/** Shared moves for the powers and curses: aiming, targets, meteors, teleports. */
public final class Moves {

    private Moves() {
    }

    // ------------------------------------------------------------------ targets

    /** Anything that may be hit: not you, not your pets, not armor stands. */
    public static boolean valid(LivingEntity e, ServerPlayerEntity p) {
        if (e == p || !e.isAlive() || e.isSpectator()) return false;
        if (e instanceof ArmorStandEntity) return false;
        if (e instanceof Tameable t && t.getOwner() == p) return false;
        return true;
    }

    /** Monsters, or any mob attacking you. Area powers only hit these. */
    public static boolean enemy(LivingEntity e, ServerPlayerEntity p) {
        if (!valid(e, p) || e instanceof ServerPlayerEntity || e instanceof MerchantEntity) return false;
        if (e instanceof Monster) return true;
        return e instanceof MobEntity m && m.getTarget() == p;
    }

    public static List<LivingEntity> enemies(Ctx c, Vec3d center, double r) {
        return c.w().getEntitiesByClass(LivingEntity.class, Box.of(center, r * 2, r * 2, r * 2),
                e -> enemy(e, c.p()) && e.getEntityPos().squaredDistanceTo(center) <= r * r);
    }

    public static List<MobEntity> mobs(Ctx c, Vec3d center, double r) {
        return c.w().getEntitiesByClass(MobEntity.class, Box.of(center, r * 2, r * 2, r * 2),
                e -> e.isAlive() && valid(e, c.p()) && e.getEntityPos().squaredDistanceTo(center) <= r * r);
    }

    /** Power damage, credited to you (you get the XP and loot). */
    public static void hit(Ctx c, LivingEntity e, float amount) {
        if (!e.isAlive()) return;
        Hooks.extraDamage(e, c.w().getDamageSources().playerAttack(c.p()), amount);
    }

    public static void push(Entity e, Vec3d v) {
        e.addVelocity(v.x, v.y, v.z);
        e.velocityDirty = true;
    }

    public static void setVel(Entity e, Vec3d v) {
        e.setVelocity(v);
        e.velocityDirty = true;
    }

    /** Push away from a point, with some lift. */
    public static void knockFrom(Entity e, Vec3d from, double strength, double lift) {
        Vec3d d = e.getEntityPos().subtract(from);
        d = new Vec3d(d.x, 0, d.z);
        if (d.lengthSquared() < 1e-4) d = new Vec3d(Fx.rand(-1, 1), 0, Fx.rand(-1, 1));
        push(e, d.normalize().multiply(strength).add(0, lift, 0));
    }

    // ------------------------------------------------------------------ aiming and places

    /** Where you are looking (block or air at max range). */
    public static Vec3d aim(Ctx c, double range) {
        HitResult hit = c.p().raycast(range, 1f, false);
        if (hit.getType() == HitResult.Type.MISS) return c.eye().add(c.look().multiply(range));
        return hit.getPos();
    }

    /** Ground level near a point (scans up and down), so effects sit on the floor. */
    public static Vec3d ground(ServerWorld w, Vec3d at) {
        BlockPos start = BlockPos.ofFloored(at);
        for (int dy = 3; dy >= -16; dy--) {
            BlockPos pos = start.add(0, dy, 0);
            BlockState below = w.getBlockState(pos.down());
            if (w.getBlockState(pos).isAir() && w.getBlockState(pos.up()).isAir() && !below.isAir()) {
                return new Vec3d(at.x, pos.getY(), at.z);
            }
        }
        return at;
    }

    /** A spot near {@code target} where your body fits, or null. */
    public static Vec3d safeSpot(Ctx c, Vec3d target) {
        Vec3d[] tries = {Vec3d.ZERO, new Vec3d(0, 1, 0), new Vec3d(0, -1, 0), new Vec3d(0, 2, 0),
                new Vec3d(0.6, 0, 0), new Vec3d(-0.6, 0, 0), new Vec3d(0, 0, 0.6), new Vec3d(0, 0, -0.6)};
        Vec3d base = new Vec3d(Math.floor(target.x) + 0.5, Math.floor(target.y), Math.floor(target.z) + 0.5);
        for (Vec3d off : tries) {
            Vec3d at = base.add(off);
            Box box = c.p().getBoundingBox().offset(at.subtract(c.p().getEntityPos()));
            if (c.w().isSpaceEmpty(c.p(), box)) return at;
        }
        return null;
    }

    public static void teleport(Ctx c, Vec3d at) {
        c.p().teleport(c.w(), at.x, at.y, at.z, java.util.Set.of(), c.p().getYaw(), c.p().getPitch(), false);
        c.p().fallDistance = 0;
    }

    // ------------------------------------------------------------------ meteors

    /**
     * A burning block falls from the sky onto {@code target} with a warning ring first,
     * then explodes. {@code warn} ticks of warning, {@code fall} ticks of falling.
     */
    public static void meteor(Ctx c, Vec3d target, BlockState look, int color, int warn, int fall, float power,
                              boolean breakBlocks, Entity source) {
        ServerWorld w = c.w();
        Vec3d ground = ground(w, target);
        Anim.groundRing(c, ground, color, 4.5f, Math.max(2, warn / 2), warn / 2 + fall, 4);
        Scheduler.repeat(c.p(), warn + fall, age -> Fx.ring(w, Fx.dust(color, 1.3f), ground.add(0, 0.15, 0),
                2.2 * (1 - age / (double) (warn + fall)) + 0.3, 16, age * 0.3));
        Scheduler.later(c.p(), warn, () -> {
            Vec3d sky = ground.add(Fx.rand(-6, 6), 34, Fx.rand(-6, 6));
            DisplayEntity rock = Vfx.block(w, sky, look, 1.6f, fall + 6);
            DisplayEntity glow = Vfx.glow(w, sky, Vfx.Sprite.FLARE, color, 3.5f, fall + 6);
            Fx.sound(w, ground, net.minecraft.sound.SoundEvents.ENTITY_GHAST_SHOOT, 1.5f, 0.5f);
            Scheduler.repeat(c.p(), fall, age -> {
                double t = (age + 1) / (double) fall;
                Vec3d at = sky.lerp(ground, t);
                Vfx.moveTo(rock, at);
                Vfx.moveTo(glow, at);
                if (age % 2 == 0) Vfx.blockTo(rock, 1.6f, new Quaternionf().rotateXYZ(age * 0.4f, age * 0.3f, age * 0.2f), 2);
                Fx.p(w, net.minecraft.particle.ParticleTypes.FLAME, at, 6, 0.4, 0.02);
                Fx.p(w, net.minecraft.particle.ParticleTypes.LARGE_SMOKE, at, 3, 0.3, 0.02);
            });
            Scheduler.later(c.p(), fall, () -> {
                Vfx.kill(rock);
                Vfx.kill(glow);
                w.createExplosion(source, ground.x, ground.y, ground.z, power,
                        breakBlocks ? World.ExplosionSourceType.TNT : World.ExplosionSourceType.NONE);
                Fx.p(w, net.minecraft.particle.ParticleTypes.LAVA, ground, 30, 1.5, 0.3);
                Fx.p(w, Fx.dust(color, 2f), ground.add(0, 1, 0), 40, 1.5, 0.2);
                Anim.flash(c, ground.add(0, 1, 0), Vfx.Sprite.SHELL, color, power * 2.5f, 2, 2, 6);
                Fx.shake(w, ground, 1.5f + power * 0.3f, 20);
            });
        });
    }
}

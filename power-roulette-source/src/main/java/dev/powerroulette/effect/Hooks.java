package dev.powerroulette.effect;

import dev.powerroulette.PowerRoulette;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;

/** Connects damage / death events to the active powers and curses. */
public final class Hooks {

    /** Set while a hook deals its own extra damage, so it doesn't trigger itself again. */
    private static boolean inHook;

    /** Mobs frozen by Time Stop carry this tag (so they unfreeze even after a crash). */
    public static final String FROZEN = "proulette_frozen";

    private Hooks() {
    }

    public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayerEntity p)) return true;
        Effect e = Roulette.current(p);
        if (e == null) return true;
        if (e.flags.contains(Effect.Flag.GOD) && !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (e.flags.contains(Effect.Flag.NO_FALL) && source.isIn(DamageTypeTags.IS_FALL)) return false;
        if (e.flags.contains(Effect.Flag.FIRE_IMMUNE) && source.isIn(DamageTypeTags.IS_FIRE)) return false;
        if (e.flags.contains(Effect.Flag.LIGHTNING_IMMUNE) && source.isIn(DamageTypeTags.IS_LIGHTNING)) return false;
        if (e.flags.contains(Effect.Flag.EXPLOSION_IMMUNE) && source.isIn(DamageTypeTags.IS_EXPLOSION)) return false;
        if (e.allowHurt != null && !inHook) return e.allowHurt.allow(Ctx.of(p), source, amount);
        return true;
    }

    public static void afterDamage(LivingEntity entity, DamageSource source, float damage) {
        if (inHook || damage <= 0) return;
        inHook = true;
        try {
            if (entity instanceof ServerPlayerEntity p) {
                Effect e = Roulette.current(p);
                if (e != null && e.onHurt != null) e.onHurt.hurt(Ctx.of(p), source, damage);
            }
            Entity attacker = source.getAttacker();
            if (attacker instanceof ServerPlayerEntity p && attacker != entity) {
                Effect e = Roulette.current(p);
                if (e != null && e.onHit != null) e.onHit.hit(Ctx.of(p), entity, damage, source);
            }
        } catch (Throwable t) {
            PowerRoulette.LOG.error("Power Roulette damage hook failed", t);
        } finally {
            inHook = false;
        }
    }

    /** Deals damage from inside a hook without starting the hooks again. Ignores the hurt cooldown. */
    public static void extraDamage(LivingEntity target, DamageSource source, float amount) {
        boolean was = inHook;
        inHook = true;
        try {
            target.timeUntilRegen = 0;
            target.damage((net.minecraft.server.world.ServerWorld) target.getEntityWorld(), source, amount);
        } finally {
            inHook = was;
        }
    }

    /** Return true to let the player die. */
    public static boolean allowDeath(LivingEntity entity) {
        if (!(entity instanceof ServerPlayerEntity p)) return true;
        Effect e = Roulette.current(p);
        if (e == null || e.onDeath == null) return true;
        return !e.onDeath.test(Ctx.of(p));
    }

    // ------------------------------------------------------------------ flags that need upkeep

    static void tickFlags(Ctx c, Effect e) {
        ServerPlayerEntity p = c.p();
        if (e.flags.contains(Effect.Flag.FLIGHT) && !p.getAbilities().allowFlying) {
            p.getAbilities().allowFlying = true;
            p.sendAbilitiesUpdate();
        }
        if (e.flags.contains(Effect.Flag.NO_FALL) || e.flags.contains(Effect.Flag.FLIGHT)) {
            if (p.getVelocity().y > -0.5) p.fallDistance = 0;
        }
        if (e.flags.contains(Effect.Flag.FIRE_IMMUNE) && p.isOnFire() && p.age % 10 == 0) {
            // stays on fire for the look, but never hurts
            p.setFireTicks(Math.min(p.getFireTicks(), 40));
        }
    }

    static void endFlags(Ctx c, Effect e) {
        ServerPlayerEntity p = c.p();
        if (e.flags.contains(Effect.Flag.FLIGHT) && !p.isCreative() && !p.isSpectator()) {
            p.getAbilities().allowFlying = false;
            if (p.getAbilities().flying) {
                p.getAbilities().flying = false;
                // a soft landing: no fall damage for a few seconds
                p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                        net.minecraft.entity.effect.StatusEffects.SLOW_FALLING, 100, 0));
            }
            p.sendAbilitiesUpdate();
        }
    }

    /** Called when an entity loads: frozen mobs left over from a quit or crash wake up again. */
    public static void onEntityLoad(Entity entity) {
        if (entity instanceof MobEntity m && m.getCommandTags().contains(FROZEN)) {
            m.removeCommandTag(FROZEN);
            m.setAiDisabled(false);
            m.setNoGravity(false);
        }
    }
}

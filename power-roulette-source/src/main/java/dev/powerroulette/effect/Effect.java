package dev.powerroulette.effect;

import dev.powerroulette.PowerRoulette;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * One super power or curse. Built with the small builder methods below, e.g.
 * {@code new Effect("swift", "Swift Feet", ..).potion(StatusEffects.SPEED, 0)}.
 * While it is active it lasts until the next swap.
 */
public final class Effect {

    /** Simple built-in behaviours checked by {@link Hooks}. */
    public enum Flag {
        NO_FALL, FIRE_IMMUNE, LIGHTNING_IMMUNE, EXPLOSION_IMMUNE, GOD, DOUBLE_JUMP, FLIGHT
    }

    public interface HitHook {
        /** The player hit {@code target} for {@code amount} damage. */
        void hit(Ctx c, LivingEntity target, float amount, DamageSource source);
    }

    public interface HurtHook {
        /** The player took {@code amount} damage. */
        void hurt(Ctx c, DamageSource source, float amount);
    }

    public interface AllowHurt {
        /** Return false to cancel the damage. */
        boolean allow(Ctx c, DamageSource source, float amount);
    }

    public interface Ability {
        /** Return true if it was used (starts the cooldown). */
        boolean use(Ctx c);
    }

    private record Potion(RegistryEntry<StatusEffect> type, int amplifier) {
    }

    private record Attr(RegistryEntry<EntityAttribute> attr, Identifier id, double value, EntityAttributeModifier.Operation op) {
    }

    public final String id;
    public final String name;
    public final String description;
    public final Tier tier;
    public final int color;

    private final List<Potion> potions = new ArrayList<>();
    private final List<Attr> attrs = new ArrayList<>();
    public final Set<Flag> flags = EnumSet.noneOf(Flag.class);

    private Consumer<Ctx> onStart = c -> { };
    private Consumer<Ctx> onEnd = c -> { };
    private BiConsumer<Ctx, Integer> onTick = (c, age) -> { };
    public HitHook onHit;
    public HurtHook onHurt;
    public AllowHurt allowHurt;
    public Predicate<Ctx> onDeath;

    public String abilityName;
    public String abilityDesc;
    public int abilityCooldown;
    public Ability ability;

    public Effect(String id, String name, Tier tier, int color, String description) {
        this.id = id;
        this.name = name;
        this.tier = tier;
        this.color = color;
        this.description = description;
    }

    public boolean good() {
        return tier.good;
    }

    // ------------------------------------------------------------------ builder

    /** A potion effect that stays on (amplifier 0 = level I). */
    public Effect potion(RegistryEntry<StatusEffect> type, int amplifier) {
        potions.add(new Potion(type, amplifier));
        return this;
    }

    public Effect attr(RegistryEntry<EntityAttribute> attr, double value, EntityAttributeModifier.Operation op) {
        attrs.add(new Attr(attr, PowerRoulette.id(id + "_" + attrs.size()), value, op));
        return this;
    }

    public Effect flag(Flag... f) {
        flags.addAll(List.of(f));
        return this;
    }

    /** Runs when the effect is gained (after the reveal animation starts). */
    public Effect start(Consumer<Ctx> c) {
        this.onStart = c;
        return this;
    }

    /** Runs every tick while active. {@code age} counts ticks since it was gained. */
    public Effect tick(BiConsumer<Ctx, Integer> c) {
        this.onTick = c;
        return this;
    }

    public Effect end(Consumer<Ctx> c) {
        this.onEnd = c;
        return this;
    }

    public Effect onHit(HitHook h) {
        this.onHit = h;
        return this;
    }

    public Effect onHurt(HurtHook h) {
        this.onHurt = h;
        return this;
    }

    public Effect allowHurt(AllowHurt h) {
        this.allowHurt = h;
        return this;
    }

    /** Return true to cancel a death (the hook must heal the player). */
    public Effect onDeath(Predicate<Ctx> h) {
        this.onDeath = h;
        return this;
    }

    /** An active ability on the Power key (R by default). */
    public Effect ability(String name, String desc, int cooldownTicks, Ability a) {
        this.abilityName = name;
        this.abilityDesc = desc;
        this.abilityCooldown = cooldownTicks;
        this.ability = a;
        return this;
    }

    // ------------------------------------------------------------------ lifecycle

    /** Puts the potions and attributes on (safe to call again, it never stacks). */
    public void ensure(Ctx c) {
        LivingEntity p = c.p();
        for (Potion po : potions) {
            StatusEffectInstance cur = p.getStatusEffect(po.type());
            if (cur == null || cur.getAmplifier() < po.amplifier() || (cur.getDuration() >= 0 && cur.getDuration() < 220)) {
                p.addStatusEffect(new StatusEffectInstance(po.type(), StatusEffectInstance.INFINITE, po.amplifier(), true, false, true));
            }
        }
        for (Attr a : attrs) {
            EntityAttributeInstance inst = p.getAttributeInstance(a.attr());
            if (inst == null || inst.hasModifier(a.id())) continue;
            inst.addTemporaryModifier(new EntityAttributeModifier(a.id(), a.value(), a.op()));
            if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        }
    }

    public void begin(Ctx c) {
        ensure(c);
        try {
            onStart.accept(c);
        } catch (Throwable t) {
            PowerRoulette.LOG.error("Start of {} failed", id, t);
        }
    }

    public void tickActive(Ctx c, int age) {
        if (age % 20 == 0) ensure(c);
        onTick.accept(c, age);
    }

    public void finish(Ctx c) {
        LivingEntity p = c.p();
        for (Potion po : potions) {
            StatusEffectInstance cur = p.getStatusEffect(po.type());
            if (cur != null && cur.isInfinite()) p.removeStatusEffect(po.type());
        }
        for (Attr a : attrs) {
            EntityAttributeInstance inst = p.getAttributeInstance(a.attr());
            if (inst != null) inst.removeModifier(a.id());
        }
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        try {
            onEnd.accept(c);
        } catch (Throwable t) {
            PowerRoulette.LOG.error("End of {} failed", id, t);
        }
    }
}

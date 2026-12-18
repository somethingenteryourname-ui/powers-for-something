package dev.powerroulette.effect;

import dev.powerroulette.Config;
import dev.powerroulette.net.Net;
import dev.powerroulette.net.SpinS2C;
import dev.powerroulette.net.StateS2C;
import dev.powerroulette.util.Fx;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The roulette itself: counts down, plays the swap animation, rolls a new power or curse
 * and swaps it in (the old one is lost).
 * <pre>
 *   ... power active ...  | 3s charge-up | 2.5s reel spins | new power lands ...
 * </pre>
 */
public final class Roulette {

    /** How long the reel spins on screen (ticks). The old effect is gone while it spins. */
    public static final int SPIN = 50;
    /** The charge-up animation before the reel spins (ticks). */
    public static final int CHARGE = 60;

    private static final Random RANDOM = Random.create();

    static final class Session {
        Effect current;
        Effect pending;
        int ticksLeft;
        int age;
        int cooldown;
        int rolls;
        String lastId = "";
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static long serverTicks;

    private Roulette() {
    }

    public static int interval() {
        return Config.get().intervalSeconds * 20;
    }

    /** The power or curse a player has right now (null while the reel spins, or when off). */
    public static Effect current(ServerPlayerEntity p) {
        Session s = SESSIONS.get(p.getUuid());
        return s == null ? null : s.current;
    }

    public static boolean isActive(ServerPlayerEntity p) {
        return RouletteData.get(p).active();
    }

    // ------------------------------------------------------------------ commands

    public static boolean start(ServerPlayerEntity p) {
        if (isActive(p)) return false;
        Session s = new Session();
        s.ticksLeft = SPIN + CHARGE + 30;
        s.rolls = RouletteData.get(p).rolls();
        SESSIONS.put(p.getUuid(), s);
        save(p, s);
        Ctx c = Ctx.of(p);
        Anim.awaken(c);
        p.sendMessage(Text.literal("\u2726 The Power Roulette awakens! ").formatted(Formatting.GOLD, Formatting.BOLD)
                .append(Text.literal("Every " + Config.get().intervalSeconds + " seconds you get a new super power... or a curse.")
                        .formatted(Formatting.YELLOW).styled(st -> st.withBold(false))), false);
        sync(p, s);
        return true;
    }

    public static boolean stop(ServerPlayerEntity p) {
        if (!isActive(p)) return false;
        Session s = SESSIONS.remove(p.getUuid());
        Ctx c = Ctx.of(p);
        if (s != null && s.current != null) finish(c, s.current);
        Anim.sleep(c);
        RouletteData.set(p, new RouletteData(false, "", 0, s == null ? 0 : s.rolls));
        Net.send(p, new StateS2C(false, "", 0, interval(), 0, 0));
        p.sendMessage(Text.literal("The Power Roulette goes quiet. Your power is gone.").formatted(Formatting.GRAY), false);
        return true;
    }

    /** Spin right now. {@code forced} picks the result (null = random). */
    public static boolean reroll(ServerPlayerEntity p, Effect forced) {
        Session s = session(p);
        if (s == null) return false;
        s.ticksLeft = SPIN;
        beginSpin(p, s, forced);
        save(p, s);
        sync(p, s);
        return true;
    }

    public static int ticksLeft(ServerPlayerEntity p) {
        Session s = SESSIONS.get(p.getUuid());
        return s == null ? 0 : s.ticksLeft;
    }

    public static int rolls(ServerPlayerEntity p) {
        Session s = SESSIONS.get(p.getUuid());
        return s == null ? RouletteData.get(p).rolls() : s.rolls;
    }

    /** New interval: if the next swap is further away than that, bring it closer. */
    public static void onIntervalChanged(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            Session s = SESSIONS.get(p.getUuid());
            if (s != null && s.ticksLeft > interval()) s.ticksLeft = interval();
        }
    }

    // ------------------------------------------------------------------ keys from the client

    public static void useAbility(ServerPlayerEntity p) {
        Session s = SESSIONS.get(p.getUuid());
        if (s == null || s.current == null || s.current.ability == null || !p.isAlive()) return;
        if (s.cooldown > 0) {
            p.sendMessage(Text.literal(s.current.abilityName + " is recharging: " + String.format("%.1fs", s.cooldown / 20f))
                    .formatted(Formatting.RED), true);
            return;
        }
        boolean used;
        try {
            used = s.current.ability.use(Ctx.of(p));
        } catch (Throwable t) {
            dev.powerroulette.PowerRoulette.LOG.error("Ability of {} failed", s.current.id, t);
            used = false;
        }
        if (used) {
            s.cooldown = s.current.abilityCooldown;
            sync(p, s);
        }
    }

    public static void doubleJump(ServerPlayerEntity p) {
        Effect e = current(p);
        if (e == null || !e.flags.contains(Effect.Flag.DOUBLE_JUMP)) return;
        p.fallDistance = 0;
        Ctx c = Ctx.of(p);
        Vec3d at = c.pos();
        Fx.ringOut(c.w(), ParticleTypes.CLOUD, at, 0.3, 16, 0.15);
        Fx.ring(c.w(), Fx.dust(e.color, 1.2f), at, 0.8, 16, 0);
        Fx.sound(c.w(), at, SoundEvents.ENTITY_BREEZE_JUMP, 0.8f, 1.2f);
    }

    // ------------------------------------------------------------------ ticking

    private static Session session(ServerPlayerEntity p) {
        RouletteData d = RouletteData.get(p);
        if (!d.active()) return null;
        Session s = SESSIONS.get(p.getUuid());
        if (s != null) return s;
        // coming back to a world / rejoining: pick up where you left off
        s = new Session();
        s.ticksLeft = Math.max(1, Math.min(d.ticksLeft(), interval()));
        s.rolls = d.rolls();
        Effect e = Effects.get(d.effectId());
        if (s.ticksLeft <= SPIN) {
            s.pending = e != null ? e : pick("");
            Net.send(p, new SpinS2C(s.pending.id, s.ticksLeft));
        } else if (e != null) {
            s.current = e;
            s.lastId = e.id;
            e.ensure(Ctx.of(p));
        }
        SESSIONS.put(p.getUuid(), s);
        return s;
    }

    public static void tick(MinecraftServer server) {
        serverTicks++;
        for (ServerPlayerEntity p : new ArrayList<>(server.getPlayerManager().getPlayerList())) {
            try {
                tickPlayer(p);
            } catch (Throwable t) {
                dev.powerroulette.PowerRoulette.LOG.error("Power Roulette tick failed", t);
            }
        }
    }

    private static void tickPlayer(ServerPlayerEntity p) {
        Session s = session(p);
        if (s == null) return;
        if (!p.isAlive()) return; // the timer waits while you're dead
        Ctx c = Ctx.of(p);

        if (s.current != null) {
            s.current.tickActive(c, s.age);
            Hooks.tickFlags(c, s.current);
            s.age++;
        }
        if (s.cooldown > 0) s.cooldown--;

        s.ticksLeft--;
        int tl = s.ticksLeft;
        if (tl > SPIN && tl <= SPIN + CHARGE) {
            int age = SPIN + CHARGE - tl;
            Anim.charge(c, s.current, age / (float) CHARGE, age);
        }
        if (tl > SPIN && tl <= SPIN + 100 && (tl - SPIN) % 20 == 0) {
            int secs = (tl - SPIN) / 20;
            p.sendMessage(Text.literal("Swap in " + secs + "...").formatted(secs <= 2 ? Formatting.RED : Formatting.GOLD, Formatting.BOLD), true);
        }
        if (tl == SPIN) {
            beginSpin(p, s, null);
        } else if (tl > 0 && tl < SPIN) {
            Anim.spinTick(c, SPIN - tl, SPIN);
        }
        if (tl <= 0) land(p, s);

        if (serverTicks % 10 == 0) sync(p, s);
        if (serverTicks % 20 == 0) save(p, s);
    }

    private static void beginSpin(ServerPlayerEntity p, Session s, Effect forced) {
        Ctx c = Ctx.of(p);
        if (s.current != null) {
            Effect old = s.current;
            s.current = null;
            finish(c, old);
            Anim.shatter(c, old);
            p.sendMessage(Text.literal("You lost ").formatted(Formatting.GRAY)
                    .append(Text.literal(old.name).withColor(old.color))
                    .append(Text.literal(".").formatted(Formatting.GRAY)), true);
        }
        s.pending = forced != null ? forced : pick(s.lastId);
        s.cooldown = 0;
        Anim.spinStart(c, SPIN);
        Net.send(p, new SpinS2C(s.pending.id, SPIN));
        sync(p, s);
    }

    private static void land(ServerPlayerEntity p, Session s) {
        Effect e = s.pending != null ? s.pending : pick(s.lastId);
        s.pending = null;
        s.current = e;
        s.lastId = e.id;
        s.age = 0;
        s.cooldown = 0;
        s.rolls++;
        s.ticksLeft = interval();
        Ctx c = Ctx.of(p);
        Anim.reveal(c, e);
        e.begin(c);
        announce(p, e);
        save(p, s);
        sync(p, s);
    }

    private static void finish(Ctx c, Effect e) {
        e.finish(c);
        Hooks.endFlags(c, e);
    }

    private static void announce(ServerPlayerEntity p, Effect e) {
        MutableText head = e.good()
                ? Text.literal("\u2726 SUPER POWER: ").formatted(Formatting.GOLD, Formatting.BOLD)
                : Text.literal("\u2620 CURSE: ").formatted(Formatting.DARK_RED, Formatting.BOLD);
        p.sendMessage(head.append(Text.literal(e.name).withColor(e.color).styled(st -> st.withBold(true)))
                .append(Text.literal("  [" + e.tier.label + "]").withColor(e.tier.color).styled(st -> st.withBold(false))), false);
        p.sendMessage(Text.literal("  " + e.description).formatted(Formatting.GRAY), false);
        if (e.ability != null) {
            p.sendMessage(Text.literal("  Press ").formatted(Formatting.GRAY)
                    .append(Text.keybind("key.powerroulette.ability").formatted(Formatting.YELLOW))
                    .append(Text.literal(" to use ").formatted(Formatting.GRAY))
                    .append(Text.literal(e.abilityName).withColor(e.color))
                    .append(Text.literal(": " + e.abilityDesc).formatted(Formatting.GRAY)), false);
        }
    }

    /** Super power or curse, then a tier by its weight, then one of that tier (never the same one twice in a row). */
    public static Effect pick(String lastId) {
        boolean good = RANDOM.nextInt(100) < Config.get().goodChance;
        int total = 0;
        for (Tier t : Tier.values()) if (t.good == good && !Effects.of(t).isEmpty()) total += t.weight;
        int roll = RANDOM.nextInt(Math.max(1, total));
        Tier tier = null;
        for (Tier t : Tier.values()) {
            if (t.good != good || Effects.of(t).isEmpty()) continue;
            roll -= t.weight;
            if (roll < 0) {
                tier = t;
                break;
            }
        }
        if (tier == null) tier = good ? Tier.MILD : Tier.BARELY;
        List<Effect> options = new ArrayList<>(Effects.of(tier));
        if (options.size() > 1) options.removeIf(e -> e.id.equals(lastId));
        return options.get(RANDOM.nextInt(options.size()));
    }

    // ------------------------------------------------------------------ saving / syncing

    private static void save(ServerPlayerEntity p, Session s) {
        Effect e = s.current != null ? s.current : s.pending;
        RouletteData.set(p, new RouletteData(true, e == null ? "" : e.id, s.ticksLeft, s.rolls));
    }

    private static void sync(ServerPlayerEntity p, Session s) {
        Effect e = s.current;
        Net.send(p, new StateS2C(true, e == null ? "" : e.id, Math.max(0, s.ticksLeft), interval(), s.cooldown,
                e == null || e.ability == null ? 0 : e.abilityCooldown));
    }

    public static void onJoin(ServerPlayerEntity p) {
        Session s = session(p);
        if (s != null) {
            sync(p, s);
            p.sendMessage(Text.literal("The Power Roulette is still running.").formatted(Formatting.GOLD), true);
        } else {
            Net.send(p, new StateS2C(false, "", 0, interval(), 0, 0));
        }
    }

    /** Leaving: take the effect off cleanly (it comes back when you join again). */
    public static void onLeave(ServerPlayerEntity p) {
        Session s = SESSIONS.remove(p.getUuid());
        if (s == null) return;
        save(p, s);
        if (s.current != null) finish(Ctx.of(p), s.current);
    }

    public static void onRespawn(ServerPlayerEntity p) {
        Session s = SESSIONS.get(p.getUuid());
        if (s == null) return;
        if (s.current != null) s.current.ensure(Ctx.of(p));
        sync(p, s);
    }

    public static void onServerStopping(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) onLeave(p);
        SESSIONS.clear();
    }
}

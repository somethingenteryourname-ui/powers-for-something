package dev.powerroulette.client;

import dev.powerroulette.effect.Effect;
import dev.powerroulette.effect.Effects;
import dev.powerroulette.effect.Roulette;
import dev.powerroulette.net.StateS2C;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** What the client knows: the current power/curse, the timer, and the reel animation. */
public final class ClientRoulette {

    public static boolean active;
    public static Effect current;
    public static int ticksLeft;
    public static int interval = 1200;
    public static int cooldown;
    public static int cooldownTotal;

    // ---- reel
    public static Effect spinResult;
    public static List<Effect> reel = new ArrayList<>();
    public static long spinStart;
    public static long spinMillis;
    public static int lastReelIndex = -1;

    // ---- reveal banner
    public static Effect revealed;
    public static long revealStart;
    public static final long REVEAL_MILLIS = 4200;

    private static final Random RANDOM = new Random();

    private ClientRoulette() {
    }

    public static void apply(StateS2C s) {
        active = s.active();
        Effect e = Effects.get(s.effectId());
        current = e;
        ticksLeft = s.ticksLeft();
        interval = Math.max(20, s.interval());
        cooldown = s.cooldown();
        cooldownTotal = s.cooldownTotal();
        if (!active) {
            spinResult = null;
            revealed = null;
        }
    }

    public static void startSpin(String resultId, int ticks) {
        Effect result = Effects.get(resultId);
        if (result == null) return;
        spinResult = result;
        spinStart = System.currentTimeMillis();
        spinMillis = Math.max(500, ticks * 50L);
        lastReelIndex = -1;
        revealed = null;
        // a long strip of random powers and curses that ends on the result
        List<Effect> all = Effects.all();
        reel = new ArrayList<>();
        int n = 26 + Math.min(14, ticks / 4);
        Effect prev = null;
        for (int i = 0; i < n - 1; i++) {
            Effect pick;
            do {
                pick = all.get(RANDOM.nextInt(all.size()));
            } while (pick == prev && all.size() > 1);
            reel.add(pick);
            prev = pick;
        }
        reel.add(result);
        // two more after the result so the strip doesn't end at the window
        reel.add(all.get(RANDOM.nextInt(all.size())));
        reel.add(all.get(RANDOM.nextInt(all.size())));
    }

    /** 0..1 progress of the reel (1 = landed). */
    public static float spinProgress() {
        if (spinResult == null) return 1f;
        return Math.min(1f, (System.currentTimeMillis() - spinStart) / (float) spinMillis);
    }

    /** Reel position in rows (fractional), eased so it slows down at the end. */
    public static double reelPosition() {
        float t = spinProgress();
        double eased = 1 - Math.pow(1 - t, 4);
        return eased * (reel.size() - 3);
    }

    public static boolean spinning() {
        return spinResult != null;
    }

    public static void tick() {
        if (ticksLeft > 0) ticksLeft--;
        if (cooldown > 0) cooldown--;
        // the reel finished: show the big reveal banner
        if (spinResult != null && System.currentTimeMillis() - spinStart > spinMillis + 350) {
            revealed = spinResult;
            revealStart = System.currentTimeMillis();
            spinResult = null;
        }
        if (revealed != null && System.currentTimeMillis() - revealStart > REVEAL_MILLIS) revealed = null;
    }

    /** Seconds until the reel starts spinning. */
    public static int secondsToSwap() {
        return Math.max(0, (ticksLeft - Roulette.SPIN + 19) / 20);
    }

    public static void reset() {
        active = false;
        current = null;
        spinResult = null;
        revealed = null;
        ticksLeft = 0;
        cooldown = 0;
    }
}

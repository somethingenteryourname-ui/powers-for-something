package dev.powerroulette.client;

import dev.powerroulette.Config;

/** Camera shake for big blasts (the server says how strong). Applied in {@code CameraMixin}. */
public final class CameraShake {

    private static float strength;
    private static int ticksLeft;
    private static int total;

    private CameraShake() {
    }

    public static void start(float s, int ticks) {
        if (!Config.get().cameraShake) return;
        if (s >= strength * (ticksLeft / (float) Math.max(1, total))) {
            strength = s;
            ticksLeft = ticks;
            total = ticks;
        }
    }

    public static void tick() {
        if (ticksLeft > 0) ticksLeft--;
    }

    /** Yaw and pitch offset for this frame, or null when not shaking. */
    public static float[] offset() {
        if (ticksLeft <= 0 || total <= 0 || !Config.get().cameraShake) return null;
        float fade = ticksLeft / (float) total;
        float amp = strength * fade * fade;
        double t = System.nanoTime() / 1.0e9;
        float yaw = (float) ((Math.sin(t * 47.0) + Math.sin(t * 29.0 + 1.3) * 0.6) * amp);
        float pitch = (float) ((Math.sin(t * 53.0 + 2.1) + Math.sin(t * 31.0) * 0.5) * amp * 0.7);
        return new float[]{yaw, pitch};
    }
}

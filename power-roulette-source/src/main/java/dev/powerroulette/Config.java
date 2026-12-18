package dev.powerroulette;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Settings, saved in config/powerroulette.json. Most can be changed in-game with /roulette commands.
 */
public final class Config {

    public static Config INSTANCE = new Config();

    /** Seconds between swaps. */
    public int intervalSeconds = 60;
    /** Chance (0-100) that a roll is a super power instead of a curse. */
    public int goodChance = 50;
    /** Curses like Meteor Hunted may blow up blocks. */
    public boolean curseBlockDamage = true;
    /** Powers like Meteor Storm may blow up blocks. */
    public boolean powerBlockDamage = true;
    /** Shake the camera on big moments. */
    public boolean cameraShake = true;
    /** 0.25 .. 1.0: how many particles effects spawn. */
    public double particleDensity = 1.0;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("powerroulette.json");
    }

    public static Config get() {
        return INSTANCE;
    }

    public static void load() {
        try {
            Path f = file();
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f)) {
                    Config c = GSON.fromJson(r, Config.class);
                    if (c != null) INSTANCE = c;
                }
            }
        } catch (Throwable t) {
            PowerRoulette.LOG.warn("Could not read Power Roulette settings, using defaults", t);
        }
        INSTANCE.clamp();
        save();
    }

    public static void save() {
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            try (Writer w = Files.newBufferedWriter(f)) {
                GSON.toJson(INSTANCE, w);
            }
        } catch (Throwable t) {
            PowerRoulette.LOG.warn("Could not save Power Roulette settings", t);
        }
    }

    private void clamp() {
        intervalSeconds = Math.max(10, Math.min(3600, intervalSeconds));
        goodChance = Math.max(0, Math.min(100, goodChance));
        particleDensity = Math.max(0.25, Math.min(1.0, particleDensity));
    }
}

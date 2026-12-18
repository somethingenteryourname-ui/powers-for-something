package dev.powerroulette.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.powerroulette.PowerRoulette;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Saved with the player (kept through death): is the roulette running, what they have now,
 * and how long until the next swap. So quitting and coming back picks up where you left off.
 */
public record RouletteData(boolean active, String effectId, int ticksLeft, int rolls) {

    public static final RouletteData OFF = new RouletteData(false, "", 0, 0);

    public static final Codec<RouletteData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("active", false).forGetter(RouletteData::active),
            Codec.STRING.optionalFieldOf("effect", "").forGetter(RouletteData::effectId),
            Codec.INT.optionalFieldOf("ticks_left", 0).forGetter(RouletteData::ticksLeft),
            Codec.INT.optionalFieldOf("rolls", 0).forGetter(RouletteData::rolls)
    ).apply(i, RouletteData::new));

    public static AttachmentType<RouletteData> TYPE;

    public static void init() {
        TYPE = AttachmentRegistry.<RouletteData>create(PowerRoulette.id("roulette"),
                builder -> builder.persistent(CODEC).copyOnDeath().initializer(() -> OFF));
    }

    public static RouletteData get(ServerPlayerEntity p) {
        RouletteData d = p.getAttached(TYPE);
        return d == null ? OFF : d;
    }

    public static void set(ServerPlayerEntity p, RouletteData d) {
        p.setAttached(TYPE, d);
    }
}

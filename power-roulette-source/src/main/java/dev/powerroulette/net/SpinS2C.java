package dev.powerroulette.net;

import dev.powerroulette.PowerRoulette;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Start the roulette reel on screen. It lands on {@code resultId} after {@code ticks}. */
public record SpinS2C(String resultId, int ticks) implements CustomPayload {

    public static final CustomPayload.Id<SpinS2C> ID = new CustomPayload.Id<>(PowerRoulette.id("spin"));

    public static final PacketCodec<RegistryByteBuf, SpinS2C> CODEC =
            PacketCodec.tuple(PacketCodecs.STRING, SpinS2C::resultId, PacketCodecs.VAR_INT, SpinS2C::ticks, SpinS2C::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}

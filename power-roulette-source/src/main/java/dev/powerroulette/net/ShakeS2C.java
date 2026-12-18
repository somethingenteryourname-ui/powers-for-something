package dev.powerroulette.net;

import dev.powerroulette.PowerRoulette;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Shake the camera: strength (degrees) and how long (ticks). */
public record ShakeS2C(float strength, int ticks) implements CustomPayload {

    public static final CustomPayload.Id<ShakeS2C> ID = new CustomPayload.Id<>(PowerRoulette.id("shake"));

    public static final PacketCodec<RegistryByteBuf, ShakeS2C> CODEC =
            PacketCodec.tuple(PacketCodecs.FLOAT, ShakeS2C::strength, PacketCodecs.VAR_INT, ShakeS2C::ticks, ShakeS2C::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}

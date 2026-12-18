package dev.powerroulette.net;

import dev.powerroulette.PowerRoulette;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** The client double jumped (Double Jump power). */
public record DoubleJumpC2S() implements CustomPayload {

    public static final CustomPayload.Id<DoubleJumpC2S> ID = new CustomPayload.Id<>(PowerRoulette.id("double_jump"));
    public static final DoubleJumpC2S INSTANCE = new DoubleJumpC2S();
    public static final PacketCodec<RegistryByteBuf, DoubleJumpC2S> CODEC = PacketCodec.unit(INSTANCE);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}

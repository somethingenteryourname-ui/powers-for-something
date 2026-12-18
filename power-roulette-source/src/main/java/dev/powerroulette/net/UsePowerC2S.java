package dev.powerroulette.net;

import dev.powerroulette.PowerRoulette;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** The ability key was pressed (powers that have an active ability). */
public record UsePowerC2S() implements CustomPayload {

    public static final CustomPayload.Id<UsePowerC2S> ID = new CustomPayload.Id<>(PowerRoulette.id("use_power"));
    public static final UsePowerC2S INSTANCE = new UsePowerC2S();
    public static final PacketCodec<RegistryByteBuf, UsePowerC2S> CODEC = PacketCodec.unit(INSTANCE);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}

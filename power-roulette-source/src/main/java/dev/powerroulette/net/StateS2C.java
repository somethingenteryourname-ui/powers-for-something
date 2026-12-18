package dev.powerroulette.net;

import dev.powerroulette.PowerRoulette;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/**
 * What the HUD shows: whether the roulette is running, the current power/curse ("" = none),
 * ticks until the next swap, the swap interval, and the cooldown of the current power's ability.
 */
public record StateS2C(boolean active, String effectId, int ticksLeft, int interval, int cooldown, int cooldownTotal)
        implements CustomPayload {

    public static final CustomPayload.Id<StateS2C> ID = new CustomPayload.Id<>(PowerRoulette.id("state"));

    public static final PacketCodec<RegistryByteBuf, StateS2C> CODEC = PacketCodec.tuple(
            PacketCodecs.BOOLEAN, StateS2C::active,
            PacketCodecs.STRING, StateS2C::effectId,
            PacketCodecs.VAR_INT, StateS2C::ticksLeft,
            PacketCodecs.VAR_INT, StateS2C::interval,
            PacketCodecs.VAR_INT, StateS2C::cooldown,
            PacketCodecs.VAR_INT, StateS2C::cooldownTotal,
            StateS2C::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}

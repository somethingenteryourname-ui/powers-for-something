package dev.powerroulette.net;

import dev.powerroulette.effect.Roulette;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

public final class Net {

    private Net() {
    }

    /** Payload types must be registered on both client and server. */
    public static void initCommon() {
        PayloadTypeRegistry.playC2S().register(UsePowerC2S.ID, UsePowerC2S.CODEC);
        PayloadTypeRegistry.playC2S().register(DoubleJumpC2S.ID, DoubleJumpC2S.CODEC);
        PayloadTypeRegistry.playS2C().register(StateS2C.ID, StateS2C.CODEC);
        PayloadTypeRegistry.playS2C().register(SpinS2C.ID, SpinS2C.CODEC);
        PayloadTypeRegistry.playS2C().register(ShakeS2C.ID, ShakeS2C.CODEC);
    }

    public static void initServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(UsePowerC2S.ID, (payload, context) -> Roulette.useAbility(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(DoubleJumpC2S.ID, (payload, context) -> Roulette.doubleJump(context.player()));
    }

    public static void send(ServerPlayerEntity p, CustomPayload payload) {
        if (ServerPlayNetworking.canSend(p, payload.getId())) ServerPlayNetworking.send(p, payload);
    }

    /** Camera shake for everyone near a big moment. */
    public static void shake(ServerWorld w, Vec3d at, float strength, double radius) {
        for (ServerPlayerEntity p : w.getPlayers()) {
            double d = p.getEntityPos().distanceTo(at);
            if (d > radius) continue;
            float s = (float) (strength * (1.0 - d / radius * 0.7));
            if (s < 0.15f) continue;
            send(p, new ShakeS2C(s, (int) (10 + strength * 6)));
        }
    }
}

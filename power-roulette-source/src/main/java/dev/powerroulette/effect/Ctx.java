package dev.powerroulette.effect;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

/** The player an effect is running on. */
public record Ctx(ServerPlayerEntity p, ServerWorld w) {

    public static Ctx of(ServerPlayerEntity p) {
        return new Ctx(p, (ServerWorld) p.getEntityWorld());
    }

    public Vec3d pos() {
        return p.getEntityPos();
    }

    public Vec3d eye() {
        return p.getEyePos();
    }

    public Vec3d look() {
        return p.getRotationVector();
    }

    /** Middle of the body. */
    public Vec3d mid() {
        return p.getEntityPos().add(0, p.getHeight() * 0.55, 0);
    }
}

package dev.powerroulette.mixin;

import dev.powerroulette.client.CameraShake;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shakes the camera during big blasts (only the view, your aim is not changed). */
@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    public abstract float getYaw();

    @Shadow
    public abstract float getPitch();

    @Inject(method = "update", at = @At("TAIL"))
    private void pa$shake(CallbackInfo ci) {
        float[] o = CameraShake.offset();
        if (o != null) setRotation(getYaw() + o[0], getPitch() + o[1]);
    }
}

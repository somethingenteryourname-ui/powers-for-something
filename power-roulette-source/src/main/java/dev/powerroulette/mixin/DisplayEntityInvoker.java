package dev.powerroulette.mixin;

import net.minecraft.entity.decoration.Brightness;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.AffineTransformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets the mod drive display entities (used for the big 3D power effects). */
@Mixin(DisplayEntity.class)
public interface DisplayEntityInvoker {

    @Invoker("setTransformation")
    void pa$setTransformation(AffineTransformation transformation);

    @Invoker("setInterpolationDuration")
    void pa$setInterpolationDuration(int ticks);

    @Invoker("setStartInterpolation")
    void pa$setStartInterpolation(int ticks);

    @Invoker("setTeleportDuration")
    void pa$setTeleportDuration(int ticks);

    @Invoker("setBillboardMode")
    void pa$setBillboardMode(DisplayEntity.BillboardMode mode);

    @Invoker("setBrightness")
    void pa$setBrightness(Brightness brightness);

    @Invoker("setViewRange")
    void pa$setViewRange(float range);

    @Invoker("setShadowRadius")
    void pa$setShadowRadius(float radius);
}

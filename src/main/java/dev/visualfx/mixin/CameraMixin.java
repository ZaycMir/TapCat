package dev.visualfx.mixin;

import dev.visualfx.fx.KillEffectManager;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Camera shake for explosions. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private float yaw;
    @Shadow private float pitch;
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void visualfx$shake(CallbackInfo ci) {
        if (KillEffectManager.shakeEnergy() <= 0.002f) return;
        this.setRotation(this.yaw + KillEffectManager.shakeYaw(), this.pitch + KillEffectManager.shakePitch());
    }
}
